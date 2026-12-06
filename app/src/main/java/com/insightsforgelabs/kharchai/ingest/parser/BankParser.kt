package com.insightsforgelabs.kharchai.ingest.parser

import java.util.regex.Pattern

data class ParsedTxn(
    val amountPaise: Long,
    val merchant: String,
    val direction: Direction,
    val bank: String,
    val source: String = "sms",
    val accountHint: String? = null,
    val smsHash: String = "",
    val txnType: TxnType = TxnType.EXPENSE,
    /** True when the counterparty looks like a person (VPA handle / contact name),
     *  not a merchant — repository uses this to file uncategorized person payments
     *  under their own "Transfer" category instead of leaving them Uncategorized. */
    val personTransfer: Boolean = false
)

enum class Direction { DEBIT, CREDIT }
enum class TxnType { EXPENSE, INCOME, REFUND, TRANSFER }

interface IngestSink {
    fun onParsedTxn(txn: ParsedTxn)
}

object BankParser {

    // ---------- Amount ----------
    private val rupeeAmount = Pattern.compile("(?i)(?:Rs\\.?|INR|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)")

    // ---------- Rejection layer (checked BEFORE any parse; word-boundary, case-insensitive) ----------
    // Real-world false positives from the 11k-message evaluation: failed txns, money requests,
    // AutoPay/collect requests, e-mandates, card toggles, verification, OTP.
    private val rejectPatterns = listOf(
        "\\bfail(?:ed|ure)?\\b", "\\bdeclined\\b", "\\bunsuccessful\\b", "\\binsufficient funds\\b",
        "\\bwill be debited\\b", "\\brequested money\\b", "\\brequest(?:ed|ing)?\\b.*\\b(?:autopay|money)\\b",
        "\\bautopay\\b", "\\be-mandate\\b", "\\bmandate\\b",
        "\\bturned (?:off|on)\\b", "\\bverification\\b", "\\botp\\b", "\\bone time password\\b",
        "\\bclick to (?:approve|pay)\\b", "\\bpay now to avoid\\b"
    ).map { Pattern.compile(it, Pattern.CASE_INSENSITIVE) }

    // ---------- Refund / reversal keywords ----------
    private val refundWords = Pattern.compile(
        "(?i)\\b(refund|reversed|reversal|cashback|chargeback|credited back)\\b"
    )

    // ---------- Transfer keywords (debit side: credit-card payments, self-transfers) ----------
    private val transferWords = listOf(
        "(?i)payment.*credit card",
        "(?i)cc payment",
        "(?i)towards.*card",
        "(?i)self transfer",
        "(?i)own account",
        "(?i)to self",
        "(?i)upi self"
    ).map { Pattern.compile(it, Pattern.CASE_INSENSITIVE) }

    // ---------- Bank-specific debit patterns ----------
    private data class Rule(val pattern: Pattern, val bank: String, val direction: Direction)

    private fun debitPat(bankRegex: String) =
        Pattern.compile("(?i)$bankRegex.*?(?:debited|sent|paid).*?(?:Rs\\.?|INR|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?).*?(?:to|at|towards)\\s*([A-Za-z0-9\\s&.@/-]+)?")

