package com.dyk.rattle.work

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dyk.rattle.MainActivity
import com.dyk.rattle.R
import com.dyk.rattle.capture.Notifier
import com.dyk.rattle.capture.Perms
import com.dyk.rattle.core.Money
import com.dyk.rattle.core.Periods
import com.dyk.rattle.data.Backup
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Repo
import java.security.KeyStore
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Every night at 22:00: a summary notification right on time, then (in the background) the Google Sheet sync
 * and an encrypted automatic backup to the folder the user picked. The notification is updated with the results.
 */
object Nightly {
    const val HOUR = 22
    private const val ID = 3005

    fun enabled(c: Context) = c.getSharedPreferences("rattle3", Context.MODE_PRIVATE).getBoolean("nightly_on", true)

    /** True when Android lets Rattle fire at exactly 22:00 (Android 12+ needs "Alarms & reminders"). */
    fun exactAllowed(c: Context): Boolean = Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun pending(c: Context) = PendingIntent.getBroadcast(c, 2200, Intent(c, NightlyAlarm::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Sets the next 22:00 alarm (or cancels it). Safe to call often. */
    fun schedule(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        if (!enabled(c)) { am.cancel(pending(c)); return }
        val now = LocalDateTime.now(Periods.zone)
        var next = now.toLocalDate().atTime(LocalTime.of(HOUR, 0))
        if (!next.isAfter(now)) next = next.plusDays(1)
        val at = next.atZone(Periods.zone).toInstant().toEpochMilli()
        try {
            if (exactAllowed(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(c))
            else am.setWindow(AlarmManager.RTC_WAKEUP, at, 5 * 60_000L, pending(c)) // within 5 minutes of 22:00
        } catch (_: SecurityException) {
            am.setWindow(AlarmManager.RTC_WAKEUP, at, 5 * 60_000L, pending(c))
        }
    }

    fun notify(c: Context, title: String, text: String) {
        if (!Perms.canNotify(c)) return
        val open = PendingIntent.getActivity(c, 2201, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        c.getSystemService(NotificationManager::class.java).notify(ID, Notification.Builder(c, Notifier.CH_ALERTS).setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title).setContentText(text).setStyle(Notification.BigTextStyle().bigText(text))
            .setAutoCancel(true).setContentIntent(open).build())
    }

    fun summaryTitle(): String {
        val t = Repo.totals(); val cur = Prefs.now.currency
        return "Today ${Money.format(t.today, cur)} · this month ${Money.format(t.month, cur)}"
    }
}

/** Fires at 22:00: shows the summary at once, starts the sync + backup, and sets tomorrow's alarm. */
class NightlyAlarm : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Prefs.init(c); Repo.init(c)
        Nightly.notify(c, Nightly.summaryTitle(), "Your 10 PM check-in. Updating your sheet and backup…")
        WorkManager.getInstance(c).enqueueUniqueWork("nightly", ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<NightlyWorker>().build())
        Nightly.schedule(c)
    }
}

class NightlyWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val c = applicationContext
        Prefs.init(c); Repo.init(c)
        val parts = ArrayList<String>()
        if (Prefs.now.sheetsOn && Prefs.now.sheetsUrl.isNotBlank())
            parts += com.dyk.rattle.sync.Sheets.sync().fold({ "Sheet updated ✓" }, { "Sheet not updated (${it.message ?: "offline"})" })
        if (AutoBackup.on(c)) parts += AutoBackup.run(c).fold({ "Backup $it ✓" }, { "Backup failed: ${it.message}" })
        if (parts.isEmpty()) parts += "Tip: turn on automatic backup in Settings › Backup & restore."
        Nightly.notify(c, Nightly.summaryTitle(), parts.joinToString(" · "))
        return Result.success()
    }
}

/**
 * Automatic encrypted backups into a folder the user picked (it survives uninstalling Rattle).
 * The backup password is kept on the phone, sealed with an Android Keystore key, so the nightly run needs no input.
 * Files: Rattle_auto_YYYY-MM-DD.rattle, newest 7 kept. Restore them with Backup & restore › Choose backup file.
 */
object AutoBackup {
    private const val KEEP = 7
    private const val ALIAS = "rattle_autobackup"
    private fun sp(c: Context) = c.getSharedPreferences("rattle3", Context.MODE_PRIVATE)

