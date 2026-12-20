package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.FailedPaymentEventEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object AiContextSerializer {
    private val json = Json { encodeDefaults = true }

    fun serialize(
        expenses: List<ExpenseEntity>,
        upcomingPayments: List<UpcomingPaymentEntity>,
        failedPaymentEvents: List<FailedPaymentEventEntity>
    ): String = buildJsonObject {
        put("schema_version", "2.0")
        put("transactions", json.encodeToJsonElement(ListSerializer(ExpenseEntity.serializer()), expenses))
        put(
            "upcoming_payments",
            json.encodeToJsonElement(ListSerializer(UpcomingPaymentEntity.serializer()), upcomingPayments)
        )
        put(
            "failed_payment_events",
            json.encodeToJsonElement(ListSerializer(FailedPaymentEventEntity.serializer()), failedPaymentEvents)
        )
    }.toString()
}
