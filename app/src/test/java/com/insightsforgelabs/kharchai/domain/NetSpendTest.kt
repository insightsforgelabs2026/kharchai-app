package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import org.junit.Assert.assertEquals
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
        assertEquals(2, filtered.size)
        assertEquals(listOf(100L, 400L), filtered.map { it.amountPaise })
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
}
