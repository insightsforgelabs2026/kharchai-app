package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.dao.CategoryRuleDao
import com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity

/**
 * Domain layer categorizer: given a merchant/note string, returns the best
 * matching category using case-insensitive match with priority + longest-keyword-wins tiebreak.
 *
 * This is the ONE place merchant -> category resolution lives.
 */
class Categorizer(private val categoryRuleDao: CategoryRuleDao) {

    /**
     * Categorize a merchant/note. Falls back to "Uncategorized".
     */
    suspend fun categorize(merchantOrNote: String, sender: String? = null): String {
        val normalized = MerchantNormalizer.normalize(merchantOrNote)
        val haystack = "$merchantOrNote ${normalized.lowercase()}"
        val rules = categoryRuleDao.getAll()
        return RuleMatcher.match(haystack, normalized, sender, rules)
    }

    /**
     * Categorize using an in-memory list of rules (for testing or pre-loaded rules).
     */
    fun categorizeWithRules(merchantOrNote: String, sender: String?, rules: List<CategoryRuleEntity>): String {
        val normalized = MerchantNormalizer.normalize(merchantOrNote)
        val haystack = "$merchantOrNote ${normalized.lowercase()}"
        return RuleMatcher.match(haystack, normalized, sender, rules)
    }
}
