package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.FailedPaymentEventEntity

/**
 * Failed-payment events stay open until a successful debit with same merchant+amount
 * or a cancellation SMS arrives.
 */
object FailedPayTracker {

    fun shouldResolve(
        event: FailedPaymentEventEntity,
        expenses: List<ExpenseEntity>
    ): Boolean {
        val match = expenses.find { e ->
            !e.isDraft && e.txnType == "EXPENSE" &&
            (event.accountId == null || e.accountId == event.accountId) &&
            e.occurredAt >= event.ts &&
            e.amountPaise == event.amountPaise &&
            e.note.contains(event.merchant, ignoreCase = true)
        }
        return match != null
    }

    fun shouldResolveByCancel(
        event: FailedPaymentEventEntity,
        cancelMerchants: List<String>
    ): Boolean {
        return cancelMerchants.any { it.equals(event.merchant, ignoreCase = true) }
    }
}
