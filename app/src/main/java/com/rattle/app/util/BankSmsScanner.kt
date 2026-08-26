package com.rattle.app.util

import android.content.Context
import android.net.Uri
import android.provider.Telephony
import android.util.Log
import com.rattle.app.data.local.AppDatabase
import com.rattle.app.data.local.PendingTransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BankSmsScanner {

    private const val TAG = "BankSmsScanner"

    suspend fun scanRecentBankSms(
        context: Context,
        hoursBack: Int = 48
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val db = AppDatabase.getDatabase(context)
            val sinceTimestamp = System.currentTimeMillis() - (hoursBack * 60 * 60 * 1000L)

            val uri = Uri.parse("content://sms/inbox")
            val projection = arrayOf(
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE
            )
            val selection = "${Telephony.Sms.DATE} >= ?"
            val selectionArgs = arrayOf(sinceTimestamp.toString())
            val sortOrder = "${Telephony.Sms.DATE} DESC"

            var newTransactionsCount = 0

            val cursor = context.contentResolver.query(
                uri,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )

            cursor?.use {
                val addressIdx = it.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = it.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = it.getColumnIndex(Telephony.Sms.DATE)

                while (it.moveToNext()) {
                    val sender = if (addressIdx != -1) it.getString(addressIdx) ?: "" else ""
                    val body = if (bodyIdx != -1) it.getString(bodyIdx) ?: "" else ""
                    val date = if (dateIdx != -1) it.getLong(dateIdx) else System.currentTimeMillis()

                    val parsed = BankSmsParser.parse(sender, body) ?: continue

                    // Check if already in pending_transactions
                    val existing = db.pendingTransactionDao().getPendingTransactionByRawSms(body)
                    if (existing == null) {
                        val entity = PendingTransactionEntity(
                            amount = parsed.amount,
                            merchant = parsed.merchant,
                            category = parsed.category.displayName,
                            bankName = parsed.bankName,
                            accountLast4 = parsed.accountLast4,
                            timestamp = date,
                            rawSms = body,
                            isCredit = parsed.isCredit,
                            isHandled = false
                        )
                        db.pendingTransactionDao().insertPendingTransaction(entity)
                        newTransactionsCount++
                    }
                }
            }

            Log.d(TAG, "Scanned recent SMS: found $newTransactionsCount new bank transactions")
            Result.success(newTransactionsCount)
        } catch (e: SecurityException) {
            Log.e(TAG, "SMS permission not granted for scan: ${e.message}")
            Result.failure(Exception("SMS permission is required to scan messages"))
        } catch (e: Throwable) {
            Log.e(TAG, "Error scanning SMS: ${e.message}", e)
            Result.failure(e)
        }
    }
}
