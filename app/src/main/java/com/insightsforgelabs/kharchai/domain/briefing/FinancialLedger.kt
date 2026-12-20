package com.insightsforgelabs.kharchai.domain.briefing

import com.insightsforgelabs.kharchai.data.model.FinancialTransactionEntity
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class FinancialLedger(
    @SerialName("schema_version") val schemaVersion: String = "2.0",
    @SerialName("data_revision") val dataRevision: Long,
    val currency: CurrencySpec,
    val transactions: List<FinancialTransactionEntity>
)

@Serializable
data class CurrencySpec(
    val code: String,
    val symbol: String,
    @SerialName("minor_unit") val minorUnit: Int
)
