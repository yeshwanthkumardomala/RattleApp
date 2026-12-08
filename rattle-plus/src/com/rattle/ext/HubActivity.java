package com.rattle.ext;

import android.content.Intent;
import android.net.Uri;
import android.widget.LinearLayout;
import java.util.Calendar;

/** Rattle+ home: every new feature in one place. */
public class HubActivity extends Base {
    @Override protected void build() {
        title("⚡ " + Str.t("app"));
        if (DriveSync.ready(this) && System.currentTimeMillis() - Ext.prefs(this).getLong("last_sync", 0) > 3600_000)
            new Thread(() -> { try { DriveSync.sync(this); } catch (Throwable t) { Ext.log(this, t); } }).start();
        Calendar k = Calendar.getInstance();
        long[] m = Report.monthRange(k.get(Calendar.YEAR), k.get(Calendar.MONTH));
        long[] d = Report.dayRange(System.currentTimeMillis());
        LinearLayout s = card(root);
        double month = Db.sumBetween(this, m[0], m[1]);
        double budget = Db.budgetFor(this, null);
        s.addView(text(Str.t("today") + ": ₹" + money(Db.sumBetween(this, d[0], d[1])), 16, TEXT, true));
        s.addView(text(Str.t("month_total") + ": ₹" + money(month), 16, TEXT, false));
        if (budget > 0) s.addView(text(Str.t("budget_left") + ": ₹" + money(budget - month), 15, budget - month < 0 ? 0xFFE76F51 : ACCENT, false));

        go(Str.t("history"), HistoryActivity.class);
        go(Str.t("reports"), ReportsActivity.class);
        go(Str.t("reminders"), RemindersActivity.class);
        go(Str.t("splits"), SplitsActivity.class);
        go(Str.t("backup"), BackupActivity.class);
        go(Str.t("sync"), SyncActivity.class);
        go(Str.t("shake"), ShakeActivity.class);
        go(Str.t("battery"), SetupActivity.class);
        go(Str.t("settings"), SettingsActivity.class);
        if (Legacy.available(this)) go(Str.t("legacy"), LegacyActivity.class);
        LinearLayout r = row(root);
        smallButton(r, "➕ " + Str.t("add"), v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("rattle://add")).setPackage(getPackageName())));
        smallButton(r, Str.t("crash"), v -> Share.file(this, Ext.crashFile(this), "text/plain"));
        root.addView(text("\nRattle v2.7 · Developed by " + Ext.AUTHOR + "\n" + Ext.COPYRIGHT, 12, SUB, false));
    }

    private void go(String label, Class<?> c) { button(root, label, v -> startActivity(new Intent(this, c))); }
}
