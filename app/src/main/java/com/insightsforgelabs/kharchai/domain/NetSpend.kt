package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity

/**
 * Pure function for computing net spending from a list of expenses.
 * Excludes INCOME and TRANSFER, subtracts REFUND amounts.
 *
 * Backward compatibility: also checks category name for pre-migration rows
 * where txnType defaults to EXPENSE.
 */
object NetSpend {

    private fun isIncome(e: ExpenseEntity): Boolean =
        e.txnType.uppercase() == "INCOME" || e.category == "Income"

    private fun isTransfer(e: ExpenseEntity): Boolean =
        e.txnType.uppercase() == "TRANSFER" || e.category == "Transfer"

    private fun isRefund(e: ExpenseEntity): Boolean =
        e.txnType.uppercase() == "REFUND"

    fun computeNetSpend(expenses: List<ExpenseEntity>): Long {
        return expenses.sumOf { e ->
            when {
                isIncome(e) || isTransfer(e) -> 0L
                isRefund(e) -> -e.amountPaise
                else -> e.amountPaise
            }
        }
    }

    fun filterForSpend(expenses: List<ExpenseEntity>): List<ExpenseEntity> {
        return expenses.filter { !isIncome(it) && !isTransfer(it) }
    }

    fun incomeOnly(expenses: List<ExpenseEntity>): List<ExpenseEntity> {
        return expenses.filter { isIncome(it) }
    }

    fun refundsOnly(expenses: List<ExpenseEntity>): List<ExpenseEntity> {
        return expenses.filter { isRefund(it) }
    }

    /**
     * Cash runway = money actually left this month: income + refunds in, ALL debits out
     * (expenses AND transfers — a credit-card payment is real cash leaving the account).
     */
    fun computeRunway(expenses: List<ExpenseEntity>): Long {
        var inflow = 0L
        var outflow = 0L
        for (e in expenses) {
            when {
                isIncome(e) -> inflow += e.amountPaise
                isRefund(e) -> inflow += e.amountPaise
                else -> outflow += e.amountPaise
            }
        }
        return inflow - outflow
    }

    fun transfersOnly(expenses: List<ExpenseEntity>): List<ExpenseEntity> {
        return expenses.filter { isTransfer(it) }
    }
}
