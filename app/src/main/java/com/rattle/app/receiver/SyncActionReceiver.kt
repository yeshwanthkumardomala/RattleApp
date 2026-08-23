package com.rattle.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import com.rattle.app.sync.EveningSyncWorker
import com.rattle.app.sync.GoogleSheetsSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SyncActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_ACCEPT_SYNC) {
            // Dismiss evening sync prompt
            NotificationManagerCompat.from(context).cancel(EveningSyncWorker.EVENING_SYNC_NOTIF_ID)

            val pendingResult = goAsync()
            val syncManager = GoogleSheetsSyncManager(context.applicationContext)

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val result = syncManager.syncAllUnsynced()
                    CoroutineScope(Dispatchers.Main).launch {
                        if (result.errorMessage != null) {
                            Toast.makeText(context, "Sync issue: ${result.errorMessage}", Toast.LENGTH_LONG).show()
                        } else if (result.successCount > 0) {
                            Toast.makeText(context, "Synced ${result.successCount} items to Google Sheets! ✅", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "All records already synced! ✅", Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (e: Exception) {
                    CoroutineScope(Dispatchers.Main).launch {
                        Toast.makeText(context, "Sync failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_ACCEPT_SYNC = "com.rattle.app.action.ACCEPT_SYNC"
    }
}
