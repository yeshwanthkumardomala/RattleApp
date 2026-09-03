package com.rattle.app.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.rattle.app.MainActivity
import com.rattle.app.QuickAddActivity
import com.rattle.app.data.preferences.UserPreferencesRepository
import com.rattle.app.sensor.ShakeDetector
import com.rattle.app.sensor.WakeWordDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ShakeService : Service() {

    private var shakeDetector: ShakeDetector? = null
    private var wakeWordDetector: WakeWordDetector? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private lateinit var prefsRepo: UserPreferencesRepository
    private var detectWhenScreenOff = false
    private var isScreenOn = true
    private var wakeWordEnabled = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOn = false
                    wakeWordDetector?.stopListening()
                    if (!detectWhenScreenOff) {
                        shakeDetector?.unregister()
                        Log.d("ShakeService", "Screen off: paused gesture & voice sensors to preserve battery")
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                    shakeDetector?.register()
                    if (wakeWordEnabled) {
                        wakeWordDetector?.startListening()
                    }
                    Log.d("ShakeService", "Screen on: resumed gesture sensor")
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefsRepo = UserPreferencesRepository(this)

        try {
            createServiceNotificationChannel()
            val notification = buildForegroundNotification()

            val hasMicPermission = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val serviceType = if (hasMicPermission && wakeWordEnabled) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                }
                try {
                    startForeground(NOTIFICATION_ID, notification, serviceType)
                } catch (e: Exception) {
                    Log.e("ShakeService", "startForeground specialUse failed: ${e.message}")
                    try {
                        startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
                    } catch (e2: Exception) {
                        startForeground(NOTIFICATION_ID, notification)
                    }
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } catch (e: Exception) {
                    startForeground(NOTIFICATION_ID, notification)
                }
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Throwable) {
            Log.e("ShakeService", "startForeground fatal caught: ${e.message}")
        }

        shakeDetector = ShakeDetector(this) {
            onGestureFlickOccurred()
        }
        shakeDetector?.register()

        wakeWordDetector = WakeWordDetector(this) { spokenCommand ->
            launchQuickAddForVoice(spokenCommand)
        }

        // Register screen state receiver
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        registerReceiver(screenReceiver, filter)

        serviceScope.launch {
            prefsRepo.userPreferencesFlow.collectLatest { prefs ->
                detectWhenScreenOff = prefs.detectWhenScreenOff
                wakeWordEnabled = prefs.wakeWordEnabled

                shakeDetector?.setEnabled(prefs.shakeEnabled)
                shakeDetector?.setSensitivity(prefs.shakeSensitivity)
                val activeStyle = prefs.gestureStyle
                shakeDetector?.setGestureStyle(activeStyle)

                if (prefs.shakeEnabled && (isScreenOn || detectWhenScreenOff)) {
                    shakeDetector?.register()
                } else {
                    shakeDetector?.unregister()
                }

                if (wakeWordEnabled && isScreenOn) {
                    wakeWordDetector?.setEnabled(true)
                } else {
                    wakeWordDetector?.setEnabled(false)
                }

                updateForegroundNotification(activeStyle)
            }
        }

        Log.d("ShakeService", "ShakeService active with Moto Precision & Voice engine")
    }

    private fun launchQuickAddForVoice(spokenCommand: String) {
        Log.d("ShakeService", "Voice Wake Word captured: '$spokenCommand' -> Launching QuickAddActivity")

        val intent = Intent(this, QuickAddActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra("trigger_source", "voice_wake_word")
            if (spokenCommand.isNotBlank()) {
                putExtra("spoken_command", spokenCommand)
            }
        }

        try {
            startActivity(intent)
        } catch (e: Exception) {
            Log.e("ShakeService", "Direct voice activity start failed, launching high-priority full-screen notification", e)
            showQuickAddNotification("Voice Wake-Up Activated 🎙️", spokenCommand)
        }
    }

    private fun onGestureFlickOccurred() {
        Log.d("ShakeService", "Gesture detected! Opening QuickAddActivity")

        val intent = Intent(this, QuickAddActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra("trigger_source", "gesture")
        }

        try {
            startActivity(intent)
        } catch (e: Exception) {
            Log.e("ShakeService", "Direct activity start failed, launching high-priority notification", e)
            showQuickAddNotification("Gesture Detected! ⚡", "")
        }
    }

    private fun showQuickAddNotification(title: String = "Gesture Detected! ⚡", spokenCommand: String = "") {
        val quickIntent = Intent(this, QuickAddActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("trigger_source", if (title.contains("Voice")) "voice_wake_word" else "gesture")
            if (spokenCommand.isNotBlank()) {
                putExtra("spoken_command", spokenCommand)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            201,
            quickIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_input_add)
            .setContentTitle(title)
            .setContentText(if (spokenCommand.isNotBlank()) "Command: \"$spokenCommand\" • Tap to log" else "Tap to record your expense or intention")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(pendingIntent, true)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(QUICK_ADD_NOTIF_ID, notification)
    }

    private fun createServiceNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Shake & Gesture Detection Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Listens for Moto Chop, Twist & Flick gestures to record expenses"
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateForegroundNotification(style: com.rattle.app.data.model.GestureStyle) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(NOTIFICATION_ID, buildForegroundNotification(style))
    }

    private fun buildForegroundNotification(style: com.rattle.app.data.model.GestureStyle = com.rattle.app.data.model.GestureStyle.MOTO_CHOP): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val quickAddIntent = Intent(this, QuickAddActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val quickAddPendingIntent = PendingIntent.getActivity(
            this,
            1,
            quickAddIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = when (style) {
            com.rattle.app.data.model.GestureStyle.MOTO_CHOP -> "Rattle Moto Chop Active ⚡"
            com.rattle.app.data.model.GestureStyle.MOTO_TWIST -> "Rattle Moto Twist Active ⚡"
            com.rattle.app.data.model.GestureStyle.SIMPLE_SHAKE -> "Rattle Quick Shake Active ⚡"
            else -> "Rattle Gesture Detection Active ⚡"
        }
        val subtitle = when (style) {
            com.rattle.app.data.model.GestureStyle.MOTO_CHOP -> "Double-chop phone anytime to log an expense"
            com.rattle.app.data.model.GestureStyle.MOTO_TWIST -> "Double-twist wrist anytime to log an expense"
            com.rattle.app.data.model.GestureStyle.SIMPLE_SHAKE -> "Quickly shake phone to log an expense"
            else -> "Double-flick wrist anytime to log an expense"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(pendingIntent)
            .addAction(
                android.R.drawable.ic_input_add,
                "+ Add Expense",
                quickAddPendingIntent
            )
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY

    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val restartIntent = Intent(applicationContext, ShakeService::class.java)
        val restartPendingIntent = PendingIntent.getService(
            applicationContext,
            999,
            restartIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT
        )
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager
        alarmManager?.set(
            android.app.AlarmManager.RTC,
            System.currentTimeMillis() + 1000,
            restartPendingIntent
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {}
        shakeDetector?.unregister()
        wakeWordDetector?.stopListening()
        serviceScope.cancel()
        Log.d("ShakeService", "ShakeService destroyed")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "rattle_shake_service_channel"
        private const val NOTIFICATION_ID = 1001
        private const val QUICK_ADD_NOTIF_ID = 1002

        fun start(context: Context) {
            try {
                val intent = Intent(context, ShakeService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Throwable) {
                Log.e("ShakeService", "Failed to start ShakeService: ${e.message}")
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ShakeService::class.java)
            context.stopService(intent)
        }
    }
}
