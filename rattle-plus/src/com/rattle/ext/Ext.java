package com.rattle.ext;

import android.app.AlarmManager;
import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.util.Calendar;

/** Entry point, called from RattleApplication.onCreate (smali hook). */
public final class Ext {
    public static final String AUTHOR = "Yeshwanth Kumar Domala (DYK)";
    public static final String COPYRIGHT = "© 2026 " + AUTHOR + ". All rights reserved.";

    public static final String CH_MAIN = "rattle_plus", CH_ALERT = "rattle_plus_alerts", CH_SERVICE = "rattle_plus_service";
    public static volatile boolean dirty;
    private static boolean inited;

    public static void init(Application app) {
        if (inited) return;
        inited = true;
        try {
            installCrashLog(app);
            SharedPreferences p = prefs(app);
            Str.lang = p.getString("lang", "en");
            channels(app);
            scheduleDaily(app);
            cleanCache(app);
            if (p.getBoolean("shake_on", true) || p.getBoolean("voice_on", false)) GestureService.start(app);
            app.registerActivityLifecycleCallbacks(new PlusButton());
        } catch (Throwable t) { log(app, t); }
    }

    /** Resource id by name; works when the app id was renamed (resources keep the original package). */
    public static int res(Context c, String name, String type) {
        int id = c.getResources().getIdentifier(name, type, c.getPackageName());
        return id != 0 ? id : c.getResources().getIdentifier(name, type, "com.rattle.app");
    }

    public static SharedPreferences prefs(Context c) { return c.getSharedPreferences("rattle_plus", Context.MODE_PRIVATE); }

    public static void dataChanged(Context c) {
        dirty = true;
        prefs(c).edit().putLong("last_change", System.currentTimeMillis()).apply();
        Widget.refresh(c);
        roomRefresh(c);
    }

    /**
     * Our writes use a separate SQLite connection, so the app's Room screens (main ledger) would not see them
     * until restart. Touch the table through Room's own connection inside a Room transaction: that marks
     * "expenses"/"wallets" changed and Room re-runs its live queries.
     */
    static void roomRefresh(Context c) {
        new Thread(() -> {
            try {
                Class<?> ad = Class.forName("com.rattle.app.data.local.AppDatabase");
                Object comp = ad.getField("Companion").get(null);
                Object db = comp.getClass().getMethod("getDatabase", Context.class).invoke(comp, c.getApplicationContext());
                Class<?> rd = Class.forName("androidx.room.RoomDatabase");
                Object helper = rd.getMethod("getOpenHelper").invoke(db);
                Class<?> sdb = Class.forName("C1.a");
                Object w = null;
                for (java.lang.reflect.Method m : helper.getClass().getMethods())
                    if (m.getParameterTypes().length == 0 && sdb.isAssignableFrom(m.getReturnType())) { w = m.invoke(helper); break; }
                if (w == null) return;
                final Object wdb = w;
                final java.lang.reflect.Method exec = sdb.getMethod("l", String.class); // execSQL
                rd.getMethod("runInTransaction", Runnable.class).invoke(db, (Runnable) () -> {
                    try {
                        exec.invoke(wdb, "UPDATE expenses SET id = id WHERE id = (SELECT MAX(id) FROM expenses)");
                        exec.invoke(wdb, "UPDATE wallets SET id = id WHERE id = (SELECT MIN(id) FROM wallets)");
                    } catch (Throwable ignored) {}
                });
            } catch (Throwable t) { /* app layout changed: screens refresh on next open */ }
        }).start();
    }

    static void channels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CH_MAIN, "Rattle+ reports & reminders", NotificationManager.IMPORTANCE_DEFAULT));
        nm.createNotificationChannel(new NotificationChannel(CH_ALERT, "Rattle+ spending alerts", NotificationManager.IMPORTANCE_HIGH));
        NotificationChannel s = new NotificationChannel(CH_SERVICE, "Rattle+ gesture & voice", NotificationManager.IMPORTANCE_LOW);
        s.setShowBadge(false);
        nm.createNotificationChannel(s);
    }

    /** Daily tick at ~09:00 (inexact, no special permission): reminders, alerts, monthly PDF, auto-backup, sync. */
    public static void scheduleDaily(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(c, 7001, new Intent(c, Tick.class).setAction("com.rattle.ext.TICK"), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Calendar k = Calendar.getInstance();
        k.set(Calendar.HOUR_OF_DAY, 9); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0);
        if (k.getTimeInMillis() < System.currentTimeMillis()) k.add(Calendar.DAY_OF_MONTH, 1);
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, k.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
    }

    static void cleanCache(Context c) {
        File[] dirs = {new File(c.getCacheDir(), "exports"), new File(c.getCacheDir(), "plus")};
        long cutoff = System.currentTimeMillis() - 3L * 24 * 3600 * 1000;
        for (File d : dirs) {
            File[] fs = d.listFiles();
            if (fs != null) for (File f : fs) if (f.lastModified() < cutoff) f.delete();
        }
    }

    static void installCrashLog(final Context c) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            log(c, e);
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    public static File crashFile(Context c) { File d = new File(c.getFilesDir(), "logs"); d.mkdirs(); return new File(d, "rattle_crash.log"); }

    public static void log(Context c, Throwable e) {
        try {
            File f = crashFile(c);
            if (f.length() > 256 * 1024) f.delete();
            PrintWriter w = new PrintWriter(new FileWriter(f, true));
            w.println("---- " + new java.util.Date() + " | Android " + Build.VERSION.RELEASE + " | " + Build.MANUFACTURER + " " + Build.MODEL);
            e.printStackTrace(w);
            w.close();
        } catch (Throwable ignored) {}
    }

    /** Restart the main app so its screens (Room flows) show edits made in Rattle+. */
    public static void relaunchMainIfDirty(android.app.Activity a) {
        if (!dirty) return;
        dirty = false;
        try {
            Intent i = new Intent();
            i.setClassName(a.getPackageName(), "com.rattle.app.MainActivity");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            a.startActivity(i);
            a.finishAffinity();
            android.os.Process.killProcess(android.os.Process.myPid());
        } catch (Throwable t) { log(a, t); }
    }

    public static PendingIntent activityPi(Context c, int req, Intent i) {
        return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    public static int smallIcon(Context c) {
        int id = res(c, "ic_quick_add_shortcut", "drawable");
        return id != 0 ? id : android.R.drawable.ic_input_add;
    }
}
