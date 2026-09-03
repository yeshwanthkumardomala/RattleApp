package com.rattle.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rattle.app.data.model.GestureStyle
import com.rattle.app.data.model.ShakeSensitivity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rattle_user_preferences")

data class UserPreferences(
    val currencySymbol: String,
    val shakeSensitivity: ShakeSensitivity,
    val gestureStyle: GestureStyle,
    val shakeEnabled: Boolean,
    val detectWhenScreenOff: Boolean,
    val floatingBubbleEnabled: Boolean,
    val wakeWordEnabled: Boolean,
    val eveningSyncReminderEnabled: Boolean,
    val googleSheetsUrl: String,
    val selectedWalletFilterId: Long,
    val biometricLockEnabled: Boolean,
    val biometricLockTimeoutMins: Int,
    val obsidianVaultUri: String,
    val obsidianAutoExportOnDayClose: Boolean,
    val autoCheckUpdatesEnabled: Boolean,
    val customUpdateUrl: String,
    val bankSmsTrackingEnabled: Boolean,
    val bankSmsNotificationsEnabled: Boolean,
    val oHapticsEnabled: Boolean = true,
    val customCategories: Set<String> = emptySet(),
    val themePaletteId: String = "VINTAGE_BRASS",
    val customAccentHex: String = "#D4AF37"
)

class UserPreferencesRepository(private val context: Context) {

    private object PreferencesKeys {
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val SHAKE_SENSITIVITY = stringPreferencesKey("shake_sensitivity")
        val GESTURE_STYLE = stringPreferencesKey("gesture_style")
        val SHAKE_ENABLED = booleanPreferencesKey("shake_enabled")
        val DETECT_WHEN_SCREEN_OFF = booleanPreferencesKey("detect_when_screen_off")
        val FLOATING_BUBBLE_ENABLED = booleanPreferencesKey("floating_bubble_enabled")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val EVENING_SYNC_REMINDER = booleanPreferencesKey("evening_sync_reminder_enabled")
        val GOOGLE_SHEETS_URL = stringPreferencesKey("google_sheets_url")
        val SELECTED_WALLET_FILTER = longPreferencesKey("selected_wallet_filter_id")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val BIOMETRIC_LOCK_TIMEOUT_MINS = intPreferencesKey("biometric_lock_timeout_mins")
        val OBSIDIAN_VAULT_URI = stringPreferencesKey("obsidian_vault_uri")
        val OBSIDIAN_AUTO_EXPORT = booleanPreferencesKey("obsidian_auto_export_day_close")
        val AUTO_CHECK_UPDATES_ENABLED = booleanPreferencesKey("auto_check_updates_enabled")
        val CUSTOM_UPDATE_URL = stringPreferencesKey("custom_update_url")
        val BANK_SMS_TRACKING_ENABLED = booleanPreferencesKey("bank_sms_tracking_enabled")
        val BANK_SMS_NOTIFICATIONS_ENABLED = booleanPreferencesKey("bank_sms_notifications_enabled")
        val O_HAPTICS_ENABLED = booleanPreferencesKey("o_haptics_enabled")
        val CUSTOM_CATEGORIES = stringSetPreferencesKey("custom_categories")
        val THEME_PALETTE_ID = stringPreferencesKey("theme_palette_id")
        val CUSTOM_ACCENT_HEX = stringPreferencesKey("custom_accent_hex")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val currency = preferences[PreferencesKeys.CURRENCY_SYMBOL] ?: "₹"
            val sensitivityStr = preferences[PreferencesKeys.SHAKE_SENSITIVITY] ?: "MEDIUM"
            val gestureStyleStr = preferences[PreferencesKeys.GESTURE_STYLE] ?: "MOTO_CHOP"
            val shakeEnabled = preferences[PreferencesKeys.SHAKE_ENABLED] ?: true
            val detectWhenScreenOff = preferences[PreferencesKeys.DETECT_WHEN_SCREEN_OFF] ?: false
            val floatingBubble = preferences[PreferencesKeys.FLOATING_BUBBLE_ENABLED] ?: false
            val wakeWord = preferences[PreferencesKeys.WAKE_WORD_ENABLED] ?: false
            val eveningSync = preferences[PreferencesKeys.EVENING_SYNC_REMINDER] ?: true
            val defaultUrl = "https://script.google.com/macros/s/AKfycbwAvDm7BU1ffds5G8a0YwMJa9QncZGpUt_djsUY-R4ijkGBJYI1fYXgLtosdMY3pcNt/exec"
            val sheetsUrl = preferences[PreferencesKeys.GOOGLE_SHEETS_URL] ?: defaultUrl
            val walletFilter = preferences[PreferencesKeys.SELECTED_WALLET_FILTER] ?: -1L
            val bioLock = preferences[PreferencesKeys.BIOMETRIC_LOCK_ENABLED] ?: false
            val bioTimeout = preferences[PreferencesKeys.BIOMETRIC_LOCK_TIMEOUT_MINS] ?: 0
            val obsidianUri = preferences[PreferencesKeys.OBSIDIAN_VAULT_URI] ?: ""
            val obsidianAuto = preferences[PreferencesKeys.OBSIDIAN_AUTO_EXPORT] ?: true
            val autoCheck = preferences[PreferencesKeys.AUTO_CHECK_UPDATES_ENABLED] ?: true
            val defaultManifestUrl = "https://raw.githubusercontent.com/yeshwanthkumardomala/RattleApp/main/version.json"
            val updateUrl = preferences[PreferencesKeys.CUSTOM_UPDATE_URL] ?: defaultManifestUrl
            val smsTracking = preferences[PreferencesKeys.BANK_SMS_TRACKING_ENABLED] ?: false
            val smsNotifs = preferences[PreferencesKeys.BANK_SMS_NOTIFICATIONS_ENABLED] ?: true
            val oHaptics = preferences[PreferencesKeys.O_HAPTICS_ENABLED] ?: true
            val customCats = preferences[PreferencesKeys.CUSTOM_CATEGORIES] ?: emptySet()
            val themePalette = preferences[PreferencesKeys.THEME_PALETTE_ID] ?: "VINTAGE_BRASS"
            val customAccent = preferences[PreferencesKeys.CUSTOM_ACCENT_HEX] ?: "#D4AF37"

