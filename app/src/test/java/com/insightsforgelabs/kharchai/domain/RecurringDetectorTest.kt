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
    fun `detects amount tolerance and preserves account`() {
        val accountId = 42L
        val rows = listOf(-60L, -30L, 0L).mapIndexed { index, offset ->
            expense(offset.toInt(), amount = if (index == 1) 205_00 else 199_00).copy(accountId = accountId)
        }
        val group = RecurringDetector.detect(rows).single()
        assertEquals(accountId, group.accountId)
        assertEquals(accountId, RecurringDetector.toUpcomingEntities(listOf(group)).single().accountId)
    }

    @Test
    fun `different accounts remain separate`() {
        val rows = listOf(1L, 2L).flatMap { accountId ->
            listOf(-30, 0).map { offset -> expense(offset).copy(accountId = accountId) }
        }
        assertEquals(2, RecurringDetector.detect(rows).size)
    }

    @Test
    fun `drafts and income are not upcoming outflows`() {
        val rows = listOf(-30, 0).map { offset -> expense(offset).copy(isDraft = true) }
        assertTrue(RecurringDetector.detect(rows).isEmpty())
        val salary = listOf(-30, 0).map { offset -> expense(offset, category = "Income").copy(txnType = "INCOME") }
        assertTrue(RecurringDetector.detect(salary).isEmpty())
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
