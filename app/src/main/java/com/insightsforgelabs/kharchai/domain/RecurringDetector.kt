package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingSource
import java.util.Calendar

/**
 * Detects recurring payments from transaction history.
 * Groups by normalized merchant + ~equal amount + ~monthly interval.
 * Creates TREND-sourced upcoming entries for both outflows and salary inflows.
 */
object RecurringDetector {

    data class RecurringGroup(
        val merchant: String,
        val amountPaise: Long,
        val direction: String, // "OUT" or "IN"
        val avgIntervalDays: Int,
        val lastDate: Long,
        val nextDate: Long,
        val count: Int
    )

    fun detect(expenses: List<ExpenseEntity>): List<RecurringGroup> {
        val spend = NetSpend.filterForSpend(expenses)
        val income = NetSpend.incomeOnly(expenses)
        val groups = mutableListOf<RecurringGroup>()

        groups += detectGroups(spend, "OUT")
        groups += detectGroups(income.filter { it.category == "Income" || it.note.contains("salary", ignoreCase = true) }, "IN")
        return groups
    }

    private fun detectGroups(items: List<ExpenseEntity>, direction: String): List<RecurringGroup> {
        val byMerchant = items.groupBy {
            MerchantNormalizer.normalize(it.note.substringBefore(" · ")).lowercase() to it.amountPaise
        }
        return byMerchant.mapNotNull { (key, list) ->
            if (list.size < 2) return@mapNotNull null
            val sorted = list.sortedBy { it.occurredAt }
            val intervals = sorted.zipWithNext { a, b ->
                val days = (b.occurredAt - a.occurredAt) / (1000 * 60 * 60 * 24)
                days.toInt()
            }
            if (intervals.isEmpty()) return@mapNotNull null
            val avgInterval = intervals.average().toInt()
            // Require roughly monthly (20-40 days)
            if (avgInterval !in 20..40) return@mapNotNull null
            val last = sorted.last().occurredAt
            val next = last + avgInterval * 24L * 60 * 60 * 1000
            RecurringGroup(
                merchant = MerchantNormalizer.normalize(sorted.first().note.substringBefore(" · ")),
                amountPaise = key.second,
                direction = direction,
                avgIntervalDays = avgInterval,
                lastDate = last,
                nextDate = next,
                count = list.size
            )
        }
    }

    fun toUpcomingEntities(groups: List<RecurringGroup>, accountId: Long?): List<UpcomingPaymentEntity> {
        return groups.map { g ->
            UpcomingPaymentEntity(
                amountPaise = g.amountPaise,
                expectedDate = g.nextDate,
                merchant = g.merchant,
                accountId = accountId,
                source = UpcomingSource.TREND.name,
                state = com.insightsforgelabs.kharchai.data.model.UpcomingState.ACTIVE.name
            )
        }
    }
}
