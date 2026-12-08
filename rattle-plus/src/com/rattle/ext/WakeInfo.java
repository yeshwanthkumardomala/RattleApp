package com.rattle.ext;

import android.content.Context;

public final class WakeInfo {
    public static boolean available(Context c) {
        try { return java.util.Arrays.asList(c.getAssets().list("wakeword")).contains("wakeword.tflite"); } catch (Exception e) { return false; }
    }
    public static String phrase(Context c) {
        try {
            java.io.InputStream in = c.getAssets().open("wakeword/phrase.txt");
            String s = new String(Backup.readAll(in), "UTF-8").trim();
            return s.isEmpty() ? "Hey Rattle" : s;
        } catch (Exception e) { return "Hey Rattle"; }
    }
}
