package com.rattle.ext;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * One JSON format for backups, Google Drive sync and the PC web app.
 * Merge rule: last-writer-wins per record uuid (updated_at), deletions carried as tombstones.
 */
public final class Snapshot {
    public static JSONObject build(Context c) throws Exception {
        JSONObject o = new JSONObject();
        o.put("format", "rattle-snapshot"); o.put("version", 1);
        o.put("exported_at", System.currentTimeMillis());
        o.put("device", Build.MANUFACTURER + " " + Build.MODEL);
        o.put("device_id", deviceId(c));
        JSONArray w = new JSONArray();
        for (Db.Wallet x : Db.wallets(c)) w.put(new JSONObject().put("name", x.name).put("type", x.type).put("opening", x.opening).put("current", x.current).put("is_default", x.isDefault));
        o.put("wallets", w);
        JSONArray b = new JSONArray();
        SQLiteDatabase d = Db.main(c);
        if (d != null) {
            Cursor q = d.rawQuery("SELECT category, monthly_limit FROM budgets", null);
            while (q.moveToNext()) b.put(new JSONObject().put("category", q.isNull(0) ? JSONObject.NULL : q.getString(0)).put("limit", q.getDouble(1)));
            q.close();
        }
        o.put("budgets", b);
        JSONArray e = new JSONArray();
        for (Db.Expense x : Db.allExpenses(c))
            e.put(new JSONObject().put("uuid", x.uuid).put("amount", x.amount).put("currency", x.currency).put("category", x.category)
                    .put("wallet", x.walletName == null ? "" : x.walletName).put("merchant", nz(x.merchant)).put("note", nz(x.note))
                    .put("ts", x.ts).put("updated_at", x.updatedAt).put("source", nz(x.source)).put("trip", nz(x.trip)).put("split", nz(x.split)));
        o.put("expenses", e);
        JSONArray in = new JSONArray();
        for (Db.Income x : Db.incomes(c, 0, Long.MAX_VALUE))
            in.put(new JSONObject().put("uuid", x.uuid).put("amount", x.amount).put("wallet", walletName(c, x.walletId)).put("note", nz(x.note)).put("ts", x.ts).put("updated_at", x.updatedAt));
        o.put("income", in);
        JSONArray r = new JSONArray();
        Cursor q = Db.ext(c).rawQuery("SELECT uuid,name,amount,category,day,last_paid,updated_at FROM reminders", null);
        while (q.moveToNext()) r.put(new JSONObject().put("uuid", q.getString(0)).put("name", q.getString(1)).put("amount", q.getDouble(2)).put("category", q.getString(3)).put("day", q.getInt(4)).put("last_paid", nz(q.getString(5))).put("updated_at", q.getLong(6)));
        q.close();
        o.put("reminders", r);
        JSONArray t = new JSONArray();
        q = Db.ext(c).rawQuery("SELECT uuid,kind,deleted_at FROM tombstones", null);
        while (q.moveToNext()) t.put(new JSONObject().put("uuid", q.getString(0)).put("kind", q.getString(1)).put("deleted_at", q.getLong(2)));
        q.close();
        o.put("tombstones", t);
        return o;
    }

    static Object nz(String s) { return s == null ? "" : s; }
    static String str(JSONObject j, String k) { String s = j.optString(k, ""); return s.isEmpty() || "null".equals(s) ? null : s; }

    public static String deviceId(Context c) {
        String id = Ext.prefs(c).getString("device_id", null);
        if (id == null) { id = java.util.UUID.randomUUID().toString().substring(0, 8); Ext.prefs(c).edit().putString("device_id", id).apply(); }
        return id;
    }

    static String walletName(Context c, long id) { for (Db.Wallet w : Db.wallets(c)) if (w.id == id) return w.name; return ""; }

    static long walletId(Context c, String name, String type) {
        if (name == null || name.isEmpty()) return Db.defaultWalletId(c);
        for (Db.Wallet w : Db.wallets(c)) if (w.name.equalsIgnoreCase(name)) return w.id;
        SQLiteDatabase d = Db.main(c);
        ContentValues v = new ContentValues();
        v.put("name", name); v.put("type", type == null ? "CASH" : type); v.put("opening_balance", 0.0); v.put("current_balance", 0.0);
        v.put("currency", "₹"); v.put("color_hex", "#C5A059"); v.put("is_default", 0); v.put("is_archived", 0); v.put("created_at", System.currentTimeMillis());
        return d.insert("wallets", null, v);
    }

