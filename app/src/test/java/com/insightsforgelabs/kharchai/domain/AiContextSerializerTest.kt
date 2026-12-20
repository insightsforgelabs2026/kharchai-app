package com.insightsforgelabs.kharchai.domain

import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.FailedPaymentEventEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class AiContextSerializerTest {
    @Test
    fun `online context retains every expense row and column including drafts and duplicates`() {
        val first = expense(id = 1, draft = false)
        val second = expense(id = 2, draft = true)
        val encoded = AiContextSerializer.serialize(
            expenses = listOf(first, second),
            upcomingPayments = listOf(
                UpcomingPaymentEntity(id = 3, amountPaise = 12_500, expectedDate = 2_000, merchant = "Merchant")
            ),
            failedPaymentEvents = listOf(
                FailedPaymentEventEntity(id = 4, amountPaise = 12_500, merchant = "Merchant", resolvedAt = 3_000)
            )
        )
        val root = Json.parseToJsonElement(encoded).jsonObject
        val transactions = root.getValue("transactions").jsonArray

        assertEquals(2, transactions.size)
        assertEquals(false, transactions[0].jsonObject.getValue("isDraft").jsonPrimitive.boolean)
        assertEquals(true, transactions[1].jsonObject.getValue("isDraft").jsonPrimitive.boolean)
        assertEquals(setOf("1", "2"), transactions.map {
            it.jsonObject.getValue("id").jsonPrimitive.content
        }.toSet())
        assertEquals(
            setOf(
                "id", "amountPaise", "category", "note", "source", "occurredAt", "profileId",
                "isDraft", "smsHash", "txnType", "paymentMode", "direction", "accountId"
            ),
            transactions[0].jsonObject.keys
        )
        assertEquals(12_500, transactions[0].jsonObject.getValue("amountPaise").jsonPrimitive.content.toLong())
        assertEquals(12_500, transactions[1].jsonObject.getValue("amountPaise").jsonPrimitive.content.toLong())
        assertEquals(1, root.getValue("upcoming_payments").jsonArray.size)
        assertEquals(1, root.getValue("failed_payment_events").jsonArray.size)
        assertEquals(
            "3000",
            root.getValue("failed_payment_events").jsonArray[0].jsonObject
                .getValue("resolvedAt").jsonPrimitive.content
        )
    }

    private fun expense(id: Long, draft: Boolean) = ExpenseEntity(
        id = id,
        amountPaise = 12_500,
        category = "Food",
        note = "Same note",
        source = "import",
        occurredAt = 1_000,
        profileId = 1,
        isDraft = draft,
        smsHash = "hash-$id",
        txnType = "EXPENSE",
        paymentMode = "UPI",
        direction = "DEBIT",
        accountId = 9
    )
}
