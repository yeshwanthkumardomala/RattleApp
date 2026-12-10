package com.dyk.rattle.capture

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.service.quicksettings.TileService
import com.dyk.rattle.core.PaymentParser
import com.dyk.rattle.data.DetectedStatus
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Repo
import com.dyk.rattle.data.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

internal val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Restarts the shake service after a reboot or an app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { GestureService.sync(c); com.dyk.rattle.work.Nightly.schedule(c) }
}

/** Bank SMS -> "Detected payments" (only when the user turned it on). Nothing else is read or stored. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION || !Prefs.now.smsOn) return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(i) ?: return
        val bySender = msgs.groupBy { it.originatingAddress.orEmpty() }
        val pending = goAsync()
        ioScope.launch {
            try {
                bySender.forEach { (sender, parts) ->
                    val body = parts.joinToString("") { it.messageBody.orEmpty() }
                    val ts = parts.first().timestampMillis.takeIf { it > 0 } ?: System.currentTimeMillis()
                    val p = PaymentParser.parse(sender, body) ?: return@forEach
                    Repo.addDetected(p, Source.SMS, ts)?.let { Notifier.detected(c, it) }
                }
            } finally { pending.finish() }
        }
    }
}

/** Payment-app notifications (GPay, PhonePe, Paytm, bank apps only) -> "Detected payments". */
class PaymentListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!Prefs.now.notifOn || sbn.packageName !in PaymentParser.PAYMENT_APPS) return
        val ex = sbn.notification.extras
        val title = ex.getCharSequence("android.title")?.toString().orEmpty()
        val text = (ex.getCharSequence("android.bigText") ?: ex.getCharSequence("android.text"))?.toString().orEmpty()
        val label = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString() } catch (_: Exception) { sbn.packageName }
        ioScope.launch {
            val p = PaymentParser.parse(label, "$title. $text") ?: return@launch
            Repo.addDetected(p.copy(bank = if (p.bank.length <= 2) label else p.bank), Source.NOTIFICATION, sbn.postTime)?.let { Notifier.detected(applicationContext, it) }
        }
    }
}

/** "Add" / "Dismiss" buttons on a detected-payment notification. */
class DetectedActions : BroadcastReceiver() {
    companion object { const val ADD = "com.dyk.rattle.DETECTED_ADD"; const val DISMISS = "com.dyk.rattle.DETECTED_DISMISS" }

    override fun onReceive(c: Context, i: Intent) {
        val id = i.getLongExtra("id", -1)
        if (id <= 0) return
        Notifier.cancel(c, Notifier.notificationId(id))
        val pending = goAsync()
        ioScope.launch {
            try {
                val d = Repo.detectedById(id) ?: return@launch
                if (d.status != DetectedStatus.NEW) return@launch
                if (i.action == ADD) Repo.acceptDetected(d) else Repo.setDetectedStatus(id, DetectedStatus.DISMISSED)
            } finally { pending.finish() }
        }
    }
}

/** Quick Settings tile: opens Quick entry from the notification shade. */
class QuickTile : TileService() {
    override fun onClick() {
        val i = Notifier.quickEntryIntent(this, Source.TILE)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 21, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        else @Suppress("DEPRECATION") startActivityAndCollapse(i)
    }
}
