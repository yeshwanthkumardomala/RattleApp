package com.rattle.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.rattle.app.data.preferences.UserPreferencesRepository
import com.rattle.app.service.ShakeService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver {
    constructor() : super()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            intent.action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            Log.d("BootReceiver", "Boot completed detected, checking if ShakeService should start")
            val prefs = UserPreferencesRepository(context)
            CoroutineScope(Dispatchers.IO).launch {
                val userPrefs = prefs.userPreferencesFlow.first()
                if (userPrefs.shakeEnabled) {
                    ShakeService.start(context)
                }
            }
        }
    }
}
