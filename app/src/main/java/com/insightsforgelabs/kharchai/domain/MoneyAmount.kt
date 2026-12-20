package com.insightsforgelabs.kharchai.domain

object MoneyAmount {
    fun parseRupeesToPaise(value: String): Long? {
        val input = value.trim()
        if (!input.matches(Regex("\\d+(?:\\.\\d{0,2})?"))) return null
        val parts = input.split('.')
        val rupees = parts[0].toLongOrNull() ?: return null
        val paise = parts.getOrNull(1).orEmpty().padEnd(2, '0').toLongOrNull() ?: return null
        return if (rupees > (Long.MAX_VALUE - paise) / 100) null else rupees * 100 + paise
    }

    fun formatPaise(value: Long): String {
        val sign = if (value < 0) "-" else ""
        val absolute = if (value == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(value)
        return "$sign${absolute / 100}.${(absolute % 100).toString().padStart(2, '0')}"
    }

    fun sanitizeRupeesInput(input: String): String {
        val filtered = input.filter { it.isDigit() || it == '.' }
        val parts = filtered.split('.')
        if (parts.size == 1) return filtered
        return parts[0] + "." + parts[1].take(2)
    }
}
