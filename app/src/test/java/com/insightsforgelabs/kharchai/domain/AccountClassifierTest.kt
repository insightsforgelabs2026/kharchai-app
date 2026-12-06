package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.AccountEntity
import com.insightsforgelabs.kharchai.data.model.AccountType
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountClassifierTest {

    @Test
    fun `savings account from salary and UPI mix`() {
        val account = AccountEntity(id = 1, label = "ICICI X944", bank = "ICICI", hint = "X944")
        val expenses = listOf(
            ExpenseEntity(amountPaise = 1000_00, category = "Income", note = "Salary", source = "sms", occurredAt = 0, profileId = 1, accountId = 1),
            ExpenseEntity(amountPaise = 350_00, category = "Food", note = "Swiggy UPI", source = "sms", occurredAt = 0, profileId = 1, accountId = 1),
            ExpenseEntity(amountPaise = 500_00, category = "Shopping", note = "Amazon", source = "sms", occurredAt = 0, profileId = 1, accountId = 1)
        )
        assertEquals(AccountType.SAVINGS, AccountClassifier.classify(expenses, account))
    }

    @Test
    fun `current account from GST and vendor NEFT mix`() {
        val account = AccountEntity(id = 2, label = "HDFC X123", bank = "HDFC", hint = "X123")
        val expenses = listOf(
            ExpenseEntity(amountPaise = 2500_00, category = "Tax", note = "GST payment CBIC", source = "sms", occurredAt = 0, profileId = 1, accountId = 2),
            ExpenseEntity(amountPaise = 50000_00, category = "Vendor Payments", note = "NEFT to vendor ABC", source = "sms", occurredAt = 0, profileId = 1, accountId = 2),
            ExpenseEntity(amountPaise = 100000_00, category = "Collections", note = "Razorpay settlement", source = "sms", occurredAt = 0, profileId = 1, accountId = 2)
        )
        assertEquals(AccountType.CURRENT, AccountClassifier.classify(expenses, account))
    }

    @Test
    fun `unknown when mix is balanced`() {
        val account = AccountEntity(id = 3, label = "SBI X555", bank = "SBI", hint = "X555")
        val expenses = listOf(
            ExpenseEntity(amountPaise = 1000_00, category = "Income", note = "Salary", source = "sms", occurredAt = 0, profileId = 1, accountId = 3),
            ExpenseEntity(amountPaise = 2500_00, category = "Tax", note = "GST", source = "sms", occurredAt = 0, profileId = 1, accountId = 3)
        )
        assertEquals(AccountType.UNKNOWN, AccountClassifier.classify(expenses, account))
    }
}