    private val rules = listOf(
        Rule(debitPat("HDFC Bank"), "HDFC", Direction.DEBIT),
        Rule(debitPat("ICICI Bank"), "ICICI", Direction.DEBIT),
        Rule(debitPat("\\bSBI\\b"), "SBI", Direction.DEBIT),
        Rule(debitPat("Axis Bank"), "Axis", Direction.DEBIT),
        Rule(debitPat("Kotak"), "Kotak", Direction.DEBIT),
        Rule(debitPat("Yes Bank"), "Yes Bank", Direction.DEBIT),
        Rule(debitPat("\\bPNB\\b"), "PNB", Direction.DEBIT),
        Rule(debitPat("Bank of Baroda"), "Bank of Baroda", Direction.DEBIT),
        Rule(debitPat("Canara Bank"), "Canara", Direction.DEBIT),
        Rule(debitPat("IDFC FIRST"), "IDFC FIRST", Direction.DEBIT),
        // Federal Bank (primary bank in the eval corpus) — debited via UPI / IMPS / NEFT
        Rule(Pattern.compile("(?i)(?:debited|sent|paid).*?(?:Rs\\.?|INR|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?).*?(?:to|at|towards)\\s*(?:VPA\\s+)?([A-Za-z0-9\\s&.@/-]+)?.*?Federal Bank"), "Federal Bank", Direction.DEBIT),
        Rule(Pattern.compile("(?i)Rs\\.?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)\\s+debited.*?\\bto\\s+(?:VPA\\s+)?([A-Za-z0-9\\s&.@/-]+)"), "Federal Bank", Direction.DEBIT),
        // Axis / generic multiline: "Debit INR 101098.00" / "Credit INR 500.00"
        Rule(Pattern.compile("(?i)\\bDebit\\s+(?:INR|Rs\\.?|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)\\b.*?([A-Za-z][A-Za-z0-9\\s&.@/-]{2,60})?"), "Bank", Direction.DEBIT),
        // UPI apps
        Rule(Pattern.compile("(?i)Google Pay.*?(?:sent|paid)\\s*([0-9,]+(?:\\.[0-9]{1,2})?).*?(?:to|at)\\s*([A-Za-z0-9\\s&.@-]+)?"), "GPay", Direction.DEBIT),
        Rule(Pattern.compile("(?i)PhonePe.*?(?:sent|paid)\\s*([0-9,]+(?:\\.[0-9]{1,2})?).*?(?:to|at)\\s*([A-Za-z0-9\\s&.@-]+)?"), "PhonePe", Direction.DEBIT),
        Rule(Pattern.compile("(?i)Paytm.*?(?:sent|paid)\\s*([0-9,]+(?:\\.[0-9]{1,2})?).*?(?:to|at)\\s*([A-Za-z0-9\\s&.@-]+)?"), "Paytm", Direction.DEBIT),
        Rule(Pattern.compile("(?i)BHIM.*?(?:sent|paid)\\s*([0-9,]+(?:\\.[0-9]{1,2})?).*?(?:to|at)\\s*([A-Za-z0-9\\s&.@-]+)?"), "BHIM", Direction.DEBIT),
    )

    // ---------- Sender-ID gate for the generic fallback ----------
    // Indian DLT sender IDs like AX-FEDBNK-S, AD-ICICIB-T + known financial tokens.
    private val dltSender = Pattern.compile("^[A-Z]{2}-[A-Z0-9]{3,12}(-[A-Z])?$")
    private val finTokens = listOf(
        "BANK", "BNK", "ICICI", "AXIS", "HDFC", "SBI", "KOTAK", "FED", "INDUS",
        "RBL", "PNB", "BOB", "CANARA", "IDFC", "YES", "SBM", "PAYTM", "PHONPE",
        "GPAY", "BHIM", "AMZPAY", "UNION", "CENT", "IOBA", "KVB", "SCBL", "HSBC"
    )

    private fun isFinancialSender(sender: String?): Boolean {
        if (sender.isNullOrBlank()) return false
        val s = sender.uppercase()
        return dltSender.matcher(s).matches() && finTokens.any { s.contains(it) }
    }

    private val creditWords = Pattern.compile("(?i)\\b(credit(?!\\s+card)|credited|received|refund|deposited)\\b")
    private val debitWords = Pattern.compile("(?i)\\b(debited|debit|spent|paid|sent|purchase|txn|withdrawn)\\b")
    private val accountHintPat = Pattern.compile("(?i)(?:A/c|acct?|card)\\s*(?:no\\.?\\s*)?((?:XX|xX|\\*\\*)?\\*?\\*?\\s*[0-9Xx]{3,6})")

