package com.insightsforgelabs.kharchai.domain.briefing

import com.insightsforgelabs.kharchai.data.dao.FinancialAggregateRow
import com.insightsforgelabs.kharchai.data.dao.FinancialAggregationDao
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.math.RoundingMode

private const val CURRENT = "current"
private const val PREVIOUS = "previous"
private val TRAILING_PERIODS = listOf("trail1", "trail2", "trail3", "trail4")

data class DateRange(val startTs: Long, val endTs: Long) {
    init {
        require(startTs <= endTs) { "Period start must not be after its end" }
    }
}

data class AggregationRequest(
    val current: DateRange,
    val previous: DateRange,
    val trailing: List<DateRange>,
    val currency: CurrencySpec = CurrencySpec("INR", "₹", 2)
) {
    init {
        require(trailing.size == 4) { "Exactly four trailing periods are required" }
        require(currency.minorUnit >= 0) { "Minor unit must be non-negative" }
    }
}

class DeterministicFinancialAggregator(
    private val dao: FinancialAggregationDao,
    private val json: Json = Json
) {
    suspend fun buildJson(request: AggregationRequest): String {
        val trailing = request.trailing
        val rows = dao.aggregatePeriods(
            startTs = request.current.startTs,
            endTs = request.current.endTs,
            prevStartTs = request.previous.startTs,
            prevEndTs = request.previous.endTs,
            trail1StartTs = trailing[0].startTs,
            trail1EndTs = trailing[0].endTs,
            trail2StartTs = trailing[1].startTs,
            trail2EndTs = trailing[1].endTs,
            trail3StartTs = trailing[2].startTs,
            trail3EndTs = trailing[2].endTs,
            trail4StartTs = trailing[3].startTs,
            trail4EndTs = trailing[3].endTs
        )
        val summary = aggregate(rows, request, dao.latestRevision())
        return json.encodeToString(PrecomputedSummary.serializer(), summary)
    }

    /** Pure deterministic core, kept separate so every calculation is JVM-testable. */
    fun aggregate(
        rows: List<FinancialAggregateRow>,
        request: AggregationRequest,
        dataRevision: Long
    ): PrecomputedSummary {
        val currentRows = rows.filter { it.period == CURRENT }
        val previousRows = rows.filter { it.period == PREVIOUS }
        val trailingRows = rows.filter { it.period in TRAILING_PERIODS }
        val currency = request.currency

        val currentTotals = totals(currentRows, currency)
        val previousTotals = totals(previousRows, currency)
        val currentCategories = categories(currentRows, currency)
        val currentMerchants = merchants(currentRows, currency)

        return PrecomputedSummary(
            dataRevision = dataRevision,
            currency = currency,
            currentPeriod = PeriodWindow(request.current.startTs, request.current.endTs),
            previousPeriod = PeriodWindow(request.previous.startTs, request.previous.endTs),
            current = currentTotals,
            previous = previousTotals,
            comparison = ComparisonMetrics(
                spend = delta(
                    currentTotals.totalSpendMinor,
                    previousTotals.totalSpendMinor,
                    currency
                ),
                income = delta(
                    currentTotals.totalIncomeMinor,
                    previousTotals.totalIncomeMinor,
                    currency
                ),
                netCashFlow = delta(
                    currentTotals.netCashFlowMinor,
                    previousTotals.netCashFlowMinor,
                    currency
                )
            ),
            topCategories = currentCategories.take(3),
            topMerchants = currentMerchants.take(3),
            anomalies = anomalies(
                currentCategories = currentCategories,
                currentMerchants = currentMerchants,
                trailingRows = trailingRows,
                currency = currency
            )
        )
    }

    private fun totals(rows: List<FinancialAggregateRow>, currency: CurrencySpec): MetricTotals {
        val spend = exactSum(rows) { it.spendMinor }
        val income = exactSum(rows) { it.incomeMinor }
        val count = exactSum(rows) { it.transactionCount }
        val net = Math.subtractExact(income, spend)
        return MetricTotals(
            totalSpendMinor = spend,
            totalSpendDisplay = formatMinor(spend.toBigDecimal(), currency),
            totalIncomeMinor = income,
            totalIncomeDisplay = formatMinor(income.toBigDecimal(), currency),
            netCashFlowMinor = net,
            netCashFlowDisplay = formatMinor(net.toBigDecimal(), currency),
            transactionCount = count
        )
    }

    private fun categories(
        rows: List<FinancialAggregateRow>,
        currency: CurrencySpec
    ): List<RankedCategory> {
        return rows.groupBy {
            CategoryKey(it.tier1Category, it.tier2Category, it.tier3Subcategory)
        }.map { (key, grouped) ->
            val spend = exactSum(grouped) { it.spendMinor }
            RankedCategory(
                name = key.displayName(),
                tier1Category = key.tier1,
                tier2Category = key.tier2,
                tier3Subcategory = key.tier3,
                spendMinor = spend,
                spendDisplay = formatMinor(spend.toBigDecimal(), currency),
                transactionCount = exactSum(grouped) { it.spendTransactionCount }
            )
        }.filter { it.spendMinor > 0L }
            .sortedWith(compareByDescending<RankedCategory> { it.spendMinor }.thenBy { it.name })
    }

    private fun merchants(
        rows: List<FinancialAggregateRow>,
        currency: CurrencySpec
    ): List<RankedMerchant> {
        return rows.groupBy { safeMerchantLabel(it.merchantName, it.merchantIsPrivate) }
            .map { (label, grouped) ->
                val spend = exactSum(grouped) { it.spendMinor }
                RankedMerchant(
                    merchantLabel = label,
                    spendMinor = spend,
                    spendDisplay = formatMinor(spend.toBigDecimal(), currency),
                    transactionCount = exactSum(grouped) { it.spendTransactionCount }
                )
            }
            .filter { it.spendMinor > 0L }
            .sortedWith(
                compareByDescending<RankedMerchant> { it.spendMinor }.thenBy { it.merchantLabel }
            )
    }

    private fun anomalies(
        currentCategories: List<RankedCategory>,
        currentMerchants: List<RankedMerchant>,
        trailingRows: List<FinancialAggregateRow>,
        currency: CurrencySpec
    ): List<Anomaly> {
        val trailingCategories = trailingRows.groupBy {
            CategoryKey(it.tier1Category, it.tier2Category, it.tier3Subcategory)
        }.mapValues { (_, grouped) -> exactSum(grouped) { it.spendMinor } }
        val trailingMerchants = trailingRows
            .groupBy { safeMerchantLabel(it.merchantName, it.merchantIsPrivate) }
            .mapValues { (_, grouped) -> exactSum(grouped) { it.spendMinor } }

        val categoryAnomalies = currentCategories.mapNotNull { category ->
            val baseline = trailingCategories[CategoryKey(
                category.tier1Category,
                category.tier2Category,
                category.tier3Subcategory
            )] ?: 0L
            anomalyIfAboveThreshold(
                entityType = "category",
                name = category.name,
                currentSpend = category.spendMinor,
                trailingTotal = baseline,
                currency = currency
            )
        }
        val merchantAnomalies = currentMerchants.mapNotNull { merchant ->
            anomalyIfAboveThreshold(
                entityType = "merchant",
                name = merchant.merchantLabel,
                currentSpend = merchant.spendMinor,
                trailingTotal = trailingMerchants[merchant.merchantLabel] ?: 0L,
                currency = currency
            )
        }
        return (categoryAnomalies + merchantAnomalies).sortedWith(
            compareByDescending<Anomaly> { it.currentSpendMinor }
                .thenBy { it.entityType }
                .thenBy { it.name }
        )
    }

    private fun anomalyIfAboveThreshold(
        entityType: String,
        name: String,
        currentSpend: Long,
        trailingTotal: Long,
        currency: CurrencySpec
    ): Anomaly? {
        if (trailingTotal == 0L) return null
        val average = trailingTotal.toBigDecimal().divide(4.toBigDecimal()).setScale(2)
        // Exact rational form of current > 1.5 * (trailingTotal / 4): 8c > 3t.
        val thresholdComparison = currentSpend.toBigDecimal().multiply(8.toBigDecimal())
            .compareTo(trailingTotal.toBigDecimal().multiply(3.toBigDecimal()))
        if (thresholdComparison <= 0) return null
        val observed = currentSpend.toBigDecimal()
            .divide(average, 20, RoundingMode.HALF_UP)
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
        return Anomaly(
            entityType = entityType,
            name = name,
            currentSpendMinor = currentSpend,
            currentSpendDisplay = formatMinor(currentSpend.toBigDecimal(), currency),
            trailingFourPeriodAverageMinor = average.toPlainString(),
            trailingFourPeriodAverageDisplay = formatMinor(average, currency),
            observedMultiple = observed + "x"
        )
    }

    private fun delta(current: Long, previous: Long, currency: CurrencySpec): DeltaMetric {
        val absolute = Math.subtractExact(current, previous)
        val percentage = if (previous == 0L) {
            null
        } else {
            absolute.toBigDecimal()
                .divide(previous.toBigDecimal(), 20, RoundingMode.HALF_UP)
                .multiply(100.toBigDecimal())
                .setScale(1, RoundingMode.HALF_UP)
                .toPlainString()
        }
        return DeltaMetric(
            absoluteMinor = absolute,
            absoluteDisplay = formatSignedMinor(absolute.toBigDecimal(), currency),
            percentageChange = percentage,
            percentageDisplay = percentage?.let {
                (if (it.startsWith("-")) it else "+$it") + "%"
            }
        )
    }
}

