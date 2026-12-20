package com.insightsforgelabs.kharchai.ingest.zero

import com.insightsforgelabs.kharchai.ingest.parser.BankParser
import com.insightsforgelabs.kharchai.ingest.parser.Direction
import com.insightsforgelabs.kharchai.ingest.parser.ParsedTxn
import com.insightsforgelabs.kharchai.ingest.parser.TxnType

/**
 * Zero-permission ingestion paths for the playProtectSafe flavor (also usable in fullSms).
 * All paths feed the existing pipeline: BankParser.parse -> MerchantNormalizer ->
 * RuleMatcher -> ExpenseRepository.onParsedTxn.
 */
object ZeroPermissionIngest {

    private val statementMimeTypes = setOf(
        "text/csv",
        "text/comma-separated-values",
        "text/plain",
        "application/csv",
        "application/vnd.ms-excel",
        "application/excel",
        "application/x-excel",
        "application/x-msexcel"
    )

    /** Android providers often assign generic or Excel MIME types to .csv files. */
    fun isSupportedStatementFile(displayName: String?, mimeType: String?): Boolean {
        val extension = displayName
            ?.substringAfterLast('.', missingDelimiterValue = "")
            ?.lowercase()
        val extensionSupported = extension == "csv" || extension == "txt"
        val mimeSupported = mimeType?.lowercase()?.substringBefore(';')?.trim() in statementMimeTypes
        return extensionSupported || mimeSupported
    }

    /**
     * Parses a single line of shared/pasted text as a bank/UPI SMS message.
     * Returns the parsed transaction or null if unparseable.
     */
    fun parseSharedText(text: String): ParsedTxn? {
        if (text.isBlank()) return null
        return BankParser.parse(sender = null, text = text.trim())
    }

