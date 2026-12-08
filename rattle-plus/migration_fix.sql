DELETE FROM budgets WHERE category IS NOT NULL AND id NOT IN (SELECT MAX(id) FROM budgets WHERE category IS NOT NULL GROUP BY category)
CREATE UNIQUE INDEX IF NOT EXISTS index_budgets_category ON budgets(category)
CREATE TABLE IF NOT EXISTS `pending_transactions_fix` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amount` REAL NOT NULL, `currency` TEXT NOT NULL DEFAULT '₹', `merchant` TEXT NOT NULL, `category` TEXT NOT NULL, `bank_name` TEXT NOT NULL, `account_last4` TEXT, `timestamp` INTEGER NOT NULL, `raw_sms` TEXT NOT NULL, `source` TEXT NOT NULL DEFAULT 'SMS', `external_transaction_id` TEXT, `fingerprint` TEXT, `confidence` REAL NOT NULL DEFAULT 1.0, `status` TEXT NOT NULL DEFAULT 'PENDING', `is_credit` INTEGER NOT NULL DEFAULT 0, `is_handled` INTEGER NOT NULL DEFAULT 0)
INSERT INTO pending_transactions_fix (id, amount, currency, merchant, category, bank_name, account_last4, timestamp, raw_sms, source, external_transaction_id, fingerprint, confidence, status, is_credit, is_handled) SELECT id, amount, currency, merchant, category, bank_name, account_last4, timestamp, raw_sms, source, external_transaction_id, fingerprint, confidence, status, is_credit, is_handled FROM pending_transactions
DROP TABLE pending_transactions
ALTER TABLE pending_transactions_fix RENAME TO pending_transactions
CREATE INDEX IF NOT EXISTS index_pending_transactions_fingerprint ON pending_transactions(fingerprint)
CREATE INDEX IF NOT EXISTS index_pending_transactions_status ON pending_transactions(status)
