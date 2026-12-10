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
 * Quick entry. Screen on: plain sensor. Screen off (optional): batched wake-up sensor, no wake lock.
 */
class GestureService : Service(), SensorEventListener {
    companion object {
        /** True while the Settings test area is open: the gesture is shown there instead of opening Quick entry. */
        @Volatile var testing = false

        /** Starts or stops the service to match the user's settings (shake, wake word, floating button). */
        fun sync(c: Context) {
            val s = Prefs.now
            val i = Intent(c, GestureService::class.java)
            if ((s.shakeOn && Perms.hasAccel(c)) || s.volumeOn || (s.wakeOn && Perms.hasMic(c)) || (s.bubbleOn && Perms.canOverlay(c))) {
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
    @Volatile private var lastMotion = 0L
    @Volatile private var lastOpen = 0L
    private var torchCb: android.hardware.camera2.CameraManager.TorchCallback? = null

    /** Moto Actions turns the torch on with a double chop. Catch that, turn the torch off again and open Quick entry. */
    private fun watchTorch(on: Boolean) {
        val cm = getSystemService(android.hardware.camera2.CameraManager::class.java) ?: return
        if (!on) { torchCb?.let { cm.unregisterTorchCallback(it) }; torchCb = null; return }
        if (torchCb != null) return
        val cb = object : android.hardware.camera2.CameraManager.TorchCallback() {
            override fun onTorchModeChanged(id: String, enabled: Boolean) {
                if (!enabled || !Prefs.now.motoTorch || testing) return
                if (SystemClock.elapsedRealtime() - lastMotion > 3000) return // torch turned on from the shade/app, not a chop
                try { cm.setTorchMode(id, false) } catch (_: Exception) {}
                triggered()
            }
        }
        cm.registerTorchCallback(cb, android.os.Handler(android.os.Looper.getMainLooper()))
        torchCb = cb
    }

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    if (Prefs.now.screenOff) {
                        // Shake: hardware-batched wake-up sensor, so the phone can sleep between batches (no wake lock).
                        // Wake word (or a phone without wake-up sensors) still needs the CPU awake.
                        stopListening()
                        if (Prefs.now.shakeOn) startListening(batched = true)
                        if (wake != null || (Prefs.now.shakeOn && !listeningBatched)) holdCpu()
                    } else { stopListening(); wake?.pause() }
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    cpu?.let { if (it.isHeld) it.release() }
                    if (Prefs.now.shakeOn) { stopListening(); startListening(batched = false) }
                    wake?.resume()
                }
            }
        }
    }

    private fun holdCpu() {
        if (cpu == null) cpu = (getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Rattle:listen").apply { setReferenceCounted(false) }
        cpu?.acquire(10 * 60 * 1000L) // renewed every few minutes below, so a crash can never leave it held for hours
        handler.removeCallbacks(renew); handler.postDelayed(renew, 9 * 60 * 1000L)
    }
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val renew = Runnable { if (!(getSystemService(POWER_SERVICE) as PowerManager).isInteractive) holdCpu() }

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
        if (!s.shakeOn && !s.wakeOn && !s.bubbleOn && !s.volumeOn) { stopSelf(); return START_NOT_STICKY }
        val micOk = goForeground()
        configure()
        val interactive = (getSystemService(POWER_SERVICE) as PowerManager).isInteractive
        if (s.shakeOn && (interactive || s.screenOff)) startListening(batched = !interactive) else if (!s.shakeOn) stopListening()
        watchTorch(s.shakeOn && s.motoTorch)
        volumeKeys(s.volumeOn)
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

    // ---- Volume up + down together, twice. No accessibility permission: a silent media session receives the volume keys.
    private var session: android.media.session.MediaSession? = null
    private val chord = com.dyk.rattle.core.VolumeChord()
    private var lastVolOpen = 0L

    private fun volumeKeys(on: Boolean) {
        if (!on) { session?.let { it.isActive = false; it.release() }; session = null; return }
        if (session != null) return
        val ms = android.media.session.MediaSession(this, "RattleVolume")
        ms.setCallback(object : android.media.session.MediaSession.Callback() {}) // without a callback Android drops volume-key events
        ms.setPlaybackToRemote(object : android.media.VolumeProvider(android.media.VolumeProvider.VOLUME_CONTROL_RELATIVE, 100, 50) {
            override fun onAdjustVolume(direction: Int) { onVolumeKey(direction) }
        })
        ms.setPlaybackState(android.media.session.PlaybackState.Builder().setState(android.media.session.PlaybackState.STATE_PLAYING, 0, 0f).setActions(0).build())
        ms.isActive = true
        session = ms
    }

    private fun onVolumeKey(direction: Int) {
        if (direction == 0) return
        // keep the volume keys working normally: pass the press on to Android's own volume handling
        // (a named stream, not "suggested": that would route straight back into this session and loop)
        try {
            val am = getSystemService(android.media.AudioManager::class.java)
            am.adjustStreamVolume(if (am.isMusicActive) android.media.AudioManager.STREAM_MUSIC else android.media.AudioManager.STREAM_RING,
                if (direction > 0) android.media.AudioManager.ADJUST_RAISE else android.media.AudioManager.ADJUST_LOWER, android.media.AudioManager.FLAG_SHOW_UI)
        } catch (_: Exception) {}
        if (testing || !Prefs.now.volumeOn) return
        val now = SystemClock.elapsedRealtime()
        if (chord.onPress(direction > 0, now) && now - lastVolOpen > 2000) {
            lastVolOpen = now
            if (Prefs.now.shakeVibrate) vibrate(this)
            openQuick(Source.VOLUME)
        }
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
        if (listening) { val b = listeningBatched; stopListening(); startListening(b) }
    }

    private var listeningBatched = false

    /** [batched]: wake-up sensor + 300 ms hardware FIFO (screen off), the CPU wakes ~3x a second instead of 50x. */
    private fun startListening(batched: Boolean = false) {
        if (listening) return
        fun sensor(type: Int): Sensor? = (if (batched) sm.getDefaultSensor(type, true) else null) ?: sm.getDefaultSensor(type)
        val acc = sensor(Sensor.TYPE_ACCELEROMETER) ?: return
        val useBatch = batched && acc.isWakeUpSensor
        val latency = if (useBatch) 300_000 else 0
        sm.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME, latency)
        if (detector.style == ShakeDetector.STYLE_TWIST) sensor(Sensor.TYPE_GYROSCOPE)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME, if (useBatch && it.isWakeUpSensor) latency else 0) }
        listeningBatched = useBatch
        listening = true
    }

    private fun stopListening() {
        if (!listening) return
        sm.unregisterListener(this)
        listening = false
        detector.reset()
    }

    override fun onSensorChanged(e: SensorEvent) {
        val t = e.timestamp / 1_000_000L // event time (same clock as elapsedRealtime), correct even when events arrive in batches
        val fired = when (e.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> detector.onAccel(e.values[0], e.values[1], e.values[2], t)
            Sensor.TYPE_GYROSCOPE -> detector.onGyro(e.values[0], e.values[1], e.values[2], t)
            else -> false
        }
        if (e.sensor.type == Sensor.TYPE_ACCELEROMETER && detector.lastStrength > detector.threshold * 0.6f) lastMotion = t
        if (fired) triggered()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun triggered() {
        if (testing || !Prefs.now.shakeOn) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastOpen < 2500) return // shake and Moto torch can both fire for one gesture
        lastOpen = now
        if (Prefs.now.shakeVibrate) vibrate(this)
        openQuick(Source.SHAKE)
    }

    override fun onDestroy() {
        stopListening()
        watchTorch(false)
        wake?.stop(); wake = null
        bubble?.hide(); bubble = null
        volumeKeys(false)
        handler.removeCallbacks(renew)
        cpu?.let { if (it.isHeld) it.release() }
        try { unregisterReceiver(screen) } catch (_: Exception) {}
        super.onDestroy()
    }
}
