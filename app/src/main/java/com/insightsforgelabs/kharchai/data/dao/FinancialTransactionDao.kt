package com.insightsforgelabs.kharchai.data.dao

import androidx.room.Dao
import androidx.room.Query
import com.insightsforgelabs.kharchai.data.model.FinancialTransactionEntity

@Dao
interface FinancialTransactionDao {
    @Query("SELECT * FROM financial_transactions ORDER BY occurred_at_ts, id")
    suspend fun readAll(): List<FinancialTransactionEntity>

    @Query("SELECT COALESCE(MAX(revision), 0) FROM financial_transactions")
    suspend fun latestRevision(): Long
}
