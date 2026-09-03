package com.rattle.app.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rattle.app.data.local.BudgetEntity
import com.rattle.app.data.local.WalletEntity
import com.rattle.app.data.model.GestureStyle
import com.rattle.app.data.model.ShakeSensitivity
import com.rattle.app.data.preferences.UserPreferences
import com.rattle.app.data.repository.ExpenseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ExpenseRepository(application)

    val userPreferences: StateFlow<UserPreferences?> = repository.userPreferencesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )

    val wallets: StateFlow<List<WalletEntity>> = repository.allWalletsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val budgets: StateFlow<List<BudgetEntity>> = repository.allBudgetsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing = _isSyncing.asStateFlow()

    private val _syncResultMessage = MutableStateFlow<String?>(null)
    val syncResultMessage = _syncResultMessage.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage = _actionMessage.asStateFlow()

    fun setCurrency(currency: String) {
        viewModelScope.launch {
            repository.setCurrency(currency)
        }
    }

    fun setShakeSensitivity(sensitivity: ShakeSensitivity) {
        viewModelScope.launch {
            repository.setShakeSensitivity(sensitivity)
        }
    }

    fun setGestureStyle(style: GestureStyle) {
        viewModelScope.launch {
            repository.setGestureStyle(style)
        }
    }

    fun setShakeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setShakeEnabled(enabled)
        }
    }

    fun setDetectWhenScreenOff(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDetectWhenScreenOff(enabled)
        }
    }

    fun setFloatingBubbleEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setFloatingBubbleEnabled(enabled)
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setWakeWordEnabled(enabled)
        }
    }

    fun setEveningSyncReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setEveningSyncReminderEnabled(enabled)
        }
    }

    fun setGoogleSheetsUrl(url: String) {
        viewModelScope.launch {
            repository.setGoogleSheetsUrl(url)
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBiometricLockEnabled(enabled)
            _actionMessage.value = if (enabled) "Biometric Lock enabled" else "Biometric Lock disabled"
        }
    }

    fun setBiometricLockTimeoutMins(minutes: Int) {
        viewModelScope.launch {
            repository.setBiometricLockTimeoutMins(minutes)
        }
    }

    fun setObsidianVaultUri(uri: String) {
        viewModelScope.launch {
            repository.setObsidianVaultUri(uri)
            _actionMessage.value = "Obsidian Vault directory updated"
        }
    }

    fun setObsidianAutoExport(enabled: Boolean) {
        viewModelScope.launch {
            repository.setObsidianAutoExport(enabled)
        }
    }

    fun testObsidianVault(context: Context, uriString: String) {
        if (uriString.isBlank()) {
            _actionMessage.value = "Please select a Vault folder first"
            return
        }
        viewModelScope.launch {
            val result = com.rattle.app.util.ObsidianVaultExporter.testWriteVault(
                context,
                android.net.Uri.parse(uriString)
            )
            result.onSuccess { msg ->
                _actionMessage.value = msg
            }.onFailure { err ->
                _actionMessage.value = "Error: ${err.message}"
            }
        }
    }

    fun addWallet(name: String, colorHex: String, isDefault: Boolean) {
        viewModelScope.launch {
            repository.addWallet(name, colorHex, isDefault)
            _actionMessage.value = "Wallet \"$name\" created"
        }
    }

    fun updateWallet(wallet: WalletEntity) {
        viewModelScope.launch {
            repository.updateWallet(wallet)
            _actionMessage.value = "Wallet updated"
        }
    }

    fun deleteWallet(walletId: Long) {
        viewModelScope.launch {
            repository.deleteWallet(walletId)
            _actionMessage.value = "Wallet removed"
        }
    }

    fun setDefaultWallet(walletId: Long) {
        viewModelScope.launch {
            repository.setDefaultWallet(walletId)
        }
    }

    fun saveBudget(category: String?, limit: Double) {
        viewModelScope.launch {
            repository.setBudget(category, limit)
            val label = if (category.isNullOrEmpty()) "Overall monthly budget" else "$category budget"
            _actionMessage.value = "$label updated"
        }
    }

    fun deleteBudget(budgetId: Long) {
        viewModelScope.launch {
            repository.deleteBudget(budgetId)
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncResultMessage.value = null
            val result = repository.syncNow()
            _isSyncing.value = false
            if (result.errorMessage != null) {
                _syncResultMessage.value = "Sync error: ${result.errorMessage} (Synced: ${result.successCount}, Failed: ${result.failCount})"
            } else if (result.successCount > 0) {
                _syncResultMessage.value = "Successfully synced ${result.successCount} entries to Google Sheets!"
            } else {
                _syncResultMessage.value = "All entries are already up to date!"
            }
        }
    }

    fun exportCsv(context: Context) {
        viewModelScope.launch {
            try {
                repository.exportCsv(context)
            } catch (e: Exception) {
                _actionMessage.value = "CSV export failed: ${e.localizedMessage}"
            }
        }
    }

    fun exportJson(context: Context) {
        viewModelScope.launch {
            try {
                repository.exportJson(context)
            } catch (e: Exception) {
                _actionMessage.value = "JSON export failed: ${e.localizedMessage}"
            }
        }
    }

    fun emailLedger(context: Context) {
        viewModelScope.launch {
            try {
                repository.emailLedger(context)
            } catch (e: Exception) {
                _actionMessage.value = "Email dispatch failed: ${e.localizedMessage}"
            }
        }
    }

    fun restoreFromJson(jsonString: String) {
        viewModelScope.launch {
            val result = repository.restoreFromJson(jsonString)
            if (result.isSuccess) {
                _actionMessage.value = "Restored ${result.getOrNull() ?: 0} expenses successfully!"
            } else {
                _actionMessage.value = "Restore failed: ${result.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            _actionMessage.value = "All data cleared successfully"
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun clearSyncMessage() {
        _syncResultMessage.value = null
    }

    // --- OTA Auto-Updater Support ---
    private val _updateInfo = MutableStateFlow<com.rattle.app.update.AppUpdateInfo?>(null)
    val updateInfo = _updateInfo.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate = _isCheckingUpdate.asStateFlow()

    private val _isDownloadingUpdate = MutableStateFlow(false)
    val isDownloadingUpdate = _isDownloadingUpdate.asStateFlow()

    private val _downloadProgress = MutableStateFlow(0)
    val downloadProgress = _downloadProgress.asStateFlow()

    private val _downloadProgressText = MutableStateFlow("")
    val downloadProgressText = _downloadProgressText.asStateFlow()

    private val _readyToInstallFile = MutableStateFlow<java.io.File?>(null)
    val readyToInstallFile = _readyToInstallFile.asStateFlow()

    fun checkForUpdates(context: Context, isManualCheck: Boolean = true) {
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            val prefs = userPreferences.value
            val customUrl = prefs?.customUpdateUrl ?: ""
            val result = com.rattle.app.update.AppUpdateManager.checkForUpdate(context, customUrl)
            _isCheckingUpdate.value = false

            result.onSuccess { info ->
                if (info.isUpdateAvailable) {
                    _updateInfo.value = info
                } else if (isManualCheck) {
                    _actionMessage.value = "Rattle is up to date (v${info.currentVersionName})"
                }
            }.onFailure { err ->
                if (isManualCheck) {
                    _actionMessage.value = "Update check failed: ${err.localizedMessage}"
                }
            }
        }
    }

    fun startDownloadUpdate(context: Context, downloadUrl: String) {
        viewModelScope.launch {
            _isDownloadingUpdate.value = true
            _downloadProgress.value = 0
            _downloadProgressText.value = "Connecting to update server..."

            val result = com.rattle.app.update.AppUpdateManager.downloadApk(
                context = context,
                downloadUrl = downloadUrl,
                onProgress = { percent, bytesRead, totalBytes ->
                    _downloadProgress.value = percent
                    val mbRead = bytesRead / (1024.0 * 1024.0)
                    if (totalBytes > 0) {
                        val mbTotal = totalBytes / (1024.0 * 1024.0)
                        _downloadProgressText.value = String.format(java.util.Locale.ROOT, "%.1f MB / %.1f MB (%d%%)", mbRead, mbTotal, percent)
                    } else {
                        _downloadProgressText.value = String.format(java.util.Locale.ROOT, "%.1f MB downloaded", mbRead)
                    }
                }
            )

            _isDownloadingUpdate.value = false
            result.onSuccess { file ->
                _readyToInstallFile.value = file
                installDownloadedApk(context)
            }.onFailure { err ->
                _actionMessage.value = "Download failed: ${err.localizedMessage}"
            }
        }
    }

    fun installDownloadedApk(context: Context) {
        val file = _readyToInstallFile.value ?: return
        if (!com.rattle.app.update.AppUpdateManager.canInstallPackages(context)) {
            _actionMessage.value = "Please grant permission to install updates"
            com.rattle.app.update.AppUpdateManager.openInstallPermissionSettings(context)
            return
        }

        val installResult = com.rattle.app.update.AppUpdateManager.installApk(context, file)
        installResult.onFailure { err ->
            _actionMessage.value = "Installer launch error: ${err.localizedMessage}"
        }
    }

    fun dismissUpdateDialog() {
        _updateInfo.value = null
        _readyToInstallFile.value = null
        _isDownloadingUpdate.value = false
    }

    fun setAutoCheckUpdatesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateAutoCheckUpdatesEnabled(enabled)
        }
    }

    fun setCustomUpdateUrl(url: String) {
        viewModelScope.launch {
            repository.updateCustomUpdateUrl(url)
        }
    }

    // --- Bank SMS Autopilot ---
    private val _isScanningSms = MutableStateFlow(false)
    val isScanningSms = _isScanningSms.asStateFlow()

    fun scanRecentBankSms(hoursBack: Int = 48) {
        viewModelScope.launch {
            _isScanningSms.value = true
            val result = repository.scanRecentBankSms(hoursBack)
            _isScanningSms.value = false

            result.onSuccess { count ->
                if (count > 0) {
                    _actionMessage.value = "Found $count new bank transactions! Check the Expenses tab to review."
                } else {
                    _actionMessage.value = "No new unlogged transactions found in recent SMS."
                }
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Failed to scan SMS"
            }
        }
    }

    fun setBankSmsTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateBankSmsTrackingEnabled(enabled)
        }
    }

    fun setBankSmsNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateBankSmsNotificationsEnabled(enabled)
        }
    }

    fun setOHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateOHapticsEnabled(enabled)
            _actionMessage.value = if (enabled) "OnePlus 13 O-Haptics enabled 📳" else "O-Haptics disabled"
        }
    }

    fun updateThemePalette(paletteId: String, customHex: String? = null) {
        viewModelScope.launch {
            repository.updateThemePalette(paletteId, customHex)
            _actionMessage.value = "Theme palette applied ✨"
        }
    }
}
