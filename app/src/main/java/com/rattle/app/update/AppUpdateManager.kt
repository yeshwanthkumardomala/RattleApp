package com.rattle.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseDate: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val isUpdateAvailable: Boolean,
    val currentVersionName: String,
    val currentVersionCode: Long
)

object AppUpdateManager {

    private const val TAG = "AppUpdateManager"
    const val DEFAULT_MANIFEST_URL = "https://raw.githubusercontent.com/yeshwanthkumardomala/RattleApp/main/version.json"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    suspend fun checkForUpdate(
        context: Context,
        manifestUrl: String = DEFAULT_MANIFEST_URL
    ): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        try {
            val urlToFetch = manifestUrl.ifBlank { DEFAULT_MANIFEST_URL }
            val request = Request.Builder()
                .url(urlToFetch)
                .header("User-Agent", "RattleApp-Android")
                .header("Cache-Control", "no-cache")
                .build()

            val response = httpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.failure(
                    Exception("Failed to check for updates: HTTP ${response.code}")
                )
            }

            val bodyString = response.body?.string()
                ?: return@withContext Result.failure(Exception("Empty update manifest response"))

            val json = JSONObject(bodyString)
            val remoteVersionCode = json.optInt("versionCode", 1)
            val remoteVersionName = json.optString("versionName", "1.0.0")
            val releaseDate = json.optString("releaseDate", "")
            val releaseNotes = json.optString("releaseNotes", "New performance and feature improvements.")
            val downloadUrl = json.optString("downloadUrl", "")

            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val currentVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
            val currentVersionName = packageInfo.versionName ?: "1.0"

            val isUpdateAvailable = remoteVersionCode > currentVersionCode

            val info = AppUpdateInfo(
                versionCode = remoteVersionCode,
                versionName = remoteVersionName,
                releaseDate = releaseDate,
                releaseNotes = releaseNotes,
                downloadUrl = downloadUrl,
                isUpdateAvailable = isUpdateAvailable,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode
            )

            Log.d(TAG, "Update check result: installed v$currentVersionCode, remote v$remoteVersionCode (Available: $isUpdateAvailable)")
            Result.success(info)
        } catch (e: Throwable) {
            Log.e(TAG, "Error checking for updates: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        onProgress: (progressPercent: Int, bytesRead: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (downloadUrl.isBlank()) {
                return@withContext Result.failure(Exception("Download URL is empty"))
            }

            val request = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "RattleApp-Android")
                .build()

            val response = httpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.failure(
                    Exception("Failed to download APK: HTTP ${response.code}")
                )
            }

            val body = response.body
                ?: return@withContext Result.failure(Exception("Empty download response body"))

            val totalBytes = body.contentLength()
            val updateDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val destinationFile = File(updateDir, "Rattle_Update.apk")

            if (destinationFile.exists()) {
                destinationFile.delete()
            }

            body.byteStream().use { input ->
                FileOutputStream(destinationFile).use { output ->
                    val buffer = ByteArray(8192)
                    var bytesCopied: Long = 0
                    var bytesRead: Int
                    var lastPercent = -1

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        bytesCopied += bytesRead

                        if (totalBytes > 0) {
                            val percent = ((bytesCopied * 100) / totalBytes).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                withContext(Dispatchers.Main) {
                                    onProgress(percent, bytesCopied, totalBytes)
                                }
                            }
                        } else {
                            withContext(Dispatchers.Main) {
                                onProgress(-1, bytesCopied, -1)
                            }
                        }
                    }
                    output.flush()
                }
            }

            Log.d(TAG, "APK successfully downloaded to: ${destinationFile.absolutePath} (${destinationFile.length()} bytes)")
            Result.success(destinationFile)
        } catch (e: Throwable) {
            Log.e(TAG, "Error downloading APK: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    }

    fun installApk(context: Context, apkFile: File): Result<Unit> {
        return try {
            if (!apkFile.exists() || apkFile.length() == 0L) {
                return Result.failure(Exception("APK file is missing or empty"))
            }

            val authority = "${context.packageName}.fileprovider"
            val apkUri: Uri = FileProvider.getUriForFile(context, authority, apkFile)

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to launch APK installer: ${e.message}", e)
            Result.failure(e)
        }
    }
}
