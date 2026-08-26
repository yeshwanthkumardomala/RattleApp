package com.rattle.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.rattle.app.data.local.AppDatabase
import com.rattle.app.data.local.PendingTransactionEntity
import com.rattle.app.data.preferences.UserPreferencesRepository
import com.rattle.app.util.BankNotificationHelper
import com.rattle.app.util.BankSmsParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BankSmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        val sender = messages[0].originatingAddress ?: "Unknown"
        val fullBody = messages.joinToString("") { it.messageBody ?: "" }
        val timestamp = messages[0].timestampMillis

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefsRepo = UserPreferencesRepository(context)
                val prefs = prefsRepo.userPreferencesFlow.first()

                if (!prefs.bankSmsTrackingEnabled) {
                    Log.d("BankSmsReceiver", "Bank SMS tracking disabled in user settings")
                    return@launch
                }

                val parsedTx = BankSmsParser.parse(sender, fullBody) ?: return@launch
                val db = AppDatabase.getDatabase(context)

                val existing = db.pendingTransactionDao().getPendingTransactionByRawSms(fullBody)
                if (existing != null) {
                    Log.d("BankSmsReceiver", "Transaction already stored")
                    return@launch
                }

                val entity = PendingTransactionEntity(
                    amount = parsedTx.amount,
                    merchant = parsedTx.merchant,
                    category = parsedTx.category.displayName,
                    bankName = parsedTx.bankName,
                    accountLast4 = parsedTx.accountLast4,
                    timestamp = if (timestamp > 0) timestamp else System.currentTimeMillis(),
                    rawSms = fullBody,
                    isCredit = parsedTx.isCredit,
                    isHandled = false
                )

                val id = db.pendingTransactionDao().insertPendingTransaction(entity)
                val savedEntity = entity.copy(id = id)

                Log.d("BankSmsReceiver", "Saved pending transaction: ₹${parsedTx.amount} at ${parsedTx.merchant}")

                if (prefs.bankSmsNotificationsEnabled) {
                    BankNotificationHelper.showTransactionNotification(context, savedEntity)
                }
            } catch (e: Exception) {
                Log.e("BankSmsReceiver", "Error processing SMS: ${e.message}", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
