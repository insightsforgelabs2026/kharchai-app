package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingSource
import kotlin.math.abs

object RecurringDetector {
    data class RecurringGroup(
        val merchant: String,
        val amountPaise: Long,
        val direction: String,
        val avgIntervalDays: Int,
        val lastDate: Long,
        val nextDate: Long,
        val count: Int,
        val accountId: Long? = null
    )

    fun detect(expenses: List<ExpenseEntity>): List<RecurringGroup> {
        return detectGroups(NetSpend.filterForSpend(expenses), "OUT")
    }

    private fun detectGroups(items: List<ExpenseEntity>, direction: String): List<RecurringGroup> {
        val byMerchantAndAccount = items.groupBy {
            MerchantNormalizer.normalize(it.note.substringBefore(" · ")).lowercase() to it.accountId
        }
        return byMerchantAndAccount.mapNotNull { (key, list) ->
            if (list.size < 2) return@mapNotNull null
            val sorted = list.sortedBy { it.occurredAt }
            val baseAmount = sorted.first().amountPaise
            if (sorted.any { abs(it.amountPaise - baseAmount) > baseAmount * 0.05 }) return@mapNotNull null
            val intervals = sorted.zipWithNext { a, b ->
                ((b.occurredAt - a.occurredAt) / (1000 * 60 * 60 * 24)).toInt()
            }
            if (intervals.isEmpty()) return@mapNotNull null
            val avgInterval = intervals.average().toInt()
            if (avgInterval !in 20..40) return@mapNotNull null
            val last = sorted.last().occurredAt
            val next = last + avgInterval * 24L * 60 * 60 * 1000
            RecurringGroup(
                merchant = MerchantNormalizer.normalize(sorted.first().note.substringBefore(" · ")),
                amountPaise = (sorted.map { it.amountPaise }.average()).toLong(),
                direction = direction,
                avgIntervalDays = avgInterval,
                lastDate = last,
                nextDate = next,
                count = sorted.size,
                accountId = key.second
            )
        }
    }

    fun toUpcomingEntities(groups: List<RecurringGroup>, accountId: Long? = null): List<UpcomingPaymentEntity> {
        return groups.filter { it.direction == "OUT" }.map { g ->
            UpcomingPaymentEntity(
                amountPaise = g.amountPaise,
                expectedDate = g.nextDate,
                merchant = g.merchant,
                accountId = g.accountId ?: accountId,
                source = UpcomingSource.TREND.name,
                state = com.insightsforgelabs.kharchai.data.model.UpcomingState.ACTIVE.name
            )
        }
    }
}
