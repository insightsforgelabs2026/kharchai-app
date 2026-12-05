package com.insightsforgelabs.kharchai.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "category_rules")
data class CategoryRuleEntity(
    @PrimaryKey
    val merchantKeyword: String,
    val category: String,
    @ColumnInfo(defaultValue = "KEYWORD")
    val matchType: String = "KEYWORD", // KEYWORD, EXACT, REGEX, SENDER
    @ColumnInfo(defaultValue = "0")
    val priority: Int = 0 // user rules = 10, server rules = 0
)
