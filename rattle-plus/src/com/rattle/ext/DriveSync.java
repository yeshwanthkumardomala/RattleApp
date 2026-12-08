package com.rattle.ext;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Multi-device sync through the user's own Google Drive (hidden appDataFolder, scope drive.appdata).
 * Each device writes its own end-to-end-encrypted snapshot file "rattle-<device>.bin"; every device
 * (and the PC web app) downloads all of them and merges (last-writer-wins). Google only stores ciphertext.
 */
public final class DriveSync {
    // Filled from the user's own Google Cloud project (OAuth client type "TVs and Limited Input devices").
    public static final String DEFAULT_CLIENT_ID = "";
    public static final String DEFAULT_CLIENT_SECRET = "";
    static final String SCOPE = "https://www.googleapis.com/auth/drive.appdata";

    public static String clientId(Context c) { String s = Ext.prefs(c).getString("g_client_id", DEFAULT_CLIENT_ID); return s == null ? "" : s.trim(); }
    public static String clientSecret(Context c) { String s = Vault.get(c, "g_client_secret"); return s == null || s.isEmpty() ? DEFAULT_CLIENT_SECRET : s.trim(); }

    public static boolean ready(Context c) { return Vault.get(c, "g_refresh") != null && Vault.get(c, "sync_pw") != null; }

    // ---------------- OAuth device flow ----------------
    public static JSONObject startDeviceFlow(Context c) throws Exception {
        return post("https://oauth2.googleapis.com/device/code", "client_id=" + enc(clientId(c)) + "&scope=" + enc(SCOPE));
    }

    /** Polls until the user approves; returns true when tokens are stored. */
    public static boolean pollDeviceFlow(Context c, JSONObject flow, java.util.concurrent.atomic.AtomicBoolean cancel) throws Exception {
        long interval = Math.max(5, flow.optLong("interval", 5)) * 1000;
        long until = System.currentTimeMillis() + flow.optLong("expires_in", 1800) * 1000;
        while (System.currentTimeMillis() < until && !cancel.get()) {
            Thread.sleep(interval);
            JSONObject r = post("https://oauth2.googleapis.com/token", "client_id=" + enc(clientId(c)) + "&client_secret=" + enc(clientSecret(c))
                    + "&device_code=" + enc(flow.getString("device_code")) + "&grant_type=" + enc("urn:ietf:params:oauth:grant-type:device_code"));
            if (r.has("refresh_token")) {
                Vault.put(c, "g_refresh", r.getString("refresh_token"));
                Ext.prefs(c).edit().putString("g_access", r.getString("access_token")).putLong("g_access_exp", System.currentTimeMillis() + r.optLong("expires_in", 3600) * 1000 - 60000).apply();
                return true;
            }
            String err = r.optString("error");
            if ("slow_down".equals(err)) interval += 5000;
            else if (!"authorization_pending".equals(err)) throw new Exception(r.optString("error_description", err));
        }
        return false;
    }

    static String token(Context c) throws Exception {
        if (System.currentTimeMillis() < Ext.prefs(c).getLong("g_access_exp", 0)) return Ext.prefs(c).getString("g_access", null);
        String rt = Vault.get(c, "g_refresh");
        if (rt == null) throw new IllegalStateException("Not signed in");
        JSONObject r = post("https://oauth2.googleapis.com/token", "client_id=" + enc(clientId(c)) + "&client_secret=" + enc(clientSecret(c)) + "&refresh_token=" + enc(rt) + "&grant_type=refresh_token");
        if (!r.has("access_token")) throw new IllegalStateException("Sign-in expired: " + r.optString("error_description", r.optString("error")));
        Ext.prefs(c).edit().putString("g_access", r.getString("access_token")).putLong("g_access_exp", System.currentTimeMillis() + r.optLong("expires_in", 3600) * 1000 - 60000).apply();
        return r.getString("access_token");
    }

    public static void signOut(Context c) {
        try { String rt = Vault.get(c, "g_refresh"); if (rt != null) post("https://oauth2.googleapis.com/revoke", "token=" + enc(rt)); } catch (Exception ignored) {}
        Vault.put(c, "g_refresh", null);
        Ext.prefs(c).edit().remove("g_access").remove("g_access_exp").remove("last_sync").apply();
    }

