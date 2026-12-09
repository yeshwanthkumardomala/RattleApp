package com.dyk.rattle.sync

import com.dyk.rattle.data.Expense
import com.dyk.rattle.data.Kind
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Repo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Google Sheets sync through the user's own Apps Script web app (google_sheets_code.js).
 * Every add/edit is sent as "upsert" and every delete as "delete", matched by the entry's ID,
 * so the sheet mirrors the ledger. Works offline: unsent changes are retried later.
 */
object Sheets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val DATE = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    /** Push pending changes ~2 s after the last edit (batches quick successive edits). */
    fun schedule() {
        val s = Prefs.now
        if (!s.sheetsOn || s.sheetsUrl.isBlank()) return
        job?.cancel()
        job = scope.launch { delay(2000); pushAll() }
    }

    suspend fun pushAll(): Result<Int> {
        val s = Prefs.now
        if (s.sheetsUrl.isBlank()) return Result.failure(IllegalStateException("No web app URL"))
        var sent = 0
        return try {
            val cats = Repo.categoryMap()
            val wallets = Repo.wallets(true).associateBy { it.id }
            for (uuid in Repo.pendingDeletes()) {
                post(s.sheetsUrl, JSONObject().put("action", "delete").put("id", uuid)); Repo.deleteSynced(uuid); sent++
            }
            while (true) {
                val batch = Repo.unsynced(25)
                if (batch.isEmpty()) break
                for (e in batch) {
                    post(s.sheetsUrl, row(e, Repo.categoryLabel(e.category, cats), wallets[e.walletId]?.name ?: ""))
                    Repo.markSynced(e.uuid, e.updatedAt); sent++
                }
                if (batch.size < 25) break
            }
            Prefs.edit { putLong("sheets_last_ok", System.currentTimeMillis()); putString("sheets_last_error", "") }
            Result.success(sent)
        } catch (t: Throwable) {
            Prefs.edit { putString("sheets_last_error", t.message ?: "Couldn't reach Google Sheets") }
            Result.failure(t)
        }
    }

    private fun row(e: Expense, category: String, wallet: String) = JSONObject()
        .put("action", "upsert").put("id", e.uuid)
        .put("date", DATE.format(Date(e.ts)))
        .put("amount", e.amount / 100.0)
        .put("category", if (e.kind == Kind.INCOME) "Income · $category" else category)
        .put("wallet", wallet)
        .put("note", e.note)

    /** Checks the URL answers like the Rattle script. */
    suspend fun test(url: String): Result<String> = runCatching {
        val h = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 20000; instanceFollowRedirects = true }
        try {
            val code = h.responseCode
            val body = (if (code in 200..299) h.inputStream else h.errorStream)?.bufferedReader()?.readText().orEmpty()
            when {
                code !in 200..399 -> error("Google returned HTTP $code. Check the URL and that access is set to \"Anyone\".")
                body.contains("Unauthorized") -> error("The secret key in the URL doesn't match RATTLE_SECRET in the script.")
                body.contains("\"status\"") -> "Connected"
                else -> error("That URL isn't a Rattle script. Paste the Web app URL ending in /exec.")
            }
        } finally { h.disconnect() }
    }

    private fun post(url: String, j: JSONObject) {
        val h = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 15000; readTimeout = 25000; instanceFollowRedirects = true
            setRequestProperty("Content-Type", "application/json")
        }
        try {
            h.outputStream.use { it.write(j.toString().toByteArray(Charsets.UTF_8)) }
            val code = h.responseCode
            if (code !in 200..399) error("HTTP $code from Google Sheets")
            if (code in 200..299) {
                val body = h.inputStream.bufferedReader().readText()
                if (body.contains("Unauthorized")) error("Secret key doesn't match the script")
                if (body.contains("\"status\":\"error\"")) error(JSONObject(body).optString("message", "Script error"))
            }
        } finally { h.disconnect() }
    }

    @Suppress("unused")
    fun cancel() { job?.cancel(); scope.launch { } }
}
