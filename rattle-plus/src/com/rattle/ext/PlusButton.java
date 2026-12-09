package com.rattle.ext;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * One app: Rattle+ has no launcher icon of its own. A small ⚡ button sits on the main Rattle screen,
 * just above the Quick Add button, and opens the Rattle+ hub (history, reports, reminders, backup, shake…).
 */
final class PlusButton implements Application.ActivityLifecycleCallbacks {
    static final String MAIN = "com.rattle.app.MainActivity", TAG = "rattle_plus_button";

    @Override public void onActivityResumed(Activity a) {
        if (!MAIN.equals(a.getClass().getName())) return;
        try {
            ViewGroup content = a.findViewById(android.R.id.content);
            if (content == null || content.findViewWithTag(TAG) != null) return;
            float d = a.getResources().getDisplayMetrics().density;
            TextView b = new TextView(a);
            b.setTag(TAG);
            b.setText("⚡");
            b.setTextSize(20);
            b.setGravity(Gravity.CENTER);
            b.setTextColor(0xFF101010);
            b.setContentDescription("Rattle+ tools: history, reports, reminders, backup, shake");
            GradientDrawable bg = new GradientDrawable(); bg.setShape(GradientDrawable.OVAL); bg.setColor(0xFFC5A059);
            b.setBackground(bg);
            if (Build.VERSION.SDK_INT >= 21) b.setElevation(6 * d);
            int size = Math.round(44 * d);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size, Gravity.BOTTOM | Gravity.END);
            lp.rightMargin = Math.round(22 * d);
            lp.bottomMargin = Math.round(167 * d); // above the Quick Add button
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> a.startActivity(new Intent(a, HubActivity.class)));
            b.setOnLongClickListener(v -> { Toast.makeText(a, "Rattle+: history, reports, reminders, splits, backup, shake & voice", Toast.LENGTH_LONG).show(); return true; });
            if (Build.VERSION.SDK_INT >= 20) {
                b.setOnApplyWindowInsetsListener((v, ins) -> {
                    FrameLayout.LayoutParams l = (FrameLayout.LayoutParams) v.getLayoutParams();
                    l.bottomMargin = Math.round(167 * d) + ins.getSystemWindowInsetBottom();
                    v.setLayoutParams(l);
                    // hide while the keyboard is open (bottom inset much larger than a nav bar)
                    v.setVisibility(ins.getSystemWindowInsetBottom() > 200 * d ? View.GONE : View.VISIBLE);
                    return ins;
                });
            }
            content.addView(b);
            b.requestApplyInsets();
        } catch (Throwable t) { Ext.log(a, t); }
    }

    @Override public void onActivityCreated(Activity a, Bundle b) {}
    @Override public void onActivityStarted(Activity a) {}
    @Override public void onActivityPaused(Activity a) {}
    @Override public void onActivityStopped(Activity a) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
    @Override public void onActivityDestroyed(Activity a) {}
}
