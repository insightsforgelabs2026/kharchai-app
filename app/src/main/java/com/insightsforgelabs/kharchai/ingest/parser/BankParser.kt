package com.insightsforgelabs.kharchai.ingest.parser

import java.util.regex.Pattern

enum class PaymentMode {
    UPI, CREDIT_CARD, DEBIT_CARD, NEFT, IMPS, ATM, NETBANKING, UNKNOWN
}

enum class CreditCategory {
    SALARY, REFUND, TRANSFER_IN, OTHER_INCOME
}

enum class SignalType {
    NONE, UPCOMING, FAILED, LIFECYCLE_COMPLETE, LIFECYCLE_CANCEL
}

data class ParsedTxn(
    val amountPaise: Long,
    val merchant: String,
    val direction: Direction,
    val bank: String,
    val source: String = "sms",
    val accountHint: String? = null,
    val smsHash: String = "",
    val txnType: TxnType = TxnType.EXPENSE,
    val personTransfer: Boolean = false,
    val paymentMode: PaymentMode = PaymentMode.UNKNOWN,
    val balancePaise: Long? = null,
    val creditCategory: CreditCategory? = null,
    val signalType: SignalType = SignalType.NONE,
    val expectedDate: Long? = null, // for upcoming signals
    val tenureCurrent: Int? = null, // for EMI signals
    val tenureTotal: Int? = null,
    val occurredAt: Long? = null
)

enum class Direction { DEBIT, CREDIT }
enum class TxnType { EXPENSE, INCOME, REFUND, TRANSFER }

interface IngestSink {
    fun onParsedTxn(txn: ParsedTxn)
}

object BankParser {

    // ---------- Amount ----------
    private val rupeeAmount = Pattern.compile("(?i)(?:Rs\\.?|INR|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)")

    // ---------- Signal patterns (checked FIRST, before normal parse) ----------
    private val upcomingPatterns = listOf(
        "(?i)\\bwill be debited\\b",
        "(?i)\\bscheduled\\b.*\\bdebited\\b",
        "(?i)\\bdue\\b.*\\bpayment\\b",
        "(?i)\\bmandate\\b.*\\bset up\\b",
        "(?i)\\bauto.?debit\\b.*\\bscheduled\\b",
        "(?i)\\bemi\\b.*\\bwill be debited\\b",
        "(?i)\\bsubscription\\b.*\\brenew\\b.*\\bwill be charged\\b"
    ).map { Pattern.compile(it) }

    private val failedPatterns = listOf(
        "(?i)\\bpayment failed\\b",
        "(?i)\\bauto.?debit failed\\b",
        "(?i)\\bauto.?pay failed\\b",
        "(?i)\\binsufficient funds\\b",
        "(?i)\\btransaction failed\\b.*\\bdebit\\b",
        "(?i)\\bstanding instruction\\b.*\\bfailed\\b",
        "(?i)\\bsi failed\\b",
        "(?i)\\bdeclined\\b",
        "(?i)\\bunsuccessful\\b"
    ).map { Pattern.compile(it) }

    private val lifecycleCompletePatterns = listOf(
        "(?i)\\bloan closed\\b",
        "(?i)\\bnoc\\b.*\\bissued\\b",
        "(?i)\\bloan\\b.*\\bfully repaid\\b",
        "(?i)\\btotal tenure\\b.*\\bcompleted\\b"
    ).map { Pattern.compile(it) }

    private val lifecycleCancelPatterns = listOf(
        "(?i)\\bsubscription\\b.*\\bcancelled\\b",
        "(?i)\\bsi cancelled\\b",
        "(?i)\\bmandate\\b.*\\bcancelled\\b",
        "(?i)\\bauto.?pay\\b.*\\brevoked\\b",
        "(?i)\\bauto.?debit\\b.*\\bcancelled\\b",
        "(?i)\\brecurring\\b.*\\bcancelled\\b"
    ).map { Pattern.compile(it) }

    // ---------- Rejection layer (noise only — NOT signals) ----------
    private val rejectPatterns = listOf(
        "\\botp\\b", "\\bone time password\\b",
        "\\bclick to (?:approve|pay)\\b", "\\bpay now to avoid\\b",
        "\\bturned (?:off|on)\\b", "\\bverification\\b"
    ).map { Pattern.compile(it, Pattern.CASE_INSENSITIVE) }

    // ---------- Refund / reversal keywords ----------
    private val refundWords = Pattern.compile(
        "(?i)\\b(refund|reversed|reversal|cashback|chargeback|credited back)\\b"
    )

