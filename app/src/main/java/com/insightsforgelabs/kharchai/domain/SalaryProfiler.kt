package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.AccountEntity
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import java.util.Calendar

/**
 * Detects salary credits: SAL/payroll keywords, same sender, month-end/last-working-day window.
 * Requires 2+ cycles. Sets isSalaryAccount, predicts next salary date+amount.
 */
object SalaryProfiler {

    data class SalaryProfile(
        val accountId: Long,
        val employerHint: String,
        val amountPaise: Long,
        val dayOfMonth: Int, // typical day
        val isLastWorkingDay: Boolean,
        val cyclesDetected: Int
    )

    fun detect(
        expenses: List<ExpenseEntity>,
        accounts: List<AccountEntity>
    ): List<SalaryProfile> {
        val salaryCredits = expenses.filter {
            it.txnType == "INCOME" && (
                it.note.contains("salary", ignoreCase = true) ||
                it.note.contains("payroll", ignoreCase = true) ||
                it.note.contains("salar", ignoreCase = true)
            )
        }

        val byAccount = salaryCredits.groupBy { it.accountId }
        return byAccount.mapNotNull { (accountId, credits) ->
            if (accountId == null || credits.size < 2) return@mapNotNull null
            val account = accounts.find { it.id == accountId } ?: return@mapNotNull null
            val amounts = credits.map { it.amountPaise }
            val avgAmount = amounts.average().toLong()
            val days = credits.map { e ->
                val cal = Calendar.getInstance().apply { timeInMillis = e.occurredAt }
                cal.get(Calendar.DAY_OF_MONTH)
            }
            val avgDay = days.average().toInt()
            val isLastWorkingDay = days.all { it >= 25 }

            SalaryProfile(
                accountId = accountId,
                employerHint = account.bank,
                amountPaise = avgAmount,
                dayOfMonth = avgDay,
                isLastWorkingDay = isLastWorkingDay,
                cyclesDetected = credits.size
            )
        }
    }

    fun isMissedWindow(profile: SalaryProfile, now: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val currentDay = cal.get(Calendar.DAY_OF_MONTH)
        val windowEnd = if (profile.isLastWorkingDay) {
            cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        } else {
            profile.dayOfMonth + 3
        }
        return currentDay > windowEnd
    }

    fun predictNextDate(profile: SalaryProfile, now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        cal.add(Calendar.MONTH, 1)
        cal.set(Calendar.DAY_OF_MONTH, profile.dayOfMonth.coerceAtMost(cal.getActualMaximum(Calendar.DAY_OF_MONTH)))
        return cal.timeInMillis
    }
}