    /**
     * Splits multi-line pasted text into lines and attempts to parse each as a transaction.
     * Returns a list of successfully parsed transactions.
     */
    fun parseMultiLinePaste(text: String): List<ParsedTxn> {
        return text.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                BankParser.parse(sender = null, text = line)?.copy(
                    smsHash = BankParser.messageHash(null, line),
                    source = "paste"
                )
            }
    }

    /**
     * Heuristic CSV/TXT bank-statement importer.
     * Maps columns (date, description/narration, debit, credit) heuristically,
     * parses each row's narration via BankParser-compatible logic, and generates
     * a dedupe hash from the raw row text.
     *
     * Expected formats (auto-detected):
     * - CSV with headers: Date, Narration/Description/Particulars, Debit, Credit
     * - Plain text with tab/space-separated columns
     *
     * Returns list of [CsvRowParseResult] containing the parsed transaction, raw row hash,
     * and extracted date timestamp (or 0 if not parsed).
     */
    fun importStatement(content: String): List<CsvRowParseResult> {
        val lines = content.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        // Detect if first line is a header (word-boundary matching to avoid false
        // positives like "debited" matching "debit" or "update" matching "date").
        val firstLower = lines.first().lowercase()
        val headerWords = listOf("date", "narration", "description", "particulars", "debit", "credit")
        val hasHeader = headerWords.any { word ->
            Regex("\\b$word\\b").containsMatchIn(firstLower)
        }

        val headerParts = if (hasHeader) splitCsvLine(lines.first()) else emptyList()
        val debitIdx = headerParts.indexOfFirst {
            it.lowercase().trim() in setOf("debit", "debit amount", "withdrawal", "withdrawal amt", "dr")
        }
        val creditIdx = headerParts.indexOfFirst {
            it.lowercase().trim() in setOf("credit", "credit amount", "deposit", "deposit amt", "cr")
        }
        val hasColumnMapping = debitIdx >= 0 || creditIdx >= 0

        val dataLines = if (hasHeader) lines.drop(1) else lines

        val results = mutableListOf<CsvRowParseResult>()
        for (line in dataLines) {
            val result = parseStatementLine(line, debitIdx, creditIdx, hasColumnMapping)
            if (result != null) results.add(result)
        }

        return results
    }

    data class CsvRowParseResult(
        val parsedTxn: ParsedTxn,
        val rowHash: String,
        val occurredAt: Long
    )

    private fun parseStatementLine(
        line: String,
        debitIdx: Int = -1,
        creditIdx: Int = -1,
        hasColumnMapping: Boolean = false
    ): CsvRowParseResult? {
        val parts = splitCsvLine(line)
        if (parts.size < 3) return null

        // Heuristic: look for a description/narration field and a debit/credit amount
        var narration: String? = null
        var debitAmount: Long? = null
        var creditAmount: Long? = null
        var dateStr: String? = null

        for ((index, part) in parts.withIndex()) {
            if (part.isBlank()) continue
            val lower = part.lowercase()
            when {
                // Date detection: dd/mm/yyyy, dd-mm-yyyy, yyyy-mm-dd
                part.matches(Regex("\\d{1,4}[/-]\\d{1,2}[/-]\\d{1,4}")) -> {
                    dateStr = part
                }
                // Debit/Credit amount (positive number, not starting with -)
                part.matches(Regex("[0-9,]+(\\.[0-9]{1,2})?")) -> {
                    val amt = parseAmount(part)
                    if (amt != null && amt > 0) {
                        if (hasColumnMapping) {
                            when (index) {
                                debitIdx -> debitAmount = amt
                                creditIdx -> creditAmount = amt
                            }
                        } else {
                            if (debitAmount == null) debitAmount = amt
                            else if (creditAmount == null) creditAmount = amt
                        }
                    }
                }
                // Credit amount (number in parentheses or with CR suffix)
                creditAmount == null && (part.startsWith("(") && part.endsWith(")") ||
                        lower.endsWith(" cr")) -> {
                    val cleaned = part.removePrefix("(").removeSuffix(")").removeSuffix(" CR").removeSuffix(" cr").trim()
                    creditAmount = parseAmount(cleaned)
                }
                // Narration: longest text field that isn't a date or pure number
                part.length > 3 && !part.matches(Regex("[0-9,.]+")) &&
                        !part.matches(Regex("\\d{1,4}[/-]\\d{1,2}[/-]\\d{1,4}")) -> {
                    if (narration == null || part.length > narration.length) {
                        narration = part
                    }
                }
            }
        }

        val amountPaise = debitAmount ?: creditAmount ?: return null
        val direction = if (debitAmount != null) Direction.DEBIT else Direction.CREDIT
        val narrationText = narration ?: return null

        // Try to parse the narration through BankParser
        val parsed = BankParser.parse(sender = null, text = narrationText)
            ?: createGenericParsedTxn(narrationText, amountPaise, direction)

        val rowHash = BankParser.messageHash(null, line)
        val occurredAt = parseDateToMillis(dateStr)
        val txnType = statementTxnType(narrationText, direction)

        return CsvRowParseResult(
            parsedTxn = parsed.copy(
                amountPaise = amountPaise,
                direction = direction,
                txnType = txnType,
                smsHash = rowHash,
                occurredAt = occurredAt
            ),
            rowHash = rowHash,
            occurredAt = occurredAt
        )
    }

    /**
     * Splits a CSV line respecting double-quoted fields.
     * Falls back to tab or multi-space split if no commas present.
     * Preserves empty fields for comma-delimited lines so that blank
     * debit/credit columns are not lost.
     */
    internal fun splitCsvLine(line: String): List<String> {
        if ("," !in line) {
            return line.split("\t", "  ").map { it.trim() }.filter { it.isNotBlank() }
        }
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        result.add(sb.toString().trim())
        return result.map { it.trim('"') }
    }

    private fun parseAmount(str: String): Long? {
        val cleaned = str.replace(",", "").trim()
        return try {
            val parts = cleaned.split(".")
            val rupees = parts[0].toLong()
            val paise = if (parts.size > 1) parts[1].padEnd(2, '0').take(2).toLong() else 0L
            rupees * 100 + paise
        } catch (_: NumberFormatException) {
            null
        }
    }

    private fun statementTxnType(narration: String, direction: Direction): TxnType {
        val lower = narration.lowercase()
        val isRefund = listOf("refund", "reversed", "reversal", "cashback", "chargeback", "credited back")
            .any { it in lower }
        val isTransfer = listOf("self transfer", "own account", "to self", "from self")
            .any { it in lower }
        return when {
            direction == Direction.CREDIT && isRefund -> TxnType.REFUND
            isTransfer -> TxnType.TRANSFER
            direction == Direction.CREDIT -> TxnType.INCOME
            else -> TxnType.EXPENSE
        }
    }

    private fun createGenericParsedTxn(
        narration: String,
        amountPaise: Long,
        direction: Direction
    ): ParsedTxn {
        val txnType = when (direction) {
            Direction.CREDIT -> TxnType.INCOME
            Direction.DEBIT -> TxnType.EXPENSE
        }
        return ParsedTxn(
            amountPaise = amountPaise,
            merchant = BankParser.cleanMerchant(narration),
            direction = direction,
            bank = "Statement",
            txnType = txnType
        )
    }

    private fun parseDateToMillis(dateStr: String?): Long {
        if (dateStr == null) return 0L
        return try {
            val sdf = when {
                dateStr.matches(Regex("\\d{2}/\\d{2}/\\d{4}")) ->
                    java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
                dateStr.matches(Regex("\\d{2}-\\d{2}-\\d{4}")) ->
                    java.text.SimpleDateFormat("dd-MM-yyyy", java.util.Locale.getDefault())
                dateStr.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) ->
                    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                else -> return 0L
            }
            sdf.parse(dateStr)?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }
}