    /** Apply a remote/backup snapshot into local data. Returns number of changed records. */
    public static int merge(Context c, JSONObject s) throws Exception {
        int changed = 0;
        SQLiteDatabase x = Db.ext(c);
        // tombstones first
        Map<String, Long> tomb = new HashMap<>();
        Cursor tq = x.rawQuery("SELECT uuid,deleted_at FROM tombstones", null);
        while (tq.moveToNext()) tomb.put(tq.getString(0), tq.getLong(1));
        tq.close();
        JSONArray ts = s.optJSONArray("tombstones");
        Map<String, Db.Expense> local = new HashMap<>();
        for (Db.Expense e : Db.allExpenses(c)) local.put(e.uuid, e);
        if (ts != null) for (int i = 0; i < ts.length(); i++) {
            JSONObject t = ts.getJSONObject(i);
            String u = t.getString("uuid"); long at = t.getLong("deleted_at");
            Db.Expense le = local.get(u);
            if (le != null && le.updatedAt <= at) { Db.deleteExpense(c, le); local.remove(u); changed++; }
            if ("income".equals(t.optString("kind"))) {
                if (x.delete("income", "uuid=? AND updated_at<=?", new String[]{u, "" + at}) > 0) changed++;
            }
            if ("reminder".equals(t.optString("kind"))) x.delete("reminders", "uuid=? AND updated_at<=?", new String[]{u, "" + at});
            ContentValues v = new ContentValues(); v.put("uuid", u); v.put("kind", t.optString("kind")); v.put("deleted_at", at);
            x.insertWithOnConflict("tombstones", null, v, SQLiteDatabase.CONFLICT_IGNORE);
            tomb.put(u, at);
        }
        // wallets present remotely but not locally
        JSONArray ws = s.optJSONArray("wallets");
        if (ws != null) for (int i = 0; i < ws.length(); i++) { JSONObject w = ws.getJSONObject(i); walletId(c, w.optString("name"), w.optString("type")); }
        // budgets: fill only where missing locally
        JSONArray bs = s.optJSONArray("budgets");
        SQLiteDatabase d = Db.main(c);
        if (bs != null && d != null) for (int i = 0; i < bs.length(); i++) {
            JSONObject b = bs.getJSONObject(i);
            String cat = b.isNull("category") ? null : b.optString("category");
            if (Db.budgetFor(c, cat) > 0) continue;
            ContentValues v = new ContentValues(); if (cat == null) v.putNull("category"); else v.put("category", cat); v.put("monthly_limit", b.getDouble("limit"));
            d.insert("budgets", null, v);
        }
        // expenses
        JSONArray es = s.optJSONArray("expenses");
        if (es != null) for (int i = 0; i < es.length(); i++) {
            JSONObject j = es.getJSONObject(i);
            String u = j.getString("uuid"); long up = j.optLong("updated_at", 0);
            Long dead = tomb.get(u);
            if (dead != null && dead >= up) continue;
            Db.Expense le = local.get(u);
            if (le != null && le.updatedAt >= up) continue;
            Db.Expense e = le != null ? le : new Db.Expense();
            e.uuid = u; e.amount = j.getDouble("amount"); e.currency = j.optString("currency", "₹"); e.category = j.optString("category", "OTHER");
            e.walletId = walletId(c, j.optString("wallet"), null); e.merchant = str(j, "merchant"); e.note = str(j, "note");
            e.ts = j.getLong("ts"); e.updatedAt = up; e.source = j.optString("source", "SYNC"); e.trip = str(j, "trip"); e.split = str(j, "split");
            Db.upsertExpense(c, e, false);
            changed++;
        }
        // income
        JSONArray is = s.optJSONArray("income");
        if (is != null) for (int i = 0; i < is.length(); i++) {
            JSONObject j = is.getJSONObject(i);
            String u = j.getString("uuid"); long up = j.optLong("updated_at", 0);
            Long dead = tomb.get(u); if (dead != null && dead >= up) continue;
            Cursor q = x.rawQuery("SELECT updated_at FROM income WHERE uuid=?", new String[]{u});
            boolean exists = q.moveToFirst(); long lu = exists ? q.getLong(0) : 0; q.close();
            if (exists && lu >= up) continue;
            ContentValues v = new ContentValues();
            v.put("uuid", u); v.put("amount", j.getDouble("amount")); v.put("wallet_id", walletId(c, j.optString("wallet"), null));
            v.put("note", str(j, "note")); v.put("ts", j.getLong("ts")); v.put("updated_at", up);
            if (exists) x.update("income", v, "uuid=?", new String[]{u}); else x.insert("income", null, v);
            changed++;
        }
        // reminders
        JSONArray rs = s.optJSONArray("reminders");
        if (rs != null) for (int i = 0; i < rs.length(); i++) {
            JSONObject j = rs.getJSONObject(i);
            String u = j.getString("uuid"); long up = j.optLong("updated_at", 0);
            Long dead = tomb.get(u); if (dead != null && dead >= up) continue;
            Cursor q = x.rawQuery("SELECT updated_at FROM reminders WHERE uuid=?", new String[]{u});
            boolean exists = q.moveToFirst(); long lu = exists ? q.getLong(0) : 0; q.close();
            if (exists && lu >= up) continue;
            ContentValues v = new ContentValues();
            v.put("uuid", u); v.put("name", j.getString("name")); v.put("amount", j.optDouble("amount", 0)); v.put("category", j.optString("category", "BILLS"));
            v.put("day", j.optInt("day", 1)); v.put("last_paid", str(j, "last_paid")); v.put("updated_at", up); v.put("wallet_id", Db.defaultWalletId(c));
            if (exists) x.update("reminders", v, "uuid=?", new String[]{u}); else x.insert("reminders", null, v);
            changed++;
        }
        if (changed > 0) Ext.dataChanged(c);
        return changed;
    }
}
