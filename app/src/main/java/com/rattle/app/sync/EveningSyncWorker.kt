package com.rattle.app.sync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rattle.app.MainActivity
import com.rattle.app.R
import com.rattle.app.data.local.AppDatabase
import com.rattle.app.receiver.SyncActionReceiver
import java.util.Calendar
import java.util.concurrent.TimeUnit

class EveningSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getDatabase(applicationContext)
        val unsyncedExpenses = db.expenseDao().getUnsyncedCount()

        showEveningSyncNotification(unsyncedExpenses)
        return Result.success()
    }

    private fun showEveningSyncNotification(unsyncedCount: Int) {
        val channelId = "rattle_evening_sync_channel"
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Daily Evening Sync Reminder",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Daily 8:00 PM notification to confirm Google Sheets ledger sync"
            }
            notificationManager.createNotificationChannel(channel)
        }

        // Open App Intent
        val openAppIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            applicationContext,
            301,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Accept & Sync Action Intent
        val syncIntent = Intent(applicationContext, SyncActionReceiver::class.java).apply {
            action = SyncActionReceiver.ACTION_ACCEPT_SYNC
        }
        val syncPendingIntent = PendingIntent.getBroadcast(
            applicationContext,
            302,
            syncIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val message = if (unsyncedCount > 0) {
            "$unsyncedCount transactions recorded today. Ready to update your personal Google Sheet?"
        } else {
            "Evening review: Ready to sync your daily activity to Google Sheets?"
        }

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setContentTitle("Evening Ledger Sync • 8:00 PM ⚡")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppPendingIntent)
            .addAction(
                android.R.drawable.ic_media_play,
                "Accept & Sync",
                syncPendingIntent
            )
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(applicationContext).notify(EVENING_SYNC_NOTIF_ID, notification)
        } catch (_: SecurityException) {}
    }

    companion object {
        const val EVENING_SYNC_NOTIF_ID = 8001
        private const val PERIODIC_WORK_NAME = "rattle_daily_8pm_sync"

        fun scheduleDaily8PMSync(context: Context) {
            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 20) // 8:00 PM
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (now.after(target)) {
                target.add(Calendar.DAY_OF_MONTH, 1)
            }

            val initialDelayMillis = target.timeInMillis - now.timeInMillis

            val workRequest = PeriodicWorkRequestBuilder<EveningSyncWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                workRequest
            )
        }
    }
}
