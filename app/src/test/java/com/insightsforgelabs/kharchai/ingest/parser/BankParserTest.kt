package com.insightsforgelabs.kharchai.ingest.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.insightsforgelabs.kharchai.domain.NetSpend
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity

class BankParserTest {

    @Test
    fun `OTP rejected`() {
        val txn = BankParser.parse("AD-ICICIB", "Your OTP for ICICI Bank transaction is 123456. Do not share it with anyone.")
        assertNull(txn)
    }

    @Test
    fun `failed declined routes to FAILED signal not ledger`() {
        val txn = BankParser.parse("AD-HDFCBK", "Your transaction of Rs 5000 has been declined due to insufficient funds.")
        assertNotNull(txn)
        assertEquals(SignalType.FAILED, txn!!.signalType)
        assertEquals(5000_00L, txn.amountPaise)
    }

    @Test
    fun `refund SMS returns REFUND`() {
        val txn = BankParser.parse("VM-FEDBNK", "Dear Customer, Rs.1,250.00 has been credited back to your account XX1234 due to refund.")
        assertNotNull(txn)
        assertEquals(TxnType.REFUND, txn!!.txnType)
    }

    @Test
    fun `cashback credit returns REFUND`() {
        val txn = BankParser.parse("VM-AMZPAY", "Rs.50 cashback credited to your Amazon Pay balance.")
        assertNotNull(txn)
        assertEquals(TxnType.REFUND, txn!!.txnType)
    }

    @Test
    fun `credit card payment debit returns TRANSFER`() {
        val txn = BankParser.parse("AD-HDFCBK", "Rs.25,000 debited from your account towards HDFC credit card payment.")
        assertNotNull(txn)
        assertEquals(TxnType.TRANSFER, txn!!.txnType)
    }

    @Test
    fun `self transfer debit returns TRANSFER`() {
        val txn = BankParser.parse("AD-SBI", "Rs.5,000 debited for self transfer to own account.")
        assertNotNull(txn)
        assertEquals(TxnType.TRANSFER, txn!!.txnType)
    }

    @Test
    fun `salary credit returns INCOME`() {
        val txn = BankParser.parse("VM-ICICIB", "Your account XX1234 has been credited with INR 75,000.00 - Salary credit from EMPLOYER PVT LTD.")
        assertNotNull(txn)
        assertEquals(TxnType.INCOME, txn!!.txnType)
        assertEquals(CreditCategory.SALARY, txn.creditCategory)
    }

    @Test
    fun `normal UPI debit returns EXPENSE`() {
        val txn = BankParser.parse("VM-PAYTM", "Rs.350 paid to Swiggy via UPI. UPI Ref: 1234567890")
        assertNotNull(txn)
        assertEquals(TxnType.EXPENSE, txn!!.txnType)
        assertEquals(PaymentMode.UPI, txn.paymentMode)
    }

    @Test
    fun `messageHash is stable`() {
        val h1 = BankParser.messageHash("VM-FEDBNK", "Rs.500 debited")
        val h2 = BankParser.messageHash("VM-FEDBNK", "Rs.500 debited")
        val h3 = BankParser.messageHash("VM-FEDBNK", "Rs.500  debited")
        assertEquals(h1, h2)
        assertEquals(h1, h3)
    }

    @Test
    fun `VPA handle debit flags personTransfer`() {
        val txn = BankParser.parse("VM-FEDBNK", "Rs.10000 debited to VPA rahul@okhdfc. Federal Bank")
        assertNotNull(txn)
        assertEquals(true, txn!!.personTransfer)
        assertEquals(Direction.DEBIT, txn.direction)
    }

    @Test
    fun `merchant payment is not flagged personTransfer`() {
        val txn = BankParser.parse("VM-PAYTM", "Rs.350 paid to Swiggy via UPI. UPI Ref: 1234567890")
        assertNotNull(txn)
        assertEquals(false, txn!!.personTransfer)
    }

    @Test
    fun `runway counts transfers as outflow`() {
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
        assertEquals(114_000_00L, NetSpend.computeNetSpend(rows))
    }