    // ---------- Transfer keywords ----------
    private val transferWords = listOf(
        "(?i)payment.*credit card",
        "(?i)cc payment",
        "(?i)towards.*card",
        "(?i)self transfer",
        "(?i)own account",
        "(?i)to self",
        "(?i)upi self"
    ).map { Pattern.compile(it, Pattern.CASE_INSENSITIVE) }

    // ---------- Payment mode detection ----------
    private val upiPatterns = listOf(
        "(?i)\\bupi\\b", "(?i)\\bvpa\\b", "(?i)\\bunified payment\\b"
    ).map { Pattern.compile(it) }
    private val creditCardPattern = Pattern.compile("(?i)\\bcredit card\\b.*(?:ending|ending with|x{2,}|\\*{2,})")
    private val debitCardPattern = Pattern.compile("(?i)\\bdebit card\\b.*(?:ending|ending with|x{2,}|\\*{2,})")
    private val atmPattern = Pattern.compile("(?i)\\batm\\b.*\\bwdl\\b|\\batm wdl\\b|\\bwithdrawn\\b.*\\batm\\b")
    private val neftPattern = Pattern.compile("(?i)\\bneft\\b")
    private val impsPattern = Pattern.compile("(?i)\\bimps\\b")
    private val netbankingPattern = Pattern.compile("(?i)\\bnet\\s*banking\\b|\\bonline\\s*banking\\b|\\binternet\\s*banking\\b")

    // ---------- Account hint ----------
    private val accountHintPat = Pattern.compile("(?i)(?:A/c|AC|acct?|card)\\s*(?:no\\.?\\s*)?((?:XX|xX|\\*\\*)?\\*?\\*?\\s*[0-9Xx]{3,6})")

    // ---------- Balance extraction ----------
    private val balancePatterns = listOf(
        Pattern.compile("(?i)(?:avl\\s*bal|available\\s*balance)[:\\s]*(?:Rs\\.?|INR|₹)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)"),
        Pattern.compile("(?i)(?:bal|balance)[:\\s]*(?:Rs\\.?|INR|₹)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)")
    )

    // ---------- Credit classification ----------
    private val salaryPattern = Pattern.compile("(?i)\\b(sal|salary|payroll|pay roll|wages)\\b")
    private val selfTransferInPattern = Pattern.compile("(?i)\\b(from self|own account|self transfer)\\b")

