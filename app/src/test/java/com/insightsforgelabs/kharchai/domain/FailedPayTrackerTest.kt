package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.FailedPaymentEventEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FailedPayTrackerTest {

    @Test
    fun `resolves when matching debit arrives`() {
        val event = FailedPaymentEventEntity(id = 1, amountPaise = 199_00, merchant = "Kuku FM", ts = 1000)
        val expenses = listOf(
            ExpenseEntity(amountPaise = 199_00, category = "Entertainment", note = "Kuku FM", source = "sms", occurredAt = 2000, profileId = 1)
        )
        assertTrue(FailedPayTracker.shouldResolve(event, expenses))
    }

    @Test
    fun `does not resolve when no matching debit`() {
        val event = FailedPaymentEventEntity(id = 1, amountPaise = 199_00, merchant = "Kuku FM", ts = 1000)
        val expenses = listOf(
            ExpenseEntity(amountPaise = 299_00, category = "Entertainment", note = "Spotify", source = "sms", occurredAt = 2000, profileId = 1)
        )
        assertFalse(FailedPayTracker.shouldResolve(event, expenses))
    }

    @Test
    fun `drafts and refunds do not resolve failed debit`() {
        val event = FailedPaymentEventEntity(id = 1, amountPaise = 199_00, merchant = "Kuku FM", ts = 1000)
        val draft = ExpenseEntity(amountPaise = 199_00, category = "Entertainment", note = "Kuku FM", source = "sms", occurredAt = 2000, profileId = 1, isDraft = true)
        val refund = draft.copy(isDraft = false, txnType = "REFUND")
        assertFalse(FailedPayTracker.shouldResolve(event, listOf(draft)))
        assertFalse(FailedPayTracker.shouldResolve(event, listOf(refund)))
    }

    @Test
    fun `resolves on cancellation merchant match`() {
        val event = FailedPaymentEventEntity(id = 1, amountPaise = 199_00, merchant = "Kuku FM", ts = 1000)
        assertTrue(FailedPayTracker.shouldResolveByCancel(event, listOf("Kuku FM")))
    }
}
