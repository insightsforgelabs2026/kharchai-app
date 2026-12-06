package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity

/**
 * Pure function for matching a haystack against category rules.
 * Used by both the repository categorizer and unit tests.
 */
object RuleMatcher {

    /**
     * Returns the best matching category, or "Uncategorized".
     * Rules are ordered by priority desc, then keyword length desc.
     */
    fun match(
        haystack: String,
        normalizedMerchant: String,
        sender: String?,
        rules: List<CategoryRuleEntity>
    ): String {
        val lowerHaystack = haystack.lowercase()
        val lowerMerchant = normalizedMerchant.lowercase()
        val lowerSender = sender?.lowercase() ?: ""

        val matches = rules.filter { rule ->
            when (rule.matchType.uppercase()) {
                "EXACT" -> lowerMerchant == rule.merchantKeyword.lowercase()
                "REGEX" -> try {
                    rule.merchantKeyword.toRegex(RegexOption.IGNORE_CASE).containsMatchIn(lowerHaystack)
                } catch (_: Exception) {
                    false
                }
                "SENDER" -> lowerSender.contains(rule.merchantKeyword.lowercase())
                else -> lowerHaystack.contains(rule.merchantKeyword.lowercase())
            }
        }

        return matches
            .sortedWith(compareByDescending<CategoryRuleEntity> { it.priority }
                .thenByDescending { it.merchantKeyword.length }
                .thenByDescending { matchTypeRank(it.matchType) })
            .firstOrNull()?.category ?: "Uncategorized"
    }

    private fun matchTypeRank(type: String): Int = when (type.uppercase()) {
        "EXACT" -> 4
        "KEYWORD" -> 3
        "REGEX" -> 2
        "SENDER" -> 1
        else -> 0
    }
}
