package com.insightsforgelabs.kharchai.data.repo

import android.content.Context
import com.insightsforgelabs.kharchai.data.dao.AccountDao
import com.insightsforgelabs.kharchai.data.dao.BalanceSnapshotDao
import com.insightsforgelabs.kharchai.data.dao.CategoryRuleDao
import com.insightsforgelabs.kharchai.data.dao.ExpenseDao
import com.insightsforgelabs.kharchai.data.dao.FailedPaymentEventDao
import com.insightsforgelabs.kharchai.data.dao.ProfileDao
import com.insightsforgelabs.kharchai.data.dao.UpcomingPaymentDao
import com.insightsforgelabs.kharchai.data.model.AccountEntity
import com.insightsforgelabs.kharchai.data.model.AccountType
import com.insightsforgelabs.kharchai.data.model.BalanceSnapshotEntity
import com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.FailedPaymentEventEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingSource
import com.insightsforgelabs.kharchai.data.model.UpcomingState
import com.insightsforgelabs.kharchai.domain.AccountClassifier
import com.insightsforgelabs.kharchai.domain.FailedPayTracker
import com.insightsforgelabs.kharchai.domain.LogReporter
import com.insightsforgelabs.kharchai.domain.MerchantNormalizer
import com.insightsforgelabs.kharchai.domain.MoneyAmount
import com.insightsforgelabs.kharchai.domain.CsvCodec
import com.insightsforgelabs.kharchai.domain.NetSpend
import com.insightsforgelabs.kharchai.domain.RecurringDetector
import com.insightsforgelabs.kharchai.domain.RuleMatcher
import com.insightsforgelabs.kharchai.domain.SalaryProfiler
import com.insightsforgelabs.kharchai.domain.SyncStateStore
import com.insightsforgelabs.kharchai.domain.TaskRunner
import com.insightsforgelabs.kharchai.domain.UpcomingLifecycle
import com.insightsforgelabs.kharchai.ingest.parser.BankParser
import com.insightsforgelabs.kharchai.ingest.parser.CreditCategory
import com.insightsforgelabs.kharchai.ingest.parser.IngestSink
import com.insightsforgelabs.kharchai.ingest.parser.ParsedTxn
import com.insightsforgelabs.kharchai.ingest.parser.PaymentMode
import com.insightsforgelabs.kharchai.ingest.parser.SignalType
import com.insightsforgelabs.kharchai.ingest.parser.TxnType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ExpenseRepository(
    private val expenseDao: ExpenseDao,
    private val profileDao: ProfileDao,
    private val categoryRuleDao: CategoryRuleDao,
    private val accountDao: AccountDao,
    private val upcomingPaymentDao: UpcomingPaymentDao,
    private val failedPaymentEventDao: FailedPaymentEventDao,
    private val balanceSnapshotDao: BalanceSnapshotDao,
    private val context: Context,
    private val ingestScope: CoroutineScope
) : IngestSink {

    suspend fun addExpense(expense: ExpenseEntity): Long {
        return expenseDao.insert(expense)
    }

    suspend fun confirmDraft(id: Long) {
        expenseDao.confirmDraft(id)
    }

    suspend fun confirmDraftWithCategory(id: Long, category: String) {
        expenseDao.confirmDraftWithCategory(id, category)
    }

    suspend fun deleteExpense(expense: ExpenseEntity) {
        expenseDao.delete(expense)
    }

    fun observeByProfile(profileId: Long): Flow<List<ExpenseEntity>> {
        return expenseDao.observeByProfile(profileId)
    }

    fun observeDrafts(): Flow<List<ExpenseEntity>> {
        return expenseDao.observeDrafts()
    }

    fun observeAccounts(): Flow<List<AccountEntity>> = accountDao.observeAll()
    fun observeUpcomingActive(): Flow<List<UpcomingPaymentEntity>> = upcomingPaymentDao.observeActive()
    fun observeFailedOpen(): Flow<List<FailedPaymentEventEntity>> = failedPaymentEventDao.observeOpen()

    suspend fun getAccount(id: Long): AccountEntity? = accountDao.getById(id)
    suspend fun updateAccountType(id: Long, type: AccountType) = accountDao.setAccountType(id, type.name)

    suspend fun getUpcomingCount(accountId: Long): Int = upcomingPaymentDao.countActiveByAccount(accountId)
    suspend fun getFailedCount(accountId: Long): Int = failedPaymentEventDao.countOpenByAccount(accountId)
    suspend fun getLatestBalance(accountId: Long) = balanceSnapshotDao.getLatest(accountId)
    suspend fun setUpcomingState(id: Long, state: String) = upcomingPaymentDao.setState(id, state)
    suspend fun keepUpcomingActive(id: Long) = upcomingPaymentDao.keepActive(id)

    suspend fun resolveOrCreateAccount(hint: String, bank: String): Long? {
        val existing = accountDao.getByHint(hint, bank)
        return if (existing != null) {
            accountDao.touch(existing.id)
            existing.id
        } else {
            accountDao.insert(AccountEntity(label = "$bank $hint", bank = bank, hint = hint))
        }
    }

    suspend fun insertBalanceSnapshot(accountId: Long, balancePaise: Long, ts: Long = System.currentTimeMillis()) {
        balanceSnapshotDao.insert(BalanceSnapshotEntity(accountId = accountId, balancePaise = balancePaise, ts = ts))
    }

    suspend fun monthlyCategoryTotals(monthsBack: Int = 3): Map<String, Map<String, Long>> = withContext(Dispatchers.Default) {
        val expenses = expenseDao.observeByProfile(1L).first()
        val now = Calendar.getInstance()
        val currentMonth = now.get(Calendar.MONTH)
        val currentYear = now.get(Calendar.YEAR)

        val result = mutableMapOf<String, Map<String, Long>>()
        (0..monthsBack).forEach { offset ->
            val m = (currentMonth - offset + 12) % 12
            val y = currentYear - if (currentMonth - offset < 0) 1 else 0
            val monthKey = String.format(Locale.getDefault(), "%04d-%02d", y, m + 1)
            val monthExpenses = expenses.filter {
                val cal = Calendar.getInstance().apply { timeInMillis = it.occurredAt }
                cal.get(Calendar.MONTH) == m && cal.get(Calendar.YEAR) == y
            }
            val spendExpenses = NetSpend.filterForSpend(monthExpenses)
            val refundAmount = NetSpend.refundsOnly(monthExpenses).sumOf { it.amountPaise }
            val totals = spendExpenses.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amountPaise } }
                .toMutableMap()
            if (refundAmount > 0) {
                totals["Refunds"] = -refundAmount
            }
            result[monthKey] = totals
        }
        result
    }

    suspend fun exportCsv(profileId: Long): File = withContext(Dispatchers.IO) {
        val expenses = expenseDao.observeByProfile(profileId).first()
        val file = File(context.getExternalFilesDir(null), "kharchai_export_${profileId}_${System.currentTimeMillis()}.csv")
        file.bufferedWriter().use { writer ->
            writer.write("ID,Amount (Rs),Category,Note,Source,Date,TxnType,PaymentMode,Direction,AccountId\n")
            expenses.forEach { e ->
                val amount = MoneyAmount.formatPaise(e.amountPaise)
                val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(e.occurredAt))
                val fields = listOf(e.id, amount, e.category, e.note, e.source, date, e.txnType, e.paymentMode, e.direction, e.accountId ?: "")
                writer.write(fields.joinToString(",") { CsvCodec.escape(it) } + "\n")
            }
        }
        file
    }

    fun observeSummary(profileId: Long): Flow<Summary> =
        expenseDao.observeByProfile(profileId)
            .map { expenses -> computeSummary(expenses) }
            .flowOn(Dispatchers.Default)

    fun observeSummaryForAccount(accountId: Long): Flow<Summary> =
        expenseDao.observeByProfile(1L)
            .map { all -> computeSummary(all.filter { it.accountId == accountId }) }
            .flowOn(Dispatchers.Default)

    private fun computeSummary(allExpenses: List<ExpenseEntity>): Summary {
        val now = Calendar.getInstance()
        val currentMonth = now.get(Calendar.MONTH)
        val currentYear = now.get(Calendar.YEAR)

        fun isThisMonth(e: ExpenseEntity): Boolean {
            val cal = Calendar.getInstance().apply { timeInMillis = e.occurredAt }
            return cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
        }

        val thisMonthAll = allExpenses.filter { isThisMonth(it) }
        val thisMonthSpend = NetSpend.filterForSpend(thisMonthAll)
        val refundsThisMonth = NetSpend.refundsOnly(thisMonthAll)
        val transfersThisMonth = NetSpend.transfersOnly(thisMonthAll)
        val incomeThisMonth = NetSpend.incomeOnly(thisMonthAll)

        val totalThisMonthPaise = NetSpend.computeNetSpend(thisMonthAll)
        val byCategory = thisMonthSpend.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amountPaise } }

        val incomeThisMonthPaise = incomeThisMonth.sumOf { it.amountPaise }
        val refundThisMonthPaise = refundsThisMonth.sumOf { it.amountPaise }
        val transferThisMonthPaise = transfersThisMonth.filter { it.direction != "CREDIT" }.sumOf { it.amountPaise }
        val transferInThisMonthPaise = transfersThisMonth.filter { it.direction == "CREDIT" }.sumOf { it.amountPaise }

        val spendForAnalysis = NetSpend.filterForSpend(allExpenses)
        val subscriptions = detectRecurring(spendForAnalysis)
        val unusualAlerts = detectUnusual(spendForAnalysis, currentMonth, currentYear)
        val forecastNextMonthPaise = computeForecast(spendForAnalysis, currentMonth, currentYear)
        val suggestions = computeSuggestions(spendForAnalysis, currentMonth, currentYear, totalThisMonthPaise)

        return Summary(
            totalThisMonthPaise = totalThisMonthPaise,
            byCategory = byCategory,
            subscriptions = subscriptions,
            unusualAlerts = unusualAlerts,
            forecastNextMonthPaise = forecastNextMonthPaise,
            suggestions = suggestions,
            incomeThisMonthPaise = incomeThisMonthPaise,
            refundThisMonthPaise = refundThisMonthPaise,
            transferThisMonthPaise = transferThisMonthPaise,
            runwayThisMonthPaise = NetSpend.computeRunway(thisMonthAll),
            grossSpendThisMonthPaise = thisMonthSpend.sumOf { it.amountPaise },
            transferInThisMonthPaise = transferInThisMonthPaise
        )
    }

    // ---------- IngestSink — the central pipeline ----------

    override fun onParsedTxn(txn: ParsedTxn) {
        ingestScope.launch(Dispatchers.IO) {
            seedCategoryRulesIfNeeded()

            // Handle signals first (they NEVER enter the ledger)
            when (txn.signalType) {
                SignalType.UPCOMING -> {
                    handleUpcomingSignal(txn)
                    return@launch
                }
                SignalType.FAILED -> {
                    handleFailedSignal(txn)
                    return@launch
                }
                SignalType.LIFECYCLE_COMPLETE -> {
                    handleLifecycleComplete(txn)
                    return@launch
                }
                SignalType.LIFECYCLE_CANCEL -> {
                    handleLifecycleCancel(txn)
                    return@launch
                }
                else -> { /* normal transaction */ }
            }

            // Hash dedupe
            if (txn.smsHash.isNotEmpty() && expenseDao.existsBySmsHash(txn.smsHash)) return@launch

            // Resolve or create account
            val accountId = txn.accountHint?.let { resolveAccount(it, txn.bank) }

            // Balance snapshot
            txn.balancePaise?.let { balance ->
                accountId?.let { acctId ->
                    balanceSnapshotDao.insert(BalanceSnapshotEntity(accountId = acctId, balancePaise = balance))
                    accountDao.touch(acctId)
                }
            }

            val note = buildString {
                append("${txn.bank}: ${txn.merchant}")
                txn.accountHint?.let { append(" · A/c $it") }
            }

            var category = when (txn.txnType) {
                TxnType.INCOME -> when (txn.creditCategory) {
                    CreditCategory.SALARY -> "Income"
                    CreditCategory.REFUND -> categorize(note, txn.merchant)
                    CreditCategory.TRANSFER_IN -> "Transfer"
                    else -> "Income"
                }
                TxnType.REFUND -> categorize(note, txn.merchant)
                TxnType.TRANSFER -> "Transfer"
                else -> categorize(note, txn.merchant)
            }

            // Business family override for current accounts
            BankParser.classifyBusiness(note)?.let { bizCat ->
                if (category == "Uncategorized" || category == "Income") category = bizCat
            }

            var txnType = if (txn.creditCategory == CreditCategory.TRANSFER_IN) TxnType.TRANSFER else txn.txnType
            if (category == "Uncategorized" && txn.personTransfer && txn.direction == com.insightsforgelabs.kharchai.ingest.parser.Direction.DEBIT) {
                category = "Transfer"
                txnType = TxnType.TRANSFER
            }

            val draft = ExpenseEntity(
                amountPaise = txn.amountPaise,
                category = category,
                note = note,
                source = txn.source,
                occurredAt = txn.occurredAt ?: System.currentTimeMillis(),
                profileId = 1,
                isDraft = true,
                smsHash = txn.smsHash,
                txnType = txnType.name,
                paymentMode = txn.paymentMode.name,
                direction = txn.direction.name,
                accountId = accountId
            )
            expenseDao.insert(draft)
            accountId?.let { accountDao.touch(it) }

            // Run lifecycle checks on existing upcoming payments
            sweepUpcomingLifecycle()
            sweepFailedPayments()
        }
    }

    private suspend fun resolveAccount(hint: String, bank: String): Long? {
        val existing = accountDao.getByHint(hint, bank)
        return if (existing != null) {
            existing.id
        } else {
            val label = "$bank $hint"
            accountDao.insert(AccountEntity(label = label, bank = bank, hint = hint))
        }
    }

    private suspend fun handleUpcomingSignal(txn: ParsedTxn) {
        val accountId = txn.accountHint?.let { resolveAccount(it, txn.bank) }
        val expectedDate = txn.expectedDate ?: (System.currentTimeMillis() + 3L * 24 * 60 * 60 * 1000)
        val entity = UpcomingPaymentEntity(
            amountPaise = txn.amountPaise,
            expectedDate = expectedDate,
            merchant = txn.merchant,
            accountId = accountId,
            source = UpcomingSource.SMS.name,
            sourceHash = txn.smsHash
        )
        // Dedupe by source hash
        if (txn.smsHash.isNotEmpty() && upcomingPaymentDao.getBySourceHash(txn.smsHash) != null) return
        upcomingPaymentDao.insert(entity)
    }

    private suspend fun handleFailedSignal(txn: ParsedTxn) {
        val accountId = txn.accountHint?.let { resolveAccount(it, txn.bank) }
        val entity = FailedPaymentEventEntity(
            amountPaise = txn.amountPaise,
            merchant = txn.merchant,
            accountId = accountId,
            sourceHash = txn.smsHash
        )
        if (txn.smsHash.isNotEmpty() && failedPaymentEventDao.getBySourceHash(txn.smsHash) != null) return
        failedPaymentEventDao.insert(entity)
    }

    private suspend fun handleLifecycleComplete(txn: ParsedTxn) {
        // Mark any matching upcoming as COMPLETED
        val active = upcomingPaymentDao.getActive()
        val match = active.find { it.merchant.equals(txn.merchant, ignoreCase = true) }
        match?.let {
            upcomingPaymentDao.setState(it.id, UpcomingState.COMPLETED.name)
        }
    }

    private suspend fun handleLifecycleCancel(txn: ParsedTxn) {
        val active = upcomingPaymentDao.getActive()
        val match = active.find { it.merchant.equals(txn.merchant, ignoreCase = true) }
        match?.let {
            upcomingPaymentDao.setState(it.id, UpcomingState.CANCELLED.name)
        }
        // Also resolve any failed payment events for this merchant
        val openFailed = failedPaymentEventDao.getOpen()
        openFailed.filter { it.merchant.equals(txn.merchant, ignoreCase = true) }
            .forEach { failedPaymentEventDao.resolve(it.id) }
    }

    private suspend fun sweepUpcomingLifecycle() {
        val now = System.currentTimeMillis()
        val allExpenses = expenseDao.exportAll()
        val active = upcomingPaymentDao.getActive()
        for (up in active) {
            val cleared = UpcomingLifecycle.tryAutoClear(up, allExpenses)
            if (cleared != null) {
                upcomingPaymentDao.update(cleared)
            } else {
                val inactive = UpcomingLifecycle.checkInactive(up, now)
                if (inactive != null) upcomingPaymentDao.update(inactive)
            }
        }
    }

    private suspend fun sweepFailedPayments() {
        val allExpenses = expenseDao.exportAll()
        val open = failedPaymentEventDao.getOpen()
        for (event in open) {
            if (FailedPayTracker.shouldResolve(event, allExpenses)) {
                failedPaymentEventDao.resolve(event.id)
            }
        }
    }

    suspend fun runRecurringDetection() = withContext(Dispatchers.IO) {
        val expenses = expenseDao.exportAll().filter { !it.isDraft }
        val groups = RecurringDetector.detect(expenses)
        for (u in RecurringDetector.toUpcomingEntities(groups)) {
            val existing = upcomingPaymentDao.getActive().find {
                it.merchant.equals(u.merchant, ignoreCase = true) &&
                    it.amountPaise == u.amountPaise && it.accountId == u.accountId
            }
            if (existing == null) upcomingPaymentDao.insert(u)
        }
    }

    suspend fun runReconciliation() = withContext(Dispatchers.IO) {
        runRecurringDetection()
        runSalaryProfiling()
        runAccountClassification()
        sweepUpcomingLifecycle()
        sweepFailedPayments()
    }

    suspend fun runSalaryProfiling() = withContext(Dispatchers.IO) {
        val expenses = expenseDao.exportAll()
        val accounts = accountDao.getAll()
        val profiles = SalaryProfiler.detect(expenses, accounts)
        for (p in profiles) {
            accountDao.setSalaryAccount(p.accountId, true)
        }
    }

    suspend fun runAccountClassification() = withContext(Dispatchers.IO) {
        val expenses = expenseDao.exportAll()
        val accounts = accountDao.getAll()
        for (a in accounts) {
            if (a.accountType == AccountType.UNKNOWN.name) {
                val inferred = AccountClassifier.classify(expenses, a)
                if (inferred != AccountType.UNKNOWN) {
                    accountDao.setAccountType(a.id, inferred.name)
                }
            }
        }
    }

    // ---------- Categorization ----------

    private var rulesSeeded = false

    suspend fun seedCategoryRulesIfNeeded() {
        if (rulesSeeded) return
        val existing = categoryRuleDao.observeAll().first()
        if (existing.isEmpty()) {
            categoryRuleDao.insertAll(com.insightsforgelabs.kharchai.data.rules.MerchantCategories.DEFAULT_CATEGORY_RULES)
        }
        rulesSeeded = true
    }

    suspend fun categorize(note: String, merchant: String): String {
        val normalized = MerchantNormalizer.normalize(merchant)
        val haystack = "$note ${normalized.lowercase()}"
        val rules = categoryRuleDao.getAll()
        return RuleMatcher.match(haystack, normalized, null, rules)
    }

    suspend fun recategorizeAll(): Int = withContext(Dispatchers.IO) {
        TaskRunner.start("Recategorizing expenses…")
        seedCategoryRulesIfNeeded()
        val all = expenseDao.exportAll()
        val rules = categoryRuleDao.getAll()
        var updated = 0
        val total = all.size
        for ((index, expense) in all.withIndex()) {
            if (expense.category == "Income" || expense.category == "Transfer" || expense.txnType == "TRANSFER") continue
            val normalized = MerchantNormalizer.normalize(expense.note)
            val haystack = "${expense.note} ${normalized.lowercase()}"
            val category = RuleMatcher.match(haystack, normalized, null, rules)
            if (category != "Uncategorized" && category != expense.category) {
                expenseDao.updateCategory(expense.id, category)
                updated++
            }
            TaskRunner.update(
                progress = (index + 1) / total.toFloat(),
                counterText = "${index + 1} of $total",
                meaningText = "Recategorizing… ${index + 1} of $total transactions · applying rules v4"
            )
        }
        TaskRunner.done("Recategorized $updated expenses", listOf("history", "insights"))
        updated
    }

    suspend fun applyRuleFromTransaction(
        expenseId: Long,
        newCategory: String,
        keyword: String,
        matchType: String,
        applyRetro: Boolean
    ): Int = withContext(Dispatchers.IO) {
        TaskRunner.start("Applying rule…")
        seedCategoryRulesIfNeeded()
        val rule = CategoryRuleEntity(
            merchantKeyword = keyword,
            category = newCategory,
            matchType = matchType,
            priority = 10
        )
        categoryRuleDao.insert(rule)
        LogReporter.log("info", "rule_created", "keyword=$keyword category=$newCategory matchType=$matchType")

        expenseDao.confirmDraftWithCategory(expenseId, newCategory)

        var retroCount = 0
        if (applyRetro) {
            val all = expenseDao.exportAll()
            val rules = categoryRuleDao.getAll()
            for ((index, expense) in all.withIndex()) {
                if (expense.category == "Income" || expense.category == "Transfer" || expense.txnType == "TRANSFER") continue
                val normalized = MerchantNormalizer.normalize(expense.note)
                val haystack = "${expense.note} ${normalized.lowercase()}"
                val matched = RuleMatcher.match(haystack, normalized, null, rules)
                if (matched == newCategory && expense.category != newCategory) {
                    expenseDao.updateCategory(expense.id, newCategory)
                    retroCount++
                }
                TaskRunner.update(
                    progress = (index + 1) / all.size.toFloat(),
                    counterText = "${index + 1} of ${all.size}",
                    meaningText = "Applying rule… ${index + 1} of ${all.size} transactions"
                )
            }
            LogReporter.log("info", "rule_retro_apply", "keyword=$keyword updated=$retroCount")
        }
        TaskRunner.done("Rule created${if (retroCount > 0) ", $retroCount transactions updated" else ""}", listOf("history", "insights"))
        retroCount
    }

    // ---------- Sync state ----------

    suspend fun recordSync(at: Long = System.currentTimeMillis(), count: Int) {
        SyncStateStore.write(context, at, count)
    }

    // ---------- AI / Briefing ----------

    suspend fun buildAiContextJson(): org.json.JSONObject = withContext(Dispatchers.IO) {
        val all = expenseDao.exportAll().filter { !it.isDraft }
        val summary = computeSummary(all)
        val upcoming = upcomingPaymentDao.getActive()
        val failed = failedPaymentEventDao.getOpen()
        org.json.JSONObject()
            .put("this_month_total_rupees", summary.totalThisMonthPaise / 100.0)
            .put("this_month_income_rupees", summary.incomeThisMonthPaise / 100.0)
            .put("this_month_refunds_rupees", summary.refundThisMonthPaise / 100.0)
            .put("this_month_transfers_rupees", summary.transferThisMonthPaise / 100.0)
            .put("runway_left_rupees", summary.runwayThisMonthPaise / 100.0)
            .put("next_month_forecast_rupees", summary.forecastNextMonthPaise / 100.0)
            .put("upcoming_count", upcoming.size)
            .put("failed_count", failed.size)
            .put("top_categories_rupees", org.json.JSONObject(
                summary.byCategory.entries.sortedByDescending { it.value }.take(8).associate { it.key to (it.value / 100.0) }))
            .put("suggestions", org.json.JSONArray(
                summary.suggestions.take(3).map { it.title }))
    }

    suspend fun buildLocalBriefing(): List<String> = withContext(Dispatchers.IO) {
        val all = expenseDao.exportAll()
        val draftCount = all.count { it.isDraft }
        val summary = computeSummary(all)
        val upcoming = upcomingPaymentDao.getActive()
        val failed = failedPaymentEventDao.getOpen()
        val fmt = { paise: Long -> "₹" + java.text.NumberFormat.getInstance(java.util.Locale("en", "IN"))
            .format(paise / 100.0) }
        val points = mutableListOf<String>()

        summary.byCategory.entries.sortedByDescending { it.value }.take(2).forEach { (cat, amt) ->
            points.add("Your biggest spend is $cat at ${fmt(amt)} this month.")
        }
        summary.suggestions.take(2).forEach { s ->
            points.add(s.title + ". " + s.description)
        }

        // Forward-looking points
        val upcoming7d = upcoming.filter {
            it.expectedDate <= System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000
        }.sumOf { it.amountPaise }
        if (upcoming7d > 0) {
            val runwayAfter = summary.runwayThisMonthPaise - upcoming7d
            points.add("${fmt(upcoming7d)} goes out in the next 7 days; runway after that is ${fmt(runwayAfter)}.")
        }

        failed.firstOrNull()?.let {
            points.add("${it.merchant} ${fmt(it.amountPaise)} auto-debit failed — watch for a retry.")
        }

        if (summary.forecastNextMonthPaise > 0) {
            points.add("On current pace you'll spend about ${fmt(summary.forecastNextMonthPaise)} next month.")
        }
        if (summary.incomeThisMonthPaise > 0) {
            points.add("After all outflows you have ${fmt(summary.runwayThisMonthPaise)} runway left this month.")
        }
        if (summary.transferThisMonthPaise > 0) {
            points.add("${fmt(summary.transferThisMonthPaise)} in transfers excluded so your real spend is accurate.")
        }
        if (draftCount > 0) {
            points.add("You have $draftCount expenses waiting for confirmation — review them in Drafts.")
        }
        if (summary.totalThisMonthPaise == 0L) {
            points.clear()
            points.add(if (com.insightsforgelabs.kharchai.BuildConfig.SMS_INGEST_ENABLED) "No expenses yet — add one or sync your SMS history to get your briefing." else "No expenses yet — add one, paste a bank SMS, or import a statement to get your briefing.")
        }
        points.take(5)
    }

    suspend fun syncServerRules(versionFile: java.io.File): Int = withContext(Dispatchers.IO) {
        try {
            val api = com.insightsforgelabs.kharchai.data.remote.ApiClient()
            val obj = api.fetchRules() ?: return@withContext -1
            val version = obj.optInt("version", 0)
            val localVersion = if (versionFile.exists()) versionFile.readText().trim().toIntOrNull() ?: 0 else 0
            if (version <= localVersion) return@withContext 0
            val arr = obj.optJSONArray("rules") ?: return@withContext -1
            val entities = (0 until arr.length()).map { i ->
                val r = arr.getJSONObject(i)
                CategoryRuleEntity(
                    merchantKeyword = r.getString("keyword"),
                    category = r.getString("category"),
                    matchType = r.optString("matchType", "KEYWORD"),
                    priority = r.optInt("priority", 0)
                )
            }
            categoryRuleDao.insertAll(entities)
            versionFile.parentFile?.mkdirs()
            versionFile.writeText(version.toString())
            entities.size
        } catch (t: Throwable) {
            -1
        }
    }

    // ---------- Helper methods (copied from original) ----------

    private fun detectRecurring(expenses: List<ExpenseEntity>): List<RecurringItem> {
        val grouped = expenses.groupBy {
            MerchantNormalizer.normalize(it.note.substringBefore(" · ")).lowercase() to it.accountId
        }
        return grouped.mapNotNull { (_, list) ->
            if (list.size < 2) return@mapNotNull null
            val baseAmount = list.first().amountPaise
            if (list.any { kotlin.math.abs(it.amountPaise - baseAmount) > baseAmount * 0.05 }) return@mapNotNull null
            val months = list.map {
                val cal = Calendar.getInstance().apply { timeInMillis = it.occurredAt }
                cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH)
            }.distinct()
            if (months.size < 2) return@mapNotNull null
            val first = list.first()
            RecurringItem(
                category = first.category,
                amountPaise = list.map { it.amountPaise }.average().toLong(),
                frequencyMonths = months.size,
                lastOccurrence = list.maxOf { it.occurredAt },
                merchant = MerchantNormalizer.normalize(first.note.substringBefore(" · "))
            )
        }
    }

    private fun detectUnusual(expenses: List<ExpenseEntity>, currentMonth: Int, currentYear: Int): List<String> {
        val alerts = mutableListOf<String>()
        val categoryThisMonth = expenses.filter {
            val cal = Calendar.getInstance().apply { timeInMillis = it.occurredAt }
            cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
        }.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amountPaise } }

        val rollingAvg = (1..3).map { offset ->
            val m = (currentMonth - offset + 12) % 12
            val y = currentYear - if (currentMonth - offset < 0) 1 else 0
            expenses.filter {
                val cal = Calendar.getInstance().apply { timeInMillis = it.occurredAt }
                cal.get(Calendar.MONTH) == m && cal.get(Calendar.YEAR) == y
            }.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amountPaise } }
        }

        categoryThisMonth.forEach { (cat, amount) ->
            val avgs = rollingAvg.mapNotNull { it[cat] }
            if (avgs.isNotEmpty()) {
                val avg = avgs.average().toLong()
                if (avg > 0 && amount > avg * 1.5) {
                    alerts.add("$cat spending is ${String.format("%.0f", amount / 100.0)} Rs, 1.5x above 3-month average")
                }
            }
        }
        return alerts
    }

    private fun computeForecast(expenses: List<ExpenseEntity>, currentMonth: Int, currentYear: Int): Long {
        val last3Months = (1..3).map { offset ->
            val m = (currentMonth - offset + 12) % 12
            val y = currentYear - if (currentMonth - offset < 0) 1 else 0
            expenses.filter {
                val cal = Calendar.getInstance().apply { timeInMillis = it.occurredAt }
                cal.get(Calendar.MONTH) == m && cal.get(Calendar.YEAR) == y
            }.sumOf { it.amountPaise }
        }
        return if (last3Months.any { it > 0 }) last3Months.average().toLong() else 0L
    }

    private fun computeSuggestions(expenses: List<ExpenseEntity>, currentMonth: Int, currentYear: Int, totalThisMonthPaise: Long): List<Suggestion> {
        val suggestions = mutableListOf<Suggestion>()
        if (totalThisMonthPaise == 0L) return suggestions

        val monthlyCategoryTotals = (0..3).map { offset ->
            val m = (currentMonth - offset + 12) % 12
            val y = currentYear - if (currentMonth - offset < 0) 1 else 0
            expenses.filter {
                val cal = Calendar.getInstance().apply { timeInMillis = it.occurredAt }
                cal.get(Calendar.MONTH) == m && cal.get(Calendar.YEAR) == y
            }.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amountPaise } }
        }

        val currentMonthTotals = monthlyCategoryTotals[0]
        val past3MonthsTotals = monthlyCategoryTotals.drop(1)

        currentMonthTotals.forEach { (cat, currentAmount) ->
            val pastAvgs = past3MonthsTotals.mapNotNull { it[cat] }
            if (pastAvgs.isNotEmpty()) {
                val avg = pastAvgs.average().toLong()
                if (avg > 0 && currentAmount > avg * 1.25) {
                    val pct = ((currentAmount - avg) * 100 / avg).toInt()
                    val extra = currentAmount - avg
                    val weeklyCap = avg / 4
                    suggestions.add(
                        Suggestion(
                            category = cat,
                            title = "$cat is up $pct% vs your recent average",
                            description = "You spent an extra \u20B9${extra / 100} this month. Consider a weekly cap of \u20B9${weeklyCap / 100}.",
                            amountExtraPaise = extra,
                            weeklyCapPaise = weeklyCap
                        )
                    )
                }
            }
        }

        val topCategory = currentMonthTotals.maxByOrNull { it.value }
        if (topCategory != null && topCategory.value > totalThisMonthPaise * 0.4) {
            val share = (topCategory.value * 100 / totalThisMonthPaise).toInt()
            suggestions.add(
                Suggestion(
                    category = topCategory.key,
                    title = "$share% of your spending is on ${topCategory.key}",
                    description = "Your spending is heavily concentrated. Try diversifying or setting a sub-budget for this category."
                )
            )
        }

        val recurring = detectRecurring(expenses)
        val largestSub = recurring.maxByOrNull { it.amountPaise }
        if (largestSub != null) {
            suggestions.add(
                Suggestion(
                    category = largestSub.category,
                    title = "Review your largest recurring payment",
                    description = "You pay ~\u20B9${largestSub.amountPaise / 100} for ${largestSub.category}. Check if you still use it."
                )
            )
        }

        return suggestions.take(3)
    }

    suspend fun answerQuestion(rawQuery: String): String = withContext(Dispatchers.Default) {
        val q = rawQuery.lowercase().trim()
        val all = expenseDao.observeByProfile(1L).first()
        val expenses = NetSpend.filterForSpend(all)
        val now = Calendar.getInstance()

        val namedMonth = listOf("january", "february", "march", "april", "may", "june",
            "july", "august", "september", "october", "november", "december").indexOfFirst { it in q }
        val targetCal = Calendar.getInstance()
        when {
            namedMonth >= 0 -> targetCal.set(Calendar.MONTH, namedMonth)
            "last month" in q -> targetCal.add(Calendar.MONTH, -1)
        }
        val tm = targetCal.get(Calendar.MONTH)
        val ty = targetCal.get(Calendar.YEAR)
        val monthLabel = "${targetCal.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.getDefault())} $ty"

        fun inTargetMonth(e: ExpenseEntity): Boolean {
            val c = Calendar.getInstance().apply { timeInMillis = e.occurredAt }
            return c.get(Calendar.MONTH) == tm && c.get(Calendar.YEAR) == ty
        }
        fun inr(paise: Long) = "₹" + java.text.NumberFormat.getInstance(java.util.Locale("en", "IN"))
            .format(paise / 100.0)

        val monthExpenses = expenses.filter { inTargetMonth(it) }
        val monthIncome = NetSpend.incomeOnly(all).filter { inTargetMonth(it) }.sumOf { it.amountPaise }

        when {
            "income" in q || "credited" in q || "salary" in q ->
                "Your income in $monthLabel was ${inr(monthIncome)}."
            "forecast" in q || "next month" in q -> {
                val f = computeForecast(expenses, now.get(Calendar.MONTH), now.get(Calendar.YEAR))
                "Based on your recent pattern, next month looks like about ${inr(f)}."
            }
            "top" in q || "highest" in q && "expense" !in q -> {
                val byCat = monthExpenses.groupBy { it.category }.mapValues { e -> e.value.sumOf { it.amountPaise } }
                val top = byCat.maxByOrNull { it.value }
                if (top == null) "No expenses recorded in $monthLabel."
                else "Your biggest category in $monthLabel was ${top.key} at ${inr(top.value)}."
            }
            "biggest expense" in q || "largest expense" in q -> {
                val big = monthExpenses.maxByOrNull { it.amountPaise }
                if (big == null) "No expenses recorded in $monthLabel."
                else "Your biggest single expense in $monthLabel was ${inr(big.amountPaise)} — ${big.note}."
            }
            "how much" in q || "total" in q || "spend" in q || "spent" in q -> {
                val stop = setOf("how", "much", "did", "i", "spend", "spent", "on", "in", "the", "a",
                    "this", "last", "month", "total", "what", "was", "my", "for", "at", "of") +
                    listOf("january", "february", "march", "april", "may", "june",
                        "july", "august", "september", "october", "november", "december").toSet()
                val keyword = q.split(Regex("[^a-z]+")).filter { it.isNotBlank() && it !in stop }
                    .joinToString(" ")
                if (keyword.isBlank()) {
                    "You spent ${inr(NetSpend.computeNetSpend(monthExpenses))} in $monthLabel."
                } else {
                    val hits = monthExpenses.filter {
                        it.note.lowercase().contains(keyword) || it.category.lowercase().contains(keyword)
                    }
                    if (hits.isEmpty()) "No expenses matching \"$keyword\" in $monthLabel."
                    else "You spent ${inr(NetSpend.computeNetSpend(hits))} on $keyword in $monthLabel across ${hits.size} transaction(s)."
                }
            }
            else -> "I can answer things like: \"How much on Swiggy in November?\", \"Top category last month\", \"Biggest expense\", \"Income this month\", \"Forecast\"."
        }
    }
}

data class Summary(
    val totalThisMonthPaise: Long,
    val byCategory: Map<String, Long>,
    val subscriptions: List<RecurringItem>,
    val unusualAlerts: List<String>,
    val forecastNextMonthPaise: Long,
    val suggestions: List<Suggestion>,
    val incomeThisMonthPaise: Long = 0,
    val refundThisMonthPaise: Long = 0,
    val transferThisMonthPaise: Long = 0,
    val runwayThisMonthPaise: Long = 0,
    val grossSpendThisMonthPaise: Long = 0,
    val transferInThisMonthPaise: Long = 0
)

data class RecurringItem(
    val category: String,
    val amountPaise: Long,
    val frequencyMonths: Int,
    val lastOccurrence: Long,
    val merchant: String = ""
)

data class Suggestion(
    val category: String,
    val title: String,
    val description: String,
    val amountExtraPaise: Long? = null,
    val weeklyCapPaise: Long? = null
)
