package com.insightsforgelabs.kharchai.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Exact ledger contract consumed by the row-level briefing DAO.
 * Amounts are always non-negative minor units; direction supplies the sign.
 */
@Serializable
@Entity(
    tableName = "financial_transactions",
    indices = [
        Index(value = ["status", "tier1_category", "occurred_at_ts"]),
        Index(value = ["merchant_name", "occurred_at_ts"]),
        Index(value = ["revision"], unique = true)
    ]
)
data class FinancialTransactionEntity(
    @PrimaryKey val id: Long,
    @SerialName("occurred_at_ts")
    @ColumnInfo(name = "occurred_at_ts") val occurredAtTs: Long,
    @SerialName("updated_at_ts")
    @ColumnInfo(name = "updated_at_ts") val updatedAtTs: Long,
    @ColumnInfo(name = "revision") val revision: Long,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "direction") val direction: String,
    @SerialName("amount_minor")
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @SerialName("tier1_category")
    @ColumnInfo(name = "tier1_category") val tier1Category: String,
    @SerialName("tier2_category")
    @ColumnInfo(name = "tier2_category") val tier2Category: String,
    @SerialName("tier3_subcategory")
    @ColumnInfo(name = "tier3_subcategory") val tier3Subcategory: String,
    @SerialName("merchant_name")
    @ColumnInfo(name = "merchant_name") val merchantName: String,
    @SerialName("merchant_is_private")
    @ColumnInfo(name = "merchant_is_private") val merchantIsPrivate: Boolean
)
