package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UpcomingLifecycleTest {

    @Test
    fun `auto-clear matches debit within 3 days and 5 percent`() {
        val upcoming = UpcomingPaymentEntity(
            id = 1,
            amountPaise = 1000_00,
            expectedDate = 1000L,
            merchant = "Netflix",
            state = UpcomingState.ACTIVE.name
        )
        val expenses = listOf(
            ExpenseEntity(amountPaise = 990_00, category = "Entertainment", note = "Netflix", source = "sms", occurredAt = 1000L, profileId = 1)
        )
        val cleared = UpcomingLifecycle.tryAutoClear(upcoming, expenses)
        assertNotNull(cleared)
        assertEquals(0, cleared!!.missedCycles)
    }

    @Test
    fun `auto-clear no match outside 3 days`() {
        val upcoming = UpcomingPaymentEntity(
            id = 1,
            amountPaise = 1000_00,
            expectedDate = 1000L,
            merchant = "Netflix",
            state = UpcomingState.ACTIVE.name
        )
        val expenses = listOf(
            ExpenseEntity(amountPaise = 1000_00, category = "Entertainment", note = "Netflix", source = "sms", occurredAt = 1000L + 5 * 86400000, profileId = 1)
        )
        val cleared = UpcomingLifecycle.tryAutoClear(upcoming, expenses)
        assertNull(cleared)
    }

    @Test
    fun `drafts and non-expense credits never clear upcoming debit`() {
        val upcoming = UpcomingPaymentEntity(id = 1, amountPaise = 1000_00, expectedDate = 1000L, merchant = "Netflix")
        val draft = ExpenseEntity(amountPaise = 1000_00, category = "Entertainment", note = "Netflix", source = "sms", occurredAt = 1000L, profileId = 1, isDraft = true)
        val refund = draft.copy(isDraft = false, txnType = "REFUND")
        assertNull(UpcomingLifecycle.tryAutoClear(upcoming, listOf(draft)))
        assertNull(UpcomingLifecycle.tryAutoClear(upcoming, listOf(refund)))
    }

    @Test
    fun `inactive after 2 missed cycles`() {
        val upcoming = UpcomingPaymentEntity(
            id = 1,
            amountPaise = 1000_00,
            expectedDate = 1000L,
            merchant = "Netflix",
            state = UpcomingState.ACTIVE.name,
            missedCycles = 1
        )
        val now = 1000L + 40L * 86400000L
        val inactive = UpcomingLifecycle.checkInactive(upcoming, now)
        assertNotNull(inactive)
        assertEquals(UpcomingState.INACTIVE.name, inactive!!.state)
        assertNull(UpcomingLifecycle.checkInactive(inactive, now))
    }

    @Test
    fun `not inactive before window passes`() {
        val upcoming = UpcomingPaymentEntity(
            id = 1,
            amountPaise = 1000_00,
            expectedDate = 1000L,
            merchant = "Netflix",
            state = UpcomingState.ACTIVE.name
        )
        val now = 1000L + 3 * 86400000
        val inactive = UpcomingLifecycle.checkInactive(upcoming, now)
        assertNull(inactive)
    }
}
