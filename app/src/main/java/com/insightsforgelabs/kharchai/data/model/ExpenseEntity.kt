package com.insightsforgelabs.kharchai.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amountPaise: Long,
    val category: String,
    val note: String,
    val source: String, // manual|sms|notification|voice
    val occurredAt: Long,
    val profileId: Long,
    val isDraft: Boolean = false
)
