package com.dyk.rattle.capture

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.dyk.rattle.core.ShakeDetector
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Source

/**
 * Listens for the shake gesture while the screen is on (including the lock screen) and opens
 * Quick entry. Stops listening when the screen turns off, so it costs almost no battery.
 */
class GestureService : Service(), SensorEventListener {
    companion object {
        /** True while the Settings test area is open: the gesture is shown there instead of opening Quick entry. */
        @Volatile var testing = false

        /** Starts or stops the service to match the user's settings (shake, wake word, floating button). */
        fun sync(c: Context) {
            val s = Prefs.now
            val i = Intent(c, GestureService::class.java)
            if ((s.shakeOn && Perms.hasAccel(c)) || (s.wakeOn && Perms.hasMic(c)) || (s.bubbleOn && Perms.canOverlay(c))) {
                try { c.startForegroundService(i) } catch (_: Exception) { /* background start not allowed now; will start on next app open */ }
            } else c.stopService(i)
        }

        /** Haptic confirmation, following the user's Haptics setting (off / subtle / strong). */
        fun vibrate(c: Context) {
            val level = Prefs.now.haptics
            if (level == 0) return
            val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) (c.getSystemService(VibratorManager::class.java)).defaultVibrator
            else @Suppress("DEPRECATION") (c.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
            if (level >= 2) v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 45, 60, 45), intArrayOf(0, 255, 0, 255), -1))
            else v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 22, 70, 22), -1))
        }
    }

    private lateinit var sm: SensorManager
    private val detector = ShakeDetector()
    private var listening = false
    private var wake: WakeEngine? = null
    private var bubble: Bubble? = null

    private var cpu: PowerManager.WakeLock? = null

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    if (Prefs.now.screenOff) {
                        // keep the CPU awake (screen stays off) so the gesture / wake word still work in the pocket or on the desk
                        if (cpu == null) cpu = (getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Rattle:listen").apply { setReferenceCounted(false) }
                        cpu?.acquire(8 * 60 * 60 * 1000L)
                    } else { stopListening(); wake?.pause() }
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    cpu?.let { if (it.isHeld) it.release() }
                    if (Prefs.now.shakeOn) startListening(); wake?.resume()
                }
            }
        }
    }

    /** Opens Quick entry: over the current app, or (screen off / locked) by waking the phone. */
    private fun openQuick(source: String, mode: String? = null) {
        val i = Notifier.quickEntryIntent(this, source).apply { if (mode != null) putExtra("mode", mode) }
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val km = getSystemService(android.app.KeyguardManager::class.java)
        if (!pm.isInteractive || km.isKeyguardLocked) Notifier.wakeLaunch(this, i)
        else if (!DirectOpen.start(this, i)) Notifier.quickFallback(this, source)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        sm = getSystemService(SENSOR_SERVICE) as SensorManager
        Notifier.channels(this)
        goForeground()
        registerReceiver(screen, IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT) })
    }

    /** The microphone type is only declared while the wake word is on (and allowed), so the mic indicator stays honest. */
    private fun goForeground(): Boolean {
        val wantMic = Prefs.now.wakeOn && Perms.hasMic(this)
        if (Build.VERSION.SDK_INT >= 34) {
            val special = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            return try { startForeground(Notifier.ID_SERVICE, Notifier.service(this), if (wantMic) special or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else special); wantMic }
            catch (_: Exception) { startForeground(Notifier.ID_SERVICE, Notifier.service(this), special); false }
        } else if (Build.VERSION.SDK_INT >= 30 && wantMic) {
            return try { startForeground(Notifier.ID_SERVICE, Notifier.service(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE); true }
            catch (_: Exception) { startForeground(Notifier.ID_SERVICE, Notifier.service(this)); false }
        }
        startForeground(Notifier.ID_SERVICE, Notifier.service(this))
        return wantMic
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val s = Prefs.now
        if (!s.shakeOn && !s.wakeOn && !s.bubbleOn) { stopSelf(); return START_NOT_STICKY }
        val micOk = goForeground()
        configure()
        val interactive = (getSystemService(POWER_SERVICE) as PowerManager).isInteractive
        if (s.shakeOn && (interactive || s.screenOff)) startListening() else if (!s.shakeOn) stopListening()
        // wake word (offline). Needs the mic type above; when Android refuses it (started from background) it waits for the next app open.
        if (s.wakeOn && micOk) {
            if (wake == null) wake = try { WakeEngine(this) { onWakeWord() } } catch (_: Throwable) { null }
            if (interactive || s.screenOff) wake?.resume()
        } else { wake?.stop(); wake = null }
        // floating button
        if (s.bubbleOn && Perms.canOverlay(this)) { if (bubble == null) bubble = Bubble(this).also { it.show() } }
        else { bubble?.hide(); bubble = null }
        return START_STICKY
    }

    private fun onWakeWord() {
        if (testing) return
        vibrate(this)
        openQuick(Source.VOICE, "voice")
    }

    private fun configure() {
        val s = Prefs.now
        detector.style = s.shakeStyle
        detector.threshold = ShakeDetector.SENS[s.shakeSensitivity.coerceIn(0, 2)]
        detector.avoidMotoChop = s.avoidMotoChop
        detector.reset()
        if (listening) { stopListening(); startListening() }
    }

    private fun startListening() {
        if (listening) return
        val acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        sm.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME)
        if (detector.style == ShakeDetector.STYLE_TWIST) sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        listening = true
    }

    private fun stopListening() {
        if (!listening) return
        sm.unregisterListener(this)
        listening = false
        detector.reset()
    }

    override fun onSensorChanged(e: SensorEvent) {
        val t = SystemClock.elapsedRealtime()
        val fired = when (e.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> detector.onAccel(e.values[0], e.values[1], e.values[2], t)
            Sensor.TYPE_GYROSCOPE -> detector.onGyro(e.values[0], e.values[1], e.values[2], t)
            else -> false
        }
        if (fired) triggered()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun triggered() {
        if (testing || !Prefs.now.shakeOn) return
        if (Prefs.now.shakeVibrate) vibrate(this)
        openQuick(Source.SHAKE)
    }

    override fun onDestroy() {
        stopListening()
        wake?.stop(); wake = null
        bubble?.hide(); bubble = null
        cpu?.let { if (it.isHeld) it.release() }
        try { unregisterReceiver(screen) } catch (_: Exception) {}
        super.onDestroy()
    }
}
