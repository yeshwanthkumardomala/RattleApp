package com.rattle.ext;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import java.util.Locale;

/** "Paid ✓" on a bill reminder → logs the expense, marks the month paid. */
public class PaidReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        long id = i.getLongExtra("id", 0);
        PendingResult pr = goAsync();
        new Thread(() -> {
            try { markPaid(c, id, i.getStringExtra("ym")); ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel((int) (9000 + id)); }
            catch (Throwable t) { Ext.log(c, t); } finally { pr.finish(); }
        }).start();
    }

    static void markPaid(Context c, long id) { markPaid(c, id, null); }

    /** ym = the bill's month (yyyy-MM). Paying the same month twice logs it only once. */
    static synchronized void markPaid(Context c, long id, String ym) {
        if (ym == null) ym = new java.text.SimpleDateFormat("yyyy-MM", Locale.US).format(System.currentTimeMillis());
        Cursor q = Db.ext(c).rawQuery("SELECT name,amount,category,wallet_id,last_paid FROM reminders WHERE id=?", new String[]{"" + id});
        if (!q.moveToFirst() || ym.equals(q.getString(4))) { q.close(); return; }
        Db.Expense e = new Db.Expense();
        e.merchant = q.getString(0); e.amount = q.getDouble(1); e.category = q.getString(2); e.walletId = q.getLong(3);
        e.source = "REMINDER"; e.ts = System.currentTimeMillis();
        q.close();
        if (e.amount > 0) Db.upsertExpense(c, e);
        ContentValues v = new ContentValues();
        v.put("last_paid", ym);
        v.put("updated_at", System.currentTimeMillis());
        Db.ext(c).update("reminders", v, "id=?", new String[]{"" + id});
    }
}
