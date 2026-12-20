package com.insightsforgelabs.kharchai.domain.briefing

import kotlinx.serialization.json.Json

fun interface BriefingLlmClient {
    suspend fun narrate(systemPrompt: String, ledgerJson: String): String
}

data class CachedBriefing(val dataRevision: Long, val narrative: String)

interface BriefingCache {
    suspend fun read(): CachedBriefing?
    suspend fun write(briefing: CachedBriefing)
}

class InMemoryBriefingCache : BriefingCache {
    private var value: CachedBriefing? = null
    override suspend fun read(): CachedBriefing? = value
    override suspend fun write(briefing: CachedBriefing) {
        value = briefing
    }
}

enum class BriefingSource { LLM, FALLBACK, CACHED }

data class BriefingResult(
    val text: String,
    val source: BriefingSource,
    val generated: Boolean
)

class FinancialBriefingService(
    private val llmClient: BriefingLlmClient,
    private val cache: BriefingCache,
    private val json: Json = Json
) {
    suspend fun generateBriefingIfNeeded(
        ledgerJson: String,
        forceRefresh: Boolean
    ): BriefingResult {
        val ledger = json.decodeFromString(FinancialLedger.serializer(), ledgerJson)
        val cached = cache.read()
        val hasNewTransactions = ledger.dataRevision > (cached?.dataRevision ?: 0L)

        if (!forceRefresh && !hasNewTransactions) {
            return if (cached != null) {
                BriefingResult(cached.narrative, BriefingSource.CACHED, generated = false)
            } else {
                BriefingResult(
                    ExactFallbackBriefing.render(),
                    BriefingSource.FALLBACK,
                    generated = false
                )
            }
        }

        val fallback = ExactFallbackBriefing.render()
        val narrative = try {
            llmClient.narrate(RuntimeSystemPrompt.TEXT, ledgerJson).trim().ifBlank { fallback }
        } catch (_: Exception) {
            fallback
        }
        val source = if (narrative == fallback) BriefingSource.FALLBACK else BriefingSource.LLM
        cache.write(CachedBriefing(ledger.dataRevision, narrative))
        return BriefingResult(narrative, source, generated = true)
    }
}

object ExactFallbackBriefing {
    fun render(): String =
        "A detailed briefing needs the AI service. Your transaction rows remain saved on this device."
}