private data class CategoryKey(val tier1: String, val tier2: String, val tier3: String) {
    fun displayName(): String = listOf(tier1, tier2, tier3)
        .filter { it.isNotBlank() }
        .joinToString(" > ")
        .ifBlank { "Uncategorized" }
}

private fun exactSum(
    rows: List<FinancialAggregateRow>,
    selector: (FinancialAggregateRow) -> Long
): Long = rows.fold(0L) { total, row -> Math.addExact(total, selector(row)) }

private fun formatSignedMinor(minor: BigDecimal, currency: CurrencySpec): String {
    val formatted = formatMinor(minor, currency)
    return if (minor.signum() > 0) "+$formatted" else formatted
}

private fun formatMinor(minor: BigDecimal, currency: CurrencySpec): String {
    val major = minor.movePointLeft(currency.minorUnit)
        .setScale(currency.minorUnit, RoundingMode.HALF_UP)
        .toPlainString()
    return if (minor.signum() < 0) {
        "-" + currency.symbol + major.removePrefix("-")
    } else {
        currency.symbol + major
    }
}

private fun safeMerchantLabel(rawName: String, isPrivate: Boolean): String {
    val trimmed = rawName.trim()
    val containsEmail = Regex("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", RegexOption.IGNORE_CASE)
    val containsIdentifier = Regex("(?:\\d[\\s-]*){4,}")
    return if (
        isPrivate || trimmed.isBlank() || containsEmail.containsMatchIn(trimmed) ||
        containsIdentifier.containsMatchIn(trimmed)
    ) {
        "Private merchant"
    } else {
        trimmed
    }
}
