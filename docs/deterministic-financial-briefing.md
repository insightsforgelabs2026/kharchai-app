# Deterministic financial briefing pipeline

## Data flow

`financial_transactions` → parameterized Room SQL → typed integer rows → deterministic Kotlin aggregation → compact `precomputed_summary` JSON → revision gate → optional LLM narration.

The LLM is never given raw transactions and never calculates metrics. If it is unavailable, `ExactFallbackBriefing` renders the same precomputed display values.

## Files

- `app/src/main/java/com/insightsforgelabs/kharchai/data/model/FinancialTransactionEntity.kt` — exact Room ledger model.
- `app/src/main/java/com/insightsforgelabs/kharchai/data/dao/FinancialAggregationDao.kt` — parameterized current/previous/trailing aggregation and revision queries.
- `app/src/main/java/com/insightsforgelabs/kharchai/domain/briefing/PrecomputedSummary.kt` — strictly serializable payload models.
- `app/src/main/java/com/insightsforgelabs/kharchai/domain/briefing/DeterministicFinancialAggregator.kt` — all totals, deltas, percentages, rankings, and anomalies.
- `app/src/main/java/com/insightsforgelabs/kharchai/domain/briefing/RuntimeSystemPrompt.kt` — LLM system contract.
- `app/src/main/java/com/insightsforgelabs/kharchai/domain/briefing/FinancialBriefingService.kt` — `generateBriefingIfNeeded`, cache gate, injected LLM boundary, and fallback.
- `docs/financial_aggregation.sql` — standalone SQLite DDL and executable queries.
- `docs/precomputed_summary.schema.json` — strict JSON Schema, with `additionalProperties: false` throughout.

## Usage

```kotlin
val request = AggregationRequest(
    current = DateRange(currentStartTs, currentEndTs),
    previous = DateRange(previousStartTs, previousEndTs),
    trailing = listOf(trail1, trail2, trail3, trail4)
)

val summaryJson = DeterministicFinancialAggregator(financialAggregationDao).buildJson(request)
val briefing = FinancialBriefingService(llmClient, persistentBriefingCache)
    .generateBriefingIfNeeded(summaryJson, forceRefresh = false)
```

`BriefingLlmClient` is injected by the host app. The production cache should persist `CachedBriefing` locally; `InMemoryBriefingCache` is provided for tests and non-persistent use.

## Deterministic rules

- Period bounds are inclusive. Only `SUCCESS` rows participate; `Internal Transfer` is excluded.
- `DEBIT` contributes to spend; `CREDIT` contributes to income. Net cash flow is income minus spend.
- Amounts and counts stay as `Long` minor units/integers. Division uses `BigDecimal`, never `Double` or `Float`.
- Percentage change is `(current - previous) / previous * 100`, half-up to one decimal. A zero previous value yields `null`.
- Top-three ordering is descending spend, then ascending display name for deterministic ties.
- Missing trailing periods contribute zero to the four-period mean. No trailing baseline means no anomaly. Threshold comparison uses the exact integer-equivalent rational test `8 * current > 3 * trailing total`.
- Raw private merchant names never enter JSON. Identifier-like, email-like, blank, or explicitly private merchant labels become `Private merchant`.

## Integration boundary

This module intentionally does not modify or register itself in KharchAI's existing v4 database. The host must create the `financial_transactions` table using `docs/financial_aggregation.sql` during its next schema migration, then expose `FinancialAggregationDao` from that database. This prevents existing expense, refund, draft, and transfer semantics from being silently reinterpreted.
