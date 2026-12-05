package com.insightsforgelabs.kharchai.data.repo

import android.content.Context
import com.insightsforgelabs.kharchai.data.dao.CategoryRuleDao
import com.insightsforgelabs.kharchai.data.dao.ExpenseDao
import com.insightsforgelabs.kharchai.data.dao.ProfileDao
import com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.domain.LogReporter
import com.insightsforgelabs.kharchai.domain.MerchantNormalizer
import com.insightsforgelabs.kharchai.domain.NetSpend
import com.insightsforgelabs.kharchai.domain.RuleMatcher
import com.insightsforgelabs.kharchai.ingest.parser.IngestSink
import com.insightsforgelabs.kharchai.ingest.parser.ParsedTxn
import com.insightsforgelabs.kharchai.ingest.parser.TxnType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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
    private val context: Context,
    private val ingestScope: CoroutineScope
) : IngestSink {

    suspend fun addExpense(expense: ExpenseEntity): Long {
        return expenseDao.insert(expense)
    }

    suspend fun confirmDraft(id: Long) {
        expenseDao.confirmDraft(id)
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
            // Net spending: exclude INCOME/TRANSFER, subtract REFUND
            val spendExpenses = NetSpend.filterForSpend(monthExpenses)
            val refundAmount = NetSpend.refundsOnly(monthExpenses).sumOf { it.amountPaise }
            val totals = spendExpenses.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amountPaise } }
                .toMutableMap()
            // If there are refunds, show them as negative in "Refunds" pseudo-category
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
            writer.write("ID,Amount (Rs),Category,Note,Source,Date,TxnType\n")
            expenses.forEach { e ->
                val amount = e.amountPaise / 100.0
                val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(e.occurredAt))
                writer.write("${e.id},$amount,${e.category},${e.note},${e.source},$date,${e.txnType}\n")
            }
        }
        file
    }

    fun observeSummary(profileId: Long): Flow<Summary> = flow {
        val expenses = expenseDao.observeByProfile(profileId).first()
        emit(computeSummary(expenses))
    }.flowOn(Dispatchers.Default)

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
        val transferThisMonthPaise = transfersThisMonth.sumOf { it.amountPaise }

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
            runwayThisMonthPaise = NetSpend.computeRunway(thisMonthAll)
        )
    }

    // ---------- Deterministic Q&A engine (powers Ask AI until the GGUF runtime ships) ----------

    private val monthNames = listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december"
    )

    /**
     * Answers plain-language money questions from the local database.
     * Deterministic and fully offline — same contract as the rest of the rules engine.
     */
    suspend fun answerQuestion(rawQuery: String): String = withContext(Dispatchers.Default) {
        val q = rawQuery.lowercase().trim()
        val all = expenseDao.observeByProfile(1L).first()
        val expenses = NetSpend.filterForSpend(all)
        val now = Calendar.getInstance()

        // Resolve target month: named month, "last month", or current month
        val namedMonth = monthNames.indexOfFirst { it in q }
        val targetCal = Calendar.getInstance()
        when {
            namedMonth >= 0 -> targetCal.set(Calendar.MONTH, namedMonth)
            "last month" in q -> targetCal.add(Calendar.MONTH, -1)
        }
        val tm = targetCal.get(Calendar.MONTH)
        val ty = targetCal.get(Calendar.YEAR)
        val monthLabel = "${monthNames[tm].replaceFirstChar { it.uppercase() }} $ty"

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

            "top" in q || "highest" in q || "most" in q && "expense" !in q -> {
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
                // "how much on X" -> filter by keyword; otherwise month total
                val stop = setOf("how", "much", "did", "i", "spend", "spent", "on", "in", "the", "a",
                    "this", "last", "month", "total", "what", "was", "my", "for", "at", "of") + monthNames.toSet()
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

    private fun detectRecurring(expenses: List<ExpenseEntity>): List<RecurringItem> {
        val grouped = expenses.groupBy { it.category to it.amountPaise }
        return grouped.filter { (_, list) ->
            if (list.size < 2) return@filter false
            val months = list.map {
                val cal = Calendar.getInstance().apply { timeInMillis = it.occurredAt }
                cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH)
            }.distinct()
            months.size >= 2
        }.map { (key, list) ->
            val monthsSeen = list.map {
                val cal = Calendar.getInstance().apply { timeInMillis = it.occurredAt }
                cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH)
            }.distinct().size
            RecurringItem(
                category = key.first,
                amountPaise = key.second,
                frequencyMonths = monthsSeen,
                lastOccurrence = list.maxOf { it.occurredAt }
            )
        }
    }

    private fun detectUnusual(
        expenses: List<ExpenseEntity>,
        currentMonth: Int,
        currentYear: Int
    ): List<String> {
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
        val last3Months = (0..2).map { offset ->
            val m = (currentMonth - offset + 12) % 12
            val y = currentYear - if (currentMonth - offset < 0) 1 else 0
            expenses.filter {
                val cal = Calendar.getInstance().apply { timeInMillis = it.occurredAt }
                cal.get(Calendar.MONTH) == m && cal.get(Calendar.YEAR) == y
            }.sumOf { it.amountPaise }
        }
        return if (last3Months.all { it > 0 }) {
            last3Months.average().toLong()
        } else {
            last3Months.firstOrNull { it > 0 } ?: 0L
        }
    }

    private fun computeSuggestions(
        expenses: List<ExpenseEntity>,
        currentMonth: Int,
        currentYear: Int,
        totalThisMonthPaise: Long
    ): List<Suggestion> {
        val suggestions = mutableListOf<Suggestion>()
        if (totalThisMonthPaise == 0L) return suggestions

        // Build monthly category totals for last 3 full months + current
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

        // Rule (a): Category spike > 25% above 3-month average
        currentMonthTotals.forEach { (cat, currentAmount) ->
            val pastAvgs = past3MonthsTotals.mapNotNull { it[cat] }
            if (pastAvgs.isNotEmpty()) {
                val avg = pastAvgs.average().toLong()
                if (avg > 0 && currentAmount > avg * 1.25) {
                    val pct = ((currentAmount - avg) * 100 / avg).toInt()
                    val extra = currentAmount - avg
                    val weeklyCap = avg / 4 // suggest capping at historical weekly avg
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

        // Rule (b): Top category > 40% of month spend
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

        // Rule (c): Review largest subscription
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

    // IngestSink implementation — called from system receivers/listeners on
    // arbitrary threads, so we hop onto our own scope for the DB insert.
    override fun onParsedTxn(txn: ParsedTxn) {
        ingestScope.launch(Dispatchers.IO) {
            seedCategoryRulesIfNeeded()
            // Hash dedupe: same message via SMS receiver + notification listener = one row
            if (txn.smsHash.isNotEmpty() && expenseDao.existsBySmsHash(txn.smsHash)) return@launch
            val note = buildString {
                append("${txn.bank}: ${txn.merchant}")
                txn.accountHint?.let { append(" · A/c $it") }
            }
            var category = when (txn.txnType) {
                TxnType.INCOME -> "Income"
                TxnType.REFUND -> categorize(note, txn.merchant)
                TxnType.TRANSFER -> "Transfer"
                else -> categorize(note, txn.merchant)
            }
            var txnType = txn.txnType
            // Person/contact transfer with no merchant rule match → own "Transfer"
            // category. The contact name stays in the note, and the user can edit
            // this transaction in Drafts ("Fix & create rule") to move it elsewhere.
            if (category == "Uncategorized" && txn.personTransfer &&
                txn.direction == com.insightsforgelabs.kharchai.ingest.parser.Direction.DEBIT) {
                category = "Transfer"
                txnType = TxnType.TRANSFER
            }
            val draft = ExpenseEntity(
                amountPaise = txn.amountPaise,
                category = category,
                note = note,
                source = txn.source,
                occurredAt = System.currentTimeMillis(),
                profileId = 1, // default profile TODO: allow profile selection
                isDraft = true,
                smsHash = txn.smsHash,
                txnType = txnType.name
            )
            expenseDao.insert(draft)
        }
    }

    // ---------- Categorization (single source of truth: category_rules table, seeded from MerchantCategories) ----------

    private var rulesSeeded = false

    suspend fun seedCategoryRulesIfNeeded() {
        if (rulesSeeded) return
        val existing = categoryRuleDao.observeAll().first()
        if (existing.isEmpty()) {
            categoryRuleDao.insertAll(com.insightsforgelabs.kharchai.data.rules.MerchantCategories.DEFAULT_CATEGORY_RULES)
        }
        rulesSeeded = true
    }

    /** Longest matching keyword wins with priority. Fallback: "Uncategorized". */
    suspend fun categorize(note: String, merchant: String): String {
        val normalized = MerchantNormalizer.normalize(merchant)
        val haystack = "$note ${normalized.lowercase()}"
        val rules = categoryRuleDao.getAll()
        return RuleMatcher.match(haystack, normalized, null, rules)
    }

    /**
     * Re-applies the current category rules to ALL expenses (Income/Transfer rows are left alone).
     * Updates any row whose category no longer matches the rules — including rows
     * previously categorized by older, weaker rules. Returns how many were changed.
     */
    suspend fun recategorizeAll(): Int = withContext(Dispatchers.IO) {
        seedCategoryRulesIfNeeded()
        val rules = categoryRuleDao.getAll()
        var updated = 0
        for (expense in expenseDao.exportAll()) {
            if (expense.category == "Income" || expense.category == "Transfer" || expense.txnType == "TRANSFER") continue
            val normalized = MerchantNormalizer.normalize(expense.note)
            val haystack = "${expense.note} ${normalized.lowercase()}"
            val category = RuleMatcher.match(haystack, normalized, null, rules)
            if (category != "Uncategorized" && category != expense.category) {
                expenseDao.updateCategory(expense.id, category)
                updated++
            }
        }
        updated
    }

    /**
     * Create a rule from a transaction edit, optionally applying it retroactively.
     * Returns count of retroactively updated rows.
     */
    suspend fun applyRuleFromTransaction(
        expenseId: Long,
        newCategory: String,
        keyword: String,
        matchType: String,
        applyRetro: Boolean
    ): Int = withContext(Dispatchers.IO) {
        seedCategoryRulesIfNeeded()
        val rule = CategoryRuleEntity(
            merchantKeyword = keyword,
            category = newCategory,
            matchType = matchType,
            priority = 10
        )
        categoryRuleDao.insert(rule)
        LogReporter.log("info", "rule_created", "keyword=$keyword category=$newCategory matchType=$matchType")

        // Confirm the draft and set its category
        expenseDao.confirmDraftWithCategory(expenseId, newCategory)

        var retroCount = 0
        if (applyRetro) {
            val rules = categoryRuleDao.getAll()
            for (expense in expenseDao.exportAll()) {
                if (expense.category == "Income" || expense.category == "Transfer" || expense.txnType == "TRANSFER") continue
                val normalized = MerchantNormalizer.normalize(expense.note)
                val haystack = "${expense.note} ${normalized.lowercase()}"
                val matched = RuleMatcher.match(haystack, normalized, null, rules)
                if (matched == newCategory && expense.category != newCategory) {
                    expenseDao.updateCategory(expense.id, newCategory)
                    retroCount++
                }
            }
            LogReporter.log("info", "rule_retro_apply", "keyword=$keyword updated=$retroCount")
        }
        retroCount
    }

    /** Anonymized aggregates for the backend AI — no notes, no SMS text, only totals. */
    suspend fun buildAiContextJson(): org.json.JSONObject = withContext(Dispatchers.IO) {
        val all = expenseDao.exportAll().filter { !it.isDraft }
        val summary = computeSummary(all)
        org.json.JSONObject()
            .put("this_month_total_rupees", summary.totalThisMonthPaise / 100.0)
            .put("this_month_income_rupees", summary.incomeThisMonthPaise / 100.0)
            .put("this_month_refunds_rupees", summary.refundThisMonthPaise / 100.0)
            .put("this_month_transfers_rupees", summary.transferThisMonthPaise / 100.0)
            .put("transfers_excluded_rupees", summary.transferThisMonthPaise / 100.0)
            .put("runway_left_rupees", summary.runwayThisMonthPaise / 100.0)
            .put("refunds_rupees", summary.refundThisMonthPaise / 100.0)
            .put("next_month_forecast_rupees", summary.forecastNextMonthPaise / 100.0)
            .put("top_categories_rupees", org.json.JSONObject(
                summary.byCategory.entries.take(8).associate { it.key to (it.value / 100.0) }))
            .put("suggestions", org.json.JSONArray(
                summary.suggestions.take(3).map { it.title }))
    }

    /**
     * Local plain-English briefing (offline fallback when the Kimi backend is unreachable).
     * Same contract as the backend: a few short points — where money is going, what to do.
     */
    suspend fun buildLocalBriefing(): List<String> = withContext(Dispatchers.IO) {
        // Same dataset as the Home totals (drafts included) — briefing and card must never disagree.
        val all = expenseDao.exportAll()
        val draftCount = all.count { it.isDraft }
        val summary = computeSummary(all)
        val fmt = { paise: Long -> "₹" + java.text.NumberFormat.getInstance(java.util.Locale("en", "IN"))
            .format(paise / 100.0) }
        val points = mutableListOf<String>()
        summary.byCategory.entries.take(2).forEach { (cat, amt) ->
            points.add("Your biggest spend is $cat at ${fmt(amt)} this month.")
        }
        summary.suggestions.take(2).forEach { s ->
            points.add(s.title + ". " + s.description)
        }
        if (summary.forecastNextMonthPaise > 0) {
            points.add("On current pace you'll spend about ${fmt(summary.forecastNextMonthPaise)} next month.")
        }
        if (summary.incomeThisMonthPaise > 0) {
            points.add("After all outflows (incl. transfers like credit-card payments) you have ${fmt(summary.runwayThisMonthPaise)} runway left this month.")
        }
        if (summary.transferThisMonthPaise > 0) {
            points.add("${fmt(summary.transferThisMonthPaise)} in transfers (e.g. credit-card payments) excluded so your real spend is accurate.")
        }
        if (draftCount > 0) {
            points.add("You have $draftCount expenses waiting for confirmation — review them in Drafts.")
        }
        if (summary.totalThisMonthPaise == 0L) {
            points.clear()
            points.add("No expenses yet — add one or sync your SMS history to get your briefing.")
        }
        points.take(4)
    }

    /**
     * Server-driven rules sync: team tunes categorization in the backend rules file,
     * every device picks it up on next app start — no APK update needed.
     * Returns number of rules applied, or -1 when the server was unreachable.
     */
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
                com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity(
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
    val runwayThisMonthPaise: Long = 0
)

data class RecurringItem(
    val category: String,
    val amountPaise: Long,
    val frequencyMonths: Int,
    val lastOccurrence: Long
)

data class Suggestion(
    val category: String,
    val title: String,
    val description: String,
    val amountExtraPaise: Long? = null,
    val weeklyCapPaise: Long? = null
)