    fun on(c: Context) = sp(c).getBoolean("auto_backup_on", false) && (folder(c) != null || drive(c)) && sp(c).getString("auto_backup_pw", "").orEmpty().isNotEmpty()
    /** Also send the encrypted backup to Google Drive through the user's Sheet script. */
    fun drive(c: Context) = sp(c).getBoolean("auto_backup_drive", false)
    fun setDrive(c: Context, on: Boolean) { sp(c).edit().putBoolean("auto_backup_drive", on).apply() }
    fun folder(c: Context): Uri? = sp(c).getString("auto_backup_tree", null)?.let(Uri::parse)
    fun last(c: Context) = sp(c).getLong("last_auto_backup", 0)
    fun lastError(c: Context) = sp(c).getString("last_auto_backup_err", "").orEmpty()

    fun setFolder(c: Context, tree: Uri) {
        c.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        sp(c).edit().putString("auto_backup_tree", tree.toString()).apply()
    }
    fun setPassword(c: Context, pw: String) { sp(c).edit().putString("auto_backup_pw", seal(pw)).apply() }
    fun setOn(c: Context, on: Boolean) { sp(c).edit().putBoolean("auto_backup_on", on).apply() }

    /** Tonight's backup: to the phone folder and/or Google Drive. Returns a short result for the notification. */
    fun run(c: Context): kotlin.Result<String> = runCatching {
        val pw = try { unseal(sp(c).getString("auto_backup_pw", "").orEmpty()).toCharArray() }
            catch (_: Exception) { sp(c).edit().remove("auto_backup_pw").apply(); error("Set the backup password again (Backup & restore)") }
        val name = "Rattle_auto_${LocalDate.now(Periods.zone)}.rattle"
        val done = ArrayList<String>(); val failed = ArrayList<String>()
        if (folder(c) != null) runCatching { toFolder(c, pw, name) }.onSuccess { done += "phone" }.onFailure { failed += "phone folder: ${it.message}" }
        if (drive(c)) {
            val r = runCatching { Backup.encrypted(c, pw).first }.mapCatching { com.dyk.rattle.sync.Sheets.uploadBackup(name, it).getOrThrow() }
            r.onSuccess { done += "Google Drive" }.onFailure { failed += "Drive: ${it.message}" }
        }
        if (done.isEmpty()) error(failed.joinToString("; ").ifBlank { "No backup place chosen" })
        sp(c).edit().putLong("last_auto_backup", System.currentTimeMillis()).putString("last_auto_backup_err", failed.joinToString("; ")).apply()
        "saved to " + done.joinToString(" + ") + if (failed.isNotEmpty()) " (" + failed.joinToString("; ") + ")" else ""
    }.onFailure { sp(c).edit().putString("last_auto_backup_err", it.message ?: "Backup failed").apply() }

    private fun toFolder(c: Context, pw: CharArray, name: String) {
        val tree = folder(c) ?: error("No folder chosen")
        val cr = c.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val existing = children(c, tree)
        val target = existing.firstOrNull { it.second == name }?.first
            ?: DocumentsContract.createDocument(cr, parent, "application/octet-stream", name) ?: error("Couldn't create the file (is the folder still there?)")
        Backup.export(c, target, pw)
        children(c, tree).filter { it.second.startsWith("Rattle_auto_") }.sortedByDescending { it.second }.drop(KEEP)
            .forEach { runCatching { DocumentsContract.deleteDocument(cr, it.first) } }
    }

    private fun children(c: Context, tree: Uri): List<Pair<Uri, String>> {
        val kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        return c.contentResolver.query(kids, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cur ->
            buildList { while (cur.moveToNext()) add(DocumentsContract.buildDocumentUriUsingTree(tree, cur.getString(0)) to cur.getString(1)) }
        }.orEmpty()
    }

    // ---- the stored password is sealed with a key that never leaves the Android Keystore
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun seal(text: String): String {
        val ci = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.encodeToString(ci.iv + ci.doFinal(text.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }
    private fun unseal(s: String): String {
        val all = Base64.decode(s, Base64.NO_WRAP)
        val ci = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, all.copyOfRange(0, 12))) }
        return String(ci.doFinal(all.copyOfRange(12, all.size)), Charsets.UTF_8)
    }
}
