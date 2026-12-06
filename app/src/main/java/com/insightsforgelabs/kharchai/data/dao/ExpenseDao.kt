package com.insightsforgelabs.kharchai.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(expenses: List<ExpenseEntity>): List<Long>

    @Query("SELECT * FROM expenses WHERE category = 'Uncategorized'")
    suspend fun getUncategorized(): List<ExpenseEntity>

    @Query("UPDATE expenses SET category = :category WHERE id = :id")
    suspend fun updateCategory(id: Long, category: String)

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Delete
    suspend fun delete(expense: ExpenseEntity)

    @Query("SELECT * FROM expenses WHERE profileId = :profileId ORDER BY occurredAt DESC")
    fun observeByProfile(profileId: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE accountId = :accountId ORDER BY occurredAt DESC")
    fun observeByAccount(accountId: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE paymentMode = :mode ORDER BY occurredAt DESC")
    suspend fun getByPaymentMode(mode: String): List<ExpenseEntity>

    @Query("UPDATE expenses SET accountId = :accountId WHERE id = :id")
    suspend fun setAccount(id: Long, accountId: Long?)

    @Query("UPDATE expenses SET paymentMode = :mode WHERE id = :id")
    suspend fun setPaymentMode(id: Long, mode: String)

    @Query("SELECT * FROM expenses WHERE isDraft = 1 ORDER BY occurredAt DESC")
    fun observeDrafts(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY occurredAt DESC")
    suspend fun exportAll(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ExpenseEntity?

    @Query("UPDATE expenses SET isDraft = 0 WHERE id = :id")
    suspend fun confirmDraft(id: Long)

    @Query("UPDATE expenses SET isDraft = 0, category = :category WHERE id = :id")
    suspend fun confirmDraftWithCategory(id: Long, category: String)

    @Query("SELECT COUNT(*) > 0 FROM expenses WHERE note = :note AND amountPaise = :amountPaise AND occurredAt BETWEEN :start AND :end")
    suspend fun existsByNoteAmountDateRange(note: String, amountPaise: Long, start: Long, end: Long): Boolean

    @Query("SELECT COUNT(*) > 0 FROM expenses WHERE smsHash = :hash AND smsHash != ''")
    suspend fun existsBySmsHash(hash: String): Boolean

    @Query("SELECT * FROM expenses WHERE profileId = :profileId AND occurredAt >= :start ORDER BY occurredAt DESC")
    suspend fun getSince(profileId: Long, start: Long): List<ExpenseEntity>

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()

    /**
     * Batch dedupe: load existing expenses in the given date range.
     * Returns (note, amountPaise, occurredAt) triples for in-memory deduping.
     */
    @Query("SELECT note, amountPaise, occurredAt FROM expenses WHERE occurredAt BETWEEN :start AND :end")
    suspend fun getExistingKeysInRange(start: Long, end: Long): List<ExpenseKey>

    data class ExpenseKey(
        val note: String,
        val amountPaise: Long,
        val occurredAt: Long
    )
}