            UserPreferences(
                currencySymbol = currency,
                shakeSensitivity = ShakeSensitivity.fromName(sensitivityStr),
                gestureStyle = GestureStyle.fromName(gestureStyleStr),
                shakeEnabled = shakeEnabled,
                detectWhenScreenOff = detectWhenScreenOff,
                floatingBubbleEnabled = floatingBubble,
                wakeWordEnabled = wakeWord,
                eveningSyncReminderEnabled = eveningSync,
                googleSheetsUrl = sheetsUrl,
                selectedWalletFilterId = walletFilter,
                biometricLockEnabled = bioLock,
                biometricLockTimeoutMins = bioTimeout,
                obsidianVaultUri = obsidianUri,
                obsidianAutoExportOnDayClose = obsidianAuto,
                autoCheckUpdatesEnabled = autoCheck,
                customUpdateUrl = updateUrl,
                bankSmsTrackingEnabled = smsTracking,
                bankSmsNotificationsEnabled = smsNotifs,
                oHapticsEnabled = oHaptics,
                customCategories = customCats,
                themePaletteId = themePalette,
                customAccentHex = customAccent
            )
        }

    suspend fun updateCurrencySymbol(currency: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.CURRENCY_SYMBOL] = currency
        }
    }

    suspend fun updateShakeSensitivity(sensitivity: ShakeSensitivity) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SHAKE_SENSITIVITY] = sensitivity.name
        }
    }

    suspend fun updateGestureStyle(style: GestureStyle) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.GESTURE_STYLE] = style.name
        }
    }

    suspend fun updateShakeEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SHAKE_ENABLED] = enabled
        }
    }

    suspend fun updateDetectWhenScreenOff(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.DETECT_WHEN_SCREEN_OFF] = enabled
        }
    }

    suspend fun updateFloatingBubbleEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.FLOATING_BUBBLE_ENABLED] = enabled
        }
    }

    suspend fun updateWakeWordEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.WAKE_WORD_ENABLED] = enabled
        }
    }

    suspend fun updateEveningSyncReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.EVENING_SYNC_REMINDER] = enabled
        }
    }

    suspend fun updateGoogleSheetsUrl(url: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.GOOGLE_SHEETS_URL] = url
        }
    }

    suspend fun updateSelectedWalletFilter(walletId: Long) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SELECTED_WALLET_FILTER] = walletId
        }
    }

    suspend fun updateBiometricLockEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.BIOMETRIC_LOCK_ENABLED] = enabled
        }
    }

    suspend fun updateBiometricLockTimeoutMins(minutes: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.BIOMETRIC_LOCK_TIMEOUT_MINS] = minutes
        }
    }

    suspend fun updateObsidianVaultUri(uri: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.OBSIDIAN_VAULT_URI] = uri
        }
    }

    suspend fun updateObsidianAutoExport(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.OBSIDIAN_AUTO_EXPORT] = enabled
        }
    }

    suspend fun updateAutoCheckUpdatesEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.AUTO_CHECK_UPDATES_ENABLED] = enabled
        }
    }

    suspend fun updateCustomUpdateUrl(url: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.CUSTOM_UPDATE_URL] = url
        }
    }

    suspend fun updateBankSmsTrackingEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.BANK_SMS_TRACKING_ENABLED] = enabled
        }
    }

    suspend fun updateBankSmsNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.BANK_SMS_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun updateOHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.O_HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun addCustomCategory(category: String) {
        if (category.isBlank()) return
        context.dataStore.edit { preferences ->
            val current = preferences[PreferencesKeys.CUSTOM_CATEGORIES] ?: emptySet()
            preferences[PreferencesKeys.CUSTOM_CATEGORIES] = current + category.trim()
        }
    }

    suspend fun removeCustomCategory(category: String) {
        context.dataStore.edit { preferences ->
            val current = preferences[PreferencesKeys.CUSTOM_CATEGORIES] ?: emptySet()
            preferences[PreferencesKeys.CUSTOM_CATEGORIES] = current - category.trim()
        }
    }

    suspend fun updateThemePalette(paletteId: String, customHex: String? = null) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.THEME_PALETTE_ID] = paletteId
            if (customHex != null) {
                preferences[PreferencesKeys.CUSTOM_ACCENT_HEX] = customHex
            }
        }
    }
}
