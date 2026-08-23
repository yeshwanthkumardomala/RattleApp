package com.rattle.app.sync

import android.content.Context
import android.util.Log
import com.rattle.app.data.local.AppDatabase
import com.rattle.app.data.local.ExpenseEntity
import com.rattle.app.data.preferences.UserPreferencesRepository
import com.rattle.app.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GoogleSheetsSyncManager(private val context: Context) {

    private val db = AppDatabase.getDatabase(context)
    private val prefs = UserPreferencesRepository(context)

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun syncAllUnsynced(): SyncResult = withContext(Dispatchers.IO) {
        val userPrefs = prefs.userPreferencesFlow.first()
        val scriptUrl = userPrefs.googleSheetsUrl.trim()

        if (scriptUrl.isEmpty()) {
            return@withContext SyncResult(0, 0, "No Google Sheet URL configured")
        }

        val unsynced = db.expenseDao().getUnsyncedExpenses()
        if (unsynced.isEmpty()) {
            return@withContext SyncResult(0, 0, null)
        }

        var successCount = 0
        var failCount = 0
        var lastError: String? = null

        val walletsMap = db.walletDao().getAllWallets().associateBy { it.id }

        for (expense in unsynced) {
            val walletName = walletsMap[expense.walletId]?.name ?: "Cash"
            val success = postExpenseToGoogleSheets(
                url = scriptUrl,
                expense = expense,
                walletName = walletName,
                currency = userPrefs.currencySymbol
            )

            if (success.isSuccess) {
                db.expenseDao().updateSyncStatus(expense.id, isSynced = true, syncError = null)
                successCount++
            } else {
                val errorMsg = success.exceptionOrNull()?.localizedMessage ?: "Sync failed"
                db.expenseDao().updateSyncStatus(expense.id, isSynced = false, syncError = errorMsg)
                failCount++
                lastError = errorMsg
            }
        }

        SyncResult(successCount, failCount, lastError)
    }

    suspend fun syncSingleExpense(expenseId: Long): Boolean = withContext(Dispatchers.IO) {
        val expense = db.expenseDao().getExpenseById(expenseId) ?: return@withContext false
        val userPrefs = prefs.userPreferencesFlow.first()
        val scriptUrl = userPrefs.googleSheetsUrl.trim()

        if (scriptUrl.isEmpty()) return@withContext false

        val wallet = db.walletDao().getWalletById(expense.walletId)
        val walletName = wallet?.name ?: "Cash"

        val result = postExpenseToGoogleSheets(
            url = scriptUrl,
            expense = expense,
            walletName = walletName,
            currency = userPrefs.currencySymbol
        )

        if (result.isSuccess) {
            db.expenseDao().updateSyncStatus(expense.id, isSynced = true, syncError = null)
            true
        } else {
            val errorMsg = result.exceptionOrNull()?.localizedMessage ?: "Sync failed"
            db.expenseDao().updateSyncStatus(expense.id, isSynced = false, syncError = errorMsg)
            false
        }
    }

    private fun postExpenseToGoogleSheets(
        url: String,
        expense: ExpenseEntity,
        walletName: String,
        currency: String
    ): Result<Unit> {
        return try {
            val json = JSONObject().apply {
                put("date", DateUtils.formatFullDateTime(expense.timestamp))
                put("wallet", walletName)
                put("category", expense.category)
                put("amount", expense.amount)
                put("note", expense.note ?: "")
                put("currency", currency)
            }

            val body = json.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(url)
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                // Google Apps script returns 200 or 302 followed to 200
                if (response.isSuccessful || response.code in 200..399) {
                    Log.d("SheetsSync", "Successfully synced expense #${expense.id}")
                    Result.success(Unit)
                } else {
                    Log.e("SheetsSync", "HTTP ${response.code}: ${response.message}")
                    Result.failure(Exception("HTTP ${response.code}: ${response.message}"))
                }
            }
        } catch (e: Exception) {
            Log.e("SheetsSync", "Error posting to Google Sheets", e)
            Result.failure(e)
        }
    }
}

data class SyncResult(
    val successCount: Int,
    val failCount: Int,
    val errorMessage: String?
)
