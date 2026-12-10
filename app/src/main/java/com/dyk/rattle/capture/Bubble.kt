package com.dyk.rattle.capture

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.ImageView
import android.widget.Toast
import com.dyk.rattle.R
import com.dyk.rattle.data.Prefs
import kotlin.math.abs

/**
 * Small floating "+" button on the screen edge (over any app). Tap: Quick entry. Drag: move it up/down.
 * Long-press: turn it off. Needs "Display over other apps".
 */
class Bubble(private val c: Context) {
    private val wm = c.getSystemService(WindowManager::class.java)
    private var view: ImageView? = null

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (view != null || !Perms.canOverlay(c)) return
        val d = c.resources.displayMetrics.density
        val size = (52 * d).toInt()
        val v = ImageView(c).apply {
            setImageResource(R.drawable.ic_tile)
            val pad = (14 * d).toInt(); setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xE610483B.toInt()) }
            elevation = 6 * d
            contentDescription = "Add expense"
        }
        val lp = WindowManager.LayoutParams(size, size, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (-size * 0.25f).toInt()
            y = c.getSharedPreferences("rattle3", Context.MODE_PRIVATE).getInt("bubble_y", (c.resources.displayMetrics.heightPixels * 0.55f).toInt())
        }
        var downY = 0f; var startY = 0; var moved = false; var downAt = 0L
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { downY = e.rawY; startY = lp.y; moved = false; downAt = System.currentTimeMillis(); v.alpha = 1f }
                MotionEvent.ACTION_MOVE -> {
                    val dy = e.rawY - downY
                    if (abs(dy) > 12 * d) moved = true
                    if (moved) { lp.y = (startY + dy).toInt().coerceIn(0, c.resources.displayMetrics.heightPixels - size); try { wm.updateViewLayout(v, lp) } catch (_: Exception) {} }
                }
                MotionEvent.ACTION_UP -> {
                    v.alpha = 0.85f
                    when {
                        moved -> c.getSharedPreferences("rattle3", Context.MODE_PRIVATE).edit().putInt("bubble_y", lp.y).apply()
                        System.currentTimeMillis() - downAt > 650 -> {
                            Prefs.edit { putBoolean("bubble_on", false) }
                            Toast.makeText(c, "Floating button off. Turn it on again in Rattle › Settings › Capture.", Toast.LENGTH_LONG).show()
                            GestureService.sync(c)
                        }
                        else -> { GestureService.vibrate(c); c.startActivity(Notifier.quickEntryIntent(c, "BUBBLE")) }
                    }
                }
            }
            true
        }
        v.alpha = 0.85f
        try { wm.addView(v, lp); view = v } catch (_: Exception) {}
    }

    fun hide() { view?.let { try { wm.removeView(it) } catch (_: Exception) {} }; view = null }
}
