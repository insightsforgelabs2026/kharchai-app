package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.AccountEntity
import com.insightsforgelabs.kharchai.data.model.AccountType
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity

/**
 * Infers SAVINGS vs CURRENT from transaction mix.
 * Settlements/GST/vendor NEFT/RTGS → CURRENT.
 * Salary + personal UPI/card → SAVINGS.
 * User can override per account.
 */
object AccountClassifier {

    fun classify(expenses: List<ExpenseEntity>, account: AccountEntity): AccountType {
        val accountExpenses = expenses.filter { !it.isDraft && it.accountId == account.id }
        if (accountExpenses.isEmpty()) return AccountType.UNKNOWN

        var businessSignals = 0
        var personalSignals = 0

        for (e in accountExpenses) {
            val noteLower = e.note.lowercase()
            val catLower = e.category.lowercase()
            when {
                catLower.contains("business") || catLower.contains("tax") ||
                catLower.contains("collections") || catLower.contains("vendor") ||
                catLower.contains("mandate") || noteLower.contains("gst") ||
                noteLower.contains("tds") || noteLower.contains("neft") ||
                noteLower.contains("rtgs") || noteLower.contains("settlement") -> businessSignals++

                catLower.contains("salary") || catLower.contains("food") ||
                catLower.contains("shopping") || catLower.contains("travel") ||
                noteLower.contains("upi") || noteLower.contains("swiggy") ||
                noteLower.contains("zomato") || noteLower.contains("salary") -> personalSignals++
            }
        }

        return when {
            businessSignals > personalSignals * 1.5 -> AccountType.CURRENT
            personalSignals > businessSignals * 1.5 -> AccountType.SAVINGS
            else -> AccountType.UNKNOWN
        }
    }
}
