package com.insightsforgelabs.kharchai.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinManagerTest {
    @Test
    fun `hashed pin verifies without storing plaintext`() {
        val stored = PinManager.hash("1234")
        assertFalse(stored.contains("1234"))
        assertTrue(PinManager.verify("1234", stored))
        assertFalse(PinManager.verify("0000", stored))
        assertNotEquals(stored, PinManager.hash("1234"))
    }

    @Test
    fun `legacy plaintext pin remains verifiable`() {
        assertTrue(PinManager.verify("1234", "1234"))
    }

    @Test
    fun `accepts only four to six digits`() {
        assertTrue(PinManager.isValid("1234"))
        assertFalse(PinManager.isValid("123"))
        assertFalse(PinManager.isValid("1234567"))
        assertFalse(PinManager.isValid("abcd"))
    }
}
