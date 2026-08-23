package com.rattle.app

import android.app.Application
import com.rattle.app.data.preferences.UserPreferencesRepository
import com.rattle.app.service.ShakeService
import com.rattle.app.sync.SyncWorker
import com.rattle.app.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RattleApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannel(this)
        SyncWorker.schedulePeriodicSync(this)

        val prefs = UserPreferencesRepository(this)
        CoroutineScope(Dispatchers.IO).launch {
            val userPrefs = prefs.userPreferencesFlow.first()
            if (userPrefs.shakeEnabled) {
                ShakeService.start(this@RattleApplication)
            }
        }
    }
}
