package com.rattle.ext;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

/**
 * Invisible router for: rattle://add | rattle://history | rattle://report | rattle://scan | rattle://voice,
 * launcher shortcuts, NFC tags and the "Digital assistant" (hold power) action.
 */
public class LinkActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ext.init(getApplication());
        Intent in = getIntent();
        String what = "add";
        Uri u = in.getData();
        if (u != null && u.getHost() != null) what = u.getHost();
        if (in.getStringExtra("go") != null) what = in.getStringExtra("go");
        if (Intent.ACTION_ASSIST.equals(in.getAction()) || "android.intent.action.VOICE_COMMAND".equals(in.getAction())) what = "add";
        try {
            switch (what) {
                case "history": startActivity(new Intent(this, HistoryActivity.class)); break;
                case "report": startActivity(new Intent(this, ReportsActivity.class)); break;
                case "hub": startActivity(new Intent(this, HubActivity.class)); break;
                case "waketest": { // self-test: scores files/waketest.wav (a file only the app itself can hold)
                    java.io.File f = new java.io.File(getFilesDir(), "waketest.wav");
                    if (f.exists()) new Thread(() -> { try { android.util.Log.i("RattleWake", "score=" + OwwWakeWord.scoreWav(this, f)); } catch (Throwable t) { android.util.Log.i("RattleWake", "error " + t); Ext.log(this, t); } }).start();
                    break;
                }
                case "scan": startActivity(new Intent(this, CaptureActivity.class).setAction("com.rattle.ext.SCAN")); break;
                case "voice":
                    try {
                        startActivityForResult(new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                .putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                                .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Say: 120 lunch"), 41);
                        return;
                    } catch (Throwable t) { quickAdd("voice_shortcut", null); }
                    break;
                default: quickAdd(u != null && "nfc".equals(u.getQueryParameter("src")) ? "nfc" : "link", null);
            }
        } catch (Throwable t) { Ext.log(this, t); }
        finish();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        String spoken = null;
        if (res == RESULT_OK && data != null) {
            java.util.ArrayList<String> r = data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
            if (r != null && !r.isEmpty()) spoken = r.get(0);
        }
        if (spoken != null) quickAdd("voice_shortcut", spoken);
        finish();
    }

    void quickAdd(String src, String spoken) {
        Intent q = new Intent().setClassName(getPackageName(), "com.rattle.app.QuickAddActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("trigger_source", src);
        if (spoken != null) q.putExtra("spoken_command", spoken);
        startActivity(q);
    }
}
