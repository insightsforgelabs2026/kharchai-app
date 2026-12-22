package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity

object NetSpend {
    private fun isConfirmed(e: ExpenseEntity): Boolean = !e.isDraft

    private fun isIncome(e: ExpenseEntity): Boolean =
        e.txnType.uppercase() == "INCOME" || e.category == "Income"

    private fun isTransfer(e: ExpenseEntity): Boolean =
        e.txnType.uppercase() == "TRANSFER" || e.category == "Transfer"

    private fun isRefund(e: ExpenseEntity): Boolean = e.txnType.uppercase() == "REFUND"

    private fun isCredit(e: ExpenseEntity): Boolean =
        e.direction.equals("CREDIT", ignoreCase = true) || isIncome(e) || isRefund(e)

    fun computeNetSpend(expenses: List<ExpenseEntity>): Long {
        return expenses.filter { isConfirmed(it) }.sumOf { e ->
            when {
                isIncome(e) || isTransfer(e) -> 0L
                isRefund(e) -> -e.amountPaise
                else -> e.amountPaise
            }
        }
    }

    fun filterForSpend(expenses: List<ExpenseEntity>): List<ExpenseEntity> {
        return expenses.filter { isConfirmed(it) && !isIncome(it) && !isTransfer(it) && !isRefund(it) }
    }

    fun incomeOnly(expenses: List<ExpenseEntity>): List<ExpenseEntity> {
        return expenses.filter { isConfirmed(it) && isIncome(it) }
    }

    fun refundsOnly(expenses: List<ExpenseEntity>): List<ExpenseEntity> {
        return expenses.filter { isConfirmed(it) && isRefund(it) }
    }

    fun creditsOnly(expenses: List<ExpenseEntity>): List<ExpenseEntity> =
        expenses.filter { isConfirmed(it) && isCredit(it) }

    fun debitsOnly(expenses: List<ExpenseEntity>): List<ExpenseEntity> =
        expenses.filter { isConfirmed(it) && !isCredit(it) }

    fun computeBalance(expenses: List<ExpenseEntity>): Long =
        creditsOnly(expenses).sumOf { it.amountPaise } - debitsOnly(expenses).sumOf { it.amountPaise }

    fun computeRunway(expenses: List<ExpenseEntity>): Long = computeBalance(expenses)

    fun transfersOnly(expenses: List<ExpenseEntity>): List<ExpenseEntity> {
        return expenses.filter { isConfirmed(it) && isTransfer(it) }
    }
}