    // ---------- Business families ----------
    private val gstPattern = Pattern.compile("(?i)\\b(gst|gstin|cbic)\\b")
    private val tdsPattern = Pattern.compile("(?i)\\b(tds)\\b")
    private val bankChargesPattern = Pattern.compile("(?i)\\b(charges|fee|commission)\\b")
    private val aggregatorPattern = Pattern.compile("(?i)(?=.*(@razorpay|@paytm|@cashfree|@payu))(?=.*\\bsettlement\\b)")
    private val vendorPaymentPattern = Pattern.compile("(?i)\\b(neft|rtgs|imps)\\b.*\\b(vendor|supplier|contractor)\\b")
    private val nachEcsPattern = Pattern.compile("(?i)\\b(nach|ecs)\\b")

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
        Rule(Pattern.compile("(?i)(?:debited|sent|paid).*?(?:Rs\\.?|INR|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?).*?(?:to|at|towards)\\s*(?:VPA\\s+)?([A-Za-z0-9\\s&.@/-]+)?.*?Federal Bank"), "Federal Bank", Direction.DEBIT),
        Rule(Pattern.compile("(?i)Rs\\.?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)\\s+debited.*?\\bto\\s+(?:VPA\\s+)?([A-Za-z0-9\\s&.@/-]+)"), "Bank", Direction.DEBIT),
        Rule(Pattern.compile("(?i)\\bDebit\\s+(?:INR|Rs\\.?|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)\\b.*?([A-Za-z][A-Za-z0-9\\s&.@/-]{2,60})?"), "Bank", Direction.DEBIT),
        Rule(Pattern.compile("(?i)Google Pay.*?(?:sent|paid)\\s*([0-9,]+(?:\\.[0-9]{1,2})?).*?(?:to|at)\\s*([A-Za-z0-9\\s&.@-]+)?"), "GPay", Direction.DEBIT),
        Rule(Pattern.compile("(?i)PhonePe.*?(?:sent|paid)\\s*([0-9,]+(?:\\.[0-9]{1,2})?).*?(?:to|at)\\s*([A-Za-z0-9\\s&.@-]+)?"), "PhonePe", Direction.DEBIT),
        Rule(Pattern.compile("(?i)Paytm.*?(?:sent|paid)\\s*([0-9,]+(?:\\.[0-9]{1,2})?).*?(?:to|at)\\s*([A-Za-z0-9\\s&.@-]+)?"), "Paytm", Direction.DEBIT),
        Rule(Pattern.compile("(?i)BHIM.*?(?:sent|paid)\\s*([0-9,]+(?:\\.[0-9]{1,2})?).*?(?:to|at)\\s*([A-Za-z0-9\\s&.@-]+)?"), "BHIM", Direction.DEBIT),
    )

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

    fun parse(sender: String?, text: String): ParsedTxn? {
        if (text.isBlank()) return null

        // 1. Rejection layer (noise only)
        if (rejectPatterns.any { it.matcher(text).find() }) return null

        // 2. Signal detection layer (upcoming/failed/lifecycle)
        val signal = detectSignal(text)
        if (signal != SignalType.NONE) {
            return parseSignal(sender, text, signal)
        }

        // 3. Normal transaction parsing
        return parseTransaction(sender, text)
    }

    private fun detectSignal(text: String): SignalType {
        return when {
            failedPatterns.any { it.matcher(text).find() } -> SignalType.FAILED
            lifecycleCancelPatterns.any { it.matcher(text).find() } -> SignalType.LIFECYCLE_CANCEL
            isFinalEmi(text) || lifecycleCompletePatterns.any { it.matcher(text).find() } -> SignalType.LIFECYCLE_COMPLETE
            upcomingPatterns.any { it.matcher(text).find() } -> SignalType.UPCOMING
            else -> SignalType.NONE
        }
    }

    private fun parseSignal(sender: String?, text: String, signal: SignalType): ParsedTxn? {
        val amountPaise = extractAmount(text) ?: 0L
        val merchant = extractMerchantFromSignal(text) ?: "Unknown"
        val accountHint = extractAccountHint(text)
        val balance = extractBalance(text)

        val (tenureCurrent, tenureTotal) = when (signal) {
            SignalType.LIFECYCLE_COMPLETE -> extractTenure(text)
            else -> null to null
        }

        return ParsedTxn(
            amountPaise = amountPaise,
            merchant = merchant,
            direction = Direction.DEBIT,
            bank = inferBank(sender, text),
            accountHint = accountHint,
            signalType = signal,
            expectedDate = if (signal == SignalType.UPCOMING) extractExpectedDate(text) else null,
            balancePaise = balance,
            tenureCurrent = tenureCurrent,
            tenureTotal = tenureTotal
        )
    }

    private fun parseTransaction(sender: String?, text: String): ParsedTxn? {
        for (rule in rules) {
            val m = rule.pattern.matcher(text)
            if (m.find()) {
                val amtStr = m.group(1)?.replace(",", "") ?: continue
                val amountPaise = rupeesToPaise(amtStr) ?: continue
                val rawMerchant = m.group(2)
                val merchant = resolveMerchant(rawMerchant, text)
                val txnType = resolveTxnType(rule.direction, text)
                val paymentMode = detectPaymentMode(text)
                val balance = extractBalance(text)
                val creditCat = if (rule.direction == Direction.CREDIT) classifyCredit(text) else null
                return ParsedTxn(
                    amountPaise = amountPaise,
                    merchant = merchant,
                    direction = rule.direction,
                    bank = if (rule.bank == "Bank" && !sender.isNullOrBlank()) sender else rule.bank,
                    accountHint = extractAccountHint(text),
                    txnType = txnType,
                    personTransfer = detectPersonTransfer(text, rawMerchant),
                    paymentMode = paymentMode,
                    balancePaise = balance,
                    creditCategory = creditCat
                )
            }
        }

        // Generic fallback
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
                val paymentMode = detectPaymentMode(text)
                val balance = extractBalance(text)
                val creditCat = if (direction == Direction.CREDIT) classifyCredit(text) else null
                return ParsedTxn(
                    amountPaise = amountPaise,
                    merchant = resolveMerchant(rawMerchant, text),
                    direction = direction,
                    bank = sender ?: "Unknown",
                    accountHint = extractAccountHint(text),
                    txnType = txnType,
                    personTransfer = detectPersonTransfer(text, rawMerchant),
                    paymentMode = paymentMode,
                    balancePaise = balance,
                    creditCategory = creditCat
                )
            }
        }

        return null
    }

    private fun detectPaymentMode(text: String): PaymentMode {
        return when {
            upiPatterns.any { it.matcher(text).find() } -> PaymentMode.UPI
            creditCardPattern.matcher(text).find() -> PaymentMode.CREDIT_CARD
            debitCardPattern.matcher(text).find() -> PaymentMode.DEBIT_CARD
            atmPattern.matcher(text).find() -> PaymentMode.ATM
            neftPattern.matcher(text).find() -> PaymentMode.NEFT
            impsPattern.matcher(text).find() -> PaymentMode.IMPS
            netbankingPattern.matcher(text).find() -> PaymentMode.NETBANKING
            else -> PaymentMode.UNKNOWN
        }
    }

    private fun extractBalance(text: String): Long? {
        for (pat in balancePatterns) {
            val m = pat.matcher(text)
            if (m.find()) {
                return rupeesToPaise(m.group(1)?.replace(",", "") ?: continue)
            }
        }
        return null
    }

    private fun classifyCredit(text: String): CreditCategory {
        return when {
            salaryPattern.matcher(text).find() -> CreditCategory.SALARY
            refundWords.matcher(text).find() -> CreditCategory.REFUND
            selfTransferInPattern.matcher(text).find() -> CreditCategory.TRANSFER_IN
            else -> CreditCategory.OTHER_INCOME
        }
    }

    fun classifyBusiness(text: String): String? {
        return when {
            gstPattern.matcher(text).find() -> "Tax"
            tdsPattern.matcher(text).find() -> "Tax"
            bankChargesPattern.matcher(text).find() -> "Bank Charges"
            aggregatorPattern.matcher(text).find() -> "Collections"
            vendorPaymentPattern.matcher(text).find() -> "Vendor Payments"
            nachEcsPattern.matcher(text).find() -> "Mandate"
            else -> null
        }
    }

    private fun extractTenure(text: String): Pair<Int?, Int?> {
        val m = Pattern.compile("(?i)\\bemi\\s+(\\d+)\\s+of\\s+(\\d+)\\b").matcher(text)
        return if (m.find()) {
            (m.group(1)?.toIntOrNull() to m.group(2)?.toIntOrNull())
        } else {
            null to null
        }
    }

    private fun isFinalEmi(text: String): Boolean {
        val (current, total) = extractTenure(text)
        return current != null && total != null && current >= total
    }

    private fun extractExpectedDate(text: String): Long? {
        val match = Pattern.compile(
            "(?i)\\b(\\d{1,2})\\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*(?:\\s+(\\d{4}))?\\b"
        ).matcher(text)
        if (!match.find()) return null
        val month = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
            .indexOf(match.group(2).lowercase().take(3))
        val now = java.util.Calendar.getInstance()
        val year = match.group(3)?.toIntOrNull() ?: now.get(java.util.Calendar.YEAR)
        val target = java.util.Calendar.getInstance().apply {
            clear()
            set(year, month, match.group(1).toInt(), 9, 0, 0)
        }
        if (match.group(3) == null && target.timeInMillis < now.timeInMillis - 86400000L) {
            target.add(java.util.Calendar.YEAR, 1)
        }
        return target.timeInMillis
    }

    private fun extractMerchantFromSignal(text: String): String? {
        val patterns = listOf(
            // Failed/declined signals: "Payment failed: Kuku FM Rs.199"
            Pattern.compile("(?i)(?:failed|declined)[:\\s]+([A-Za-z0-9\\s&.@-]+?)(?:\\s+(?:Rs\\.?|INR|₹))"),
            // Original pattern for "to/at/towards/for MERCHANT"
            Pattern.compile("(?i)(?:\\bto\\b|\\bat\\b|\\btowards\\b|\\bfor\\b)\\s+([A-Za-z0-9\\s&.@-]+?)(?:\\.|\\s+on\\s|\\s+via\\s|\\s+using\\s|$)")
        )
        for (pat in patterns) {
            val m = pat.matcher(text)
            if (m.find()) {
                return cleanMerchant(m.group(1))
            }
        }
        return null
    }

    private fun inferBank(sender: String?, text: String): String {
        val banks = listOf("HDFC", "ICICI", "SBI", "Axis", "Kotak", "Federal Bank", "IDFC FIRST", "Yes Bank", "PNB", "Canara")
        for (b in banks) {
            if (text.contains(b, ignoreCase = true)) return b
        }
        return sender ?: "Unknown"
    }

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

    fun messageHash(sender: String?, body: String): String {
        val normalized = "${sender.orEmpty().uppercase()}|${body.trim().replace(Regex("\\s+"), " ")}"
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        return digest.digest(normalized.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    private fun resolveMerchant(raw: String?, text: String): String {
        val merchant = cleanMerchant(raw)
        if (merchant != "Unknown") return merchant
        val loan = Pattern.compile("(?i)\\b([A-Za-z]+\\s+loan(?:\\s+emi)?|emi)\\b").matcher(text)
        return if (loan.find()) cleanMerchant(loan.group(1)) else merchant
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
