package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingState

/**
 * Manages lifecycle of upcoming payments:
 * - Auto-clear on matching debit (amount ±5%, merchant fuzzy, ±3 days)
 * - COMPLETED on tenure/loan-closed
 * - CANCELLED on cancel SMS
 * - INACTIVE after 2 missed cycles
 */
object UpcomingLifecycle {

    fun tryAutoClear(
        upcoming: UpcomingPaymentEntity,
        expenses: List<ExpenseEntity>
    ): UpcomingPaymentEntity? {
        val windowStart = upcoming.expectedDate - 3L * 24 * 60 * 60 * 1000
        val windowEnd = upcoming.expectedDate + 3L * 24 * 60 * 60 * 1000
        val minAmount = (upcoming.amountPaise * 0.95).toLong()
        val maxAmount = (upcoming.amountPaise * 1.05).toLong()

        val match = expenses.find { e ->
            e.occurredAt in windowStart..windowEnd &&
            e.amountPaise in minAmount..maxAmount &&
            merchantFuzzyMatch(e.note, upcoming.merchant)
        }

        return if (match != null) {
            // Roll to next cycle (+1 month)
            val nextDate = upcoming.expectedDate + 30L * 24 * 60 * 60 * 1000
            upcoming.copy(
                expectedDate = nextDate,
                nextExpectedDate = nextDate,
                clearedAt = match.occurredAt,
                missedCycles = 0
            )
        } else null
    }

    fun checkInactive(upcoming: UpcomingPaymentEntity, now: Long = System.currentTimeMillis()): UpcomingPaymentEntity? {
        if (upcoming.state != UpcomingState.ACTIVE.name) return null
        if (now > upcoming.expectedDate + 7L * 24 * 60 * 60 * 1000) {
            val newMissed = upcoming.missedCycles + 1
            return if (newMissed >= 2) {
                upcoming.copy(state = UpcomingState.INACTIVE.name, missedCycles = newMissed)
            } else {
                upcoming.copy(missedCycles = newMissed)
            }
        }
        return null
    }

    private fun merchantFuzzyMatch(note: String, merchant: String): Boolean {
        val n = note.lowercase()
        val m = merchant.lowercase()
        return n.contains(m) || m.contains(n.substringBefore(" · ")) ||
               n.split(" ").any { it.length > 3 && m.contains(it) }
    }
}
