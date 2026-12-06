package com.insightsforgelabs.kharchai.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Exact ledger contract consumed by the deterministic briefing DAO.
 * Amounts are always non-negative minor units; direction supplies the sign.
 */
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
    @ColumnInfo(name = "occurred_at_ts") val occurredAtTs: Long,
    @ColumnInfo(name = "updated_at_ts") val updatedAtTs: Long,
    @ColumnInfo(name = "revision") val revision: Long,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "direction") val direction: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "tier1_category") val tier1Category: String,
    @ColumnInfo(name = "tier2_category") val tier2Category: String,
    @ColumnInfo(name = "tier3_subcategory") val tier3Subcategory: String,
    @ColumnInfo(name = "merchant_name") val merchantName: String,
    @ColumnInfo(name = "merchant_is_private") val merchantIsPrivate: Boolean
)
