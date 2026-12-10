package com.dyk.rattle.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import com.dyk.rattle.BuildConfig
import com.dyk.rattle.data.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Fingerprint / face / PIN lock using the phone's own screen lock (nothing extra to remember). */
object Lock {
    @Volatile var unlockedAt = 0L

    private val authenticators get() = if (Build.VERSION.SDK_INT >= 30) BIOMETRIC_WEAK or DEVICE_CREDENTIAL else BIOMETRIC_WEAK

    /** True when the phone has a screen lock / fingerprint Rattle can use. */
    fun available(c: Context): Boolean =
        BiometricManager.from(c).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS ||
            (Build.VERSION.SDK_INT < 30 && (c.getSystemService(android.app.KeyguardManager::class.java)).isDeviceSecure)

    fun needed(c: Context): Boolean {
        val s = Prefs.now
        if (!s.lockOn) return false
        if (!available(c)) return false // screen lock removed: never lock the owner out
        val after = s.lockAfterMin * 60_000L
        return unlockedAt == 0L || System.currentTimeMillis() - unlockedAt > after
    }

    fun prompt(a: FragmentActivity, onOk: () -> Unit, onFail: (String) -> Unit) {
        val p = BiometricPrompt(a, ContextCompat.getMainExecutor(a), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { unlockedAt = System.currentTimeMillis(); onOk() }
            override fun onAuthenticationError(code: Int, msg: CharSequence) {
                // no fingerprint enrolled / no screen lock any more: let the owner in rather than locking them out
                if (code == BiometricPrompt.ERROR_NO_BIOMETRICS || code == BiometricPrompt.ERROR_HW_NOT_PRESENT || code == BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL) {
                    unlockedAt = System.currentTimeMillis(); onOk()
                } else onFail(msg.toString())
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder().setTitle("Unlock Rattle").setSubtitle("Use your fingerprint, face or screen lock")
            .apply { if (Build.VERSION.SDK_INT >= 30) setAllowedAuthenticators(authenticators) else { setAllowedAuthenticators(BIOMETRIC_WEAK); setNegativeButtonText("Cancel") } }
            .build()
        p.authenticate(info)
    }
}

/**
 * In-app updates from the Rattle GitHub release channel. The APK is checked against the SHA-256 in
 * version.json before Android's installer is opened, so a damaged or swapped file is never installed.
 */
object Updater {
    const val URL = "https://raw.githubusercontent.com/yeshwanthkumardomala/RattleApp/v3/version.json"
    /** Same file through GitHub's API: never served from a stale cache (raw links can lag ~5 minutes after a release). */
    const val API_URL = "https://api.github.com/repos/yeshwanthkumardomala/RattleApp/contents/version.json?ref=v3"
    data class Info(val code: Int, val name: String, val url: String, val sha256: String, val notes: String)

    val available = MutableStateFlow<Info?>(null)
    private var lastCheck = 0L

    fun check(force: Boolean = false): Result<Info?> = runCatching {
        if (!force && System.currentTimeMillis() - lastCheck < 3_600_000L) return@runCatching available.value
        lastCheck = System.currentTimeMillis()
        val j = JSONObject(fetch())
        val info = Info(j.getInt("versionCode"), j.getString("versionName"), j.getString("downloadUrl"), j.getString("sha256").lowercase(), j.optString("releaseNotes"))
        require(info.url.startsWith("https://github.com/yeshwanthkumardomala/RattleApp/")) { "Unexpected download location" }
        (if (info.code > BuildConfig.VERSION_CODE) info else null).also { available.value = it }
    }

    /** The newest version.json: the API first (always current), the raw link if the API is unreachable or rate-limited. */
    private fun fetch(): String {
        fun get(u: String, accept: String?): String {
            val h = (URL(u).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000; readTimeout = 15000; useCaches = false
                setRequestProperty("Cache-Control", "no-cache"); accept?.let { setRequestProperty("Accept", it) }
                setRequestProperty("User-Agent", "Rattle-Android")
            }
            try { if (h.responseCode !in 200..299) error("HTTP ${h.responseCode}"); return h.inputStream.bufferedReader().readText() } finally { h.disconnect() }
        }
        return try { get(API_URL, "application/vnd.github.raw").also { JSONObject(it) } } catch (_: Exception) { get(URL, null) }
    }

    fun download(c: Context, info: Info, progress: (Float) -> Unit): File {
        val dir = File(c.cacheDir, "exports").apply { mkdirs() }
        val f = File(dir, "Rattle_${info.name}.apk")
        var url = URL(info.url)
        var h: HttpURLConnection
        var hops = 0
        while (true) { // follow GitHub's redirect to its download host
            h = (url.openConnection() as HttpURLConnection).apply { instanceFollowRedirects = false; connectTimeout = 15000; readTimeout = 30000 }
            if (h.responseCode in 300..399 && hops++ < 5) { url = URL(h.getHeaderField("Location")); h.disconnect() } else break
        }
        val total = h.contentLengthLong.coerceAtLeast(1)
        val md = MessageDigest.getInstance("SHA-256")
        h.inputStream.use { input ->
            f.outputStream().use { out ->
                val buf = ByteArray(64 * 1024); var done = 0L
                while (true) { val n = input.read(buf); if (n < 0) break; out.write(buf, 0, n); md.update(buf, 0, n); done += n; progress(done.toFloat() / total) }
            }
        }
        h.disconnect()
        val got = md.digest().joinToString("") { "%02x".format(it) }
        if (got != info.sha256) { f.delete(); error("The download didn't match its checksum. Nothing was installed.") }
        return f
    }

    fun canInstall(c: Context) = c.packageManager.canRequestPackageInstalls()
    fun allowInstallIntent(c: Context) = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.packageName))

    fun install(c: Context, f: File) {
        val uri = FileProvider.getUriForFile(c, c.packageName + ".files", f)
        c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
