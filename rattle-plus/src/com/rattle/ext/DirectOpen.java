package com.rattle.ext;

import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

/**
 * Opens an activity straight from a background service (shake / wake word).
 * Android blocks background activity starts unless the app has a visible window, so with
 * "Display over other apps" allowed we briefly add an invisible, non-touchable overlay window,
 * start the activity, then remove the overlay. Works on Android 10–16.
 */
final class DirectOpen {
    private DirectOpen() {}

    static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c);
    }

    /** @return false if it could not try (no overlay permission). */
    static boolean start(Context ctx, Intent intent) {
        if (Build.VERSION.SDK_INT < 29) {
            try { ctx.startActivity(intent); return true; } catch (Throwable t) { Ext.log(ctx, t); return false; }
        }
        if (!allowed(ctx)) return false;
        final Context c = ctx.getApplicationContext();
        new Handler(Looper.getMainLooper()).post(() -> {
            WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
            View v = new View(c);
            boolean added = false;
            try {
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.TOP | Gravity.START;
                lp.alpha = 0.5f; // below the 0.8 limit, so touches pass through; nothing is drawn anyway
                lp.setTitle("RattleBridge");
                wm.addView(v, lp);
                added = true;
            } catch (Throwable t) { Ext.log(c, t); }
            final boolean wasAdded = added;
            Handler h = new Handler(Looper.getMainLooper());
            h.postDelayed(() -> {
                try { c.startActivity(intent); } catch (Throwable t) { Ext.log(c, t); }
            }, wasAdded ? 120 : 0);
            if (wasAdded) h.postDelayed(() -> { try { wm.removeView(v); } catch (Throwable ignore) {} }, 1800);
        });
        return true;
    }
}
