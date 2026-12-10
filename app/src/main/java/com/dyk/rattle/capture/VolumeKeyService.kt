package com.dyk.rattle.capture

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.dyk.rattle.core.VolumeChord
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Source

/**
 * Press volume up + down together, twice, to open Quick entry (works over any app and on the lock screen
 * while the screen is on). Uses Android's accessibility key filter, the only way an app can see volume keys.
 * Rattle reads nothing from the screen: it listens to no accessibility events, only these two keys.
 */
class VolumeKeyService : AccessibilityService() {
    private val chord = VolumeChord()
    private var lastOpen = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onKeyEvent(e: KeyEvent): Boolean {
        if (e.action != KeyEvent.ACTION_DOWN || e.repeatCount != 0) return false
        if (e.keyCode != KeyEvent.KEYCODE_VOLUME_UP && e.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) return false
        Prefs.init(applicationContext)
        if (!Prefs.now.volumeOn || GestureService.testing) return false
        val fired = chord.onPress(e.keyCode == KeyEvent.KEYCODE_VOLUME_UP, SystemClock.elapsedRealtime())
        if (fired) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastOpen < 2000) return false
            lastOpen = now
            if (Prefs.now.shakeVibrate) GestureService.vibrate(this)
            try { startActivity(Notifier.quickEntryIntent(this, Source.VOLUME)) } catch (_: Exception) {}
            return true
        }
        return false
    }
}
