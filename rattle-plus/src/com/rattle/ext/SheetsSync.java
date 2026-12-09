package com.rattle.ext;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Locale;
import org.json.JSONObject;

/** Sends edits/deletes of past entries to the user's Google Sheets webhook (row matched by ID). */
public final class SheetsSync {
    public static String url(Context c) {
        String u = Ext.prefs(c).getString("sheets_url", null);
        if (u == null) {
            u = findInDataStore(c);
            if (u != null) Ext.prefs(c).edit().putString("sheets_url", u).apply();
        }
        return u;
    }

    /** The original app keeps its webhook URL in DataStore; pick it up so the user doesn't re-enter it. */
    static String findInDataStore(Context c) {
        File dir = new File(c.getFilesDir(), "datastore");
        File[] fs = dir.listFiles();
        if (fs == null) return null;
        for (File f : fs) {
            try {
                byte[] b = new byte[(int) Math.min(f.length(), 65536)];
                FileInputStream in = new FileInputStream(f); int n = in.read(b); in.close();
                String s = new String(b, 0, Math.max(0, n), "ISO-8859-1");
                int i = s.indexOf("https://script.google.com/");
                if (i >= 0) { int j = i; while (j < s.length() && s.charAt(j) > 32 && s.charAt(j) < 127) j++; return s.substring(i, j); }
            } catch (Exception ignored) {}
        }
        return null;
    }

    /** Called from the original app's Sheets sync (smali hook): adds the entry's ID so later edits/deletes find the row. */
    public static void addId(JSONObject j, Object entity) {
        try { j.put("id", entity.getClass().getMethod("getId").invoke(entity)); } catch (Throwable ignored) {}
    }

    public static void push(Context c, Db.Expense e, boolean delete) {
        String u = url(c);
        if (u == null || u.isEmpty() || !Ext.prefs(c).getBoolean("sheets_edit_sync", true)) return;
        try {
            JSONObject j = new JSONObject();
            j.put("action", delete ? "delete" : "upsert");
            j.put("id", e.id);
            j.put("date", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(e.ts));
            j.put("amount", e.amount);
            j.put("category", e.category);
            j.put("wallet", e.walletName == null ? "" : e.walletName);
            j.put("note", e.label());
            HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
            h.setRequestMethod("POST"); h.setDoOutput(true); h.setConnectTimeout(15000); h.setReadTimeout(20000);
            h.setInstanceFollowRedirects(true);
            h.setRequestProperty("Content-Type", "application/json");
            OutputStream o = h.getOutputStream(); o.write(j.toString().getBytes("UTF-8")); o.close();
            h.getResponseCode();
            h.disconnect();
        } catch (Exception ex) { /* offline: ignore, never log content */ }
    }
}
