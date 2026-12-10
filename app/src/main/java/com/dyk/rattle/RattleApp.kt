package com.dyk.rattle

import android.app.Application
import com.dyk.rattle.capture.GestureService
import com.dyk.rattle.capture.Notifier
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Repo
import com.dyk.rattle.sync.Sheets

class RattleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Repo.init(this)
        Notifier.channels(this)
        Repo.onSheetsDirty = { Sheets.schedule() }
        Repo.onChanged = { com.dyk.rattle.work.TotalsWidget.refresh(this) }
        Repo.onSaved = { e -> com.dyk.rattle.work.Alerts.afterSave(this, e) }
        com.dyk.rattle.work.DailyWorker.schedule(this)
        com.dyk.rattle.work.SyncWorker.schedule(this)
        com.dyk.rattle.work.Nightly.schedule(this)
        GestureService.sync(this)
        Sheets.schedule()
    }
}
