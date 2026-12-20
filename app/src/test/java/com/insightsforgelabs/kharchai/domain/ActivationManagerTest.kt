package com.insightsforgelabs.kharchai.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivationManagerTest {
    @Test
    fun `documented code passes with normalized casing and whitespace`() {
        assertTrue(ActivationManager.isValidCode("  kharchai-admin2026x  "))
    }

    @Test
    fun `arbitrary prefix codes are rejected`() {
        assertFalse(ActivationManager.isValidCode("kharchai-any12345"))
        assertFalse(ActivationManager.isValidCode("KHARCHAI-SHORT"))
        assertFalse(ActivationManager.isValidCode("INVALID-ADMIN2026X"))
    }
}
