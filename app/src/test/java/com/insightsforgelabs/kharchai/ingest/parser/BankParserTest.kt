package com.insightsforgelabs.kharchai.ingest.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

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
}
