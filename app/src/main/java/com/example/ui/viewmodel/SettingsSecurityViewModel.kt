package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppDateFormat
import com.example.core.AppLanguage
import com.example.core.NetworkUtils
import com.example.core.SecurityCrypto
import com.example.data.export.ExportManager
import com.example.data.local.*
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SecuritySettingsUiState(
    val settings: AppSettings = AppSettings(),
    val backupMetadata: List<BackupMetadataEntity> = emptyList(),
    val isLocked: Boolean = false,
    val statusMessage: String? = null,
    val isBusy: Boolean = false,
    val hasLoaded: Boolean = false
)

class SettingsSecurityViewModel(application: Application) : AndroidViewModel(application) {
    private val container = FmaAppContainer.get(application)
    private val repo = container.repository
    private val settingsStore = container.settingsStore
    private val backupManager = container.backupManager

    private val _isLocked = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)
    private val _isBusy = MutableStateFlow(false)
    private var initializedLockCheck = false

    val uiState: StateFlow<SecuritySettingsUiState> = combine(
        settingsStore.settingsFlow,
        repo.backupMetadataFlow,
        _isLocked,
        _statusMessage,
        _isBusy
    ) { settings, backups, locked, msg, busy ->
        if (!initializedLockCheck) {
            initializedLockCheck = true
            if (settings.hasPin) {
                _isLocked.value = true
            }
        }
        SecuritySettingsUiState(
            settings = settings,
            backupMetadata = backups,
            isLocked = locked && settings.hasPin,
            statusMessage = msg,
            isBusy = busy,
            hasLoaded = true
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SecuritySettingsUiState())

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showStatus(message: String) {
        _statusMessage.value = message
    }

    fun onAppBackgrounded() {
        viewModelScope.launch {
            settingsStore.setLastBackgroundAt(System.currentTimeMillis())
        }
    }

    fun onAppForegrounded() {
        viewModelScope.launch {
            val s = settingsStore.settingsFlow.first()
            if (s.hasPin && s.lastBackgroundAt > 0L) {
                val elapsedSec = (System.currentTimeMillis() - s.lastBackgroundAt) / 1000L
                if (elapsedSec >= s.autoLockSeconds) {
                    _isLocked.value = true
                }
            }
        }
    }

    fun verifyPinAndUnlock(pin: String): Boolean {
        val s = uiState.value.settings
        val ok = SecurityCrypto.verifyPin(pin, s.pinSalt, s.pinHash)
        if (ok) {
            _isLocked.value = false
        }
        return ok
    }

    fun unlockViaBiometrics() {
        _isLocked.value = false
    }

    fun setPin(newPin: String) {
        if (newPin.length != 4 || newPin.any { !it.isDigit() }) return
        viewModelScope.launch {
            val salt = SecurityCrypto.generateSaltBase64()
            val hash = SecurityCrypto.hashPin(newPin, salt)
            settingsStore.setPin(hash, salt)
            _statusMessage.value = "PIN lock enabled."
        }
    }

    fun removePin() {
        viewModelScope.launch {
            settingsStore.clearPin()
            _isLocked.value = false
            _statusMessage.value = "PIN lock removed."
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setBiometricEnabled(enabled) }
    }

    fun setAutoLockSeconds(seconds: Int) {
        viewModelScope.launch { settingsStore.setAutoLockSeconds(seconds) }
    }

    fun setPrivacyMode(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setPrivacyMode(enabled) }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { settingsStore.setLanguage(lang) }
    }

    fun setCurrency(code: String, symbol: String) {
        viewModelScope.launch { settingsStore.setCurrency(code, symbol) }
    }

    fun setDateFormat(format: AppDateFormat) {
        viewModelScope.launch { settingsStore.setDateFormat(format) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setNotificationsEnabled(enabled) }
    }

    fun saveDriveConfig(email: String, token: String, autoSync: Boolean) {
        viewModelScope.launch {
            settingsStore.setDriveConfig(email.trim(), token.trim(), autoSync)
            _statusMessage.value = "Google Drive backup configuration saved."
        }
    }

    fun exportEncryptedBackupToUri(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val bytes = backupManager.exportEncryptedBackup(passphrase)
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                    } ?: error("Cannot open output destination.")
                }
                _statusMessage.value = "Encrypted backup (.fmaenc) saved successfully."
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Backup failed."
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restoreEncryptedBackupFromUri(uri: Uri, passphrase: String, replaceExisting: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val bytes = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Cannot read selected file.")
                }
                val summary = backupManager.restoreFromEncrypted(bytes, passphrase, replaceExisting)
                _statusMessage.value = "Restored ${summary.importedRecords} records (${summary.skippedDuplicates} duplicates skipped)."
            } catch (e: Exception) {
                _statusMessage.value = "Restore failed: ${e.localizedMessage ?: "Check passphrase or file."}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportPlainJsonToUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val json = backupManager.serializeToJson()
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot write JSON file.")
                }
                _statusMessage.value = "JSON backup exported."
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "JSON export failed."
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun importPlainJsonFromUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val json = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Cannot read JSON file.")
                }
                val summary = backupManager.restoreFromJson(json, replaceExisting = false)
                _statusMessage.value = "Imported ${summary.importedRecords} records (${summary.skippedDuplicates} duplicates skipped)."
            } catch (e: Exception) {
                _statusMessage.value = "JSON import failed: ${e.localizedMessage}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun syncToGoogleDrive(passphrase: String) {
        if (!NetworkUtils.isOnline(getApplication())) {
            val isBn = uiState.value.settings.language == AppLanguage.BN
            _statusMessage.value = if (isBn) {
                "ইন্টারনেট সংযোগ নেই। Google Drive-এ সিঙ্ক করতে ইন্টারনেট চালু করুন।"
            } else {
                "No internet connection. Connect to the internet to sync with Google Drive."
            }
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val token = uiState.value.settings.driveAccessToken
            val res = backupManager.uploadEncryptedToGoogleDrive(token, passphrase)
            _statusMessage.value = res.fold(
                onSuccess = { "Encrypted backup synced to Google Drive (${it.recordCount} records)." },
                onFailure = { it.localizedMessage ?: "Drive sync failed." }
            )
            _isBusy.value = false
        }
    }

    fun restoreFromGoogleDrive(passphrase: String) {
        if (!NetworkUtils.isOnline(getApplication())) {
            val isBn = uiState.value.settings.language == AppLanguage.BN
            _statusMessage.value = if (isBn) {
                "ইন্টারনেট সংযোগ নেই। Google Drive থেকে পুনরুদ্ধার করতে ইন্টারনেট চালু করুন।"
            } else {
                "No internet connection. Connect to the internet to restore from Google Drive."
            }
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val token = uiState.value.settings.driveAccessToken
            val res = backupManager.restoreEncryptedFromGoogleDrive(token, passphrase)
            _statusMessage.value = res.fold(
                onSuccess = { "Restored ${it.importedRecords} records from Drive (${it.skippedDuplicates} duplicates skipped)." },
                onFailure = { it.localizedMessage ?: "Drive restore failed." }
            )
            _isBusy.value = false
        }
    }

    fun exportStatementToUri(
        uri: Uri,
        format: String,
        transactions: List<TransactionEntity>,
        wallets: List<WalletEntity>,
        categories: List<CategoryEntity>,
        periodLabel: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val s = uiState.value.settings
                val walletMap = wallets.associateBy { it.id }
                val catMap = categories.associateBy { it.id }
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        when (format) {
                            "PDF" -> ExportManager.exportPdfStatement(
                                getApplication(), out, transactions, walletMap, catMap,
                                s.currencySymbol, s.dateFormat, s.use12Hour, periodLabel
                            )
                            "XLSX" -> ExportManager.exportXlsx(
                                out, transactions, walletMap, catMap,
                                s.currencySymbol, s.dateFormat, s.use12Hour
                            )
                            "CSV" -> ExportManager.exportCsv(
                                out, transactions, walletMap, catMap,
                                s.currencySymbol, s.dateFormat, s.use12Hour
                            )
                        }
                    } ?: error("Unable to open file for writing.")
                }
                _statusMessage.value = "$format statement exported (${transactions.size} rows)."
            } catch (e: Exception) {
                _statusMessage.value = "Export failed: ${e.localizedMessage}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun loadDemoSampleData() {
        viewModelScope.launch {
            _isBusy.value = true
            repo.loadDemoModeData()
            settingsStore.setDemoMode(true)
            _statusMessage.value = "Sample Demo Mode data loaded."
            _isBusy.value = false
        }
    }

    fun resetEntireApp() {
        viewModelScope.launch {
            _isBusy.value = true
            repo.resetAllData()
            settingsStore.resetAll()
            _isLocked.value = false
            _statusMessage.value = "Application reset complete."
            _isBusy.value = false
        }
    }
}
