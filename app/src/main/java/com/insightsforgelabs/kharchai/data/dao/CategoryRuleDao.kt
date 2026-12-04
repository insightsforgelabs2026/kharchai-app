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

    @Query("SELECT * FROM category_rules")
    fun observeAll(): Flow<List<CategoryRuleEntity>>

    @Query("SELECT category FROM category_rules WHERE :merchant LIKE '%' || merchantKeyword || '%' LIMIT 1")
    suspend fun findCategoryForMerchant(merchant: String): String?
}
