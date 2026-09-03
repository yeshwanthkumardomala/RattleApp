package com.rattle.app.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import com.rattle.app.QuickAddActivity
import com.rattle.app.R
import com.rattle.app.util.OHapticsHelper
import kotlin.math.abs

/**
 * Ultra-compact, non-intrusive Edge Side Widget (Smart Floating Handle).
 * Docks flush to the left or right bezel like the OnePlus Smart Sidebar / Samsung Edge Panel.
 * Takes minimal screen space (~14dp x 44dp), snaps to edges, and opens Quick Add with 1 tap.
 */
class FloatingBubbleService : Service() {

    private var windowManager: WindowManager? = null
    private var edgePillView: View? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Log.w("FloatingBubbleService", "Overlay permission not granted, stopping service")
            stopSelf()
            return
        }
        setupEdgePill()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupEdgePill() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val widthPx = (14 * resources.displayMetrics.density).toInt()
        val heightPx = (44 * resources.displayMetrics.density).toInt()
        val cornerRadius = 24 * resources.displayMetrics.density

        // Create elegant translucent brass & navy pill background
        val pillBackground = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.parseColor("#E60B1320")) // Translucent dark navy
            setStroke((1.5f * resources.displayMetrics.density).toInt(), Color.parseColor("#D4AF37")) // Polished Brass Gold
            this.cornerRadius = cornerRadius
        }

        val container = FrameLayout(this).apply {
            background = pillBackground
            elevation = 12f
        }

        // Inner vertical gold accent bar
        val indicatorView = View(this).apply {
            val indicatorBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.parseColor("#D4AF37"))
                this.cornerRadius = 4f * resources.displayMetrics.density
            }
            background = indicatorBg
        }
        val indicatorParams = FrameLayout.LayoutParams(
            (3 * resources.displayMetrics.density).toInt(),
            (18 * resources.displayMetrics.density).toInt(),
            Gravity.CENTER
        )
        container.addView(indicatorView, indicatorParams)

        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val screenHeight = displayMetrics.heightPixels

        val params = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenWidth - widthPx // Dock flush to right edge by default
            y = screenHeight / 3
        }

        container.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f
            private var isClick = false

            override fun onTouch(v: View?, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        isClick = true
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - initialTouchX
                        val dy = event.rawY - initialTouchY
                        if (abs(dx) > 8 || abs(dy) > 8) {
                            isClick = false
                        }
                        params.x = (initialX + dx).toInt()
                        params.y = (initialY + dy).toInt()
                        try {
                            windowManager?.updateViewLayout(container, params)
                        } catch (_: Exception) {}
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (isClick) {
                            OHapticsHelper.playKeyTick(this@FloatingBubbleService)
                            val intent = Intent(this@FloatingBubbleService, QuickAddActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra("trigger_source", "edge_pill")
                            }
                            startActivity(intent)
                        } else {
                            // Snap magnetically to the closest screen bezel edge (left or right)
                            val currentCenterX = params.x + widthPx / 2
                            val targetX = if (currentCenterX < screenWidth / 2) 0 else screenWidth - widthPx
                            params.x = targetX
                            try {
                                windowManager?.updateViewLayout(container, params)
                            } catch (_: Exception) {}
                        }
                        return true
                    }
                }
                return false
            }
        })

        edgePillView = container
        try {
            windowManager?.addView(container, params)
            Log.d("FloatingBubbleService", "Ultra-compact Edge Pill added to window")
        } catch (e: Exception) {
            Log.e("FloatingBubbleService", "Failed to add edge pill view", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        edgePillView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {}
        }
        edgePillView = null
        Log.d("FloatingBubbleService", "Edge pill removed")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, FloatingBubbleService::class.java)
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingBubbleService::class.java)
            context.stopService(intent)
        }
    }
}
