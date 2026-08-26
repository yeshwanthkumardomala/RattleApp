package com.rattle.app.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.rattle.app.MainActivity
import com.rattle.app.QuickAddActivity
import com.rattle.app.R
import com.rattle.app.data.local.PendingTransactionEntity
import com.rattle.app.receiver.BankActionReceiver

object BankNotificationHelper {

    const val CHANNEL_ID = "rattle_bank_transactions_channel"
    const val ACTION_ACCEPT = "com.rattle.app.action.ACCEPT_SMS_TX"
    const val ACTION_DISMISS = "com.rattle.app.action.DISMISS_SMS_TX"

    const val EXTRA_TX_ID = "extra_tx_id"
    const val EXTRA_AMOUNT = "extra_amount"
    const val EXTRA_CATEGORY = "extra_category"
    const val EXTRA_MERCHANT = "extra_merchant"
    const val EXTRA_BANK = "extra_bank"
    const val EXTRA_ACCOUNT_LAST4 = "extra_account_last4"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Bank & Payment Transactions"
            val descriptionText = "Instant 1-tap logging for detected bank and UPI payments"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                enableVibration(true)
                setShowBadge(true)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun showTransactionNotification(context: Context, tx: PendingTransactionEntity) {
        createNotificationChannel(context)

        val notificationId = (2000 + (tx.id % 1000)).toInt()

        // 1. Content tap -> Open Main app
        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            contentIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // 2. Action 1: [ ✓ Log Expense ]
        val acceptIntent = Intent(context, BankActionReceiver::class.java).apply {
            action = ACTION_ACCEPT
            putExtra(EXTRA_TX_ID, tx.id)
            putExtra(EXTRA_AMOUNT, tx.amount)
            putExtra(EXTRA_CATEGORY, tx.category)
            putExtra(EXTRA_MERCHANT, tx.merchant)
            putExtra(EXTRA_BANK, tx.bankName)
            putExtra(EXTRA_ACCOUNT_LAST4, tx.accountLast4)
        }
        val acceptPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 1,
            acceptIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // 3. Action 2: [ ✏️ Edit ] -> Open QuickAddActivity
        val editIntent = Intent(context, QuickAddActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("prefill_amount", tx.amount.toString())
            putExtra("prefill_note", "${tx.merchant} (${tx.bankName})")
            putExtra("prefill_category", tx.category)
            putExtra("trigger_source", "bank_sms")
        }
        val editPendingIntent = PendingIntent.getActivity(
            context,
            notificationId * 10 + 2,
            editIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // 4. Action 3: [ ✕ Dismiss ]
        val dismissIntent = Intent(context, BankActionReceiver::class.java).apply {
            action = ACTION_DISMISS
            putExtra(EXTRA_TX_ID, tx.id)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 3,
            dismissIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val formattedAmount = String.format(java.util.Locale.ROOT, "%.0f", tx.amount)
        val title = if (tx.isCredit) "💰 ₹$formattedAmount Received (${tx.category})" else "🔔 ₹$formattedAmount Paid at ${tx.merchant}"
        val accountText = if (!tx.accountLast4.isNullOrBlank()) " • A/c **${tx.accountLast4}" else ""
        val body = "${tx.bankName}$accountText • Tap 'Log' to record"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.rattle_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$body\n\"${tx.rawSms}\""))
            .setColor(0xD4AF37)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(R.drawable.ic_check_rounded, "✓ Log Expense", acceptPendingIntent)
            .addAction(R.drawable.ic_quick_add_shortcut, "✏️ Edit", editPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "✕ Dismiss", dismissPendingIntent)
            .build()

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(notificationId, notification)
    }

    fun dismissNotification(context: Context, txId: Long) {
        val notificationId = (2000 + (txId % 1000)).toInt()
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(notificationId)
    }
}
