package com.insightsforgelabs.kharchai.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class UpcomingSource { SMS, TREND }
enum class UpcomingState { ACTIVE, INACTIVE, COMPLETED, CANCELLED }

@Serializable
@Entity(tableName = "upcoming_payments")
data class UpcomingPaymentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amountPaise: Long,
    val expectedDate: Long,      // epoch millis
    val merchant: String,
    val accountId: Long? = null,
    val source: String = UpcomingSource.SMS.name, // SMS/TREND
    val state: String = UpcomingState.ACTIVE.name, // ACTIVE/INACTIVE/COMPLETED/CANCELLED
    val sourceHash: String = "", // dedupe hash for SMS-sourced entries
    val createdAt: Long = System.currentTimeMillis(),
    val clearedAt: Long? = null,
    val nextExpectedDate: Long? = null, // rolled forward after auto-clear
    val missedCycles: Int = 0
)
