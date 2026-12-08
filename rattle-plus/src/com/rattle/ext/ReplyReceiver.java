package com.rattle.ext;

import android.app.Notification;
import android.app.RemoteInput;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import java.util.List;

/** Reply-to-log: type "120 lunch" (or "spent 150 on lunch and 450 groceries") in the notification. */
public class ReplyReceiver extends BroadcastReceiver {
    public static final String KEY = "rattle_reply";

    @Override public void onReceive(Context c, Intent i) {
        Bundle r = RemoteInput.getResultsFromIntent(i);
        CharSequence cs = r == null ? null : r.getCharSequence(KEY);
        if (cs == null) return;
        String text = cs.toString().trim();
        PendingResult pr = goAsync();
        new Thread(() -> {
            String msg;
            try {
                List<Db.Expense> l = QuickParse.parse(c, text);
                StringBuilder b = new StringBuilder();
                for (Db.Expense e : l) { Db.upsertExpense(c, e); b.append(Str.f("logged", Base.money(e.amount), e.label())).append("  "); }
                msg = l.isEmpty() ? "Couldn't find an amount in \"" + text + "\"" : b.toString().trim();
            } catch (Throwable t) { Ext.log(c, t); msg = "Error: " + t.getMessage(); }
            Notification n = Tick.builder(c, Ext.CH_MAIN).setContentTitle(msg).setTimeoutAfter(6000).build();
            Tick.notify(c, 7310, n);
            GestureService.start(c); // re-post the ongoing notification so the reply box resets
            pr.finish();
        }).start();
    }
}
