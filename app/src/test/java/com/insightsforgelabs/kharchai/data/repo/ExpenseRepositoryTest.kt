package com.insightsforgelabs.kharchai.data.repo

import com.insightsforgelabs.kharchai.domain.NetSpend
import com.insightsforgelabs.kharchai.ingest.parser.Direction
import com.insightsforgelabs.kharchai.ingest.parser.ParsedTxn
import com.insightsforgelabs.kharchai.ingest.parser.PaymentMode
import com.insightsforgelabs.kharchai.ingest.parser.TxnType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ExpenseRepositoryTest {

    @Test
    fun `parsed transactions are confirmed and included in financial totals`() {
        val parsed = ParsedTxn(
            amountPaise = 1250_00,
            merchant = "Swiggy",
            direction = Direction.DEBIT,
            bank = "HDFC",
            source = "sms",
            smsHash = "message-hash",
            paymentMode = PaymentMode.UPI
        )

        val expense = ExpenseRepository.expenseFromParsedTxn(
            txn = parsed,
            note = "HDFC: Swiggy",
            category = "Food & Dining",
            txnType = TxnType.EXPENSE,
            occurredAt = 1234L,
            accountId = 7L
        )

        assertFalse(expense.isDraft)
        assertEquals("Food & Dining", expense.category)
        assertEquals("message-hash", expense.smsHash)
        assertEquals(PaymentMode.UPI.name, expense.paymentMode)
        assertEquals(1250_00L, NetSpend.computeNetSpend(listOf(expense)))
    }
}
