package com.insightsforgelabs.kharchai.domain.briefing

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialBriefingServiceTest {
    private val json = Json

    @Test
    fun `llm is called only for new revisions or forced refresh`() = runTest {
        var calls = 0
        var receivedPrompt = ""
        var receivedJson = ""
        val service = FinancialBriefingService(
            llmClient = { prompt, summaryJson ->
                calls++
                receivedPrompt = prompt
                receivedJson = summaryJson
                "Narration $calls"
            },
            cache = InMemoryBriefingCache(),
            json = json
        )
        val revision1 = summaryJson(1, previousSpend = 10_000)
        val revision2 = summaryJson(2, previousSpend = 10_000)

        val first = service.generateBriefingIfNeeded(revision1, forceRefresh = false)
        val unchanged = service.generateBriefingIfNeeded(revision1, forceRefresh = false)
        val changed = service.generateBriefingIfNeeded(revision2, forceRefresh = false)
        val forced = service.generateBriefingIfNeeded(revision2, forceRefresh = true)

        assertEquals(3, calls)
        assertEquals(BriefingSource.LLM, first.source)
        assertEquals(BriefingSource.CACHED, unchanged.source)
        assertFalse(unchanged.generated)
        assertEquals("Narration 2", changed.text)
        assertEquals("Narration 3", forced.text)
        assertEquals(RuntimeSystemPrompt.TEXT, receivedPrompt)
        assertEquals(revision2, receivedJson)
    }

    @Test
    fun `offline llm returns exact fallback with no baseline invented`() = runTest {
        val service = FinancialBriefingService(
            llmClient = { _, _ -> throw IllegalStateException("offline") },
            cache = InMemoryBriefingCache(),
            json = json
        )
        val result = service.generateBriefingIfNeeded(
            summaryJson(7, previousSpend = 0),
            forceRefresh = false
        )

        assertEquals(BriefingSource.FALLBACK, result.source)
        assertTrue(result.text.contains("₹125.00"))
        assertTrue(result.text.contains("there is no prior baseline"))
        assertTrue(result.text.contains("Groceries > Daily > General"))
        assertTrue(result.text.contains("Public Store"))
        assertFalse(result.text.contains("null"))
    }

    @Test
    fun `empty unchanged ledger does not call llm`() = runTest {
        var calls = 0
        val service = FinancialBriefingService(
            llmClient = { _, _ -> calls++; "should not happen" },
            cache = InMemoryBriefingCache(),
            json = json
        )
        val result = service.generateBriefingIfNeeded(
            summaryJson(0, previousSpend = 0),
            forceRefresh = false
        )
        assertEquals(0, calls)
        assertFalse(result.generated)
        assertEquals(BriefingSource.FALLBACK, result.source)
    }

    private fun summaryJson(revision: Long, previousSpend: Long): String {
        val summary = PrecomputedSummary(
            dataRevision = revision,
            currency = CurrencySpec("INR", "₹", 2),
            currentPeriod = PeriodWindow(1000, 1999),
            previousPeriod = PeriodWindow(0, 999),
            current = totals(spend = 12_500, income = 20_000, net = 7_500, count = 2),
            previous = totals(
                spend = previousSpend,
                income = 0,
                net = -previousSpend,
                count = if (previousSpend == 0L) 0 else 1
            ),
            comparison = ComparisonMetrics(
                spend = DeltaMetric(2_500, "+₹25.00", "25.0", "+25.0%"),
                income = DeltaMetric(20_000, "+₹200.00", null, null),
                netCashFlow = DeltaMetric(7_500, "+₹75.00", null, null)
            ),
            topCategories = listOf(
                RankedCategory(
                    name = "Groceries > Daily > General",
                    tier1Category = "Groceries",
                    tier2Category = "Daily",
                    tier3Subcategory = "General",
                    spendMinor = 12_500,
                    spendDisplay = "₹125.00",
                    transactionCount = 1
                )
            ),
            topMerchants = listOf(
                RankedMerchant("Public Store", 12_500, "₹125.00", 1)
            ),
            anomalies = emptyList()
        )
        return json.encodeToString(PrecomputedSummary.serializer(), summary)
    }

    private fun totals(spend: Long, income: Long, net: Long, count: Long) = MetricTotals(
        totalSpendMinor = spend,
        totalSpendDisplay = "₹125.00",
        totalIncomeMinor = income,
        totalIncomeDisplay = "₹200.00",
        netCashFlowMinor = net,
        netCashFlowDisplay = "₹75.00",
        transactionCount = count
    )
}
