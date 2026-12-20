package com.insightsforgelabs.kharchai.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.insightsforgelabs.kharchai.data.model.BalanceSnapshotEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BalanceSnapshotDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(snapshot: BalanceSnapshotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(snapshots: List<BalanceSnapshotEntity>)

    @Query("SELECT * FROM balance_snapshots")
    suspend fun getAll(): List<BalanceSnapshotEntity>

    @Query("DELETE FROM balance_snapshots")
    suspend fun deleteAll()

    @Query("SELECT * FROM balance_snapshots WHERE accountId = :accountId ORDER BY ts DESC")
    fun observeByAccount(accountId: Long): Flow<List<BalanceSnapshotEntity>>

    @Query("SELECT * FROM balance_snapshots WHERE accountId = :accountId ORDER BY ts DESC LIMIT 1")
    suspend fun getLatest(accountId: Long): BalanceSnapshotEntity?

    @Query("SELECT * FROM balance_snapshots WHERE accountId = :accountId AND ts >= :start ORDER BY ts DESC")
    suspend fun getSince(accountId: Long, start: Long): List<BalanceSnapshotEntity>

    @Query("SELECT * FROM balance_snapshots WHERE accountId = :accountId AND ts BETWEEN :start AND :end ORDER BY ts ASC")
    suspend fun getInRange(accountId: Long, start: Long, end: Long): List<BalanceSnapshotEntity>
}
