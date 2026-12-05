package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class RuleMatcherTest {

    @Test
    fun `user rule priority 10 beats default priority 0`() {
        val rules = listOf(
            CategoryRuleEntity("swiggy", "Food & Dining", "KEYWORD", 0),
            CategoryRuleEntity("swiggy", "Custom", "KEYWORD", 10)
        )
        val result = RuleMatcher.match("paid to swiggy", "swiggy", null, rules)
        assertEquals("Custom", result)
    }

    @Test
    fun `EXACT match wins over KEYWORD substring`() {
        val rules = listOf(
            CategoryRuleEntity("swiggy", "Food & Dining", "KEYWORD", 10),
            CategoryRuleEntity("swiggy", "ExactMatch", "EXACT", 10)
        )
        val result = RuleMatcher.match("paid to swiggy", "swiggy", null, rules)
        assertEquals("ExactMatch", result)
    }

    @Test
    fun `longest keyword wins within same priority`() {
        val rules = listOf(
            CategoryRuleEntity("swig", "Short", "KEYWORD", 5),
            CategoryRuleEntity("swiggy", "Long", "KEYWORD", 5)
        )
        val result = RuleMatcher.match("paid to swiggy", "swiggy", null, rules)
        assertEquals("Long", result)
    }

    @Test
    fun `REGEX match works`() {
        val rules = listOf(
            CategoryRuleEntity("swiggy\\d+", "RegexMatch", "REGEX", 5)
        )
        val result = RuleMatcher.match("paid to swiggy123", "swiggy123", null, rules)
        assertEquals("RegexMatch", result)
    }

    @Test
    fun `SENDER match works`() {
        val rules = listOf(
            CategoryRuleEntity("amazon", "AmazonStore", "SENDER", 5)
        )
        val result = RuleMatcher.match("some note", "merchant", "AMAZON-PAY", rules)
        assertEquals("AmazonStore", result)
    }

    @Test
    fun `no match returns Uncategorized`() {
        val rules = listOf(
            CategoryRuleEntity("swiggy", "Food", "KEYWORD", 0)
        )
        val result = RuleMatcher.match("paid to zomato", "zomato", null, rules)
        assertEquals("Uncategorized", result)
    }
}
