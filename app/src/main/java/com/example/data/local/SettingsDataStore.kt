package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.AppDateFormat
import com.example.core.AppLanguage
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fma_settings")

data class AppSettings(
    val language: AppLanguage = AppLanguage.EN,
    val currencySymbol: String = "৳",
    val currencyCode: String = "BDT",
    val dateFormat: AppDateFormat = AppDateFormat.DD_MM_YYYY,
    val use12Hour: Boolean = true,
    val timeZoneId: String = "Asia/Dhaka",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val privacyMode: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val biometricEnabled: Boolean = false,
    val autoLockSeconds: Int = 60,
    val notificationsEnabled: Boolean = true,
    val autoDriveSyncEnabled: Boolean = false,
    val driveAccountEmail: String = "",
    val driveAccessToken: String = "",
    val lastBackgroundAt: Long = 0L,
    val isDemoMode: Boolean = false
) {
    val hasPin: Boolean get() = pinHash.isNotBlank() && pinSalt.isNotBlank()
}

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val USE_12_HOUR = booleanPreferencesKey("use_12_hour")
        val TIME_ZONE = stringPreferencesKey("time_zone")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PRIVACY_MODE = booleanPreferencesKey("privacy_mode")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val AUTO_LOCK_SECONDS = intPreferencesKey("auto_lock_seconds")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val AUTO_DRIVE_SYNC = booleanPreferencesKey("auto_drive_sync")
        val DRIVE_EMAIL = stringPreferencesKey("drive_email")
        val DRIVE_TOKEN = stringPreferencesKey("drive_token")
        val LAST_BACKGROUND_AT = longPreferencesKey("last_background_at")
        val IS_DEMO_MODE = booleanPreferencesKey("is_demo_mode")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            language = prefs[Keys.LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: AppLanguage.EN,
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "৳",
            currencyCode = prefs[Keys.CURRENCY_CODE] ?: "BDT",
            dateFormat = prefs[Keys.DATE_FORMAT]?.let { runCatching { AppDateFormat.valueOf(it) }.getOrNull() } ?: AppDateFormat.DD_MM_YYYY,
            use12Hour = prefs[Keys.USE_12_HOUR] ?: true,
            timeZoneId = prefs[Keys.TIME_ZONE] ?: "Asia/Dhaka",
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            privacyMode = prefs[Keys.PRIVACY_MODE] ?: false,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            pinSalt = prefs[Keys.PIN_SALT] ?: "",
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            autoLockSeconds = prefs[Keys.AUTO_LOCK_SECONDS] ?: 60,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            autoDriveSyncEnabled = prefs[Keys.AUTO_DRIVE_SYNC] ?: false,
            driveAccountEmail = prefs[Keys.DRIVE_EMAIL] ?: "",
            driveAccessToken = prefs[Keys.DRIVE_TOKEN] ?: "",
            lastBackgroundAt = prefs[Keys.LAST_BACKGROUND_AT] ?: 0L,
            isDemoMode = prefs[Keys.IS_DEMO_MODE] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setCurrency(code: String, symbol: String) {
        context.dataStore.edit {
            it[Keys.CURRENCY_CODE] = code
            it[Keys.CURRENCY_SYMBOL] = symbol
        }
    }

    suspend fun setDateFormat(format: AppDateFormat) {
        context.dataStore.edit { it[Keys.DATE_FORMAT] = format.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setPrivacyMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PRIVACY_MODE] = enabled }
    }

    suspend fun setPin(hash: String, salt: String) {
        context.dataStore.edit {
            it[Keys.PIN_HASH] = hash
            it[Keys.PIN_SALT] = salt
        }
    }

    suspend fun clearPin() {
        context.dataStore.edit {
            it[Keys.PIN_HASH] = ""
            it[Keys.PIN_SALT] = ""
            it[Keys.BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAutoLockSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.AUTO_LOCK_SECONDS] = seconds }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setDriveConfig(email: String, token: String, autoSync: Boolean) {
        context.dataStore.edit {
            it[Keys.DRIVE_EMAIL] = email
            it[Keys.DRIVE_TOKEN] = token
            it[Keys.AUTO_DRIVE_SYNC] = autoSync
        }
    }

    suspend fun setAutoDriveSync(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_DRIVE_SYNC] = enabled }
    }

    suspend fun setLastBackgroundAt(timestamp: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKGROUND_AT] = timestamp }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IS_DEMO_MODE] = enabled }
    }

    suspend fun resetAll() {
        context.dataStore.edit { it.clear() }
    }
}
