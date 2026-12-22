package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LocalBriefingTest {
    private val now = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 20, 12, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun expense(amount: Long, category: String, note: String, occurredAt: Long = now) = ExpenseEntity(
        amountPaise = amount,
        category = category,
        note = note,
        source = "sms",
        occurredAt = occurredAt,
        profileId = 1
    )

    @Test
    fun `briefing uses dominant amounts or category totals with supporting links`() {
        val expenses = listOf(
            expense(12000_00, "Loan EMI", "HDFC: Home Loan"),
            expense(5000_00, "Shopping", "HDFC: Amazon"),
            expense(100_00, "Food & Dining", "UPI: Swiggy"),
            expense(100_00, "Food & Dining", "UPI: Cafe"),
            expense(100_00, "Food & Dining", "UPI: Lunch"),
            expense(100_00, "Food & Dining", "UPI: Snacks"),
            expense(90000_00, "Shopping", "Old month", now - 40L * 24 * 60 * 60 * 1000)
        )
        val upcoming = listOf(
            UpcomingPaymentEntity(
                amountPaise = 499_00,
                expectedDate = now + 24L * 60 * 60 * 1000,
                merchant = "Netflix"
            )
        )

        val points = LocalBriefing.build(expenses, upcoming, now)

        assertEquals(4, points.size)
        assertTrue(points[0].text.contains("Loan EMI"))
        assertTrue(points[0].text.contains("12,000"))
        assertTrue(points[0].text.contains("Home Loan"))
        assertEquals("Loan EMI", points[0].category)
        assertEquals(BriefingTarget.HISTORY, points[0].target)
        assertTrue(points[1].text.contains("Shopping"))
        assertTrue(points[1].text.contains("Amazon"))
        assertTrue(points[2].text.contains("Food & Dining"))
        assertTrue(points[2].text.contains("400"))
        assertTrue(points[2].text.contains("4 transactions"))
        assertEquals(BriefingTarget.PLANNED, points[3].target)
        assertTrue(points[3].text.contains("Netflix"))
        assertFalse(points.any { it.text.contains("runway", ignoreCase = true) || it.text.contains("balance", ignoreCase = true) })
    }

    @Test
    fun `empty ledger has no repetitive briefing points`() {
        assertTrue(LocalBriefing.build(emptyList(), emptyList(), now).isEmpty())
    }
}
