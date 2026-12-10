package com.dyk.rattle.core

/**
 * Volume up + volume down pressed together, twice in a row, fires once.
 * "Together" = the two presses are within [chordMs]; the two chords must be [minGapMs]..[windowMs] apart.
 * No Android types, so it is unit-tested on a PC.
 */
class VolumeChord {
    var chordMs = 350L
    var minGapMs = 150L
    var windowMs = 1500L
    private var upT = -10_000L
    private var downT = -10_000L
    private var lastChord = -10_000L
    private var chords = 0

    /** Call on every key press (not release, not auto-repeat). Returns true when the double chord completes. */
    fun onPress(isUp: Boolean, t: Long): Boolean {
        if (isUp) upT = t else downT = t
        if (kotlin.math.abs(upT - downT) > chordMs) return false
        if (t - lastChord < minGapMs) return false // same chord (the second key of it was already counted)
        // a chord is complete: both keys pressed within chordMs
        val prev = lastChord
        lastChord = t
        upT = -10_000L; downT = -10_000L
        if (chords == 1 && t - prev <= windowMs) { chords = 0; lastChord = -10_000L; return true }
        chords = 1
        return false
    }
    fun reset() { chords = 0; upT = -10_000L; downT = -10_000L; lastChord = -10_000L }
}
