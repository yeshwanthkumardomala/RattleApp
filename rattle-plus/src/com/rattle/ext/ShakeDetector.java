package com.rattle.ext;

/**
 * Pure gesture logic (no Android types → unit-testable on a PC).
 * A "flick" = sharp acceleration peak followed by an opposite-direction peak 40–380 ms later.
 * Trigger = two flicks within 900 ms, starting from relative stillness (rejects walking/running/continuous shaking).
 * Works with accelerometer only (Samsung M14-class phones); gyroscope, when present, only adds the TWIST style.
 */
public final class ShakeDetector {
    public static final int STYLE_DOUBLE_FLICK = 0, STYLE_CHOP = 1, STYLE_TWIST = 2;
    public static final float[] SENS = {23f, 17f, 12.5f}; // m/s² linear accel: low / medium / high sensitivity

    public int style = STYLE_DOUBLE_FLICK;
    public float threshold = SENS[1];
    public float twistThreshold = 5.5f;   // rad/s
    public long cooldownMs = 2500;

    private final float[] gravity = new float[3];
    private boolean gravityInit;
    private int state; // 0 idle, 1 waiting for reversal
    private int peakSign, peakAxis;
    private long peakT, lastFlickEnd = -1, lastTrigger = -10_000;
    private int flicks;
    private long firstFlickT;
    public float lastStrength; // for the live test meter

    /** Feed raw accelerometer (includes gravity). t in ms. Returns true when the gesture fires. */
    public boolean onAccel(float x, float y, float z, long t) {
        if (!gravityInit) { gravity[0] = x; gravity[1] = y; gravity[2] = z; gravityInit = true; }
        final float a = 0.85f;
        gravity[0] = a * gravity[0] + (1 - a) * x;
        gravity[1] = a * gravity[1] + (1 - a) * y;
        gravity[2] = a * gravity[2] + (1 - a) * z;
        return onLinear(x - gravity[0], y - gravity[1], z - gravity[2], t);
    }

    /** Feed gravity-free linear acceleration (TYPE_LINEAR_ACCELERATION or derived). */
    public boolean onLinear(float lx, float ly, float lz, long t) {
        if (style == STYLE_TWIST) return false;
        float[] v = {lx, ly, lz};
        int ax = 0;
        for (int i = 1; i < 3; i++) if (Math.abs(v[i]) > Math.abs(v[ax])) ax = i;
        float val = v[ax];
        float mag = Math.abs(val);
        lastStrength = mag;
        if (style == STYLE_CHOP && ax != 0 && mag > threshold) return false; // chop = sideways (X axis) motion
        return step(ax, val, mag, threshold, t);
    }

    /** Feed gyroscope (rad/s). Only used by the TWIST style. */
    public boolean onGyro(float gx, float gy, float gz, long t) {
        if (style != STYLE_TWIST) return false;
        float mag = Math.abs(gy);
        lastStrength = mag * 4;
        return step(1, gy, mag, twistThreshold, t);
    }

    private long streakStart = -1, lastLoudSample = -10_000, lastLoudEnd = -10_000, gapBeforeStreak = 10_000;

    private boolean step(int ax, float val, float mag, float thr, long t) {
        // track "loud streaks" to require stillness before the first flick
        if (mag > thr * 0.45f) {
            if (streakStart < 0) { streakStart = t; gapBeforeStreak = t - lastLoudEnd; }
            lastLoudSample = t;
        } else if (streakStart >= 0 && t - lastLoudSample > 60) { lastLoudEnd = lastLoudSample; streakStart = -1; }
        if (flicks == 1 && t - firstFlickT > 900) flicks = 0;
        if (state == 0) {
            boolean fresh = streakStart >= 0 && t - streakStart < 160 && gapBeforeStreak > 250;
            boolean second = flicks == 1;
            if (mag > thr && (fresh || second) && t - lastTrigger > cooldownMs && (lastFlickEnd < 0 || t - lastFlickEnd > 100)) {
                state = 1; peakSign = val > 0 ? 1 : -1; peakAxis = ax; peakT = t;
            }
            return false;
        }
        long dt = t - peakT;
        if (dt > 380) { state = 0; flicks = 0; return false; }
        if (ax == peakAxis && val * peakSign < 0 && mag > thr * 0.6f && dt >= 40) {
            state = 0;
            lastFlickEnd = t;
            if (flicks == 0) { flicks = 1; firstFlickT = peakT; return false; }
            if (peakT - firstFlickT >= 150 && peakT - firstFlickT <= 900) {
                flicks = 0; lastTrigger = t; lastFlickEnd = -1;
                return true;
            }
            flicks = 1; firstFlickT = peakT;
        }
        return false;
    }

    public void reset() { state = 0; flicks = 0; gravityInit = false; lastFlickEnd = -1; }
}
