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
                BankParser.parse(sender = null, text = line)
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

        val results = mutableListOf<CsvRowParseResult>()

        // Detect if first line is a header
        val firstLower = lines.first().lowercase()
        val hasHeader = firstLower.contains("date") ||
                firstLower.contains("narration") ||
                firstLower.contains("description") ||
                firstLower.contains("particulars") ||
                firstLower.contains("debit") ||
                firstLower.contains("credit")

        val dataLines = if (hasHeader) lines.drop(1) else lines

        for (line in dataLines) {
            val result = parseStatementLine(line)
            if (result != null) results.add(result)
        }

        return results
    }

    data class CsvRowParseResult(
        val parsedTxn: ParsedTxn,
        val rowHash: String,
        val occurredAt: Long
    )

    private fun parseStatementLine(line: String): CsvRowParseResult? {
        val parts = splitCsvLine(line)
        if (parts.size < 3) return null

        // Heuristic: look for a description/narration field and a debit/credit amount
        var narration: String? = null
        var debitAmount: Long? = null
        var creditAmount: Long? = null
        var dateStr: String? = null

        for (part in parts) {
            val lower = part.lowercase()
            when {
                // Date detection: dd/mm/yyyy, dd-mm-yyyy, yyyy-mm-dd
                part.matches(Regex("\\d{1,4}[/-]\\d{1,2}[/-]\\d{1,4}")) -> {
                    dateStr = part
                }
                // Debit amount (positive number, not starting with -)
                debitAmount == null && part.matches(Regex("[0-9,]+(\\.[0-9]{1,2})?")) -> {
                    val amt = parseAmount(part)
                    if (amt != null && amt > 0) debitAmount = amt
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

        // If we found both debit and credit in same row, prefer debit (expense)
        val amountPaise = debitAmount ?: creditAmount ?: return null
        val direction = if (debitAmount != null) Direction.DEBIT else Direction.CREDIT
        val narrationText = narration ?: return null

        // Try to parse the narration through BankParser
        val parsed = BankParser.parse(sender = null, text = narrationText)
            ?: createGenericParsedTxn(narrationText, amountPaise, direction)

        val rowHash = BankParser.messageHash(null, line)
        val occurredAt = parseDateToMillis(dateStr)

        return CsvRowParseResult(
            parsedTxn = parsed.copy(smsHash = rowHash),
            rowHash = rowHash,
            occurredAt = occurredAt
        )
    }

    /**
     * Splits a CSV line respecting double-quoted fields.
     * Falls back to tab or multi-space split if no commas present.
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
        return result.map { it.trim('"') }.filter { it.isNotBlank() }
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
