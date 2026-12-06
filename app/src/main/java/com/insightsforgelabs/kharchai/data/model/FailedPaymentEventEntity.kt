package com.insightsforgelabs.kharchai.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "failed_payment_events")
data class FailedPaymentEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amountPaise: Long,
    val merchant: String,
    val accountId: Long? = null,
    val ts: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null,
    val sourceHash: String = ""
)
