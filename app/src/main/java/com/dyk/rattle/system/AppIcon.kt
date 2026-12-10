package com.dyk.rattle.system

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** Launcher icon choice. Each icon is an activity-alias of MainActivity; exactly one is enabled. */
object AppIcon {
    val all = listOf("green" to "Rupee green", "midnight" to "Midnight", "saffron" to "Saffron")
    private fun alias(c: Context, key: String) = ComponentName(c, "com.dyk.rattle.Launcher" + key.replaceFirstChar { it.uppercase() })

    fun set(c: Context, key: String) {
        val pm = c.packageManager
        // enable the new one first, so the app is never without a launcher icon
        pm.setComponentEnabledSetting(alias(c, key), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        all.map { it.first }.filter { it != key }.forEach {
            pm.setComponentEnabledSetting(alias(c, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
        c.getSharedPreferences("rattle3", Context.MODE_PRIVATE).edit().putString("app_icon", key).apply()
    }
}
