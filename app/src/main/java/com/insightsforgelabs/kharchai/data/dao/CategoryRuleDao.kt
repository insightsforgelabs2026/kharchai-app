package com.insightsforgelabs.kharchai.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryRuleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: CategoryRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rules: List<CategoryRuleEntity>)

    @Query("SELECT * FROM category_rules")
    fun observeAll(): Flow<List<CategoryRuleEntity>>

    @Query("SELECT * FROM category_rules")
    suspend fun getAll(): List<CategoryRuleEntity>

    /**
     * Returns ALL rules whose keyword is a substring of [merchant].
     * Callers must apply tiebreak (longest keyword wins).
     * Kept for KEYWORD match type compatibility.
     */
    @Query("SELECT * FROM category_rules WHERE :merchant LIKE '%' || merchantKeyword || '%'")
    suspend fun findAllMatches(merchant: String): List<CategoryRuleEntity>

    @Query("DELETE FROM category_rules")
    suspend fun deleteAll()
}
