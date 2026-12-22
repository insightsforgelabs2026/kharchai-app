package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetSpendTest {

    private fun expense(amount: Long, txnType: String, category: String = "Test") = ExpenseEntity(
        id = 0,
        amountPaise = amount,
        category = category,
        note = "",
        source = "sms",
        occurredAt = 0L,
        profileId = 1,
        txnType = txnType
    )

    @Test
    fun `net spend excludes TRANSFER`() {
        val expenses = listOf(
            expense(50000, "EXPENSE"),
            expense(25000, "TRANSFER")
        )
        assertEquals(50000L, NetSpend.computeNetSpend(expenses))
    }

    @Test
    fun `net spend excludes INCOME`() {
        val expenses = listOf(
            expense(50000, "EXPENSE"),
            expense(75000, "INCOME")
        )
        assertEquals(50000L, NetSpend.computeNetSpend(expenses))
    }

    @Test
    fun `net spend subtracts REFUND`() {
        val expenses = listOf(
            expense(50000, "EXPENSE"),
            expense(10000, "REFUND")
        )
        assertEquals(40000L, NetSpend.computeNetSpend(expenses))
    }

    @Test
    fun `net spend with all types`() {
        val expenses = listOf(
            expense(100000, "EXPENSE"),   // +100000
            expense(25000, "TRANSFER"),   // 0
            expense(50000, "INCOME"),     // 0
            expense(15000, "REFUND")      // -15000
        )
        assertEquals(85000L, NetSpend.computeNetSpend(expenses))
    }

    @Test
    fun `filterForSpend excludes INCOME and TRANSFER`() {
        val expenses = listOf(
            expense(100, "EXPENSE"),
            expense(200, "INCOME"),
            expense(300, "TRANSFER"),
            expense(400, "REFUND")
        )
        val filtered = NetSpend.filterForSpend(expenses)
        assertEquals(1, filtered.size)
        assertEquals(listOf(100L), filtered.map { it.amountPaise })
    }

    @Test
    fun `backward compatible - pre-migration Income category treated as income`() {
        // Before migration, txnType defaults to EXPENSE but category was "Income"
        val expenses = listOf(
            expense(50000, "EXPENSE", "Income")
        )
        assertEquals(0L, NetSpend.computeNetSpend(expenses))
        assertEquals(0, NetSpend.filterForSpend(expenses).size)
    }

    @Test
    fun `backward compatible - pre-migration Transfer category treated as transfer`() {
        val expenses = listOf(
            expense(25000, "EXPENSE", "Transfer"),
            expense(10000, "EXPENSE", "Food")
        )
        assertEquals(10000L, NetSpend.computeNetSpend(expenses))
    }

    @Test
    fun `drafts are excluded from every financial aggregate`() {
        val confirmed = expense(50000, "EXPENSE")
        val draft = expense(90000, "EXPENSE").copy(isDraft = true)
        val rows = listOf(confirmed, draft)
        assertEquals(50000L, NetSpend.computeNetSpend(rows))
        assertEquals(50000L, NetSpend.filterForSpend(rows).sumOf { it.amountPaise })
        assertEquals(-50000L, NetSpend.computeRunway(rows))
    }

    @Test
    fun `transfer credits are inflows without becoming income`() {
        val transferIn = expense(25000, "TRANSFER", "Transfer").copy(direction = "CREDIT")
        assertEquals(0L, NetSpend.computeNetSpend(listOf(transferIn)))
        assertEquals(25000L, NetSpend.computeRunway(listOf(transferIn)))
        assertTrue(NetSpend.incomeOnly(listOf(transferIn)).isEmpty())
    }

    @Test
    fun `credits minus debits covers every confirmed row`() {
        val rows = listOf(
            expense(75000, "INCOME"),
            expense(5000, "EXPENSE"),
            expense(1250, "REFUND"),
            expense(500, "TRANSFER").copy(direction = "CREDIT"),
            expense(700, "TRANSFER"),
            expense(90000, "INCOME").copy(isDraft = true)
        )

        assertEquals(76750L, NetSpend.creditsOnly(rows).sumOf { it.amountPaise })
        assertEquals(5700L, NetSpend.debitsOnly(rows).sumOf { it.amountPaise })
        assertEquals(71050L, NetSpend.computeBalance(rows))
    }

    @Test
    fun `account-wise runway filters by accountId then computes`() {
        val account1Expenses = listOf(
            ExpenseEntity(amountPaise = 100_000_00, category = "Income", note = "salary", source = "sms", occurredAt = 0, profileId = 1, txnType = "INCOME", accountId = 1),
            ExpenseEntity(amountPaise = 30_000_00, category = "EMI", note = "emi", source = "sms", occurredAt = 0, profileId = 1, accountId = 1),
            ExpenseEntity(amountPaise = 10_000_00, category = "Food", note = "swiggy", source = "sms", occurredAt = 0, profileId = 1, accountId = 1)
        )
        val account2Expenses = listOf(
            ExpenseEntity(amountPaise = 50_000_00, category = "Income", note = "freelance", source = "sms", occurredAt = 0, profileId = 1, txnType = "INCOME", accountId = 2),
            ExpenseEntity(amountPaise = 20_000_00, category = "Business", note = "gst", source = "sms", occurredAt = 0, profileId = 1, accountId = 2)
        )
        assertEquals(60_000_00L, NetSpend.computeRunway(account1Expenses)) // 1L - 30k - 10k = 60k
        assertEquals(30_000_00L, NetSpend.computeRunway(account2Expenses)) // 50k - 20k = 30k
    }
}
