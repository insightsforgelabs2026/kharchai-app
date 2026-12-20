package com.insightsforgelabs.kharchai.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyAmountTest {
    @Test
    fun `parses decimal rupees exactly without floating point loss`() {
        assertEquals(29L, MoneyAmount.parseRupeesToPaise("0.29"))
        assertEquals(115L, MoneyAmount.parseRupeesToPaise("1.15"))
        assertEquals(12345L, MoneyAmount.parseRupeesToPaise("123.45"))
        assertEquals(100L, MoneyAmount.parseRupeesToPaise("1."))
    }

    @Test
    fun `rejects invalid amounts and excess precision`() {
        assertNull(MoneyAmount.parseRupeesToPaise(""))
        assertNull(MoneyAmount.parseRupeesToPaise("-1.00"))
        assertNull(MoneyAmount.parseRupeesToPaise("1.234"))
        assertNull(MoneyAmount.parseRupeesToPaise("1,000.00"))
        assertNull(MoneyAmount.parseRupeesToPaise("abc"))
    }

    @Test
    fun `sanitizes to two decimal places`() {
        assertEquals("1.23", MoneyAmount.sanitizeRupeesInput("1.234"))
        assertEquals("12.3", MoneyAmount.sanitizeRupeesInput("1a2.3.4"))
    }
}
