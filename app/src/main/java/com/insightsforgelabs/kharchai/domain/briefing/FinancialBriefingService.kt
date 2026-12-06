package com.insightsforgelabs.kharchai.domain.briefing

import kotlinx.serialization.json.Json

fun interface BriefingLlmClient {
    suspend fun narrate(systemPrompt: String, precomputedSummaryJson: String): String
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
    /**
     * The injected LLM receives only summaryJson. Raw transactions never enter this boundary.
     */
    suspend fun generateBriefingIfNeeded(
        summaryJson: String,
        forceRefresh: Boolean
    ): BriefingResult {
        val summary = json.decodeFromString(PrecomputedSummary.serializer(), summaryJson)
        val cached = cache.read()
        val hasNewTransactions = summary.dataRevision > (cached?.dataRevision ?: 0L)

        if (!forceRefresh && !hasNewTransactions) {
            return if (cached != null) {
                BriefingResult(cached.narrative, BriefingSource.CACHED, generated = false)
            } else {
                BriefingResult(
                    ExactFallbackBriefing.render(summary),
                    BriefingSource.FALLBACK,
                    generated = false
                )
            }
        }

        val narrative = try {
            llmClient.narrate(RuntimeSystemPrompt.TEXT, summaryJson).trim()
                .ifBlank { ExactFallbackBriefing.render(summary) }
        } catch (_: Exception) {
            ExactFallbackBriefing.render(summary)
        }
        val source = if (narrative == ExactFallbackBriefing.render(summary)) {
            BriefingSource.FALLBACK
        } else {
            BriefingSource.LLM
        }
        cache.write(CachedBriefing(summary.dataRevision, narrative))
        return BriefingResult(narrative, source, generated = true)
    }
}

object ExactFallbackBriefing {
    fun render(summary: PrecomputedSummary): String {
        val bullets = mutableListOf<String>()
        val spendComparison = if (
            summary.previous.totalSpendMinor == 0L ||
            summary.comparison.spend.percentageDisplay == null
        ) {
            "there is no prior baseline"
        } else {
            "previous spend was ${summary.previous.totalSpendDisplay} and the change was " +
                "${summary.comparison.spend.percentageDisplay}"
        }
        bullets += "Overall spend was ${summary.current.totalSpendDisplay}; $spendComparison."

        val category = summary.topCategories.firstOrNull()
        val merchant = summary.topMerchants.firstOrNull()
        bullets += when {
            category != null && merchant != null ->
                "The biggest spending drivers were ${category.name} at ${category.spendDisplay} " +
                    "and ${merchant.merchantLabel} at ${merchant.spendDisplay}."
            category != null ->
                "The biggest spending category was ${category.name} at ${category.spendDisplay}."
            merchant != null ->
                "The biggest spending merchant was ${merchant.merchantLabel} at ${merchant.spendDisplay}."
            else -> "No successful spending categories or merchants are present in this period."
        }

        if (summary.anomalies.isNotEmpty()) {
            bullets += summary.anomalies.joinToString(
                prefix = "Flagged spending spikes: ",
                postfix = ".",
                separator = "; "
            ) {
                "${it.name} at ${it.currentSpendDisplay}, versus a trailing four-period average " +
                    "of ${it.trailingFourPeriodAverageDisplay} (${it.observedMultiple})"
            }
        }

        bullets += "Income was ${summary.current.totalIncomeDisplay} and net cash flow was " +
            "${summary.current.netCashFlowDisplay}."
        return bullets.joinToString("\n") { "- $it" }
    }
}
