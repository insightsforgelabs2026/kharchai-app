package com.insightsforgelabs.kharchai.domain.briefing

import com.insightsforgelabs.kharchai.data.dao.FinancialAggregateRow
import com.insightsforgelabs.kharchai.data.dao.FinancialAggregationDao
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeterministicFinancialAggregatorTest {
    private val aggregator = DeterministicFinancialAggregator(FakeDao())
    private val request = AggregationRequest(
        current = DateRange(1_000L, 1_999L),
        previous = DateRange(500L, 999L),
        trailing = listOf(
            DateRange(100L, 199L), DateRange(200L, 299L),
            DateRange(300L, 399L), DateRange(400L, 499L)
        )
    )

    @Test
    fun `integer totals deltas percentages and net cash flow are exact`() {
        val summary = aggregator.aggregate(
            rows = listOf(
                row(CURRENT_TEST, tier1 = "Food", spend = 10_000),
                row(CURRENT_TEST, tier1 = "Travel", spend = 5_000),
                row(CURRENT_TEST, tier1 = "Salary", income = 20_000),
                row(PREVIOUS_TEST, tier1 = "Food", spend = 10_000),
                row(PREVIOUS_TEST, tier1 = "Salary", income = 10_000)
            ),
            request = request,
            dataRevision = 9L
        )

        assertEquals(15_000, summary.current.totalSpendMinor)
        assertEquals("₹150.00", summary.current.totalSpendDisplay)
        assertEquals(20_000, summary.current.totalIncomeMinor)
        assertEquals(5_000, summary.current.netCashFlowMinor)
        assertEquals(3, summary.current.transactionCount)
        assertEquals(5_000, summary.comparison.spend.absoluteMinor)
        assertEquals("+₹50.00", summary.comparison.spend.absoluteDisplay)
        assertEquals("50.0", summary.comparison.spend.percentageChange)
        assertEquals("+50.0%", summary.comparison.spend.percentageDisplay)
        assertEquals("100.0", summary.comparison.income.percentageChange)
        assertNull(summary.comparison.netCashFlow.percentageChange)
    }

    @Test
    fun `zero previous baseline produces null percentages`() {
        val summary = aggregator.aggregate(
            listOf(row(CURRENT_TEST, spend = 125)),
            request,
            dataRevision = 1
        )
        assertNull(summary.comparison.spend.percentageChange)
        assertNull(summary.comparison.income.percentageChange)
        assertNull(summary.comparison.netCashFlow.percentageChange)
        assertEquals("₹1.25", summary.current.totalSpendDisplay)
    }

    @Test
    fun `top three uses descending spend and deterministic name ties`() {
        val categorySummary = aggregator.aggregate(
            listOf(
                row(CURRENT_TEST, tier1 = "Zulu", tier2 = "", tier3 = "", spend = 200),
                row(CURRENT_TEST, tier1 = "Alpha", tier2 = "", tier3 = "", spend = 200),
                row(CURRENT_TEST, tier1 = "Middle", tier2 = "", tier3 = "", spend = 300),
                row(CURRENT_TEST, tier1 = "Last", tier2 = "", tier3 = "", spend = 100)
            ),
            request,
            1
        )
        val merchantSummary = aggregator.aggregate(
            listOf(
                row(CURRENT_TEST, merchant = "Shop Z", spend = 200),
                row(CURRENT_TEST, merchant = "Shop A", spend = 200),
                row(CURRENT_TEST, merchant = "Shop M", spend = 300),
                row(CURRENT_TEST, merchant = "Shop L", spend = 100)
            ),
            request,
            1
        )
        assertEquals(
            listOf("Middle", "Alpha", "Zulu"),
            categorySummary.topCategories.map { it.name }
        )
        assertEquals(
            listOf("Shop M", "Shop A", "Shop Z"),
            merchantSummary.topMerchants.map { it.merchantLabel }
        )
    }

    @Test
    fun `anomaly uses exactly four trailing periods and strict threshold`() {
        val rows = mutableListOf(
            row(CURRENT_TEST, tier1 = "Food", merchant = "Cafe", spend = 20_000),
            row(CURRENT_TEST, tier1 = "At threshold", merchant = "Other", spend = 15_000)
        )
        listOf("trail1", "trail2", "trail3", "trail4").forEach { period ->
            rows += row(period, tier1 = "Food", merchant = "Cafe", spend = 10_000)
            rows += row(period, tier1 = "At threshold", merchant = "Other", spend = 10_000)
        }
        val summary = aggregator.aggregate(rows, request, 1)

        assertEquals(2, summary.anomalies.size)
        val food = summary.anomalies.first { it.entityType == "category" && it.name.startsWith("Food") }
        assertEquals("10000.00", food.trailingFourPeriodAverageMinor)
        assertEquals("₹100.00", food.trailingFourPeriodAverageDisplay)
        assertEquals("2x", food.observedMultiple)
        assertFalse(summary.anomalies.any { it.name.startsWith("At threshold") || it.name == "Other" })
    }

    @Test
    fun `zero trailing baseline does not invent an anomaly`() {
        val summary = aggregator.aggregate(
            listOf(row(CURRENT_TEST, tier1 = "New", merchant = "New shop", spend = 100_000)),
            request,
            1
        )
        assertTrue(summary.anomalies.isEmpty())
    }

    @Test
    fun `private email phone and account-like merchant identifiers never serialize`() {
        val summary = aggregator.aggregate(
            listOf(
                row(CURRENT_TEST, merchant = "919951860002", spend = 200),
                row(CURRENT_TEST, merchant = "person@example.com", spend = 300),
                row(CURRENT_TEST, merchant = "A Person", private = true, spend = 400),
                row(CURRENT_TEST, merchant = "Public Store", spend = 100)
            ),
            request,
            1
        )
        val encoded = Json.encodeToString(PrecomputedSummary.serializer(), summary)
        assertEquals("Private merchant", summary.topMerchants.first().merchantLabel)
        assertEquals(900, summary.topMerchants.first().spendMinor)
        assertFalse(encoded.contains("919951860002"))
        assertFalse(encoded.contains("person@example.com"))
        assertFalse(encoded.contains("A Person"))
        assertTrue(encoded.contains("Public Store"))
    }

    @Test
    fun `typed json round trip preserves exact values`() {
        val json = Json
        val summary = aggregator.aggregate(
            listOf(row(CURRENT_TEST, spend = 1), row(PREVIOUS_TEST, spend = 2)),
            request,
            44
        )
        val encoded = json.encodeToString(PrecomputedSummary.serializer(), summary)
        val decoded = json.decodeFromString(PrecomputedSummary.serializer(), encoded)
        assertEquals(summary, decoded)
        assertEquals("-100.0", decoded.comparison.spend.percentageChange)
    }

    private class FakeDao : FinancialAggregationDao {
        override suspend fun aggregatePeriods(
            startTs: Long, endTs: Long, prevStartTs: Long, prevEndTs: Long,
            trail1StartTs: Long, trail1EndTs: Long, trail2StartTs: Long, trail2EndTs: Long,
            trail3StartTs: Long, trail3EndTs: Long, trail4StartTs: Long, trail4EndTs: Long
        ): List<FinancialAggregateRow> = emptyList()

        override suspend fun latestRevision(): Long = 0L
    }

    companion object {
        private const val CURRENT_TEST = "current"
        private const val PREVIOUS_TEST = "previous"

        fun row(
            period: String,
            tier1: String = "Food",
            tier2: String = "Daily",
            tier3: String = "General",
            merchant: String = "Merchant",
            private: Boolean = false,
            spend: Long = 0,
            income: Long = 0
        ) = FinancialAggregateRow(
            period = period,
            tier1Category = tier1,
            tier2Category = tier2,
            tier3Subcategory = tier3,
            merchantName = merchant,
            merchantIsPrivate = private,
            spendMinor = spend,
            incomeMinor = income,
            transactionCount = (if (spend > 0) 1L else 0L) + (if (income > 0) 1L else 0L),
            spendTransactionCount = if (spend > 0) 1L else 0L,
            incomeTransactionCount = if (income > 0) 1L else 0L
        )
    }
}
