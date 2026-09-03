package com.rattle.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.rattle.app.data.preferences.UserPreferencesRepository
import com.rattle.app.service.ShakeService
import com.rattle.app.ui.screens.MainScreen
import com.rattle.app.ui.screens.SplashScreen
import com.rattle.app.ui.theme.BrassGold
import com.rattle.app.ui.theme.NavyCard
import com.rattle.app.ui.theme.NavyDeep
import com.rattle.app.ui.theme.RattlePalettes
import com.rattle.app.ui.theme.RattleTheme
import com.rattle.app.util.BiometricHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private lateinit var prefsRepo: UserPreferencesRepository
    private var lastBackgroundTimestamp: Long = 0L
    private val isAppLocked = mutableStateOf(false)
    private val availableUpdate = mutableStateOf<com.rattle.app.update.AppUpdateInfo?>(null)
    private val isDownloadingUpdate = mutableStateOf(false)
    private val downloadProgress = mutableStateOf(0)
    private val downloadProgressText = mutableStateOf("")
    private val readyToInstallFile = mutableStateOf<java.io.File?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefsRepo = UserPreferencesRepository(this)

        // Request POST_NOTIFICATIONS permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Start universal background service
        ShakeService.start(this)

        // Initial check for biometric lock
        lifecycleScope.launch {
            try {
                val prefs = prefsRepo.userPreferencesFlow.first()
                if (prefs.biometricLockEnabled && BiometricHelper.isBiometricAvailable(this@MainActivity)) {
                    isAppLocked.value = true
                }
            } catch (_: Throwable) {}
        }

        // Background check for updates if enabled
        lifecycleScope.launch {
            try {
                kotlinx.coroutines.delay(2500)
                val prefs = prefsRepo.userPreferencesFlow.first()
                if (prefs.autoCheckUpdatesEnabled) {
                    val result = com.rattle.app.update.AppUpdateManager.checkForUpdate(this@MainActivity, prefs.customUpdateUrl)
                    result.onSuccess { info ->
                        if (info.isUpdateAvailable) {
                            availableUpdate.value = info
                        }
                    }
                }
            } catch (_: Throwable) {}
        }

        setContent {
            val userPrefs by prefsRepo.userPreferencesFlow.collectAsState(initial = null)
            val currentPalette = remember(userPrefs?.themePaletteId, userPrefs?.customAccentHex) {
                RattlePalettes.fromId(userPrefs?.themePaletteId, userPrefs?.customAccentHex)
            }

            RattleTheme(palette = currentPalette) {
                var isShowingSplash by rememberSaveable { mutableStateOf(true) }
                val locked by remember { isAppLocked }
                val updateToPrompt by remember { availableUpdate }

                if (locked) {
                    BiometricLockScreen(
                        onUnlockClick = { promptBiometricUnlock() }
                    )
                } else {
                    Crossfade(
                        targetState = isShowingSplash,
                        animationSpec = tween(400),
                        label = "splash_transition"
                    ) { showSplash ->
                        if (showSplash) {
                            SplashScreen(
                                onAnimationFinished = {
                                    isShowingSplash = false
                                }
                            )
                        } else {
                            MainScreen()
                        }
                    }
                }

                if (updateToPrompt != null && !locked) {
                    com.rattle.app.ui.components.UpdateAvailableDialog(
                        updateInfo = updateToPrompt!!,
                        isDownloading = isDownloadingUpdate.value,
                        downloadProgress = downloadProgress.value,
                        downloadProgressText = downloadProgressText.value,
                        readyToInstallFile = readyToInstallFile.value,
                        onDownloadClick = { url ->
                            startDownloadUpdate(url)
                        },
                        onInstallClick = {
                            installDownloadedUpdate()
                        },
                        onDismiss = {
                            availableUpdate.value = null
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (lastBackgroundTimestamp > 0) {
            lifecycleScope.launch {
                try {
                    val prefs = prefsRepo.userPreferencesFlow.first()
                    if (prefs.biometricLockEnabled && BiometricHelper.isBiometricAvailable(this@MainActivity)) {
                        val timeoutMillis = prefs.biometricLockTimeoutMins * 60 * 1000L
                        val elapsed = System.currentTimeMillis() - lastBackgroundTimestamp
                        if (elapsed >= timeoutMillis) {
                            isAppLocked.value = true
                        }
                    }
                } catch (_: Throwable) {}
            }
        }
    }

    override fun onPause() {
        super.onPause()
        lastBackgroundTimestamp = System.currentTimeMillis()
    }

    private fun startDownloadUpdate(downloadUrl: String) {
        lifecycleScope.launch {
            isDownloadingUpdate.value = true
            downloadProgress.value = 0
            downloadProgressText.value = "Connecting to update server..."

            val result = com.rattle.app.update.AppUpdateManager.downloadApk(
                context = this@MainActivity,
                downloadUrl = downloadUrl,
                onProgress = { percent, bytesRead, totalBytes ->
                    downloadProgress.value = percent
                    val mbRead = bytesRead / (1024.0 * 1024.0)
                    if (totalBytes > 0) {
                        val mbTotal = totalBytes / (1024.0 * 1024.0)
                        downloadProgressText.value = String.format(java.util.Locale.ROOT, "%.1f MB / %.1f MB (%d%%)", mbRead, mbTotal, percent)
                    } else {
                        downloadProgressText.value = String.format(java.util.Locale.ROOT, "%.1f MB downloaded", mbRead)
                    }
                }
            )

            isDownloadingUpdate.value = false
            result.onSuccess { file ->
                readyToInstallFile.value = file
                installDownloadedUpdate()
            }.onFailure { err ->
                android.widget.Toast.makeText(this@MainActivity, "Download failed: ${err.localizedMessage}", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun installDownloadedUpdate() {
        val file = readyToInstallFile.value ?: return
        if (!com.rattle.app.update.AppUpdateManager.canInstallPackages(this)) {
            android.widget.Toast.makeText(this, "Please allow permission to install updates", android.widget.Toast.LENGTH_SHORT).show()
            com.rattle.app.update.AppUpdateManager.openInstallPermissionSettings(this)
            return
        }
        com.rattle.app.update.AppUpdateManager.installApk(this, file)
    }

    private fun promptBiometricUnlock() {
        try {
            BiometricHelper.authenticate(
                activity = this,
                title = "Unlock Rattle",
                subtitle = "Verify identity to access private ledger & memory",
                onSuccess = {
                    isAppLocked.value = false
                },
                onError = {
                    // Remain locked, user can tap button
                }
            )
        } catch (_: Throwable) {}
    }
}

@Composable
fun BiometricLockScreen(
    onUnlockClick: () -> Unit
) {
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(350)
        onUnlockClick()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyDeep),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(NavyCard),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Locked",
                    tint = BrassGold,
                    modifier = Modifier.size(44.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "RATTLE",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = BrassGold,
                letterSpacing = 3.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "App is locked for privacy",
                fontSize = 14.sp,
                color = Color(0xFF94A3B8)
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = onUnlockClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrassGold,
                    contentColor = NavyDeep
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Unlock with Biometrics",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}
