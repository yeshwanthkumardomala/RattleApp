package com.rattle.ext;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import org.json.JSONObject;

/**
 * Called (smali hook) right before the in-app updater launches the installer.
 * Deletes the downloaded APK unless its SHA-256 matches "sha256" in the published version.json.
 * In the Play build updates are always refused (Play policy: no self-updating).
 */
public final class UpdateCheck {
    public static final String MANIFEST = "https://raw.githubusercontent.com/yeshwanthkumardomala/RattleApp/v2.7/version.json";

    public static boolean isPlay(Context c) {
        try { InputStream in = c.getAssets().open("flavor.txt"); String s = new String(Backup.readAll(in), "UTF-8").trim(); return "play".equals(s); }
        catch (Exception e) { return false; }
    }

    public static void verify(Context c, File apk) {
        boolean ok = false;
        try {
            if (!isPlay(c) && apk != null && apk.exists()) {
                HttpURLConnection h = (HttpURLConnection) new URL(MANIFEST).openConnection();
                h.setConnectTimeout(15000); h.setReadTimeout(15000);
                String expected = new JSONObject(new String(Backup.readAll(h.getInputStream()), "UTF-8")).optString("sha256", "");
                ok = !expected.isEmpty() && expected.equalsIgnoreCase(sha256(apk));
            }
        } catch (Throwable t) { Ext.log(c, t); }
        if (!ok && apk != null) apk.delete(); // installer then reports "APK file is missing" instead of installing
    }

    public static String sha256(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        FileInputStream in = new FileInputStream(f);
        byte[] b = new byte[65536]; int n;
        while ((n = in.read(b)) > 0) md.update(b, 0, n);
        in.close();
        StringBuilder s = new StringBuilder();
        for (byte x : md.digest()) s.append(String.format("%02x", x));
        return s.toString();
    }
}
