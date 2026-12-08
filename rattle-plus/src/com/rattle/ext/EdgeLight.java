package com.rattle.ext;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;

/** Short brass glow around the screen edges when a gesture/wake word is caught (needs "display over apps"; otherwise vibration only). */
public final class EdgeLight {
    public static void flash(Context c) {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(c)) return;
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
                View v = new View(c) {
                    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                    @Override protected void onDraw(Canvas cv) {
                        float w = getResources().getDisplayMetrics().density * 6;
                        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); p.setColor(0xFFC5A059);
                        p.setAlpha((int) (255 * getAlpha()));
                        cv.drawRoundRect(new RectF(w / 2, w / 2, getWidth() - w / 2, getHeight() - w / 2), w * 6, w * 6, p);
                    }
                };
                int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, type,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                        PixelFormat.TRANSLUCENT);
                wm.addView(v, lp);
                ValueAnimator a = ValueAnimator.ofFloat(0f, 1f, 0f);
                a.setDuration(700);
                a.addUpdateListener(x -> { v.setAlpha((float) x.getAnimatedValue()); v.invalidate(); });
                a.addListener(new android.animation.AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(android.animation.Animator an) { try { wm.removeView(v); } catch (Throwable ignored) {} }
                });
                a.start();
            } catch (Throwable t) { Ext.log(c, t); }
        });
    }
}
