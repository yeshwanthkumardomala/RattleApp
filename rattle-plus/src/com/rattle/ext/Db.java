package com.rattle.ext;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Access to the original Room DB (expenses/wallets/budgets) + Rattle+'s own rattle_ext.db. */
public final class Db {
    private static SQLiteDatabase main;
    private static ExtHelper ext;

    public static synchronized SQLiteDatabase main(Context c) {
        if (main == null || !main.isOpen()) {
            File f = c.getApplicationContext().getDatabasePath("rattle_database");
            if (!f.exists()) return null;
            main = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READWRITE | SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING);
        }
        return main;
    }

    public static synchronized SQLiteDatabase ext(Context c) {
        if (ext == null) ext = new ExtHelper(c.getApplicationContext());
        return ext.getWritableDatabase();
    }

    static final class ExtHelper extends SQLiteOpenHelper {
        ExtHelper(Context c) { super(c, "rattle_ext.db", null, 1); }
        @Override public void onCreate(SQLiteDatabase d) {
            d.execSQL("CREATE TABLE meta(expense_id INTEGER PRIMARY KEY, uuid TEXT UNIQUE, trip TEXT, receipt TEXT, split TEXT, updated_at INTEGER NOT NULL DEFAULT 0)");
            d.execSQL("CREATE TABLE income(id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT UNIQUE, amount REAL NOT NULL, wallet_id INTEGER, note TEXT, ts INTEGER NOT NULL, updated_at INTEGER NOT NULL)");
            d.execSQL("CREATE TABLE transfers(id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT UNIQUE, from_wallet INTEGER, to_wallet INTEGER, amount REAL, ts INTEGER, note TEXT, updated_at INTEGER NOT NULL)");
            d.execSQL("CREATE TABLE reminders(id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT UNIQUE, name TEXT NOT NULL, amount REAL, category TEXT, wallet_id INTEGER, day INTEGER NOT NULL, last_paid TEXT, updated_at INTEGER NOT NULL)");
            d.execSQL("CREATE TABLE tombstones(uuid TEXT PRIMARY KEY, kind TEXT, deleted_at INTEGER)");
            d.execSQL("CREATE TABLE alerts_seen(key TEXT PRIMARY KEY)");
        }
        @Override public void onUpgrade(SQLiteDatabase d, int o, int n) {}
    }

    // ---------- model ----------
    public static final class Expense {
        public long id, walletId, ts, updatedAt;
        public double amount;
        public String category = "OTHER", merchant, note, source = "MANUAL", currency = "₹", walletName, uuid, trip, receipt, split, extId;
        public String label() {
            if (merchant != null && !merchant.isEmpty()) return merchant;
            if (note != null && !note.isEmpty()) return note;
            return Cat.label(category);
        }
    }

    public static final class Wallet { public long id; public String name, type; public double opening, current; public boolean isDefault; }

    // ---------- queries ----------
    public static List<Expense> expenses(Context c, long from, long to) {
        List<Expense> out = new ArrayList<>();
        SQLiteDatabase d = main(c); if (d == null) return out;
        Cursor q = d.rawQuery("SELECT e.id,e.amount,e.category,e.wallet_id,e.merchant,e.note,e.timestamp,e.updated_at,e.source,e.currency,w.name,e.external_transaction_id FROM expenses e LEFT JOIN wallets w ON w.id=e.wallet_id WHERE e.timestamp>=? AND e.timestamp<? ORDER BY e.timestamp DESC",
                new String[]{"" + from, "" + to});
        while (q.moveToNext()) {
            Expense e = new Expense();
            e.id = q.getLong(0); e.amount = q.getDouble(1); e.category = q.getString(2); e.walletId = q.getLong(3);
            e.merchant = q.getString(4); e.note = q.getString(5); e.ts = q.getLong(6); e.updatedAt = q.getLong(7);
            e.source = q.getString(8); e.currency = q.getString(9); e.walletName = q.getString(10); e.extId = q.getString(11);
            out.add(e);
        }
        q.close();
        attachMeta(c, out);
        return out;
    }

    public static List<Expense> allExpenses(Context c) { return expenses(c, 0, Long.MAX_VALUE); }

    static void attachMeta(Context c, List<Expense> list) {
        SQLiteDatabase x = ext(c);
        for (Expense e : list) {
            Cursor m = x.rawQuery("SELECT uuid,trip,receipt,split,updated_at FROM meta WHERE expense_id=?", new String[]{"" + e.id});
            if (m.moveToFirst()) { e.uuid = m.getString(0); e.trip = m.getString(1); e.receipt = m.getString(2); e.split = m.getString(3); e.updatedAt = Math.max(e.updatedAt, m.getLong(4)); }
            m.close();
            if (e.uuid == null) { e.uuid = UUID.randomUUID().toString(); saveMeta(c, e); }
        }
    }

    public static void saveMeta(Context c, Expense e) {
        ContentValues v = new ContentValues();
        v.put("expense_id", e.id); v.put("uuid", e.uuid); v.put("trip", e.trip); v.put("receipt", e.receipt); v.put("split", e.split);
        v.put("updated_at", e.updatedAt);
        ext(c).insertWithOnConflict("meta", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public static List<Wallet> wallets(Context c) {
        List<Wallet> out = new ArrayList<>();
        SQLiteDatabase d = main(c); if (d == null) return out;
        Cursor q = d.rawQuery("SELECT id,name,type,opening_balance,current_balance,is_default FROM wallets WHERE is_archived=0 ORDER BY is_default DESC,name", null);
        while (q.moveToNext()) {
            Wallet w = new Wallet(); w.id = q.getLong(0); w.name = q.getString(1); w.type = q.getString(2);
            w.opening = q.getDouble(3); w.current = q.getDouble(4); w.isDefault = q.getInt(5) == 1; out.add(w);
        }
        q.close();
        return out;
    }

    public static long defaultWalletId(Context c) {
        List<Wallet> w = wallets(c);
        return w.isEmpty() ? 1 : w.get(0).id;
    }

    public static long cashWalletId(Context c) {
        for (Wallet w : wallets(c)) if ("CASH".equalsIgnoreCase(w.type) || w.name.toLowerCase().contains("cash")) return w.id;
        return -1;
    }

    /** Insert or update an expense in the original ledger. Returns id. */
    public static long upsertExpense(Context c, Expense e) { return upsertExpense(c, e, true); }

    /** stamp=false keeps e.updatedAt (used when applying synced/restored data, avoids ping-pong). */
    public static long upsertExpense(Context c, Expense e, boolean stamp) {
        SQLiteDatabase d = main(c);
        if (d == null) return -1;
        long now = stamp || e.updatedAt <= 0 ? System.currentTimeMillis() : e.updatedAt;
        ContentValues v = new ContentValues();
        v.put("amount", e.amount); v.put("currency", e.currency == null ? "₹" : e.currency);
        v.put("category", e.category == null ? "OTHER" : e.category); v.put("wallet_id", e.walletId > 0 ? e.walletId : defaultWalletId(c));
        v.put("merchant", e.merchant); v.put("note", e.note); v.put("timestamp", e.ts > 0 ? e.ts : now);
        v.put("updated_at", now); v.put("source", e.source == null ? "MANUAL" : e.source);
        v.put("is_synced", 0); v.putNull("sync_error");
        d.beginTransaction();
        try {
            if (e.id > 0) d.update("expenses", v, "id=?", new String[]{"" + e.id});
            else { v.put("created_at", now); if (e.extId != null) v.put("external_transaction_id", e.extId); e.id = d.insert("expenses", null, v); }
            recomputeBalances(d);
            d.setTransactionSuccessful();
        } finally { d.endTransaction(); }
        if (e.uuid == null) e.uuid = UUID.randomUUID().toString();
        e.updatedAt = now;
        saveMeta(c, e);
        if (stamp) Ext.dataChanged(c); else Ext.dirty = true;
        return e.id;
    }

    public static void deleteExpense(Context c, Expense e) {
        SQLiteDatabase d = main(c); if (d == null) return;
        d.beginTransaction();
        try { d.delete("expenses", "id=?", new String[]{"" + e.id}); recomputeBalances(d); d.setTransactionSuccessful(); }
        finally { d.endTransaction(); }
        SQLiteDatabase x = ext(c);
        x.delete("meta", "expense_id=?", new String[]{"" + e.id});
        if (e.uuid != null) {
            ContentValues t = new ContentValues(); t.put("uuid", e.uuid); t.put("kind", "expense"); t.put("deleted_at", System.currentTimeMillis());
            x.insertWithOnConflict("tombstones", null, t, SQLiteDatabase.CONFLICT_REPLACE);
        }
        if (e.receipt != null) new File(e.receipt).delete();
        Ext.dataChanged(c);
    }

    /** Same formula the app's own migration uses: current = opening - spent. */
    public static void recomputeBalances(SQLiteDatabase d) {
        d.execSQL("UPDATE wallets SET current_balance = opening_balance - (SELECT COALESCE(SUM(amount),0.0) FROM expenses WHERE expenses.wallet_id = wallets.id)");
    }

    public static void adjustOpening(Context c, long walletId, double delta) {
        SQLiteDatabase d = main(c); if (d == null) return;
        d.execSQL("UPDATE wallets SET opening_balance = opening_balance + ? WHERE id=?", new Object[]{delta, walletId});
        recomputeBalances(d);
    }

    public static double budgetFor(Context c, String category) {
        SQLiteDatabase d = main(c); if (d == null) return 0;
        Cursor q = category == null
                ? d.rawQuery("SELECT monthly_limit FROM budgets WHERE category IS NULL OR category='' LIMIT 1", null)
                : d.rawQuery("SELECT monthly_limit FROM budgets WHERE category=? LIMIT 1", new String[]{category});
        double v = q.moveToFirst() ? q.getDouble(0) : 0;
        q.close();
        return v;
    }

    public static double sumBetween(Context c, long from, long to) {
        SQLiteDatabase d = main(c); if (d == null) return 0;
        Cursor q = d.rawQuery("SELECT COALESCE(SUM(amount),0) FROM expenses WHERE timestamp>=? AND timestamp<?", new String[]{"" + from, "" + to});
        double v = q.moveToFirst() ? q.getDouble(0) : 0; q.close(); return v;
    }

    // ---------- income ----------
    public static final class Income { public long id, walletId, ts, updatedAt; public double amount; public String note, uuid; }

    public static List<Income> incomes(Context c, long from, long to) {
        List<Income> out = new ArrayList<>();
        Cursor q = ext(c).rawQuery("SELECT id,uuid,amount,wallet_id,note,ts,updated_at FROM income WHERE ts>=? AND ts<? ORDER BY ts DESC", new String[]{"" + from, "" + to});
        while (q.moveToNext()) { Income i = new Income(); i.id = q.getLong(0); i.uuid = q.getString(1); i.amount = q.getDouble(2); i.walletId = q.getLong(3); i.note = q.getString(4); i.ts = q.getLong(5); i.updatedAt = q.getLong(6); out.add(i); }
        q.close();
        return out;
    }

    public static void saveIncome(Context c, Income i) {
        ContentValues v = new ContentValues();
        if (i.uuid == null) i.uuid = UUID.randomUUID().toString();
        i.updatedAt = System.currentTimeMillis();
        v.put("uuid", i.uuid); v.put("amount", i.amount); v.put("wallet_id", i.walletId); v.put("note", i.note); v.put("ts", i.ts > 0 ? i.ts : i.updatedAt); v.put("updated_at", i.updatedAt);
        if (i.id > 0) ext(c).update("income", v, "id=?", new String[]{"" + i.id}); else i.id = ext(c).insert("income", null, v);
        Ext.dataChanged(c);
    }

    public static void deleteIncome(Context c, Income i) {
        ext(c).delete("income", "id=?", new String[]{"" + i.id});
        ContentValues t = new ContentValues(); t.put("uuid", i.uuid); t.put("kind", "income"); t.put("deleted_at", System.currentTimeMillis());
        ext(c).insertWithOnConflict("tombstones", null, t, SQLiteDatabase.CONFLICT_REPLACE);
        Ext.dataChanged(c);
    }

    public static boolean tableExists(SQLiteDatabase d, String t) {
        if (d == null) return false;
        Cursor q = d.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?", new String[]{t});
        boolean b = q.moveToFirst(); q.close(); return b;
    }
}
