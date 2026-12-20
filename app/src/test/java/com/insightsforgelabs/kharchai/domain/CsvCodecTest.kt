package com.insightsforgelabs.kharchai.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvCodecTest {
    @Test
    fun `escapes commas quotes and line breaks`() {
        assertEquals("\"Rent, Mumbai\"", CsvCodec.escape("Rent, Mumbai"))
        assertEquals("\"A \"\"quoted\"\" merchant\"", CsvCodec.escape("A \"quoted\" merchant"))
        assertEquals("\"line 1\nline 2\"", CsvCodec.escape("line 1\nline 2"))
    }

    @Test
    fun `neutralizes spreadsheet formulas`() {
        assertEquals("'=1+1", CsvCodec.escape("=1+1"))
        assertEquals("'  @SUM(A1:A2)", CsvCodec.escape("  @SUM(A1:A2)"))
    }

    @Test
    fun `keeps ordinary fields unchanged`() {
        assertEquals("Swiggy", CsvCodec.escape("Swiggy"))
        assertEquals("", CsvCodec.escape(null))
    }
}
