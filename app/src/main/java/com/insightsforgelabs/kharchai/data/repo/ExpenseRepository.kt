package com.insightsforgelabs.kharchai.data.repo

import android.content.Context
import com.insightsforgelabs.kharchai.data.dao.CategoryRuleDao
import com.insightsforgelabs.kharchai.data.dao.ExpenseDao
import com.insightsforgelabs.kharchai.data.dao.ProfileDao
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.ingest.parser.IngestSink
import com.insightsforgelabs.kharchai.ingest.parser.ParsedTxn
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

    suspend fun exportCsv(profileId: Long): File = withContext(Dispatchers.IO) {
        val expenses = expenseDao.observeByProfile(profileId).first()
        val file = File(context.getExternalFilesDir(null), "kharchai_export_${profileId}_${System.currentTimeMillis()}.csv")
        file.bufferedWriter().use { writer ->
            writer.write("ID,Amount (Rs),Category,Note,Source,Date\n")
            expenses.forEach { e ->
                val amount = e.amountPaise / 100.0
                val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(e.occurredAt))
                writer.write("${e.id},$amount,${e.category},${e.note},${e.source},$date\n")
            }
        }
        file
    }

    fun observeSummary(profileId: Long): Flow<Summary> = flow {
        val expenses = expenseDao.observeByProfile(profileId).first()
        emit(computeSummary(expenses))
    }.flowOn(Dispatchers.Default)

    private fun computeSummary(expenses: List<ExpenseEntity>): Summary {
        val now = Calendar.getInstance()
        val currentMonth = now.get(Calendar.MONTH)
        val currentYear = now.get(Calendar.YEAR)

        val thisMonthExpenses = expenses.filter {
            val cal = Calendar.getInstance().apply { timeInMillis = it.occurredAt }
            cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
        }

        val totalThisMonthPaise = thisMonthExpenses.sumOf { it.amountPaise }
        val byCategory = thisMonthExpenses.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.amountPaise } }

        val subscriptions = detectRecurring(expenses)
        val unusualAlerts = detectUnusual(expenses, currentMonth, currentYear)
        val forecastNextMonthPaise = computeForecast(expenses, currentMonth, currentYear)

        return Summary(
            totalThisMonthPaise = totalThisMonthPaise,
            byCategory = byCategory,
            subscriptions = subscriptions,
            unusualAlerts = unusualAlerts,
            forecastNextMonthPaise = forecastNextMonthPaise
        )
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

    // IngestSink implementation — called from system receivers/listeners on
    // arbitrary threads, so we hop onto our own scope for the DB insert.
    override fun onParsedTxn(txn: ParsedTxn) {
        if (txn.direction != com.insightsforgelabs.kharchai.ingest.parser.Direction.DEBIT) return
        ingestScope.launch(Dispatchers.IO) {
            val draft = ExpenseEntity(
                amountPaise = txn.amountPaise,
                category = "Uncategorized",
                note = "${txn.bank}: ${txn.merchant}",
                source = txn.source,
                occurredAt = System.currentTimeMillis(),
                profileId = 1, // default profile TODO: allow profile selection
                isDraft = true
            )
            expenseDao.insert(draft)
        }
    }
}

data class Summary(
    val totalThisMonthPaise: Long,
    val byCategory: Map<String, Long>,
    val subscriptions: List<RecurringItem>,
    val unusualAlerts: List<String>,
    val forecastNextMonthPaise: Long
)

data class RecurringItem(
    val category: String,
    val amountPaise: Long,
    val frequencyMonths: Int,
    val lastOccurrence: Long
)
