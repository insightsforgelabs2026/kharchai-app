package com.insightsforgelabs.kharchai.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UpcomingPaymentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: UpcomingPaymentEntity): Long

    @Update
    suspend fun update(item: UpcomingPaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<UpcomingPaymentEntity>)

    @Query("SELECT * FROM upcoming_payments")
    suspend fun getAll(): List<UpcomingPaymentEntity>

    @Query("DELETE FROM upcoming_payments")
    suspend fun deleteAll()
    @Query("SELECT * FROM upcoming_payments WHERE state IN ('ACTIVE','INACTIVE') ORDER BY expectedDate ASC")
    fun observeActive(): Flow<List<UpcomingPaymentEntity>>

    @Query("SELECT * FROM upcoming_payments WHERE state IN ('ACTIVE','INACTIVE') ORDER BY expectedDate ASC")
    suspend fun getActive(): List<UpcomingPaymentEntity>

    @Query("SELECT * FROM upcoming_payments WHERE state IN ('COMPLETED','CANCELLED') ORDER BY createdAt DESC")
    suspend fun getCompletedOrCancelled(): List<UpcomingPaymentEntity>

    @Query("SELECT * FROM upcoming_payments WHERE accountId = :accountId AND state IN ('ACTIVE','INACTIVE') ORDER BY expectedDate ASC")
    suspend fun getActiveByAccount(accountId: Long): List<UpcomingPaymentEntity>

    @Query("SELECT COUNT(*) FROM upcoming_payments WHERE accountId = :accountId AND state IN ('ACTIVE','INACTIVE')")
    suspend fun countActiveByAccount(accountId: Long): Int

    @Query("SELECT * FROM upcoming_payments WHERE sourceHash = :hash AND sourceHash != '' LIMIT 1")
    suspend fun getBySourceHash(hash: String): UpcomingPaymentEntity?

    @Query("DELETE FROM upcoming_payments WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE upcoming_payments SET state = :state WHERE id = :id")
    suspend fun setState(id: Long, state: String)

    @Query("UPDATE upcoming_payments SET state = 'ACTIVE', missedCycles = 0 WHERE id = :id")
    suspend fun keepActive(id: Long)
}
