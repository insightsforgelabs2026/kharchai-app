package com.insightsforgelabs.kharchai.data.dao

import androidx.room.Dao
import androidx.room.Query

data class FinancialAggregateRow(
    val period: String,
    val tier1Category: String,
    val tier2Category: String,
    val tier3Subcategory: String,
    val merchantName: String,
    val merchantIsPrivate: Boolean,
    val spendMinor: Long,
    val incomeMinor: Long,
    val transactionCount: Long,
    val spendTransactionCount: Long,
    val incomeTransactionCount: Long
)

@Dao
interface FinancialAggregationDao {
    @Query(
        """
        WITH period_bounds(period, start_ts, end_ts) AS (
            SELECT 'current', :startTs, :endTs
            UNION ALL SELECT 'previous', :prevStartTs, :prevEndTs
            UNION ALL SELECT 'trail1', :trail1StartTs, :trail1EndTs
            UNION ALL SELECT 'trail2', :trail2StartTs, :trail2EndTs
            UNION ALL SELECT 'trail3', :trail3StartTs, :trail3EndTs
            UNION ALL SELECT 'trail4', :trail4StartTs, :trail4EndTs
        )
        SELECT
            p.period AS period,
            t.tier1_category AS tier1Category,
            t.tier2_category AS tier2Category,
            t.tier3_subcategory AS tier3Subcategory,
            t.merchant_name AS merchantName,
            t.merchant_is_private AS merchantIsPrivate,
            SUM(CASE WHEN t.direction = 'DEBIT' THEN t.amount_minor ELSE 0 END) AS spendMinor,
            SUM(CASE WHEN t.direction = 'CREDIT' THEN t.amount_minor ELSE 0 END) AS incomeMinor,
            COUNT(*) AS transactionCount,
            SUM(CASE WHEN t.direction = 'DEBIT' THEN 1 ELSE 0 END) AS spendTransactionCount,
            SUM(CASE WHEN t.direction = 'CREDIT' THEN 1 ELSE 0 END) AS incomeTransactionCount
        FROM period_bounds AS p
        INNER JOIN financial_transactions AS t
            ON t.occurred_at_ts BETWEEN p.start_ts AND p.end_ts
        WHERE t.status = 'SUCCESS'
          AND t.tier1_category != 'Internal Transfer'
          AND t.direction IN ('DEBIT', 'CREDIT')
        GROUP BY
            p.period,
            t.tier1_category,
            t.tier2_category,
            t.tier3_subcategory,
            t.merchant_name,
            t.merchant_is_private
        """
    )
    suspend fun aggregatePeriods(
        startTs: Long,
        endTs: Long,
        prevStartTs: Long,
        prevEndTs: Long,
        trail1StartTs: Long,
        trail1EndTs: Long,
        trail2StartTs: Long,
        trail2EndTs: Long,
        trail3StartTs: Long,
        trail3EndTs: Long,
        trail4StartTs: Long,
        trail4EndTs: Long
    ): List<FinancialAggregateRow>

    @Query(
        """
        SELECT COALESCE(MAX(revision), 0)
        FROM financial_transactions
        WHERE status = 'SUCCESS'
          AND tier1_category != 'Internal Transfer'
        """
    )
    suspend fun latestRevision(): Long
}
