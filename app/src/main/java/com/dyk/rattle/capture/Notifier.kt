package com.dyk.rattle.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.dyk.rattle.MainActivity
import com.dyk.rattle.QuickEntryActivity
import com.dyk.rattle.R
import com.dyk.rattle.core.Money
import com.dyk.rattle.data.Detected
import com.dyk.rattle.data.Prefs

object Notifier {
    const val CH_CAPTURE = "capture"
    const val CH_PAYMENTS = "payments"
    const val CH_QUICK = "quick"
    const val CH_ALERTS = "alerts"
    const val CH_BILLS = "bills"
    const val ID_SERVICE = 1001
    const val ID_QUICK = 1002
    private const val ID_DETECTED_BASE = 5000

    fun channels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_CAPTURE, "Shake to add (always on)", NotificationManager.IMPORTANCE_MIN).apply {
            description = "Shown while the shake gesture is listening. Android requires it."; setShowBadge(false)
        })
        nm.createNotificationChannel(NotificationChannel(CH_PAYMENTS, "Detected payments", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Payments found in bank SMS or payment-app alerts, with Add / Dismiss."
        })
        nm.createNotificationChannel(NotificationChannel(CH_QUICK, "Quick entry", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Used only when Rattle can't open Quick entry directly after a shake."
        })
        nm.createNotificationChannel(NotificationChannel(CH_ALERTS, "Budget alerts & reports", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Budget 80% / 100%, unusually large spends, and the monthly report."
        })
        nm.createNotificationChannel(NotificationChannel(CH_BILLS, "Bill reminders", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Bills and subscriptions due tomorrow or today, with a Paid button."
        })
    }

    fun quickEntryIntent(c: Context, source: String): Intent =
        Intent(c, QuickEntryActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("source", source)

    private fun pi(c: Context, code: Int, i: Intent) = PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun service(c: Context, status: String? = null): Notification =
        Notification.Builder(c, CH_CAPTURE)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Shake to add is on")
            .setContentText(status ?: "Flick twice, or reply here with \"120 lunch\"")
            .addAction(Notification.Action.Builder(null, "Log by typing",
                android.app.PendingIntent.getBroadcast(c, 14, Intent(c, com.dyk.rattle.work.ReplyReceiver::class.java),
                    android.app.PendingIntent.FLAG_MUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT))
                .addRemoteInput(android.app.RemoteInput.Builder(com.dyk.rattle.work.ReplyReceiver.KEY).setLabel("e.g. 120 lunch").build()).build())
            .setOngoing(true)
            .setContentIntent(pi(c, 11, Intent(c, MainActivity::class.java).putExtra("sub", "capture")))
            .addAction(Notification.Action.Builder(null, "Add expense", pi(c, 12, quickEntryIntent(c, "NOTIFICATION_SHORTCUT"))).build())
            .build()

    /** Fallback when "Display over other apps" isn't allowed: one tap opens Quick entry. */
    fun quickFallback(c: Context, source: String) {
        if (!Perms.canNotify(c)) return
        val n = Notification.Builder(c, CH_QUICK)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Tap to add an expense")
            .setContentText("Allow \"Display over other apps\" in Rattle to skip this step")
            .setAutoCancel(true)
            .setTimeoutAfter(20_000)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(pi(c, 13, quickEntryIntent(c, source)))
            .build()
        c.getSystemService(NotificationManager::class.java).notify(ID_QUICK, n)
    }

    /** Screen off or locked: a full-screen notification turns the screen on and opens Quick entry over the lock screen. */
    fun wakeLaunch(c: Context, i: Intent) {
        val pi = pi(c, 15, i)
        val n = Notification.Builder(c, CH_QUICK)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Add an expense")
            .setContentText("Tap to open Quick entry")
            .setCategory(Notification.CATEGORY_CALL)
            .setFullScreenIntent(pi, true)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setTimeoutAfter(30_000)
            .build()
        c.getSystemService(NotificationManager::class.java).notify(ID_QUICK, n)
    }

    fun detected(c: Context, d: Detected) {
        if (!Perms.canNotify(c)) return
        val cur = Prefs.now.currency
        fun action(act: String, code: Int) = PendingIntent.getBroadcast(c, code,
            Intent(c, DetectedActions::class.java).setAction(act).putExtra("id", d.id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val amount = Money.format(d.amount, cur)
        val n = Notification.Builder(c, CH_PAYMENTS)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(if (d.isCredit) "$amount received" else "$amount to ${d.merchant}")
            .setContentText("${d.bank}${d.last4?.let { " ••$it" } ?: ""} · Add it to Rattle?")
            .setAutoCancel(true)
            .setContentIntent(pi(c, (ID_DETECTED_BASE + d.id).toInt(), Intent(c, MainActivity::class.java)))
            .addAction(Notification.Action.Builder(null, when { d.isAtm -> "Move to Cash"; d.isCredit -> "Add income"; else -> "Add" }, action(DetectedActions.ADD, (ID_DETECTED_BASE * 2 + d.id).toInt())).build())
            .addAction(Notification.Action.Builder(null, "Dismiss", action(DetectedActions.DISMISS, (ID_DETECTED_BASE * 3 + d.id).toInt())).build())
            .build()
        c.getSystemService(NotificationManager::class.java).notify(notificationId(d.id), n)
    }

    fun notificationId(detectedId: Long) = (ID_DETECTED_BASE + detectedId % 100_000).toInt()

    fun cancel(c: Context, id: Int) = c.getSystemService(NotificationManager::class.java).cancel(id)
}
