package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TransactionListAnswer {
    fun isRequested(query: String): Boolean {
        val q = query.lowercase().trim()
        return "list" in q && ("every transaction" in q || "all transactions" in q || "each transaction" in q)
    }

    fun formatIfRequested(query: String, expenses: List<ExpenseEntity>): String? {
        if (!isRequested(query)) return null
        if (expenses.isEmpty()) return "No transactions recorded."

        val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        val amountFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        return expenses.sortedByDescending { it.occurredAt }.mapIndexed { index, expense ->
            val note = expense.note.trim().replace(Regex("\\s+"), " ").ifBlank { "(no note)" }
            val fields = listOf(
                "Date: ${dateFormat.format(Date(expense.occurredAt))}",
                "Amount: ${amountFormat.format(expense.amountPaise / 100.0)}",
                "Note: $note",
                "Category: ${expense.category}",
                "Draft status: ${if (expense.isDraft) "Draft" else "Confirmed"}"
            )
            "${index + 1}. ${fields.joinToString(" | ")}"
        }.joinToString("\n")
    }
}
