package com.insightsforgelabs.kharchai.domain.briefing

import com.insightsforgelabs.kharchai.data.dao.FinancialTransactionDao
import com.insightsforgelabs.kharchai.data.model.FinancialTransactionEntity
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class FinancialLedgerSerializerTest {
    @Test
    fun `every row and every column is serialized without aggregation or filtering`() = runTest {
        val rows = listOf(
            row(id = 1, status = "SUCCESS", category = "Food"),
            row(id = 2, status = "PENDING", category = "Internal Transfer")
        )
        val encoded = FinancialLedgerSerializer(FakeDao(rows)).buildJson()
        val root = Json.parseToJsonElement(encoded).jsonObject
        val transactions = root.getValue("transactions").jsonArray

        assertEquals("2.0", root.getValue("schema_version").jsonPrimitive.content)
        assertEquals(2, transactions.size)
        assertEquals(setOf("1", "2"), transactions.map {
            it.jsonObject.getValue("id").jsonPrimitive.content
        }.toSet())
        assertEquals(setOf("SUCCESS", "PENDING"), transactions.map {
            it.jsonObject.getValue("status").jsonPrimitive.content
        }.toSet())
        transactions.forEach { transaction ->
            assertEquals(
                setOf(
                    "id", "occurred_at_ts", "updated_at_ts", "revision", "status", "direction",
                    "amount_minor", "tier1_category", "tier2_category", "tier3_subcategory",
                    "merchant_name", "merchant_is_private"
                ),
                transaction.jsonObject.keys
            )
        }

        val decoded = Json.decodeFromString(FinancialLedger.serializer(), encoded)
        assertEquals(rows, decoded.transactions)
        assertEquals(2L, decoded.dataRevision)
    }

    private class FakeDao(
        private val rows: List<FinancialTransactionEntity>
    ) : FinancialTransactionDao {
        override suspend fun readAll(): List<FinancialTransactionEntity> = rows
        override suspend fun latestRevision(): Long = rows.maxOfOrNull { it.revision } ?: 0L
    }

    companion object {
        fun row(id: Long, status: String, category: String) = FinancialTransactionEntity(
            id = id,
            occurredAtTs = 1_000L + id,
            updatedAtTs = 2_000L + id,
            revision = id,
            status = status,
            direction = "DEBIT",
            amountMinor = 12_500L,
            tier1Category = category,
            tier2Category = "Daily",
            tier3Subcategory = "General",
            merchantName = "Same Merchant",
            merchantIsPrivate = id == 2L
        )
    }
}
