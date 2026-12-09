package com.rattle.ext;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Build;
import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Daily work + boot: reminders, smart alerts, monthly report, weekly auto-backup, Drive sync, widget. */
public class Tick extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            Ext.scheduleDaily(c);
            if (Ext.prefs(c).getBoolean("shake_on", true)) GestureService.start(c);
        }
        PendingResult pr = goAsync();
        new Thread(() -> {
            try { run(c); } catch (Throwable t) { Ext.log(c, t); } finally { pr.finish(); }
        }).start();
    }

    static void run(Context c) {
        SharedPreferences p = Ext.prefs(c);
        String today = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(System.currentTimeMillis());
        if (today.equals(p.getString("tick_day", ""))) return;
        p.edit().putString("tick_day", today).apply();
        Str.lang = p.getString("lang", "en");
        reminders(c);
        alerts(c);
        monthly(c);
        try { Backup.autoBackupIfDue(c); } catch (Throwable t) { Ext.log(c, t); }
        try { if (DriveSync.ready(c)) DriveSync.sync(c); } catch (Throwable t) { Ext.log(c, t); }
        Widget.refresh(c);
    }

    // ---- bill reminders: notify the day before the due day ----
    static void reminders(Context c) {
        Calendar tomorrow = Calendar.getInstance(); tomorrow.add(Calendar.DAY_OF_MONTH, 1);
        int day = tomorrow.get(Calendar.DAY_OF_MONTH);
        boolean lastDay = day == tomorrow.getActualMaximum(Calendar.DAY_OF_MONTH);
        String ym = new java.text.SimpleDateFormat("yyyy-MM", Locale.US).format(tomorrow.getTime());
        Cursor q = Db.ext(c).rawQuery("SELECT id,name,amount,last_paid,day FROM reminders", null);
        while (q.moveToNext()) {
            int due = q.getInt(4);
            boolean match = due == day || (lastDay && due > day);
            if (!match || ym.equals(q.getString(3))) continue;
            long id = q.getLong(0);
            Intent paid = new Intent(c, PaidReceiver.class).setAction("com.rattle.ext.PAID").putExtra("id", id).putExtra("ym", ym);
            PendingIntent pp = PendingIntent.getBroadcast(c, (int) (9000 + id), paid, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b = builder(c, Ext.CH_MAIN)
                    .setContentTitle(Str.f("due_tomorrow", q.getString(1), Base.money(q.getDouble(2))))
                    .setContentText("Rattle+ " + Str.t("reminders"))
                    .addAction(new Notification.Action.Builder(null, Str.t("paid"), pp).build())
                    .setContentIntent(Ext.activityPi(c, 9500, new Intent(c, RemindersActivity.class)));
            notify(c, (int) (9000 + id), b.build());
        }
        q.close();
    }

    // ---- smart alerts: 80% budget and unusual spends ----
    static void alerts(Context c) {
        if (!Ext.prefs(c).getBoolean("alerts", true)) return;
        Calendar k = Calendar.getInstance();
        long[] mr = Report.monthRange(k.get(Calendar.YEAR), k.get(Calendar.MONTH));
        String ym = k.get(Calendar.YEAR) + "-" + k.get(Calendar.MONTH);
        List<Db.Expense> month = Report.spending(Db.expenses(c, mr[0], mr[1]));
        java.util.Map<String, Double> cats = Report.byCategory(month);
        List<String> keys = new ArrayList<>(); Collections.addAll(keys, Cat.KEYS); keys.add(null);
        for (String key : keys) {
            double lim = Db.budgetFor(c, key);
            if (lim <= 0) continue;
            double spent = key == null ? Report.total(month) : (cats.containsKey(key) ? cats.get(key) : 0);
            int pct = (int) (spent / lim * 100);
            int level = pct >= 100 ? 100 : pct >= 80 ? 80 : 0;
            if (level == 0 || seen(c, "b|" + ym + "|" + key + "|" + level)) continue;
            notify(c, 9700 + (key == null ? 9 : Cat.index(key)), builder(c, Ext.CH_ALERT)
                    .setContentTitle(Str.f("budget_alert", pct, key == null ? "monthly" : Cat.label(key)))
                    .setContentText("₹" + Base.money(spent) + " / ₹" + Base.money(lim))
                    .setContentIntent(Ext.activityPi(c, 9501, new Intent(c, HistoryActivity.class))).build());
        }
        // unusual: spend > 3x the median of the same category over the last 90 days
        long since = System.currentTimeMillis() - 90L * 24 * 3600 * 1000;
        List<Db.Expense> hist = Report.spending(Db.expenses(c, since, Long.MAX_VALUE));
        long recent = System.currentTimeMillis() - 2L * 24 * 3600 * 1000;
        for (Db.Expense e : hist) {
            if (e.ts < recent || seen(c, "u|" + e.uuid)) continue;
            List<Double> same = new ArrayList<>();
            for (Db.Expense o : hist) if (o != e && o.category.equals(e.category)) same.add(o.amount);
            if (same.size() < 5) continue;
            Collections.sort(same);
            double med = same.get(same.size() / 2);
            if (med > 0 && e.amount >= 3 * med && e.amount >= 500) {
                notify(c, (int) (9800 + (e.id % 100)), builder(c, Ext.CH_ALERT)
                        .setContentTitle(Str.f("unusual", Base.money(e.amount), e.label(), e.amount / med))
                        .setContentIntent(Ext.activityPi(c, 9502, new Intent(c, HistoryActivity.class))).build());
            }
        }
    }

    // ---- 1st of month: last month's PDF ----
    static void monthly(Context c) {
        Calendar k = Calendar.getInstance();
        if (!Ext.prefs(c).getBoolean("auto_pdf", true)) return;
        k.add(Calendar.MONTH, -1);
        String key = "pdf|" + k.get(Calendar.YEAR) + "-" + k.get(Calendar.MONTH);
        if (Calendar.getInstance().get(Calendar.DAY_OF_MONTH) > 3 || seen(c, key)) return;
        File f = Pdf.month(c, k.get(Calendar.YEAR), k.get(Calendar.MONTH));
        Intent v = new Intent(Intent.ACTION_VIEW).setDataAndType(Share.uri(c, f), "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        notify(c, 9600, builder(c, Ext.CH_MAIN)
                .setContentTitle(Str.f("report_ready", Report.monthName(k.get(Calendar.YEAR), k.get(Calendar.MONTH))))
                .setContentText("Tap to open the PDF")
                .setContentIntent(Ext.activityPi(c, 9601, v)).build());
    }

    static boolean seen(Context c, String key) {
        android.content.ContentValues v = new android.content.ContentValues(); v.put("key", key);
        return Db.ext(c).insertWithOnConflict("alerts_seen", null, v, android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE) == -1;
    }

    static Notification.Builder builder(Context c, String ch) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, ch) : new Notification.Builder(c);
        return b.setSmallIcon(Ext.smallIcon(c)).setAutoCancel(true).setColor(0xFFC5A059);
    }

    static void notify(Context c, int id, Notification n) {
        try { ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(id, n); } catch (SecurityException ignored) {}
    }
}
