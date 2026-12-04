package com.insightsforgelabs.kharchai.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "category_rules")
data class CategoryRuleEntity(
    @PrimaryKey
    val merchantKeyword: String,
    val category: String
)
