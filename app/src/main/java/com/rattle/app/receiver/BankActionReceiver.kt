package com.rattle.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.rattle.app.data.local.AppDatabase
import com.rattle.app.data.repository.ExpenseRepository
import com.rattle.app.util.BankNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BankActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return

        val txId = intent.getLongExtra(BankNotificationHelper.EXTRA_TX_ID, -1L)
        val action = intent.action

        if (txId != -1L) {
            BankNotificationHelper.dismissNotification(context, txId)
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getDatabase(context)

                when (action) {
                    BankNotificationHelper.ACTION_ACCEPT -> {
                        val amount = intent.getDoubleExtra(BankNotificationHelper.EXTRA_AMOUNT, 0.0)
                        val category = intent.getStringExtra(BankNotificationHelper.EXTRA_CATEGORY) ?: "Other"
                        val merchant = intent.getStringExtra(BankNotificationHelper.EXTRA_MERCHANT) ?: "Bank Payment"
                        val bank = intent.getStringExtra(BankNotificationHelper.EXTRA_BANK) ?: ""
                        val accountLast4 = intent.getStringExtra(BankNotificationHelper.EXTRA_ACCOUNT_LAST4)

                        if (amount > 0.0) {
                            val expenseRepo = ExpenseRepository(context)
                            val wallets = expenseRepo.allWalletsFlow.first()

                            val matchedWallet = wallets.find { wallet ->
                                (!accountLast4.isNullOrBlank() && wallet.name.contains(accountLast4)) ||
                                        (bank.isNotBlank() && wallet.name.contains(bank, ignoreCase = true))
                            } ?: wallets.firstOrNull()

                            val note = if (!accountLast4.isNullOrBlank()) {
                                "$merchant ($bank **$accountLast4)"
                            } else if (bank.isNotBlank()) {
                                "$merchant ($bank)"
                            } else {
                                merchant
                            }

                            expenseRepo.addExpense(
                                amount = amount,
                                category = category,
                                walletId = matchedWallet?.id ?: 1L,
                                note = note
                            )

                            if (txId != -1L) {
                                db.pendingTransactionDao().markHandled(txId)
                            }

                            Handler(Looper.getMainLooper()).post {
                                Toast.makeText(
                                    context.applicationContext,
                                    "✓ Logged ₹${amount.toInt()} ($category) to Ledger",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                    BankNotificationHelper.ACTION_DISMISS -> {
                        if (txId != -1L) {
                            db.pendingTransactionDao().markHandled(txId)
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                pendingResult.finish()
            }
        }
    }
}
