package com.rattle.ext;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;
import java.util.Calendar;

/** Home widget: today / this month / budget left + "+" quick add. Layout: res/layout/plus_widget.xml */
public class Widget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { update(c, m, ids); }

    public static void refresh(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, Widget.class));
            if (ids.length > 0) update(c, m, ids);
        } catch (Throwable ignored) {}
    }

    static void update(Context c, AppWidgetManager m, int[] ids) {
        String pkg = c.getPackageName();
        int layout = c.getResources().getIdentifier("plus_widget", "layout", pkg);
        if (layout == 0) return;
        Calendar k = Calendar.getInstance();
        long[] mr = Report.monthRange(k.get(Calendar.YEAR), k.get(Calendar.MONTH));
        long[] dr = Report.dayRange(System.currentTimeMillis());
        double today = Db.sumBetween(c, dr[0], dr[1]), month = Db.sumBetween(c, mr[0], mr[1]), budget = Db.budgetFor(c, null);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(pkg, layout);
            v.setTextViewText(c.getResources().getIdentifier("pw_today", "id", pkg), "₹" + Base.money(today));
            v.setTextViewText(c.getResources().getIdentifier("pw_month", "id", pkg), Str.t("month_total") + " ₹" + Base.money(month));
            v.setTextViewText(c.getResources().getIdentifier("pw_budget", "id", pkg), budget > 0 ? Str.t("budget_left") + " ₹" + Base.money(budget - month) : "");
            Intent add = new Intent(Intent.ACTION_VIEW, Uri.parse("rattle://add")).setPackage(pkg);
            v.setOnClickPendingIntent(c.getResources().getIdentifier("pw_add", "id", pkg), Ext.activityPi(c, 8101, add));
            v.setOnClickPendingIntent(c.getResources().getIdentifier("pw_root", "id", pkg), Ext.activityPi(c, 8102, new Intent(c, HistoryActivity.class)));
            m.updateAppWidget(id, v);
        }
    }
}
