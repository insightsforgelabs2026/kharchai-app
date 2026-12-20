# Row-level financial briefing pipeline

## Data flow

`financial_transactions` → unfiltered Room row query → typed ledger entities → complete `financial_ledger` JSON → revision gate → optional LLM analysis and narration.

The app does not calculate totals, rankings, comparisons, or anomalies for this pipeline. The LLM receives every row and every stored column, including rows with repeated amounts or merchants. If it is unavailable, `ExactFallbackBriefing` returns a fixed offline message without deriving financial metrics.

## Files

- `app/src/main/java/com/insightsforgelabs/kharchai/data/model/FinancialTransactionEntity.kt` — serializable Room ledger model containing every transaction column.
- `app/src/main/java/com/insightsforgelabs/kharchai/data/dao/FinancialTransactionDao.kt` — unfiltered row and revision queries.
- `app/src/main/java/com/insightsforgelabs/kharchai/domain/briefing/FinancialLedger.kt` — strictly serializable row-level payload models.
- `app/src/main/java/com/insightsforgelabs/kharchai/domain/briefing/FinancialLedgerSerializer.kt` — complete ledger JSON serialization without aggregation.
- `app/src/main/java/com/insightsforgelabs/kharchai/domain/briefing/RuntimeSystemPrompt.kt` — LLM row-level analysis contract.
- `app/src/main/java/com/insightsforgelabs/kharchai/domain/briefing/FinancialBriefingService.kt` — revision gate, injected LLM boundary, and offline fallback.
- `docs/financial_ledger.sql` — standalone SQLite DDL and row-level queries.
- `docs/financial_ledger.schema.json` — strict JSON Schema, with `additionalProperties: false` throughout.

## Usage

```kotlin
val ledgerJson = FinancialLedgerSerializer(financialTransactionDao).buildJson()
val briefing = FinancialBriefingService(llmClient, persistentBriefingCache)
    .generateBriefingIfNeeded(ledgerJson, forceRefresh = false)
```

`BriefingLlmClient` is injected by the host app. The production cache should persist `CachedBriefing` locally; `InMemoryBriefingCache` is provided for tests and non-persistent use.

## Data contract

- Every ledger row is serialized independently in ascending `occurred_at_ts, id` order.
- No status, category, direction, or privacy flag causes a row or column to be omitted.
- Repeated values remain separate records when row IDs differ.
- Amounts remain integer minor units. The currency object supplies the code, symbol, and minor unit for AI-side calculations.
- The complete payload can contain private merchant names and other ledger fields. Send it only through the explicitly enabled AI path.

## Integration boundary

This module is not registered in KharchAI's existing expense database. The host must create the `financial_transactions` table using `docs/financial_ledger.sql` during its next schema migration, then expose `FinancialTransactionDao` from that database. The active online AI path separately uses `AiContextSerializer` to send complete expense, upcoming-payment, and failed-payment rows.
