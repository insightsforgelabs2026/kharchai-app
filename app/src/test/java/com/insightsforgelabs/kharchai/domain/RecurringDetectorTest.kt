package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RecurringDetectorTest {

    private fun expense(dayOffset: Int, category: String = "Entertainment", amount: Long = 199_00, note: String = "Netflix"): ExpenseEntity {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, dayOffset)
        return ExpenseEntity(
            amountPaise = amount,
            category = category,
            note = note,
            source = "sms",
            occurredAt = cal.timeInMillis,
            profileId = 1
        )
    }

    @Test
    fun `detects monthly recurring from 3 transactions`() {
        val expenses = listOf(
            expense(-60),
            expense(-30),
            expense(0)
        )
        val groups = RecurringDetector.detect(expenses)
        assertEquals(1, groups.size)
        assertEquals("Netflix", groups[0].merchant)
        assertEquals(199_00, groups[0].amountPaise)
    }

    @Test
    fun `no recurring from single transaction`() {
        val expenses = listOf(expense(0))
        val groups = RecurringDetector.detect(expenses)
        assertTrue(groups.isEmpty())
    }

    @Test
    fun `converts to upcoming entities`() {
        val groups = listOf(
            RecurringDetector.RecurringGroup("Netflix", 199_00, "OUT", 30, 0, System.currentTimeMillis() + 30L * 86400000, 3)
        )
        val upcoming = RecurringDetector.toUpcomingEntities(groups, 1L)
        assertEquals(1, upcoming.size)
        assertEquals("Netflix", upcoming[0].merchant)
        assertEquals(1L, upcoming[0].accountId)
    }
}
