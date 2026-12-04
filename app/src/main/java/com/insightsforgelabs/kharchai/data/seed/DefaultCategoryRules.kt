package com.insightsforgelabs.kharchai.data.seed

import com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity
import com.insightsforgelabs.kharchai.data.rules.MerchantCategories

/**
 * Backward-compatible alias. The SINGLE SOURCE OF TRUTH for merchant → category
 * rules is [MerchantCategories] (data/rules/MerchantCategories.kt).
 * This object only exists so older call sites keep compiling — do not add rules here.
 */
object DefaultCategoryRules {
    val ALL: List<CategoryRuleEntity> get() = MerchantCategories.DEFAULT_CATEGORY_RULES
}
