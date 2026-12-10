package com.dyk.rattle.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** User preferences, remembered between sessions. Observable so screens update immediately. */
object Prefs {
    private lateinit var sp: SharedPreferences
    private val _state = MutableStateFlow(Settings())
    val state: StateFlow<Settings> = _state
    val now: Settings get() = _state.value

    fun init(c: Context) {
        if (::sp.isInitialized) return
        sp = c.applicationContext.getSharedPreferences("rattle3", Context.MODE_PRIVATE)
        _state.value = read()
    }

    private fun read() = Settings(
        theme = sp.getString("theme", "system")!!,
        accent = sp.getString("accent", "green")!!,
        appIcon = sp.getString("app_icon", "green")!!,
        tourDone = sp.getBoolean("tour_done", false),
        currency = sp.getString("currency", "₹")!!,
        shakeOn = sp.getBoolean("shake_on", false),
        shakeStyle = sp.getInt("shake_style", 0),
        shakeSensitivity = sp.getInt("shake_sens", 1),
        avoidMotoChop = sp.getBoolean("avoid_moto_chop2", false),
        motoTorch = sp.getBoolean("moto_torch", isMoto()),
        shakeVibrate = sp.getBoolean("shake_vibrate", true),
        volumeOn = sp.getBoolean("volume_on", false),
        smsOn = sp.getBoolean("sms_on", false),
        notifOn = sp.getBoolean("notif_on", false),
        sheetsUrl = sp.getString("sheets_url", "")!!,
        sheetsOn = sp.getBoolean("sheets_on", false),
        sheetsLastOk = sp.getLong("sheets_last_ok", 0),
        sheetsLastError = sp.getString("sheets_last_error", "")!!,
        lastWallet = sp.getLong("last_wallet", -1),
        setupCardHidden = sp.getBoolean("setup_hidden", false),
        welcomed = sp.getBoolean("welcomed", false),
        alertsOn = sp.getBoolean("alerts_on", true),
        autoReport = sp.getBoolean("auto_report", true),
        lastAutoReport = sp.getString("last_auto_report", "")!!,
        lockOn = sp.getBoolean("lock_on", false),
        lockAfterMin = sp.getInt("lock_after", 1),
        language = sp.getString("language", "en")!!,
        haptics = sp.getInt("haptics", 1),
        bubbleOn = sp.getBoolean("bubble_on", false),
        wakeOn = sp.getBoolean("wake_on", false),
        autoUpdate = sp.getBoolean("auto_update", true),
        backupReminder = sp.getLong("last_backup", 0),
        rattleId = sp.getString("rattle_id", "")!!,
        personName = sp.getString("person_name", "")!!,
        togetherOwner = sp.getBoolean("together_owner", true),
        sheetsLastPull = sp.getLong("sheets_last_pull", 0),
        screenOff = sp.getBoolean("screen_off", false),
        recurringSkip = sp.getString("recurring_skip", "")!!.split('|').filter { it.isNotBlank() }.toSet(),
    )

    fun edit(block: SharedPreferences.Editor.() -> Unit) {
        sp.edit().apply(block).apply()
        _state.value = read()
    }

    fun isMoto(): Boolean = Build.MANUFACTURER.equals("motorola", ignoreCase = true) || Build.BRAND.equals("motorola", ignoreCase = true)
}

data class Settings(
    val accent: String = "green",          // green | midnight | saffron
    val appIcon: String = "green",         // launcher icon variant
    val tourDone: Boolean = false,         // first-launch intro shown
    val theme: String = "system",          // system | light | dark
    val currency: String = "₹",
    val shakeOn: Boolean = false,
    val shakeStyle: Int = 0,               // ShakeDetector.STYLE_*
    val shakeSensitivity: Int = 1,         // 0 low, 1 medium, 2 high
    val avoidMotoChop: Boolean = false,
    val motoTorch: Boolean = false,      // Moto "chop" torch -> torch off + Quick entry
    val shakeVibrate: Boolean = true,
    val volumeOn: Boolean = false,       // volume up + down twice (silent media session; screen on only)
    val smsOn: Boolean = false,
    val notifOn: Boolean = false,
    val sheetsUrl: String = "",
    val sheetsOn: Boolean = false,
    val sheetsLastOk: Long = 0,
    val sheetsLastError: String = "",
    val lastWallet: Long = -1,
    val setupCardHidden: Boolean = false,
    val welcomed: Boolean = false,
    val alertsOn: Boolean = true,
    val autoReport: Boolean = true,
    val lastAutoReport: String = "",
    val lockOn: Boolean = false,
    val lockAfterMin: Int = 1,
    val language: String = "en",
    val haptics: Int = 1,            // 0 off, 1 subtle, 2 strong
    val bubbleOn: Boolean = false,
    val wakeOn: Boolean = false,
    val autoUpdate: Boolean = true,
    val backupReminder: Long = 0,    // last backup time
    val personName: String = "",     // shared ledger: your name (empty = shared ledger off)
    val togetherOwner: Boolean = true, // true = you created the sheet; false = you joined someone else's
    val rattleId: String = "",       // shared key between this phone, the Google Sheet and the PC app
    val sheetsLastPull: Long = 0,
    val screenOff: Boolean = false,  // shake / wake word also with the screen off (wakes the phone)
    val recurringSkip: Set<String> = emptySet(),
)
