package com.dyk.rattle.sync

import android.content.Context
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.SecureRandom

/**
 * Two-way sync with the user's own Google Sheet (Apps Script web app from assets/rattle_sheet_script.gs).
 * Phone -> sheet: every add/edit/delete, matched by the entry's ID.  Sheet -> phone: changes made on the PC app
 * (or in the sheet) since the last pull. The same URL opened on a PC is the Rattle PC app. One "Rattle ID"
 * (generated on the phone, written into the script) is the shared key for both.
 */
object Sheets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val lock = Mutex()

    /** The shared key, like RTL-7KQ4-M2XP (no look-alike characters). Created once on this phone. */
    fun rattleId(): String {
        Prefs.now.rattleId.takeIf { it.isNotBlank() }?.let { return it }
        val abc = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        val r = SecureRandom()
        val id = "RTL-" + (1..4).map { abc[r.nextInt(abc.length)] }.joinToString("") + "-" + (1..4).map { abc[r.nextInt(abc.length)] }.joinToString("")
        Prefs.edit { putString("rattle_id", id) }
        return id
    }

    /** The Apps Script to paste into Google Sheets, with this phone's Rattle ID already filled in. */
    fun script(c: Context): String = c.assets.open("rattle_sheet_script.gs").bufferedReader().readText().replace("__RATTLE_ID__", rattleId())

    private fun on() = Prefs.now.sheetsOn && Prefs.now.sheetsUrl.isNotBlank()

    /** Push pending changes ~2 s after the last edit (batches quick successive edits). */
    fun schedule() {
        if (!on()) return
        job?.cancel()
        job = scope.launch { delay(2000); sync() }
    }

    /** Pull PC/sheet changes soon (app opened). */
    fun pullSoon() { if (on()) scope.launch { sync() } }

    /** Push local changes, then pull remote ones. Returns (sent, received). */
    suspend fun sync(): Result<Pair<Int, Int>> = lock.withLock {
        if (Prefs.now.sheetsUrl.isBlank()) return Result.failure(IllegalStateException("No web app URL"))
        runCatching { val sent = push(); val got = pull(); sent to got }
            .onSuccess { Prefs.edit { putLong("sheets_last_ok", System.currentTimeMillis()); putString("sheets_last_error", "") } }
            .onFailure { Prefs.edit { putString("sheets_last_error", it.message ?: "Couldn't reach Google Sheets") } }
    }

    @Deprecated("use sync()") suspend fun pushAll(): Result<Int> = sync().map { it.first + it.second }

    private fun push(): Int {
        val url = Prefs.now.sheetsUrl
        var sent = 0
        val cats = Repo.categoryMap()
        val wallets = Repo.wallets(true).associateBy { it.id }
        for (uuid in Repo.pendingDeletes()) {
            if (uuid.startsWith("goal:")) post(url, JSONObject().put("action", "goal_delete").put("id", uuid.removePrefix("goal:")))
            else post(url, JSONObject().put("action", "delete").put("id", uuid))
            Repo.deleteSynced(uuid); sent++
        }
        for (g in Repo.unsyncedGoals()) {
            post(url, JSONObject().put("action", "goal_put").put("id", g.uuid).put("name", g.name).put("target", g.target / 100.0)
                .put("saved", g.saved / 100.0).put("deadline", if (g.deadline > 0) java.time.LocalDate.ofEpochDay(g.deadline).toString() else "").put("updated", g.updated))
            Repo.markGoalSynced(g.uuid); sent++
        }
        while (true) {
            val batch = Repo.unsynced(25)
            if (batch.isEmpty()) break
            for (e in batch) {
                post(url, row(e, Repo.categoryLabel(e.category, cats), wallets[e.walletId]?.name ?: "", wallets[e.toWalletId]?.name))
                Repo.markSynced(e.uuid, e.updatedAt); sent++
            }
            if (batch.size < 25) break
        }
        return sent
    }

    private fun pull(): Int {
        val since = Prefs.now.sheetsLastPull
        val r = post(Prefs.now.sheetsUrl, JSONObject().put("action", "list").put("since", since))
        val j = JSONObject(r)
        val items = j.optJSONArray("items")
        var got = 0
        if (items != null) for (i in 0 until items.length()) {
            val o = items.getJSONObject(i)
            val me = Prefs.now.personName.trim()
            if (me.isNotEmpty()) { // shared ledger: somebody else's rows go to the Together list, not into your own ledger
                val dev = o.optString("device"); val who = com.dyk.rattle.core.Together.person(dev)
                if (com.dyk.rattle.core.Together.isTheirs(dev, me, Prefs.now.togetherOwner)) {
                    if (Repo.partnerUpsert(o.getString("id"), who.ifEmpty { if (dev.equals("PC", true)) "PC" else "Sheet" }, Math.round(o.optDouble("amount", 0.0) * 100),
                            o.optString("category"), o.optString("note"), o.optLong("ts"), o.optString("kind", Kind.EXPENSE), o.optLong("updated"))) got++
                    continue
                }
            }
            if (Repo.applyRemote(o.getString("id"), o.optLong("ts"), Math.round(o.optDouble("amount", 0.0) * 100), o.optString("category"),
                    o.optString("wallet"), o.optString("note"), o.optString("kind", Kind.EXPENSE), o.optString("trip"), o.optLong("updated"))) got++
        }
        j.optJSONArray("goals")?.let { gs ->
            for (i in 0 until gs.length()) {
                val o = gs.getJSONObject(i)
                val dl = o.optString("deadline").let { d -> runCatching { java.time.LocalDate.parse(d.take(10)).toEpochDay() }.getOrDefault(0L) }
                Repo.saveGoal(com.dyk.rattle.data.Goal(uuid = o.getString("id"), name = o.optString("name"), target = Math.round(o.optDouble("target", 0.0) * 100),
                    saved = Math.round(o.optDouble("saved", 0.0) * 100), deadline = dl, updated = o.optLong("updated")), fromSync = true)
                got++
            }
        }
        j.optJSONArray("goalsDeleted")?.let { d -> for (i in 0 until d.length()) Repo.deleteGoalRemote(d.getString(i)) }
        val del = j.optJSONArray("deleted")
        if (del != null) for (i in 0 until del.length()) if (Repo.deleteRemote(del.getString(i))) got++
        // small overlap so nothing is missed between the sheet's clock and ours
        Prefs.edit { putLong("sheets_last_pull", (j.optLong("now", System.currentTimeMillis()) - 120_000).coerceAtLeast(0)) }
        if (got > 0) Repo.changed(fromSync = true)
        return got
    }

    /** Rows carry who wrote them in the sheet's existing "device" column, so older scripts keep working. */
    private fun deviceTag() = com.dyk.rattle.core.Together.tag(Prefs.now.personName)

    private fun row(e: Expense, category: String, wallet: String, toWallet: String?) = JSONObject()
        .put("action", "upsert").put("id", e.uuid)
        .put("ts", e.ts)
        .put("amount", e.amount / 100.0)
        .put("category", if (e.kind == Kind.TRANSFER) "Transfer" else category)
        .put("wallet", if (e.kind == Kind.TRANSFER && toWallet != null) "$wallet → $toWallet" else wallet)
        .put("note", e.note)
        .put("kind", e.kind)
        .put("trip", e.trip)
        .put("updated", e.updatedAt)
        .put("device", deviceTag())

    /** Checks the URL is a Rattle 3 script with this phone's Rattle ID. */
    fun test(url: String): Result<String> = runCatching {
        val u = url.trim() + (if (url.contains('?')) "&" else "?") + "action=ping&key=" + URLEncoder.encode(rattleId(), "UTF-8")
        val h = (URL(u).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 20000; instanceFollowRedirects = true }
        try {
            val code = h.responseCode
            val body = (if (code in 200..299) h.inputStream else h.errorStream)?.bufferedReader()?.readText().orEmpty()
            when {
                code !in 200..399 -> error("Google returned HTTP $code. Check the URL and that access is set to \"Anyone\".")
                body.contains("Unauthorized") -> error("The script has a different Rattle ID. Copy the script again from this screen and redeploy.")
                body.contains("Rattle sheet connected") -> "Connected"
                body.contains("\"status\"") -> error("This is an older Rattle script. Paste the new one from this screen and deploy a new version.")
                else -> error("That URL isn't a Rattle script. Paste the Web app URL ending in /exec.")
            }
        } finally { h.disconnect() }
    }

    /** Saves an encrypted backup into the user's Google Drive (folder "Rattle Backups") through their own script. */
    fun uploadBackup(name: String, bytes: ByteArray): Result<String> = runCatching {
        if (Prefs.now.sheetsUrl.isBlank()) error("Google Sheet not connected")
        val body = post(Prefs.now.sheetsUrl, JSONObject().put("action", "backup_put").put("name", name)
            .put("data", android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)), readMs = 120_000)
        if (body.contains("Unknown action")) error("Update the script in your Google Sheet (Settings › Google Sheets › send setup script) and run authorizeDrive once")
        JSONObject(body).optString("folder")
    }

    private fun post(url: String, j: JSONObject, readMs: Int = 30000): String {
        j.put("key", rattleId())
        val h = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 15000; readTimeout = readMs; instanceFollowRedirects = true
            setRequestProperty("Content-Type", "application/json")
        }
        try {
            h.outputStream.use { it.write(j.toString().toByteArray(Charsets.UTF_8)) }
            var code = h.responseCode
            var body = ""
            if (code in 300..399) { // Apps Script answers POST with a redirect to the result
                val loc = h.getHeaderField("Location")
                if (loc != null) {
                    val g = (URL(loc).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 30000 }
                    try { g.readTimeout = readMs; code = g.responseCode; body = g.inputStream.bufferedReader().readText() } finally { g.disconnect() }
                }
            } else if (code in 200..299) body = h.inputStream.bufferedReader().readText()
            if (code !in 200..299) error("HTTP $code from Google Sheets")
            if (body.contains("Unauthorized")) error("The sheet's Rattle ID doesn't match this phone")
            if (body.contains("\"status\":\"error\"")) error(runCatching { JSONObject(body).optString("message") }.getOrNull() ?: "Script error")
            return body
        } finally { h.disconnect() }
    }
}
