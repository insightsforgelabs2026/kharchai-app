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

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Delete
    suspend fun delete(expense: ExpenseEntity)

    @Query("SELECT * FROM expenses WHERE profileId = :profileId ORDER BY occurredAt DESC")
    fun observeByProfile(profileId: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE isDraft = 1 ORDER BY occurredAt DESC")
    fun observeDrafts(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY occurredAt DESC")
    suspend fun exportAll(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ExpenseEntity?

    @Query("UPDATE expenses SET isDraft = 0 WHERE id = :id")
    suspend fun confirmDraft(id: Long)
}