    // v0.2 new tests

    @Test
    fun `upcoming will be debited routes to signal not ledger`() {
        val txn = BankParser.parse("AD-ICICIB", "Your ICICI Bank Credit Card payment of Rs.199 will be debited from A/c XX944 on 05 Dec.")
        assertNotNull(txn)
        assertEquals(SignalType.UPCOMING, txn!!.signalType)
        assertEquals("ICICI", txn.bank)
    }

    @Test
    fun `failed payment Kuku FM routes to failed signal`() {
        val txn = BankParser.parse("AD-ICICIB", "Payment failed: Kuku FM Rs.199 could not be auto-debited from ICICI A/c XX944 due to insufficient funds.")
        assertNotNull(txn)
        assertEquals(SignalType.FAILED, txn!!.signalType)
        assertEquals(199_00L, txn.amountPaise)
        assertEquals("Kuku FM", txn.merchant)
    }

    @Test
    fun `partial EMI remains a normal expense`() {
        val txn = BankParser.parse("AD-SBI", "SBI Loan EMI 2 of 36 debited Rs.12000.")
        assertNotNull(txn)
        assertEquals(SignalType.NONE, txn!!.signalType)
        assertEquals(TxnType.EXPENSE, txn.txnType)
        assertEquals("SBI Loan EMI", txn.merchant)
    }

    @Test
    fun `upcoming SMS extracts its stated due date`() {
        val txn = BankParser.parse("VM-FEDBNK", "Rs.499 will be debited from A/c XX1234 for Netflix on 25 Dec. Auto-debit scheduled")
        assertNotNull(txn)
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = txn!!.expectedDate!! }
        assertEquals(25, cal.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(java.util.Calendar.DECEMBER, cal.get(java.util.Calendar.MONTH))
    }

    @Test
    fun `EMI 36 of 36 routes to lifecycle complete`() {
        val txn = BankParser.parse("AD-SBI", "SBI Loan EMI 36 of 36 debited Rs.12000. Loan closed.")
        assertNotNull(txn)
        assertEquals(SignalType.LIFECYCLE_COMPLETE, txn!!.signalType)
    }

    @Test
    fun `subscription cancelled routes to lifecycle cancel`() {
        val txn = BankParser.parse("AD-AMZPAY", "Your Amazon Prime subscription has been cancelled. Auto-pay revoked.")
        assertNotNull(txn)
        assertEquals(SignalType.LIFECYCLE_CANCEL, txn!!.signalType)
    }

    @Test
    fun `payment mode detection UPI`() {
        val txn = BankParser.parse("VM-PAYTM", "Rs.350 paid to Swiggy via UPI")
        assertNotNull(txn)
        assertEquals(PaymentMode.UPI, txn!!.paymentMode)
    }

    @Test
    fun `payment mode detection credit card`() {
        val txn = BankParser.parse("AD-HDFCBK", "Rs.5000 debited using credit card ending 4456 to Amazon")
        assertNotNull(txn)
        assertEquals(PaymentMode.CREDIT_CARD, txn!!.paymentMode)
    }

    @Test
    fun `balance extraction Avl Bal`() {
        val txn = BankParser.parse("VM-FEDBNK", "Rs.500 debited to Swiggy. Avl Bal Rs.15,420.50")
        assertNotNull(txn)
        assertEquals(1542_050L, txn!!.balancePaise)
    }

    @Test
    fun `account hint extraction AC XX944`() {
        val txn = BankParser.parse("AD-ICICIB", "Rs.199 debited from AC XX944 to Kuku FM")
        assertNotNull(txn)
        assertEquals("XX944", txn!!.accountHint)
    }

    @Test
    fun `business family GST classification`() {
        val category = BankParser.classifyBusiness("GST payment of Rs.2500 to CBIC")
        assertEquals("Tax", category)
    }

    @Test
    fun `business family aggregator settlement`() {
        val category = BankParser.classifyBusiness("Settlement received from @razorpay")
        assertEquals("Collections", category)
    }
}
