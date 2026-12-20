package com.insightsforgelabs.kharchai.domain.briefing

import com.insightsforgelabs.kharchai.data.model.FinancialTransactionEntity
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialBriefingServiceTest {
    private val json = Json

    @Test
    fun `llm receives unchanged row-level json only for new revisions or forced refresh`() = runTest {
        var calls = 0
        var receivedPrompt = ""
        var receivedJson = ""
        val service = FinancialBriefingService(
            llmClient = { prompt, ledgerJson ->
                calls++
                receivedPrompt = prompt
                receivedJson = ledgerJson
                "Narration $calls"
            },
            cache = InMemoryBriefingCache(),
            json = json
        )
        val revision1 = ledgerJson(1)
        val revision2 = ledgerJson(2)

        val first = service.generateBriefingIfNeeded(revision1, forceRefresh = false)
        val unchanged = service.generateBriefingIfNeeded(revision1, forceRefresh = false)
        val changed = service.generateBriefingIfNeeded(revision2, forceRefresh = false)
        val forced = service.generateBriefingIfNeeded(revision2, forceRefresh = true)

        assertEquals(3, calls)
        assertEquals(BriefingSource.LLM, first.source)
        assertEquals(BriefingSource.CACHED, unchanged.source)
        assertFalse(unchanged.generated)
        assertEquals("Narration 2", changed.text)
        assertEquals("Narration 3", forced.text)
        assertEquals(RuntimeSystemPrompt.TEXT, receivedPrompt)
        assertEquals(revision2, receivedJson)
        assertTrue(receivedJson.contains("Private merchant name"))
        assertTrue(receivedJson.contains("merchant_is_private"))
    }

    @Test
    fun `offline llm returns fallback without calculating aggregates`() = runTest {
        val service = FinancialBriefingService(
            llmClient = { _, _ -> throw IllegalStateException("offline") },
            cache = InMemoryBriefingCache(),
            json = json
        )
        val result = service.generateBriefingIfNeeded(ledgerJson(7), forceRefresh = false)

        assertEquals(BriefingSource.FALLBACK, result.source)
        assertEquals(ExactFallbackBriefing.render(), result.text)
        assertFalse(result.text.contains("125"))
        assertFalse(result.text.contains("total", ignoreCase = true))
    }

    @Test
    fun `empty unchanged ledger does not call llm`() = runTest {
        var calls = 0
        val service = FinancialBriefingService(
            llmClient = { _, _ -> calls++; "should not happen" },
            cache = InMemoryBriefingCache(),
            json = json
        )
        val result = service.generateBriefingIfNeeded(
            json.encodeToString(
                FinancialLedger.serializer(),
                FinancialLedger("2.0", 0, CurrencySpec("INR", "₹", 2), emptyList())
            ),
            forceRefresh = false
        )
        assertEquals(0, calls)
        assertFalse(result.generated)
        assertEquals(BriefingSource.FALLBACK, result.source)
    }

    private fun ledgerJson(revision: Long): String {
        val ledger = FinancialLedger(
            dataRevision = revision,
            currency = CurrencySpec("INR", "₹", 2),
            transactions = listOf(
                FinancialTransactionEntity(
                    id = 1,
                    occurredAtTs = 1_000,
                    updatedAtTs = 1_100,
                    revision = revision,
                    status = "SUCCESS",
                    direction = "DEBIT",
                    amountMinor = 12_500,
                    tier1Category = "Groceries",
                    tier2Category = "Daily",
                    tier3Subcategory = "General",
                    merchantName = "Private merchant name",
                    merchantIsPrivate = true
                )
            )
        )
        return json.encodeToString(FinancialLedger.serializer(), ledger)
    }
}
