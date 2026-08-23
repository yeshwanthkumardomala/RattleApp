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
}
