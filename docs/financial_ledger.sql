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

SELECT * FROM financial_transactions ORDER BY occurred_at_ts, id;

SELECT COALESCE(MAX(revision), 0) FROM financial_transactions;
