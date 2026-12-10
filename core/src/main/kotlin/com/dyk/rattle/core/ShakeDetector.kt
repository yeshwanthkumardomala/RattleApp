package com.dyk.rattle.core

import kotlin.math.abs

/**
 * Gesture logic with no Android types (unit-testable on a PC).
 * A "flick" = a sharp acceleration peak followed by an opposite peak 40–380 ms later.
 * The gesture fires on two flicks within 900 ms that start from stillness, which rejects walking,
 * running and continuous shaking. Accelerometer only, so it works on phones without a gyroscope.
 *
 * Moto phones: Moto Actions use "chop twice" (sideways, X axis) for the torch and "twist twice"
 * for the camera. [STYLE_DOUBLE_FLICK] ignores sideways-only chops by default ([avoidMotoChop]),
 * so the two don't fire together.
 */
class ShakeDetector {
    companion object {
        const val STYLE_DOUBLE_FLICK = 0
        const val STYLE_CHOP = 1
        const val STYLE_TWIST = 2
        /** m/s² peak of linear acceleration for low / medium / high sensitivity. */
        val SENS = floatArrayOf(23f, 17f, 12.5f)
    }

    var style = STYLE_DOUBLE_FLICK
    var threshold = SENS[1]
    var twistThreshold = 5.5f
    var cooldownMs = 2500L
    var avoidMotoChop = false
    var lastStrength = 0f
        private set

    private val gravity = FloatArray(3)
    private var gravityInit = false
    private var state = 0
    private var peakSign = 0
    private var peakAxis = 0
    private var peakT = 0L
    private var lastFlickEnd = -1L
    private var lastTrigger = -10_000L
    private var flicks = 0
    private var firstFlickT = 0L
    private var streakStart = -1L
    private var lastLoudSample = -10_000L
    private var lastLoudEnd = -10_000L
    private var gapBeforeStreak = 10_000L

    /** Raw accelerometer (includes gravity); t in ms. Returns true when the gesture fires. */
    fun onAccel(x: Float, y: Float, z: Float, t: Long): Boolean {
        if (!gravityInit) { gravity[0] = x; gravity[1] = y; gravity[2] = z; gravityInit = true }
        val a = 0.85f
        gravity[0] = a * gravity[0] + (1 - a) * x
        gravity[1] = a * gravity[1] + (1 - a) * y
        gravity[2] = a * gravity[2] + (1 - a) * z
        return onLinear(x - gravity[0], y - gravity[1], z - gravity[2], t)
    }

    fun onLinear(lx: Float, ly: Float, lz: Float, t: Long): Boolean {
        if (style == STYLE_TWIST) return false
        val v = floatArrayOf(lx, ly, lz)
        var ax = 0
        for (i in 1..2) if (abs(v[i]) > abs(v[ax])) ax = i
        val value = v[ax]
        val mag = abs(value)
        lastStrength = mag
        if (style == STYLE_CHOP && ax != 0 && mag > threshold) return false
        if (style == STYLE_DOUBLE_FLICK && avoidMotoChop && ax == 0 && mag > threshold) {
            // sideways-only motion = Moto "chop" torch gesture: don't start a flick on it
            if (state == 0) { track(mag, threshold, t); return false }
        }
        return step(ax, value, mag, threshold, t)
    }

    fun onGyro(gx: Float, gy: Float, gz: Float, t: Long): Boolean {
        if (style != STYLE_TWIST) return false
        val mag = abs(gy)
        lastStrength = mag * 4
        return step(1, gy, mag, twistThreshold, t)
    }

    private fun track(mag: Float, thr: Float, t: Long) {
        if (mag > thr * 0.45f) {
            if (streakStart < 0) { streakStart = t; gapBeforeStreak = t - lastLoudEnd }
            lastLoudSample = t
        } else if (streakStart >= 0 && t - lastLoudSample > 60) { lastLoudEnd = lastLoudSample; streakStart = -1 }
    }

    private fun step(ax: Int, value: Float, mag: Float, thr: Float, t: Long): Boolean {
        track(mag, thr, t)
        if (flicks == 1 && t - firstFlickT > 900) flicks = 0
        if (state == 0) {
            val fresh = streakStart >= 0 && t - streakStart < 160 && gapBeforeStreak > 250
            val second = flicks == 1
            if (mag > thr && (fresh || second) && t - lastTrigger > cooldownMs && (lastFlickEnd < 0 || t - lastFlickEnd > 100)) {
                state = 1; peakSign = if (value > 0) 1 else -1; peakAxis = ax; peakT = t
            }
            return false
        }
        val dt = t - peakT
        if (dt > 380) { state = 0; flicks = 0; return false }
        if (ax == peakAxis && value * peakSign < 0 && mag > thr * 0.6f && dt >= 40) {
            state = 0
            lastFlickEnd = t
            if (flicks == 0) { flicks = 1; firstFlickT = peakT; return false }
            if (peakT - firstFlickT in 150..900) {
                flicks = 0; lastTrigger = t; lastFlickEnd = -1
                return true
            }
            flicks = 1; firstFlickT = peakT
        }
        return false
    }

    fun reset() { state = 0; flicks = 0; gravityInit = false; lastFlickEnd = -1 }
}
