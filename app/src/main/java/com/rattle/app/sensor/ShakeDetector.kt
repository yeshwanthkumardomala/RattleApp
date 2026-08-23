package com.rattle.app.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.rattle.app.data.model.GestureStyle
import com.rattle.app.data.model.ShakeSensitivity
import kotlin.math.abs
import kotlin.math.sqrt

class ShakeDetector(
    private val context: Context,
    private var gestureStyle: GestureStyle = GestureStyle.DOUBLE_FLICK,
    private val onShakeDetected: () -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val sensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    private var currentSensitivity = ShakeSensitivity.MEDIUM
    private var isEnabled = true
    private var isRegistered = false

    // Previous sensor values for jerk derivative & direction-reversal
    private var prevX = 0f
    private var prevY = 0f
    private var prevZ = 0f
    private var prevTimestamp: Long = 0

    // Cycle tracking state
    private var isPositiveHalfWave = false
    private var halfWaveStartTime: Long = 0
    private var completedCycles = 0
    private var firstCycleTime: Long = 0
    private var lastTriggerTimestamp: Long = 0

    private val minHalfWaveMs = 40L
    private val maxHalfWaveMs = 320L
    private val maxCycleGapMs = 850L
    private val triggerCooldownMs = 1400L

    fun setSensitivity(sensitivity: ShakeSensitivity) {
        this.currentSensitivity = sensitivity
    }

    fun setGestureStyle(style: GestureStyle) {
        this.gestureStyle = style
        resetState()
    }

    fun setEnabled(enabled: Boolean) {
        this.isEnabled = enabled
        if (!enabled && isRegistered) {
            unregister()
        }
    }

    fun register() {
        if (!isEnabled || isRegistered) return
        if (sensorManager != null && sensor != null) {
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
            isRegistered = true
            Log.d("ShakeDetector", "Registered Direction-Reversal Gesture engine ($gestureStyle)")
        }
    }

    fun unregister() {
        if (isRegistered && sensorManager != null) {
            sensorManager.unregisterListener(this)
            isRegistered = false
            resetState()
            Log.d("ShakeDetector", "Unregistered gesture sensor")
        }
    }

    private fun resetState() {
        isPositiveHalfWave = false
        halfWaveStartTime = 0L
        completedCycles = 0
        firstCycleTime = 0L
        prevX = 0f
        prevY = 0f
        prevZ = 0f
        prevTimestamp = 0L
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (!isEnabled || event == null) return

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val now = System.currentTimeMillis()

        if (now - lastTriggerTimestamp < triggerCooldownMs) {
            return
        }

        // Calculate delta jerk
        val dX = x - prevX
        val dY = y - prevY
        val dZ = z - prevZ
        prevX = x
        prevY = y
        prevZ = z

        // Normalized G-Force
        val gX = x / SensorManager.GRAVITY_EARTH
        val gY = y / SensorManager.GRAVITY_EARTH
        val gZ = z / SensorManager.GRAVITY_EARTH
        val gForce = sqrt((gX * gX + gY * gY + gZ * gZ).toDouble()).toFloat()

        // Jerk magnitude in m/s^2
        val jerk = sqrt((dX * dX + dY * dY + dZ * dZ).toDouble()).toFloat()
        val jerkThreshold = currentSensitivity.thresholdG * 7.5f

        // Check if cycle sequence timed out
        if (completedCycles > 0 && (now - firstCycleTime > maxCycleGapMs * completedCycles)) {
            completedCycles = 0
            firstCycleTime = 0L
        }

        // Direction-Reversal State Machine
        if (!isPositiveHalfWave) {
            // Looking for forward jerk peak
            if (gForce >= currentSensitivity.thresholdG && jerk >= jerkThreshold) {
                isPositiveHalfWave = true
                halfWaveStartTime = now
            }
        } else {
            // Looking for immediate opposing rebound wave
            val duration = now - halfWaveStartTime
            if (duration in minHalfWaveMs..maxHalfWaveMs) {
                // If strong deceleration or direction change
                if (jerk >= jerkThreshold * 0.7f) {
                    // ONE COMPLETE DIRECTION-REVERSAL CYCLE CONFIRMED!
                    isPositiveHalfWave = false
                    completedCycles++
                    if (firstCycleTime == 0L) {
                        firstCycleTime = now
                    }

                    // Check if required cycles met
                    if (completedCycles >= gestureStyle.cyclesRequired) {
                        lastTriggerTimestamp = now
                        resetState()
                        triggerDoubleFlickHaptic()
                        onShakeDetected()
                    } else {
                        triggerLightTickHaptic()
                    }
                }
            } else if (duration > maxHalfWaveMs) {
                // Half-wave timed out without rebound, reset to half-wave search
                isPositiveHalfWave = false
            }
        }
    }

    private fun triggerLightTickHaptic() {
        try {
            val vibrator = getVibrator()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(18, 80))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(18)
            }
        } catch (_: Exception) {}
    }

    private fun triggerDoubleFlickHaptic() {
        try {
            val vibrator = getVibrator()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0, 35, 45, 65)
                val amplitudes = intArrayOf(0, 190, 0, 255)
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(longArrayOf(0, 35, 45, 65), -1)
            }
        } catch (_: Exception) {}
    }

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
