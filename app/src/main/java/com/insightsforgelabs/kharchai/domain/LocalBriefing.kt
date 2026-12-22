package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class BriefingTarget { HISTORY, PLANNED }

data class BriefingPoint(
    val text: String,
    val target: BriefingTarget,
    val category: String? = null
)

object LocalBriefing {
    fun build(
        expenses: List<ExpenseEntity>,
        upcoming: List<UpcomingPaymentEntity>,
        now: Long = System.currentTimeMillis()
    ): List<BriefingPoint> {
        val currentMonth = Calendar.getInstance().apply { timeInMillis = now }
        val monthRows = expenses.filter {
            val occurred = Calendar.getInstance().apply { timeInMillis = it.occurredAt }
            occurred.get(Calendar.YEAR) == currentMonth.get(Calendar.YEAR) &&
                occurred.get(Calendar.MONTH) == currentMonth.get(Calendar.MONTH)
        }
        val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        val points = mutableListOf<BriefingPoint>()

        NetSpend.filterForSpend(monthRows)
            .groupBy { it.category }
            .entries
            .sortedByDescending { (_, rows) -> rows.sumOf { it.amountPaise } }
            .take(3)
            .forEach { (category, rows) ->
                val total = rows.sumOf { it.amountPaise }
                val largest = rows.maxByOrNull { it.amountPaise } ?: return@forEach
                val text = if (largest.amountPaise >= total - largest.amountPaise) {
                    val merchant = largest.note.substringAfter(": ").substringBefore(" · ").ifBlank { "transaction" }
                    "$category: ${formatter.format(largest.amountPaise / 100.0)} at $merchant."
                } else {
                    "$category: ${formatter.format(total / 100.0)} across ${rows.size} transactions."
                }
                points.add(BriefingPoint(text, BriefingTarget.HISTORY, category))
            }

        val future = upcoming.filter { it.expectedDate >= now }.sortedBy { it.expectedDate }
        val next30Days = future.filter { it.expectedDate <= now + 30L * 24 * 60 * 60 * 1000 }
        val included = next30Days.ifEmpty { future.take(1) }
        if (included.isNotEmpty()) {
            val total = included.sumOf { it.amountPaise }
            val text = if (included.size == 1) {
                val payment = included.first()
                val date = SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(payment.expectedDate))
                "Upcoming: ${formatter.format(total / 100.0)} for ${payment.merchant} on $date."
            } else {
                "Upcoming: ${formatter.format(total / 100.0)} across ${included.size} payments in the next 30 days."
            }
            points.add(BriefingPoint(text, BriefingTarget.PLANNED))
        }

        return points
    }
}
