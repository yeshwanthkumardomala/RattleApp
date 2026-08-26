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
    // Prioritize TYPE_LINEAR_ACCELERATION (hardware isolated from gravity) if available, otherwise TYPE_ACCELEROMETER
    private val isLinearSensorAvailable = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) != null
    private val sensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var currentSensitivity = ShakeSensitivity.MEDIUM
    private var isEnabled = true
    private var isRegistered = false

    // Gravity estimation for high-pass filtering when using standard ACCELEROMETER
    private val gravity = FloatArray(3)
    private var isGravityInitialized = false

    // State machine tracking for direction-reversal
    private var isHalfWaveActive = false
    private var halfWaveAxis = -1 // 0 = X, 1 = Y, 2 = Z
    private var halfWaveDirection = 0 // +1 or -1
    private var halfWaveStartTime = 0L
    private var completedCycles = 0
    private var firstCycleTime = 0L
    private var lastTriggerTimestamp = 0L

    private val minHalfWaveMs = 50L
    private val maxHalfWaveMs = 380L
    private val maxCycleGapMs = 900L
    private val triggerCooldownMs = 1800L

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
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
            isRegistered = true
            resetState()
            Log.d("ShakeDetector", "Registered Precision Gesture engine ($gestureStyle, linearSensor=$isLinearSensorAvailable)")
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
        isHalfWaveActive = false
        halfWaveAxis = -1
        halfWaveDirection = 0
        halfWaveStartTime = 0L
        completedCycles = 0
        firstCycleTime = 0L
        isGravityInitialized = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (!isEnabled || event == null) return

        val now = System.currentTimeMillis()
        if (now - lastTriggerTimestamp < triggerCooldownMs) {
            return
        }

        val linX: Float
        val linY: Float
        val linZ: Float

        if (isLinearSensorAvailable) {
            linX = event.values[0]
            linY = event.values[1]
            linZ = event.values[2]
        } else {
            // Apply high-pass filter to strip static 1.0G gravity
            if (!isGravityInitialized) {
                gravity[0] = event.values[0]
                gravity[1] = event.values[1]
                gravity[2] = event.values[2]
                isGravityInitialized = true
                return
            }
            val alpha = 0.82f
            gravity[0] = alpha * gravity[0] + (1 - alpha) * event.values[0]
            gravity[1] = alpha * gravity[1] + (1 - alpha) * event.values[1]
            gravity[2] = alpha * gravity[2] + (1 - alpha) * event.values[2]

            linX = event.values[0] - gravity[0]
            linY = event.values[1] - gravity[1]
            linZ = event.values[2] - gravity[2]
        }

        // Dynamic linear G-Force magnitude
        val linearGForce = sqrt((linX * linX + linY * linY + linZ * linZ).toDouble()).toFloat() / SensorManager.GRAVITY_EARTH

        // Peak linear threshold in m/s^2 (e.g. 1.8 * 9.81 = 17.65 m/s^2)
        val peakThresholdMs2 = currentSensitivity.thresholdG * SensorManager.GRAVITY_EARTH

        // Check if cycle sequence timed out
        if (completedCycles > 0 && (now - firstCycleTime > maxCycleGapMs * completedCycles)) {
            completedCycles = 0
            firstCycleTime = 0L
        }

        val absX = abs(linX)
        val absY = abs(linY)
        val absZ = abs(linZ)
        val maxAxisVal = maxOf(absX, absY, absZ)
        val dominantAxis = when {
            absX == maxAxisVal -> 0
            absY == maxAxisVal -> 1
            else -> 2
        }
        val dominantVal = when (dominantAxis) {
            0 -> linX
            1 -> linY
            else -> linZ
        }

        if (!isHalfWaveActive) {
            // Phase 1: Look for initial high-energy directional snap
            if (linearGForce >= currentSensitivity.thresholdG && maxAxisVal >= peakThresholdMs2) {
                isHalfWaveActive = true
                halfWaveAxis = dominantAxis
                halfWaveDirection = if (dominantVal > 0) 1 else -1
                halfWaveStartTime = now
            }
        } else {
            // Phase 2: Look for rapid opposite rebound on the SAME axis
            val duration = now - halfWaveStartTime
            val currentVal = when (halfWaveAxis) {
                0 -> linX
                1 -> linY
                else -> linZ
            }
            val currentDir = if (currentVal > 0) 1 else -1

            if (duration in minHalfWaveMs..maxHalfWaveMs) {
                if (currentDir != halfWaveDirection && abs(currentVal) >= peakThresholdMs2 * 0.70f) {
                    // Confirmed direction-reversal wave!
                    isHalfWaveActive = false
                    completedCycles++
                    if (firstCycleTime == 0L) {
                        firstCycleTime = now
                    }

                    if (completedCycles >= gestureStyle.cyclesRequired) {
                        lastTriggerTimestamp = now
                        resetState()
                        triggerDoubleFlickHaptic()
                        onShakeDetected()
                    } else {
                        triggerLightTickHaptic()
                        // Arm for immediate next half wave
                        isHalfWaveActive = true
                        halfWaveDirection = currentDir
                        halfWaveStartTime = now
                    }
                }
            } else if (duration > maxHalfWaveMs) {
                isHalfWaveActive = false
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
