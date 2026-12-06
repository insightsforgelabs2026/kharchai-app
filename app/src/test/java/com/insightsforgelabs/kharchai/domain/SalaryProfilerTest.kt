package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.AccountEntity
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SalaryProfilerTest {

    private fun salaryExpense(day: Int, amount: Long = 150_000_00): ExpenseEntity {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, day)
        return ExpenseEntity(
            amountPaise = amount,
            category = "Income",
            note = "Salary credited from EMPLOYER PVT LTD",
            source = "sms",
            occurredAt = cal.timeInMillis,
            profileId = 1,
            txnType = "INCOME",
            accountId = 1
        )
    }

    @Test
    fun `detects salary from 2 cycles month-end`() {
        val accounts = listOf(AccountEntity(id = 1, label = "ICICI X944", bank = "ICICI", hint = "X944"))
        val expenses = listOf(salaryExpense(31), salaryExpense(30))
        val profiles = SalaryProfiler.detect(expenses, accounts)
        assertEquals(1, profiles.size)
        assertEquals(1L, profiles[0].accountId)
        assertTrue(profiles[0].isLastWorkingDay)
    }

    @Test
    fun `missed window alert after month-end`() {
        val profile = SalaryProfiler.SalaryProfile(
            accountId = 1,
            employerHint = "ICICI",
            amountPaise = 150_000_00,
            dayOfMonth = 31,
            isLastWorkingDay = true,
            cyclesDetected = 3
        )
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        val now = cal.timeInMillis + 2 * 86400000
        assertTrue(SalaryProfiler.isMissedWindow(profile, now))
    }
}
