package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.dao.CategoryRuleDao

/**
 * Domain layer categorizer: given a merchant/note string, returns the best
 * matching category using case-insensitive substring match with
 * longest-keyword-wins tiebreak.
 *
 * This is the ONE place merchant -> category resolution lives.
 */
class Categorizer(private val categoryRuleDao: CategoryRuleDao) {

    /**
     * Categorize a merchant/note. Falls back to "Uncategorized".
     */
    suspend fun categorize(merchantOrNote: String): String {
        val text = merchantOrNote.lowercase()
        val rules = categoryRuleDao.findAllMatches(text)
        return rules.maxByOrNull { it.merchantKeyword.length }?.category ?: "Uncategorized"
    }
}
