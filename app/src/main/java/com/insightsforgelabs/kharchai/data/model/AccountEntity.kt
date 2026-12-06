package com.insightsforgelabs.kharchai.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class AccountType { SAVINGS, CURRENT, UNKNOWN }

@Serializable
@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val label: String,          // e.g. "ICICI X944"
    val bank: String,           // e.g. "ICICI"
    val hint: String,           // e.g. "X944"
    val accountType: String = AccountType.UNKNOWN.name, // SAVINGS/CURRENT/UNKNOWN
    val isSalaryAccount: Boolean = false,
    val firstSeen: Long = System.currentTimeMillis(),
    val lastActivityAt: Long = System.currentTimeMillis()
)
