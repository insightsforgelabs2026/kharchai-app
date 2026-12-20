package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity

object NetSpend {
    private fun isConfirmed(e: ExpenseEntity): Boolean = !e.isDraft

    private fun isIncome(e: ExpenseEntity): Boolean =
        e.txnType.uppercase() == "INCOME" || e.category == "Income"

    private fun isTransfer(e: ExpenseEntity): Boolean =
        e.txnType.uppercase() == "TRANSFER" || e.category == "Transfer"

    private fun isRefund(e: ExpenseEntity): Boolean = e.txnType.uppercase() == "REFUND"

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

    fun computeRunway(expenses: List<ExpenseEntity>): Long {
        var inflow = 0L
        var outflow = 0L
        for (e in expenses.filter { isConfirmed(it) }) {
            when {
                isIncome(e) -> inflow += e.amountPaise
                isRefund(e) -> inflow += e.amountPaise
                isTransfer(e) && e.direction == "CREDIT" -> inflow += e.amountPaise
                else -> outflow += e.amountPaise
            }
        }
        return inflow - outflow
    }

    fun transfersOnly(expenses: List<ExpenseEntity>): List<ExpenseEntity> {
        return expenses.filter { isConfirmed(it) && isTransfer(it) }
    }
}
