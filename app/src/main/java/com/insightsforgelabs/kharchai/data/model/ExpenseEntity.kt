package com.insightsforgelabs.kharchai.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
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
    val isDraft: Boolean = false,
    @ColumnInfo(defaultValue = "")
    val smsHash: String = "", // SHA-256 of sender+body — bulletproof dedupe across SMS + notification paths
    @ColumnInfo(defaultValue = "EXPENSE")
    val txnType: String = "EXPENSE", // EXPENSE, INCOME, REFUND, TRANSFER
    @ColumnInfo(defaultValue = "UNKNOWN")
    val paymentMode: String = "UNKNOWN", // UPI, CREDIT_CARD, DEBIT_CARD, NEFT, IMPS, ATM, NETBANKING, UNKNOWN
    @ColumnInfo(defaultValue = "DEBIT")
    val direction: String = "DEBIT",
    val accountId: Long? = null
)