    fun parse(sender: String?, text: String): ParsedTxn? {
        if (text.isBlank()) return null

        // Rejection layer first
        if (rejectPatterns.any { it.matcher(text).find() }) return null

        // Bank-specific patterns
        for (rule in rules) {
            val m = rule.pattern.matcher(text)
            if (m.find()) {
                val amtStr = m.group(1)?.replace(",", "") ?: continue
                val amountPaise = rupeesToPaise(amtStr) ?: continue
                val rawMerchant = m.group(2)
                val merchant = cleanMerchant(rawMerchant)
                val txnType = resolveTxnType(rule.direction, text)
                return ParsedTxn(
                    amountPaise = amountPaise,
                    merchant = merchant,
                    direction = rule.direction,
                    bank = rule.bank,
                    accountHint = extractAccountHint(text),
                    txnType = txnType,
                    personTransfer = detectPersonTransfer(text, rawMerchant)
                )
            }
        }

        // Generic fallback — only for verified financial sender IDs (kills promo FPs)
        if (isFinancialSender(sender)) {
            val hasDebit = debitWords.matcher(text).find()
            val hasCredit = creditWords.matcher(text).find()
            val direction = when {
                hasDebit && !hasCredit -> Direction.DEBIT
                hasCredit && !hasDebit -> Direction.CREDIT
                else -> null
            }
            if (direction != null) {
                val amountPaise = extractAmount(text) ?: return null
                val txnType = resolveTxnType(direction, text)
                val rawMerchant = extractMerchantRaw(text)
                return ParsedTxn(
                    amountPaise = amountPaise,
                    merchant = cleanMerchant(rawMerchant),
                    direction = direction,
                    bank = sender ?: "Unknown",
                    accountHint = extractAccountHint(text),
                    txnType = txnType,
                    personTransfer = detectPersonTransfer(text, rawMerchant)
                )
            }
        }

        return null
    }

    /**
     * Person/contact transfer detection: a VPA/UPI handle (name@bank) or an explicit
     * "VPA" marker in the SMS means the counterparty is a person, not a merchant.
     * Only debits matter here — callers combine this with the rules engine.
     */
    private fun detectPersonTransfer(text: String, rawMerchant: String?): Boolean {
        if (rawMerchant != null && rawMerchant.contains("@")) return true
        return Pattern.compile("(?i)\\bVPA\\b").matcher(text).find()
    }

    private fun resolveTxnType(direction: Direction, text: String): TxnType {
        val isRefund = refundWords.matcher(text).find()
        val isTransfer = transferWords.any { it.matcher(text).find() }
        return when {
            direction == Direction.CREDIT && isRefund -> TxnType.REFUND
            direction == Direction.CREDIT -> TxnType.INCOME
            direction == Direction.DEBIT && isTransfer -> TxnType.TRANSFER
            else -> TxnType.EXPENSE
        }
    }

    /** SHA-256 of normalized sender+body — stable dedupe key across SMS and notification paths. */
    fun messageHash(sender: String?, body: String): String {
        val normalized = "${sender.orEmpty().uppercase()}|${body.trim().replace(Regex("\\s+"), " ")}"
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        return digest.digest(normalized.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    fun cleanMerchant(raw: String?): String {
        if (raw.isNullOrBlank()) return "Unknown"
        var m = raw.trim()
        m = m.replace(Regex("(?i)^VPA\\s+"), "")
        if (m.contains("@")) m = m.substringBefore("@")
        m = m.replace(Regex("(?i)\\.?(Ref\\s*No|UPI\\s*Ref).*$") ,"")
        m = m.replace(Regex("[._](payu|paytm|ybl|okicici|okhdfc|okaxis|oksbi|mairtel)$"), "")
        m = m.replace(Regex("\\s+"), " ").trim(' ', '.', ',', '-')
        if (m.length > 60) m = m.take(60).trim()
        return m.ifBlank { "Unknown" }
    }

    private fun extractAccountHint(text: String): String? {
        val m = accountHintPat.matcher(text)
        return if (m.find()) m.group(1)?.replace(" ", "") else null
    }

    private fun rupeesToPaise(amt: String): Long? {
        return try {
            val parts = amt.split(".")
            val rupees = parts[0].toLong()
            val paise = if (parts.size > 1) parts[1].padEnd(2, '0').take(2).toLong() else 0L
            rupees * 100 + paise
        } catch (_: NumberFormatException) {
            null
        }
    }

    private fun extractAmount(text: String): Long? {
        val m = rupeeAmount.matcher(text)
        return if (m.find()) rupeesToPaise(m.group(1)?.replace(",", "") ?: return null) else null
    }

    private fun extractMerchantRaw(text: String): String? {
        val keywords = listOf("towards", " to ", " at ")
        val lower = text.lowercase()
        for (kw in keywords) {
            val idx = lower.indexOf(kw)
            if (idx >= 0) {
                val after = text.substring(idx + kw.length).trimStart().trimStart(':', ' ', '-')
                return after.split("[,.,;\\n]|\\s{2,}".toRegex()).firstOrNull()?.trim()?.takeIf { it.isNotBlank() }
            }
        }
        return null
    }
}
