package com.rattle.ext;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;

/**
 * Replaces the old ShakeService. Runs while the screen is on (incl. lock screen), sleeps when it's off.
 * Hosts: shake gesture, pocket guard, edge-light feedback, reply-to-log notification, optional offline wake word.
 */
public class GestureService extends Service implements SensorEventListener {
    public static final int NOTIF_ID = 7301;
    private SensorManager sm;
    private final ShakeDetector det = new ShakeDetector();
    private boolean listening, inPocket;
    private float proxMax;
    private WakeWord wake;
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) { stopSensors(); if (wake != null && !wakeAlways()) wake.pause(); }
            else { startSensors(); if (wake != null) wake.resume(); }
        }
    };

    public static void start(Context c) {
        Intent i = new Intent(c, GestureService.class);
        try { if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i); }
        catch (Throwable t) { Ext.log(c, t); } // Android 12+ may refuse from background; next app open retries
    }

    public static void stop(Context c) { c.stopService(new Intent(c, GestureService.class)); }

    public static boolean hasGyro(Context c) { return ((SensorManager) c.getSystemService(SENSOR_SERVICE)).getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null; }

    @Override public void onCreate() {
        super.onCreate();
        Ext.init(getApplication());
        sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        goForeground(false);
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF); f.addAction(Intent.ACTION_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screen, f, Context.RECEIVER_NOT_EXPORTED); else registerReceiver(screen, f);
        configure();
        if (((PowerManager) getSystemService(POWER_SERVICE)).isInteractive()) startSensors();
    }

    /** Microphone FGS type only when voice is on AND we were started while visible (Android 14+ rule). */
    void goForeground(boolean mic) {
        Notification n = notification();
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                int type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE | (mic ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE : 0);
                startForeground(NOTIF_ID, n, type);
            } else startForeground(NOTIF_ID, n);
        } catch (Throwable t) {
            Ext.log(this, t);
            if (mic) goForeground(false); // mic not allowed now (e.g. started from boot) → gestures only
        }
    }

    void configure() {
        SharedPreferences p = Ext.prefs(this);
        det.style = p.getInt("shake_style", ShakeDetector.STYLE_DOUBLE_FLICK);
        if (det.style == ShakeDetector.STYLE_TWIST && !hasGyro(this)) det.style = ShakeDetector.STYLE_DOUBLE_FLICK;
        det.threshold = ShakeDetector.SENS[Math.max(0, Math.min(2, p.getInt("shake_sens", 1)))];
        if (p.getBoolean("voice_on", false) && wake == null) {
            wake = WakeWord.create(this, this::onWake);
            if (wake != null) { goForeground(true); wake.resume(); }
        } else if (p.getBoolean("voice_on", false) && wake != null) {
            wake.resume(); // e.g. mic permission was just granted: retry listening
        } else if (!p.getBoolean("voice_on", false) && wake != null) { wake.stop(); wake = null; goForeground(false); }
    }

    boolean wakeAlways() {
        String m = Ext.prefs(this).getString("voice_mode", "screen");
        if ("always".equals(m)) return true;
        if ("charging".equals(m)) {
            Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            return b != null && b.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) != 0;
        }
        return false;
    }

    void startSensors() {
        if (listening || !Ext.prefs(this).getBoolean("shake_on", true)) return;
        det.reset();
        Sensor acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (acc != null) sm.registerListener(this, acc, 20_000); // 50 Hz: enough for a flick, light on battery
        if (det.style == ShakeDetector.STYLE_TWIST) { Sensor g = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE); if (g != null) sm.registerListener(this, g, 20_000); }
        Sensor prox = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY);
        if (prox != null) { proxMax = prox.getMaximumRange(); sm.registerListener(this, prox, SensorManager.SENSOR_DELAY_NORMAL); }
        listening = true;
    }

    void stopSensors() { if (listening) { sm.unregisterListener(this); listening = false; } }

    @Override public void onSensorChanged(SensorEvent e) {
        long t = SystemClock.elapsedRealtime();
        int type = e.sensor.getType();
        if (type == Sensor.TYPE_PROXIMITY) { inPocket = e.values[0] < Math.min(proxMax, 3f); return; }
        if (inPocket) return;
        boolean fire = type == Sensor.TYPE_GYROSCOPE ? det.onGyro(e.values[0], e.values[1], e.values[2], t) : det.onAccel(e.values[0], e.values[1], e.values[2], t);
        if (fire) triggered("gesture", null);
    }

    @Override public void onAccuracyChanged(Sensor s, int a) {}

    void onWake(String spoken) { triggered("voice_wake_word", spoken); }

    /** Feedback + open quick add (directly when Android allows it, otherwise a tap-to-add alert). */
    void triggered(String source, String spoken) {
        vibrate(this);
        if (Ext.prefs(this).getBoolean("edge_light", true)) EdgeLight.flash(this);
        Intent qa = new Intent().setClassName(getPackageName(), "com.rattle.app.QuickAddActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("trigger_source", source);
        if (spoken != null && !spoken.isEmpty()) qa.putExtra("spoken_command", spoken);
        // best: our own bottom panel over the current app (works on every Android version, no tap needed)
        // optional: the small Rattle+ panel instead of the app's own Quick Entry screen
        if (Ext.prefs(this).getBoolean("mini_panel", false) && QuickSheet.available(this)) { QuickSheet.show(this, source, spoken); return; }
        // default: open the app's Quick Entry screen directly (no notification tap)
        android.app.KeyguardManager km = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        boolean locked = km != null && km.isKeyguardLocked();
        if (DirectOpen.start(this, qa) && !locked) return;   // locked: also leave the notification as a backup
        Notification.Builder b = Tick.builder(this, Ext.CH_ALERT)
                .setContentTitle("voice_wake_word".equals(source) ? "🎙 Hey Rattle — tap to log" : "⚡ Gesture — tap to add expense")
                .setContentText(spoken != null ? spoken : (DirectOpen.allowed(this) ? "Rattle quick add" : "Tip: ⚡ → Shake & Voice → allow Display over other apps to open directly"))
                .setPriority(Notification.PRIORITY_HIGH)
                .setTimeoutAfter(15000)
                .setContentIntent(Ext.activityPi(this, 7302, qa));
        Tick.notify(this, 7303, b.build());
    }

    static void vibrate(Context c) {
        Vibrator v = (Vibrator) c.getSystemService(VIBRATOR_SERVICE);
        if (v == null) return;
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(new long[]{0, 35, 60, 35}, -1)); else v.vibrate(new long[]{0, 35, 60, 35}, -1);
    }

    Notification notification() {
        Intent hub = new Intent(this, HubActivity.class);
        Notification.Builder b = Tick.builder(this, Ext.CH_SERVICE)
                .setContentTitle("Rattle is ready")
                .setContentText(Str.t("quick_log") + " · shake to add")
                .setOngoing(true).setAutoCancel(false)
                .setContentIntent(Ext.activityPi(this, 7304, hub));
        if (Build.VERSION.SDK_INT >= 24) {
            RemoteInput ri = new RemoteInput.Builder(ReplyReceiver.KEY).setLabel("120 lunch").build();
            int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            PendingIntent pi = PendingIntent.getBroadcast(this, 7305, new Intent(this, ReplyReceiver.class).setAction("com.rattle.ext.REPLY"), fl);
            b.addAction(new Notification.Action.Builder(null, "✍ Log expense", pi).addRemoteInput(ri).build());
        }
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }

    @Override public int onStartCommand(Intent i, int f, int id) {
        SharedPreferences p = Ext.prefs(this);
        if (!p.getBoolean("shake_on", true) && !p.getBoolean("voice_on", false)) { stopSelf(); return START_NOT_STICKY; }
        try { ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(NOTIF_ID, notification()); } catch (Throwable ignored) {}
        if (i != null && "reconfigure".equals(i.getAction())) { stopSensors(); configure(); if (((PowerManager) getSystemService(POWER_SERVICE)).isInteractive()) startSensors(); }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        stopSensors();
        if (wake != null) wake.stop();
        try { unregisterReceiver(screen); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }

    public static void reconfigure(Context c) {
        Intent i = new Intent(c, GestureService.class).setAction("reconfigure");
        try { if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i); } catch (Throwable t) { Ext.log(c, t); }
    }
}
