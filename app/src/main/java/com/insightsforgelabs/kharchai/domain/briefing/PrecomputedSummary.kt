package com.insightsforgelabs.kharchai.domain.briefing

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PrecomputedSummary(
    @SerialName("schema_version") val schemaVersion: String = "1.0",
    @SerialName("data_revision") val dataRevision: Long,
    val currency: CurrencySpec,
    @SerialName("current_period") val currentPeriod: PeriodWindow,
    @SerialName("previous_period") val previousPeriod: PeriodWindow,
    val current: MetricTotals,
    val previous: MetricTotals,
    val comparison: ComparisonMetrics,
    @SerialName("top_categories") val topCategories: List<RankedCategory>,
    @SerialName("top_merchants") val topMerchants: List<RankedMerchant>,
    val anomalies: List<Anomaly>
)

@Serializable
data class CurrencySpec(
    val code: String,
    val symbol: String,
    @SerialName("minor_unit") val minorUnit: Int
)

@Serializable
data class PeriodWindow(
    @SerialName("start_ts") val startTs: Long,
    @SerialName("end_ts") val endTs: Long
)

@Serializable
data class MetricTotals(
    @SerialName("total_spend_minor") val totalSpendMinor: Long,
    @SerialName("total_spend_display") val totalSpendDisplay: String,
    @SerialName("total_income_minor") val totalIncomeMinor: Long,
    @SerialName("total_income_display") val totalIncomeDisplay: String,
    @SerialName("net_cash_flow_minor") val netCashFlowMinor: Long,
    @SerialName("net_cash_flow_display") val netCashFlowDisplay: String,
    @SerialName("transaction_count") val transactionCount: Long
)

@Serializable
data class ComparisonMetrics(
    val spend: DeltaMetric,
    val income: DeltaMetric,
    @SerialName("net_cash_flow") val netCashFlow: DeltaMetric
)

@Serializable
data class DeltaMetric(
    @SerialName("absolute_minor") val absoluteMinor: Long,
    @SerialName("absolute_display") val absoluteDisplay: String,
    @SerialName("percentage_change") val percentageChange: String?,
    @SerialName("percentage_display") val percentageDisplay: String?
)

@Serializable
data class RankedCategory(
    val name: String,
    @SerialName("tier1_category") val tier1Category: String,
    @SerialName("tier2_category") val tier2Category: String,
    @SerialName("tier3_subcategory") val tier3Subcategory: String,
    @SerialName("spend_minor") val spendMinor: Long,
    @SerialName("spend_display") val spendDisplay: String,
    @SerialName("transaction_count") val transactionCount: Long
)

@Serializable
data class RankedMerchant(
    @SerialName("merchant_label") val merchantLabel: String,
    @SerialName("spend_minor") val spendMinor: Long,
    @SerialName("spend_display") val spendDisplay: String,
    @SerialName("transaction_count") val transactionCount: Long
)

@Serializable
data class Anomaly(
    @SerialName("entity_type") val entityType: String,
    val name: String,
    @SerialName("current_spend_minor") val currentSpendMinor: Long,
    @SerialName("current_spend_display") val currentSpendDisplay: String,
    @SerialName("trailing_four_period_average_minor") val trailingFourPeriodAverageMinor: String,
    @SerialName("trailing_four_period_average_display") val trailingFourPeriodAverageDisplay: String,
    @SerialName("observed_multiple") val observedMultiple: String,
    @SerialName("threshold_multiple") val thresholdMultiple: String = "1.5x"
)
