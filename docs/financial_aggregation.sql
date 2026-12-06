PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS financial_transactions (
    id INTEGER PRIMARY KEY,
    occurred_at_ts INTEGER NOT NULL,
    updated_at_ts INTEGER NOT NULL,
    revision INTEGER NOT NULL UNIQUE,
    status TEXT NOT NULL CHECK (status IN ('PENDING', 'SUCCESS', 'FAILED', 'CANCELLED')),
    direction TEXT NOT NULL CHECK (direction IN ('DEBIT', 'CREDIT')),
    amount_minor INTEGER NOT NULL CHECK (amount_minor >= 0),
    tier1_category TEXT NOT NULL,
    tier2_category TEXT NOT NULL,
    tier3_subcategory TEXT NOT NULL,
    merchant_name TEXT NOT NULL,
    merchant_is_private INTEGER NOT NULL DEFAULT 0 CHECK (merchant_is_private IN (0, 1))
);

CREATE INDEX IF NOT EXISTS financial_transactions_period_category
    ON financial_transactions(status, tier1_category, occurred_at_ts);
CREATE INDEX IF NOT EXISTS financial_transactions_period_merchant
    ON financial_transactions(merchant_name, occurred_at_ts);

-- Integer-only, parameterized aggregation for current, previous, and four trailing periods.
WITH period_bounds(period, start_ts, end_ts) AS (
    SELECT 'current', :startTs, :endTs
    UNION ALL SELECT 'previous', :prevStartTs, :prevEndTs
    UNION ALL SELECT 'trail1', :trail1StartTs, :trail1EndTs
    UNION ALL SELECT 'trail2', :trail2StartTs, :trail2EndTs
    UNION ALL SELECT 'trail3', :trail3StartTs, :trail3EndTs
    UNION ALL SELECT 'trail4', :trail4StartTs, :trail4EndTs
)
SELECT
    p.period AS period,
    t.tier1_category AS tier1Category,
    t.tier2_category AS tier2Category,
    t.tier3_subcategory AS tier3Subcategory,
    t.merchant_name AS merchantName,
    t.merchant_is_private AS merchantIsPrivate,
    SUM(CASE WHEN t.direction = 'DEBIT' THEN t.amount_minor ELSE 0 END) AS spendMinor,
    SUM(CASE WHEN t.direction = 'CREDIT' THEN t.amount_minor ELSE 0 END) AS incomeMinor,
    COUNT(*) AS transactionCount,
    SUM(CASE WHEN t.direction = 'DEBIT' THEN 1 ELSE 0 END) AS spendTransactionCount,
    SUM(CASE WHEN t.direction = 'CREDIT' THEN 1 ELSE 0 END) AS incomeTransactionCount
FROM period_bounds AS p
INNER JOIN financial_transactions AS t
    ON t.occurred_at_ts BETWEEN p.start_ts AND p.end_ts
WHERE t.status = 'SUCCESS'
  AND t.tier1_category != 'Internal Transfer'
  AND t.direction IN ('DEBIT', 'CREDIT')
GROUP BY
    p.period,
    t.tier1_category,
    t.tier2_category,
    t.tier3_subcategory,
    t.merchant_name,
    t.merchant_is_private;

-- Monotonic ledger revision used to suppress unnecessary LLM calls.
SELECT COALESCE(MAX(revision), 0)
FROM financial_transactions
WHERE status = 'SUCCESS'
  AND tier1_category != 'Internal Transfer';
