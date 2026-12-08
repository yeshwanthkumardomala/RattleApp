"""Replays Rattle's 4->5 migration (+ optional fix SQL) on a v2.1 DB and diffs it against the v5 schema Room validates."""
import shutil, sqlite3, sys

src, schema_file = sys.argv[1], sys.argv[2]
fix = sys.argv[3:]  # extra SQL statements to append to the migration

M45 = [
 "ALTER TABLE wallets ADD COLUMN type TEXT NOT NULL DEFAULT 'CASH'",
 "ALTER TABLE wallets ADD COLUMN opening_balance REAL NOT NULL DEFAULT 0.0",
 "ALTER TABLE wallets ADD COLUMN current_balance REAL NOT NULL DEFAULT 0.0",
 "ALTER TABLE wallets ADD COLUMN currency TEXT NOT NULL DEFAULT '₹'",
 "ALTER TABLE wallets ADD COLUMN is_archived INTEGER NOT NULL DEFAULT 0",
 """CREATE TABLE IF NOT EXISTS expenses_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, amount REAL NOT NULL, currency TEXT NOT NULL DEFAULT '₹', category TEXT NOT NULL, wallet_id INTEGER NOT NULL, merchant TEXT, note TEXT, timestamp INTEGER NOT NULL, created_at INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL DEFAULT 0, source TEXT NOT NULL DEFAULT 'MANUAL', external_transaction_id TEXT, fingerprint TEXT, is_synced INTEGER NOT NULL, sync_error TEXT, FOREIGN KEY(wallet_id) REFERENCES wallets(id) ON UPDATE NO ACTION ON DELETE RESTRICT)""",
 """INSERT INTO expenses_new (id, amount, currency, category, wallet_id, merchant, note, timestamp, created_at, updated_at, source, external_transaction_id, fingerprint, is_synced, sync_error) SELECT id, amount, '₹', category, wallet_id, NULL, note, timestamp, timestamp, timestamp, 'MANUAL', NULL, NULL, is_synced, sync_error FROM expenses""",
 "DROP TABLE expenses",
 "ALTER TABLE expenses_new RENAME TO expenses",
 "CREATE INDEX IF NOT EXISTS index_expenses_wallet_id ON expenses(wallet_id)",
 "CREATE INDEX IF NOT EXISTS index_expenses_timestamp ON expenses(timestamp)",
 "CREATE INDEX IF NOT EXISTS index_expenses_category ON expenses(category)",
 "CREATE INDEX IF NOT EXISTS index_expenses_is_synced ON expenses(is_synced)",
 "CREATE INDEX IF NOT EXISTS index_expenses_fingerprint ON expenses(fingerprint)",
 "CREATE INDEX IF NOT EXISTS index_expenses_external_transaction_id ON expenses(external_transaction_id)",
 "ALTER TABLE pending_transactions ADD COLUMN currency TEXT NOT NULL DEFAULT '₹'",
 "ALTER TABLE pending_transactions ADD COLUMN source TEXT NOT NULL DEFAULT 'SMS'",
 "ALTER TABLE pending_transactions ADD COLUMN external_transaction_id TEXT",
 "ALTER TABLE pending_transactions ADD COLUMN fingerprint TEXT",
 "ALTER TABLE pending_transactions ADD COLUMN confidence REAL NOT NULL DEFAULT 1.0",
 "ALTER TABLE pending_transactions ADD COLUMN status TEXT NOT NULL DEFAULT 'PENDING'",
 "CREATE INDEX IF NOT EXISTS index_pending_transactions_fingerprint ON pending_transactions(fingerprint)",
 "CREATE INDEX IF NOT EXISTS index_pending_transactions_status ON pending_transactions(status)",
 "UPDATE wallets SET current_balance = opening_balance - (SELECT COALESCE(SUM(amount), 0.0) FROM expenses WHERE expenses.wallet_id = wallets.id)",
]

def info(db, t):
    cols = sorted((r[1], r[2].upper(), r[3], r[5], r[4]) for r in db.execute(f"PRAGMA table_info(`{t}`)"))  # name,type,notnull,pk,default
    fks = sorted((r[2], r[3], r[4], r[5], r[6]) for r in db.execute(f"PRAGMA foreign_key_list(`{t}`)"))
    idx = []
    for r in db.execute(f"PRAGMA index_list(`{t}`)"):
        if r[1].startswith("sqlite_autoindex"): continue
        idx.append((r[1], r[2], tuple(c[2] for c in db.execute(f"PRAGMA index_info(`{r[1]}`)"))))
    return cols, fks, sorted(idx)

work = src + ".check"
shutil.copy(src, work)
db = sqlite3.connect(work)
for s in M45 + fix: db.execute(s)
db.commit()
exp = sqlite3.connect(":memory:")
for s in open(schema_file, encoding="utf-8").read().splitlines():
    if s.strip(): exp.execute(s)
tables = [r[0] for r in exp.execute("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'")]
bad = 0
for t in tables:
    a, b = info(exp, t), info(db, t)
    # Room only fails on a default when the entity declares one (expected non-null)
    ea_cols = {c[0]: c for c in a[0]}; fa_cols = {c[0]: c for c in b[0]}
    for n, c in ea_cols.items():
        f = fa_cols.get(n)
        if f is None or c[:4] != f[:4] or (c[4] is not None and str(c[4]).strip("'") != str(f[4]).strip("'")):
            bad += 1; print(f"MISMATCH {t}.column {n}\n  expected {c}\n  found    {f}")
    for name, ea, fa in zip(("foreign keys", "indices"), a[1:], b[1:]):
        if ea != fa:
            bad += 1
            print(f"MISMATCH {t}.{name}\n  expected {ea}\n  found    {fa}")
print("OK: schema matches" if not bad else f"{bad} mismatch(es)")
print("rows:", {t: db.execute(f"SELECT COUNT(*) FROM `{t}`").fetchone()[0] for t in ["expenses", "wallets", "budgets", "activities", "projects", "today_sessions", "pending_transactions"]})
