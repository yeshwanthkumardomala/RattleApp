package com.rattle.ext;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shake & voice settings + live test/tuning meter. */
public class ShakeActivity extends Base implements SensorEventListener {
    private final ShakeDetector det = new ShakeDetector();
    private View bar;
    private TextView meter, hits;
    private int count;
    private SensorManager sm;
    private boolean testing;

    @Override protected boolean needsLock() { return false; }

    @Override protected void build() {
        title(Str.t("shake"));
        SharedPreferences p = Ext.prefs(this);
        boolean gyro = GestureService.hasGyro(this);
        root.addView(text("Sensors: accelerometer ✓ · gyroscope " + (gyro ? "✓" : "✗ (accelerometer-only mode)"), 13, SUB, false));
        if (isMoto() ) root.addView(text("Moto Actions detected: its \"chop twice\" (flashlight) and \"twist\" (camera) use similar motions. Keep Rattle on Double wrist-flick, or turn those Moto Actions off.", 13, 0xFFE9C46A, false));

        check("Shake gesture on (screen on & lock screen)", "shake_on", true);
        // quick-add panel straight after a shake / wake word (no notification tap)
        LinearLayout qs = card(root);
        qs.addView(text("⚡ Shake opens Quick Entry", 15, TEXT, true));
        boolean overlay = Build.VERSION.SDK_INT < 23 || android.provider.Settings.canDrawOverlays(this);
        if (overlay) {
            qs.addView(text("✓ After a shake, the Quick Entry screen opens straight away over any app — type the amount, pick a category, Record expense. No notification to tap.", 12, SUB, false));
            CheckBox on = new CheckBox(this); on.setText("Use the small Rattle+ panel instead"); on.setTextColor(TEXT); on.setChecked(p.getBoolean("mini_panel", false));
            on.setOnCheckedChangeListener((b, c) -> p.edit().putBoolean("mini_panel", c).apply());
            qs.addView(on);
            smallButton(row(qs), "Try it now", v -> {
                if (p.getBoolean("mini_panel", false)) QuickSheet.show(this, "gesture", null);
                else startActivity(new Intent().setClassName(getPackageName(), "com.rattle.app.QuickAddActivity").putExtra("trigger_source", "gesture").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            });
        } else {
            qs.addView(text("Android blocks apps from opening a screen from the background, so right now a shake only shows a notification you have to tap. Allow \"Display over other apps\" and a shake opens Quick Entry right away instead.", 12, 0xFFE9C46A, false));
            smallButton(row(qs), "Allow display over other apps", v -> {
                try { startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + getPackageName()))); }
                catch (Throwable t) { startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION)); }
            });
        }
        label(root, "Gesture");
        LinearLayout g = row(root);
        style(g, "Double flick", ShakeDetector.STYLE_DOUBLE_FLICK, true);
        style(g, "Chop ×2", ShakeDetector.STYLE_CHOP, true);
        style(g, "Twist ×2", ShakeDetector.STYLE_TWIST, gyro);
        label(root, "Sensitivity");
        LinearLayout s = row(root);
        sens(s, "Firm", 0); sens(s, "Medium", 1); sens(s, "Light", 2);
        check("Edge glow when caught (needs display-over-apps)", "edge_light", true);

        LinearLayout t = card(root);
        t.addView(text("Test & tune — flick your wrist twice", 15, TEXT, true));
        meter = text("Strength: 0", 13, SUB, false); t.addView(meter);
        bar = new View(this);
        GradientDrawable d = new GradientDrawable(); d.setColor(ACCENT); d.setCornerRadius(dp(4)); bar.setBackground(d);
        t.addView(bar, new LinearLayout.LayoutParams(dp(4), dp(10)));
        hits = text("Detected: 0", 16, ACCENT, true); t.addView(hits);
        t.addView(text("Tip: if it fires too easily choose Firm; if you must flick hard choose Light.", 12, SUB, false));

        LinearLayout v = card(root);
        v.addView(text("🎙 Voice: \"" + WakeInfo.phrase(this) + "\" (offline)", 15, TEXT, true));
        v.addView(text(WakeInfo.available(this) ? "Runs fully on this phone. After the wake word, say the expense, e.g. \"120 lunch\". Android shows a green mic dot while listening." : "Voice model not included in this build.", 12, SUB, false));
        if (WakeInfo.available(this)) {
            CheckBox on = check("Listen for the wake word", "voice_on", false);
            on.setOnCheckedChangeListener((b, c) -> {
                if (c && Build.VERSION.SDK_INT >= 23 && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 77);
                }
                p.edit().putBoolean("voice_on", c).apply();
                GestureService.reconfigure(this);
            });
            LinearLayout m = row(v);
            mode(m, "Screen on", "screen"); mode(m, "Charging", "charging"); mode(m, "Always", "always");
        }
        startTest();
    }

    boolean isMoto() {
        try { getPackageManager().getPackageInfo("com.motorola.actions", 0); return true; } catch (Exception e) { return Build.MANUFACTURER.toLowerCase().contains("motorola"); }
    }

    CheckBox check(String label, String key, boolean def) {
        CheckBox c = new CheckBox(this);
        c.setText(label); c.setTextColor(TEXT); c.setChecked(Ext.prefs(this).getBoolean(key, def));
        c.setOnCheckedChangeListener((b, on) -> { Ext.prefs(this).edit().putBoolean(key, on).apply(); GestureService.reconfigure(this); });
        root.addView(c);
        return c;
    }

    void style(LinearLayout r, String label, int st, boolean enabled) {
        boolean sel = Ext.prefs(this).getInt("shake_style", 0) == st;
        smallButton(r, (sel ? "● " : "") + label, v -> {
            if (!enabled) { toast("Needs a gyroscope (not on this phone)"); return; }
            Ext.prefs(this).edit().putInt("shake_style", st).apply(); GestureService.reconfigure(this); stopTest(); rebuild();
        });
    }

    void sens(LinearLayout r, String label, int i) {
        boolean sel = Ext.prefs(this).getInt("shake_sens", 1) == i;
        smallButton(r, (sel ? "● " : "") + label, v -> { Ext.prefs(this).edit().putInt("shake_sens", i).apply(); GestureService.reconfigure(this); stopTest(); rebuild(); });
    }

    void mode(LinearLayout r, String label, String m) {
        boolean sel = m.equals(Ext.prefs(this).getString("voice_mode", "screen"));
        smallButton(r, (sel ? "● " : "") + label, v -> { Ext.prefs(this).edit().putString("voice_mode", m).apply(); GestureService.reconfigure(this); stopTest(); rebuild(); });
    }

    void startTest() {
        SharedPreferences p = Ext.prefs(this);
        det.style = p.getInt("shake_style", 0);
        det.threshold = ShakeDetector.SENS[p.getInt("shake_sens", 1)];
        det.cooldownMs = 800;
        det.reset();
        sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        Sensor a = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (a != null) sm.registerListener(this, a, 20_000);
        if (det.style == ShakeDetector.STYLE_TWIST) { Sensor gy = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE); if (gy != null) sm.registerListener(this, gy, 20_000); }
        testing = true;
    }

    void stopTest() { if (testing && sm != null) sm.unregisterListener(this); testing = false; }

    @Override public void onSensorChanged(SensorEvent e) {
        long t = SystemClock.elapsedRealtime();
        boolean f = e.sensor.getType() == Sensor.TYPE_GYROSCOPE ? det.onGyro(e.values[0], e.values[1], e.values[2], t) : det.onAccel(e.values[0], e.values[1], e.values[2], t);
        float s = det.lastStrength;
        if (meter != null) {
            meter.setText(String.format(java.util.Locale.US, "Strength: %.1f  (trigger ≥ %.1f)", s, det.style == ShakeDetector.STYLE_TWIST ? det.twistThreshold * 4 : det.threshold));
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) bar.getLayoutParams();
            lp.width = (int) Math.min(root.getWidth() - dp(60), dp(4) + s * dp(8)); bar.setLayoutParams(lp);
        }
        if (f) { count++; hits.setText("Detected: " + count + " ✓"); GestureService.vibrate(this); }
    }

    @Override public void onAccuracyChanged(Sensor s, int a) {}
    @Override protected void onPause() { super.onPause(); stopTest(); }
    private Boolean overlayWas;

    @Override protected void onResume() {
        super.onResume();
        boolean now = Build.VERSION.SDK_INT < 23 || android.provider.Settings.canDrawOverlays(this);
        if (overlayWas != null && overlayWas != now) { recreate(); return; }
        overlayWas = now;
        if (!testing && meter != null) startTest();
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] g) {
        super.onRequestPermissionsResult(req, perms, g);
        if (req == 77) {
            if (g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) GestureService.reconfigure(this);
            else { Ext.prefs(this).edit().putBoolean("voice_on", false).apply(); toast("Microphone permission is needed for the wake word"); recreate(); }
        }
    }
}
