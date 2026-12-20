package com.insightsforgelabs.kharchai.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.insightsforgelabs.kharchai.data.model.FailedPaymentEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FailedPaymentEventDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: FailedPaymentEventEntity): Long

    @Update
    suspend fun update(event: FailedPaymentEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<FailedPaymentEventEntity>)

    @Query("SELECT * FROM failed_payment_events")
    suspend fun getAll(): List<FailedPaymentEventEntity>

    @Query("DELETE FROM failed_payment_events")
    suspend fun deleteAll()
    @Query("SELECT * FROM failed_payment_events WHERE resolvedAt IS NULL ORDER BY ts DESC")
    fun observeOpen(): Flow<List<FailedPaymentEventEntity>>

    @Query("SELECT * FROM failed_payment_events WHERE resolvedAt IS NULL ORDER BY ts DESC")
    suspend fun getOpen(): List<FailedPaymentEventEntity>

    @Query("SELECT * FROM failed_payment_events WHERE accountId = :accountId AND resolvedAt IS NULL ORDER BY ts DESC")
    suspend fun getOpenByAccount(accountId: Long): List<FailedPaymentEventEntity>

    @Query("SELECT COUNT(*) FROM failed_payment_events WHERE accountId = :accountId AND resolvedAt IS NULL")
    suspend fun countOpenByAccount(accountId: Long): Int

    @Query("UPDATE failed_payment_events SET resolvedAt = :ts WHERE id = :id")
    suspend fun resolve(id: Long, ts: Long = System.currentTimeMillis())

    @Query("SELECT * FROM failed_payment_events WHERE sourceHash = :hash AND sourceHash != '' LIMIT 1")
    suspend fun getBySourceHash(hash: String): FailedPaymentEventEntity?
}
