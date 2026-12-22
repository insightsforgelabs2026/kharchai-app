package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionListAnswerTest {
    private val prompt = "List every transaction separately with its date, amount, note, category, and draft status. Do not combine duplicate amounts."

    @Test
    fun `transaction listing preserves duplicate amounts and draft status`() {
        val rows = listOf(
            ExpenseEntity(
                id = 1,
                amountPaise = 500_00,
                category = "Food",
                note = "First lunch",
                source = "manual",
                occurredAt = 1000,
                profileId = 1
            ),
            ExpenseEntity(
                id = 2,
                amountPaise = 500_00,
                category = "Food",
                note = "Second lunch",
                source = "sms",
                occurredAt = 2000,
                profileId = 1,
                isDraft = true
            )
        )

        val answer = TransactionListAnswer.formatIfRequested(prompt, rows)!!

        val lines = answer.lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].contains("Second lunch"))
        assertTrue(lines[1].contains("First lunch"))
        assertTrue(lines.all { "Date:" in it && "Amount:" in it && "Note:" in it && "Category:" in it && "Draft status:" in it })
        assertTrue(lines[0].contains("Draft status: Draft"))
        assertTrue(lines[1].contains("Draft status: Confirmed"))
        assertEquals(2, answer.split("₹500.00").size - 1)
    }

    @Test
    fun `other questions are left for the AI or existing local rules`() {
        assertTrue(TransactionListAnswer.isRequested(prompt))
        assertFalse(TransactionListAnswer.isRequested("How much did I spend on food?"))
        assertNull(TransactionListAnswer.formatIfRequested("How much did I spend on food?", emptyList()))
    }
}
