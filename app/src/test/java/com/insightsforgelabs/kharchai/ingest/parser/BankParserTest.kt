package com.insightsforgelabs.kharchai.ingest.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import com.insightsforgelabs.kharchai.domain.NetSpend
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity

class BankParserTest {

    @Test
    fun `OTP rejected`() {
        val txn = BankParser.parse(
            "AD-ICICIB",
            "Your OTP for ICICI Bank transaction is 123456. Do not share it with anyone."
        )
        assertNull(txn)
    }

    @Test
    fun `failed declined rejected`() {
        val txn = BankParser.parse(
            "AD-HDFCBK",
            "Your transaction of Rs 5000 has been declined due to insufficient funds."
        )
        assertNull(txn)
    }

    @Test
    fun `refund SMS returns REFUND`() {
        val txn = BankParser.parse(
            "VM-FEDBNK",
            "Dear Customer, Rs.1,250.00 has been credited back to your account XX1234 due to refund."
        )
        assertNotNull(txn)
        assertEquals(TxnType.REFUND, txn!!.txnType)
    }

    @Test
    fun `cashback credit returns REFUND`() {
        val txn = BankParser.parse(
            "VM-AMZPAY",
            "Rs.50 cashback credited to your Amazon Pay balance."
        )
        assertNotNull(txn)
        assertEquals(TxnType.REFUND, txn!!.txnType)
    }

    @Test
    fun `credit card payment debit returns TRANSFER`() {
        val txn = BankParser.parse(
            "AD-HDFCBK",
            "Rs.25,000 debited from your account towards HDFC credit card payment."
        )
        assertNotNull(txn)
        assertEquals(TxnType.TRANSFER, txn!!.txnType)
    }

    @Test
    fun `self transfer debit returns TRANSFER`() {
        val txn = BankParser.parse(
            "AD-SBI",
            "Rs.5,000 debited for self transfer to own account."
        )
        assertNotNull(txn)
        assertEquals(TxnType.TRANSFER, txn!!.txnType)
    }

    @Test
    fun `salary credit returns INCOME`() {
        val txn = BankParser.parse(
            "VM-ICICIB",
            "Your account XX1234 has been credited with INR 75,000.00 - Salary credit from EMPLOYER PVT LTD."
        )
        assertNotNull(txn)
        assertEquals(TxnType.INCOME, txn!!.txnType)
    }

    @Test
    fun `normal UPI debit returns EXPENSE`() {
        val txn = BankParser.parse(
            "VM-PAYTM",
            "Rs.350 paid to Swiggy via UPI. UPI Ref: 1234567890"
        )
        assertNotNull(txn)
        assertEquals(TxnType.EXPENSE, txn!!.txnType)
    }

    @Test
    fun `messageHash is stable`() {
        val h1 = BankParser.messageHash("VM-FEDBNK", "Rs.500 debited")
        val h2 = BankParser.messageHash("VM-FEDBNK", "Rs.500 debited")
        val h3 = BankParser.messageHash("VM-FEDBNK", "Rs.500  debited") // extra space
        assertEquals(h1, h2)
        assertEquals(h1, h3) // normalized whitespace
    }

    @Test
    fun `VPA handle debit flags personTransfer`() {
        val txn = BankParser.parse(
            "VM-FEDBNK",
            "Rs.10000 debited to VPA rahul@okhdfc. Federal Bank"
        )
        assertNotNull(txn)
        assertEquals(true, txn!!.personTransfer)
        assertEquals(Direction.DEBIT, txn.direction)
    }

    @Test
    fun `merchant payment is not flagged personTransfer`() {
        val txn = BankParser.parse(
            "VM-PAYTM",
            "Rs.350 paid to Swiggy via UPI. UPI Ref: 1234567890"
        )
        assertNotNull(txn)
        assertEquals(false, txn!!.personTransfer)
    }

    @Test
    fun `runway counts transfers as outflow`() {
        // Ledger check: income 1,50,000 - (60k EMI + 16k card + 10k friend + 44k household
        // + 5k stocks + 5k business) = 10,000 runway; transfers (card) must NOT vanish.
        val rows = listOf(
            ExpenseEntity(amountPaise = 150_000_00L, category = "Income", note = "salary", source = "manual", occurredAt = 0, profileId = 1, txnType = "INCOME"),
            ExpenseEntity(amountPaise = 60_000_00L, category = "EMI & Loans", note = "emi", source = "manual", occurredAt = 0, profileId = 1),
            ExpenseEntity(amountPaise = 16_000_00L, category = "Transfer", note = "cc payment", source = "manual", occurredAt = 0, profileId = 1, txnType = "TRANSFER"),
            ExpenseEntity(amountPaise = 44_000_00L, category = "Household", note = "household", source = "manual", occurredAt = 0, profileId = 1),
            ExpenseEntity(amountPaise = 10_000_00L, category = "Transfer", note = "friend", source = "manual", occurredAt = 0, profileId = 1, txnType = "TRANSFER"),
            ExpenseEntity(amountPaise = 5_000_00L, category = "Investment", note = "stocks", source = "manual", occurredAt = 0, profileId = 1),
            ExpenseEntity(amountPaise = 5_000_00L, category = "Business", note = "business", source = "manual", occurredAt = 0, profileId = 1)
        )
        assertEquals(10_000_00L, NetSpend.computeRunway(rows))
        // Net spend excludes transfers: 60k + 44k + 5k + 5k = 1,14,000
        assertEquals(114_000_00L, NetSpend.computeNetSpend(rows))
    }
}
