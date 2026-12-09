package com.dyk.rattle.capture

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Opens a screen from the background (after a shake). Android only allows that while the app has a
 * visible window, so with "Display over other apps" allowed we add an invisible, non-touchable
 * overlay for a moment, start the screen, then remove the overlay. Works on Android 10–16.
 */
object DirectOpen {
    /** @return false when it can't try (no overlay permission); the caller then shows a notification. */
    fun start(ctx: Context, intent: Intent): Boolean {
        if (!Perms.canOverlay(ctx)) return false
        val c = ctx.applicationContext
        val main = Handler(Looper.getMainLooper())
        main.post {
            val wm = c.getSystemService(WindowManager::class.java)
            val v = View(c)
            var added = false
            try {
                val lp = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT,
                ).apply { gravity = Gravity.TOP or Gravity.START; alpha = 0.5f; title = "RattleBridge" }
                wm.addView(v, lp)
                added = true
            } catch (_: Exception) {}
            main.postDelayed({ try { c.startActivity(intent) } catch (_: Exception) { Notifier.quickFallback(c, intent.getStringExtra("source") ?: "SHAKE") } }, if (added) 120 else 0)
            if (added) main.postDelayed({ try { wm.removeView(v) } catch (_: Exception) {} }, 1800)
        }
        return true
    }
}