    // ---------------- sync ----------------
    public static synchronized String sync(Context c) throws Exception {
        String pw = Vault.get(c, "sync_pw");
        if (pw == null) throw new IllegalStateException("Set a sync password first");
        String tok = token(c);
        String mine = "rattle-" + Snapshot.deviceId(c) + ".bin";
        JSONArray files = list(tok);
        int merged = 0, devices = 0;
        String myId = null;
        for (int i = 0; i < files.length(); i++) {
            JSONObject f = files.getJSONObject(i);
            String name = f.getString("name");
            if (!name.startsWith("rattle-") || !name.endsWith(".bin")) continue;
            if (name.equals(mine)) { myId = f.getString("id"); continue; }
            byte[] blob = download(tok, f.getString("id"));
            try { merged += Snapshot.merge(c, Backup.open(blob, pw.toCharArray())); devices++; }
            catch (SecurityException wrong) { throw new SecurityException("Another device used a different sync password (" + name + ")"); }
        }
        byte[] up = Backup.create(c, pw.toCharArray());
        upload(tok, myId, mine, up);
        Ext.prefs(c).edit().putLong("last_sync", System.currentTimeMillis()).apply();
        return "Synced ✓ · " + devices + " other device(s) · " + merged + " change(s) received";
    }

    static JSONArray list(String tok) throws Exception {
        HttpURLConnection h = open("https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&pageSize=100&fields=" + enc("files(id,name,modifiedTime)"), tok, "GET");
        JSONArray a = new JSONObject(read(h)).optJSONArray("files");
        return a == null ? new JSONArray() : a;
    }

    static byte[] download(String tok, String id) throws Exception {
        HttpURLConnection h = open("https://www.googleapis.com/drive/v3/files/" + id + "?alt=media", tok, "GET");
        if (h.getResponseCode() >= 300) throw new Exception("Drive download failed: HTTP " + h.getResponseCode());
        return Backup.readAll(h.getInputStream());
    }

    static void upload(String tok, String id, String name, byte[] data) throws Exception {
        HttpURLConnection h;
        if (id != null) {
            h = open("https://www.googleapis.com/upload/drive/v3/files/" + id + "?uploadType=media", tok, "PATCH");
            h.setRequestProperty("Content-Type", "application/octet-stream");
            h.setDoOutput(true);
            OutputStream o = h.getOutputStream(); o.write(data); o.close();
        } else {
            String b = "rattleBoundary" + System.nanoTime();
            h = open("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart", tok, "POST");
            h.setRequestProperty("Content-Type", "multipart/related; boundary=" + b);
            h.setDoOutput(true);
            OutputStream o = h.getOutputStream();
            o.write(("--" + b + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n" + new JSONObject().put("name", name).put("parents", new JSONArray().put("appDataFolder")) + "\r\n--" + b + "\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes("UTF-8"));
            o.write(data);
            o.write(("\r\n--" + b + "--\r\n").getBytes("UTF-8"));
            o.close();
        }
        int code = h.getResponseCode();
        if (code >= 300) throw new Exception("Drive upload failed: HTTP " + code + " " + readErr(h));
    }

    // ---------------- http ----------------
    static String lastBody;

    static HttpURLConnection open(String url, String tok, String method) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        if ("PATCH".equals(method)) { h.setRequestMethod("POST"); h.setRequestProperty("X-HTTP-Method-Override", "PATCH"); }
        else h.setRequestMethod(method);
        h.setConnectTimeout(20000); h.setReadTimeout(60000);
        if (tok != null) h.setRequestProperty("Authorization", "Bearer " + tok);
        return h;
    }

    static JSONObject post(String url, String form) throws Exception {
        HttpURLConnection h = open(url, null, "POST");
        h.setDoOutput(true);
        h.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        OutputStream o = h.getOutputStream(); o.write(form.getBytes("UTF-8")); o.close();
        String body = h.getResponseCode() >= 400 ? readErr(h) : read(h);
        return body.trim().isEmpty() ? new JSONObject() : new JSONObject(body);
    }

    static String read(HttpURLConnection h) throws Exception {
        if (h.getResponseCode() >= 400) throw new Exception("HTTP " + h.getResponseCode() + " " + readErr(h));
        lastBody = new String(Backup.readAll(h.getInputStream()), "UTF-8");
        return lastBody;
    }

    static String readErr(HttpURLConnection h) {
        try { InputStream e = h.getErrorStream(); return e == null ? "" : new String(Backup.readAll(e), "UTF-8"); } catch (Exception x) { return ""; }
    }

    static String enc(String s) throws Exception { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); }
}
