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
import com.rattle.app.util.OHapticsHelper
import kotlin.math.abs
import kotlin.math.sqrt

class ShakeDetector(
    private val context: Context,
    private var gestureStyle: GestureStyle = GestureStyle.MOTO_CHOP,
    private val onShakeDetected: () -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val linearAccelSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val rawAccelSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val isLinearSensorAvailable = linearAccelSensor != null
    private val mainSensor: Sensor? = linearAccelSensor ?: rawAccelSensor

    private var currentSensitivity = ShakeSensitivity.MEDIUM
    private var isEnabled = true
    private var isRegistered = false

    // Gravity estimation for high-pass filtering when using standard ACCELEROMETER
    private val gravity = FloatArray(3)
    private var isGravityInitialized = false

    // State machine tracking for direction-reversal
    private var isHalfWaveActive = false
    private var halfWaveAxis = -1 // 0 = X, 1 = Y, 2 = Z, 3 = Gyro/Twist
    private var halfWaveDirection = 0 // +1 or -1
    private var halfWaveStartTime = 0L
    private var completedCycles = 0
    private var firstCycleTime = 0L
    private var lastTriggerTimestamp = 0L

    private val minHalfWaveMs = 45L
    private val maxHalfWaveMs = 420L
    private val maxCycleGapMs = 1100L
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
        if (sensorManager != null) {
            mainSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
            gyroSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
            isRegistered = true
            resetState()
            Log.d("ShakeDetector", "Registered Precision Gesture engine ($gestureStyle, linear=$isLinearSensorAvailable, gyro=${gyroSensor != null})")
        }
    }

    fun unregister() {
        if (isRegistered && sensorManager != null) {
            sensorManager.unregisterListener(this)
            isRegistered = false
            resetState()
            Log.d("ShakeDetector", "Unregistered gesture sensors")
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

        // Check if cycle sequence timed out
        if (completedCycles > 0 && (now - firstCycleTime > maxCycleGapMs * completedCycles)) {
            completedCycles = 0
            firstCycleTime = 0L
            isHalfWaveActive = false
        }

        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                if (gestureStyle == GestureStyle.MOTO_TWIST) {
                    processGyroTwist(event, now)
                }
            }
            Sensor.TYPE_LINEAR_ACCELERATION, Sensor.TYPE_ACCELEROMETER -> {
                processAccelerometer(event, now)
            }
        }
    }

    private fun processGyroTwist(event: SensorEvent, now: Long) {
        val wx = event.values[0]
        val wy = event.values[1]
        val wz = event.values[2]

        val twistRate = sqrt((wx * wx + wy * wy + wz * wz).toDouble()).toFloat()
        val twistThreshold = when (currentSensitivity) {
            ShakeSensitivity.HIGH -> 3.2f
            ShakeSensitivity.MEDIUM -> 4.5f
            ShakeSensitivity.LOW -> 5.8f
        }

        val dominantVal = if (abs(wy) > abs(wz)) wy else wz
        val dominantDir = if (dominantVal > 0) 1 else -1

        if (!isHalfWaveActive) {
            if (twistRate >= twistThreshold) {
                isHalfWaveActive = true
                halfWaveAxis = 3
                halfWaveDirection = dominantDir
                halfWaveStartTime = now
            }
        } else if (halfWaveAxis == 3) {
            val duration = now - halfWaveStartTime
            if (duration in minHalfWaveMs..maxHalfWaveMs) {
                if (dominantDir != halfWaveDirection && twistRate >= twistThreshold * 0.65f) {
                    isHalfWaveActive = false
                    completedCycles++
                    if (firstCycleTime == 0L) firstCycleTime = now

                    if (completedCycles >= gestureStyle.cyclesRequired) {
                        fireGestureTrigger(now)
                    } else {
                        triggerLightTickHaptic()
                        isHalfWaveActive = true
                        halfWaveDirection = dominantDir
                        halfWaveStartTime = now
                    }
                }
            } else if (duration > maxHalfWaveMs) {
                isHalfWaveActive = false
            }
        }
    }

    private fun processAccelerometer(event: SensorEvent, now: Long) {
        val linX: Float
        val linY: Float
        val linZ: Float

        if (isLinearSensorAvailable && event.sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) {
            linX = event.values[0]
            linY = event.values[1]
            linZ = event.values[2]
        } else {
            // Apply high-pass filter to isolate dynamic motion from 1.0G static gravity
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

        val absX = abs(linX)
        val absY = abs(linY)
        val absZ = abs(linZ)

        // For Moto Double Chop (Edge 50 style), focus on vertical Y / pitch Z chopping motions
        val isChopMode = gestureStyle == GestureStyle.MOTO_CHOP
        val linearGForce = sqrt((linX * linX + linY * linY + linZ * linZ).toDouble()).toFloat() / SensorManager.GRAVITY_EARTH

        // Sensitivity threshold in m/s^2
        val peakThresholdMs2 = when (gestureStyle) {
            GestureStyle.MOTO_CHOP -> (currentSensitivity.thresholdG * 0.95f) * SensorManager.GRAVITY_EARTH
            GestureStyle.SIMPLE_SHAKE -> (currentSensitivity.thresholdG * 0.90f) * SensorManager.GRAVITY_EARTH
            else -> currentSensitivity.thresholdG * SensorManager.GRAVITY_EARTH
        }

        // Determine dominant axis for current motion
        val maxAxisVal = if (isChopMode) {
            maxOf(absY, absZ)
        } else {
            maxOf(absX, absY, absZ)
        }

        val dominantAxis = when {
            isChopMode -> if (absY >= absZ) 1 else 2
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
            // Phase 1: High-energy directional stroke (e.g. downward chop or side flick)
            val thresholdToMeet = if (isChopMode) currentSensitivity.thresholdG * 0.9f else currentSensitivity.thresholdG
            if (linearGForce >= thresholdToMeet && maxAxisVal >= peakThresholdMs2) {
                isHalfWaveActive = true
                halfWaveAxis = dominantAxis
                halfWaveDirection = if (dominantVal > 0) 1 else -1
                halfWaveStartTime = now
            }
        } else if (halfWaveAxis in 0..2) {
            // Phase 2: Rapid opposite rebound (braking / recovery stroke)
            val duration = now - halfWaveStartTime
            val currentVal = when (halfWaveAxis) {
                0 -> linX
                1 -> linY
                else -> linZ
            }
            val currentDir = if (currentVal > 0) 1 else -1

            if (duration in minHalfWaveMs..maxHalfWaveMs) {
                if (currentDir != halfWaveDirection && abs(currentVal) >= peakThresholdMs2 * 0.65f) {
                    isHalfWaveActive = false
                    completedCycles++
                    if (firstCycleTime == 0L) {
                        firstCycleTime = now
                    }

                    if (completedCycles >= gestureStyle.cyclesRequired) {
                        fireGestureTrigger(now)
                    } else {
                        triggerLightTickHaptic()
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

    private fun fireGestureTrigger(now: Long) {
        lastTriggerTimestamp = now
        resetState()
        triggerSuccessHaptic()
        onShakeDetected()
    }

    private fun triggerLightTickHaptic() {
        OHapticsHelper.playKeyTick(context)
    }

    private fun triggerSuccessHaptic() {
        OHapticsHelper.playGesturePulse(context)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
