package com.example.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.*
import com.example.data.local.*
import com.example.ui.components.FmaCard
import com.example.ui.theme.LocalFmaColors
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.DashboardUiState
import com.example.ui.viewmodel.SecuritySettingsUiState
import com.example.ui.viewmodel.SettingsSecurityViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    dashState: DashboardUiState,
    secState: SecuritySettingsUiState,
    secVm: SettingsSecurityViewModel,
    onSaveCategory: (String?, String, String, CategoryType, String?, Long) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onSaveQuickAction: (QuickActionEntity) -> Unit,
    onDeleteQuickAction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val settings = secState.settings
    val fmaColors = LocalFmaColors.current

    var backupPassphrase by remember { mutableStateOf("") }
    var exportTypeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showCategoryManager by remember { mutableStateOf(false) }
    var showQuickActionManager by remember { mutableStateOf(false) }
    var showDriveConfigDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val filteredForExport = remember(dashState.transactions, exportTypeFilter) {
        if (exportTypeFilter == null) dashState.transactions
        else dashState.transactions.filter { it.type == exportTypeFilter }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        secVm.setNotificationsEnabled(granted)
    }

    val createEncBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null && backupPassphrase.length >= 4) {
            secVm.exportEncryptedBackupToUri(uri, backupPassphrase)
        }
    }

    val restoreEncBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && backupPassphrase.length >= 4) {
            secVm.restoreEncryptedBackupFromUri(uri, backupPassphrase, replaceExisting = false)
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { secVm.exportPlainJsonToUri(it) } }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { secVm.importPlainJsonFromUri(it) } }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let {
            secVm.exportStatementToUri(it, "PDF", filteredForExport, dashState.wallets, dashState.categories, dashState.dateFilter.name)
        }
    }

    val exportXlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        uri?.let {
            secVm.exportStatementToUri(it, "XLSX", filteredForExport, dashState.wallets, dashState.categories, dashState.dateFilter.name)
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let {
            secVm.exportStatementToUri(it, "CSV", filteredForExport, dashState.wallets, dashState.categories, dashState.dateFilter.name)
        }
    }

    fun launchSaf(action: () -> Unit) {
        try {
            action()
        } catch (_: ActivityNotFoundException) {
            secVm.showStatus("No file manager / document picker available on this device.")
        } catch (e: Exception) {
            secVm.showStatus(e.localizedMessage ?: "Unable to open file picker.")
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (secState.statusMessage != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(secState.statusMessage ?: "", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { secVm.clearStatusMessage() }) {
                            Icon(Icons.Rounded.Close, contentDescription = s.close)
                        }
                    }
                }
            }
        }

        // Regional & Language
        item {
            FmaCard(modifier = Modifier.fillMaxWidth()) {
                Text("${s.language} & ${s.currency}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.language == AppLanguage.EN,
                        onClick = { secVm.setLanguage(AppLanguage.EN) },
                        label = { Text("English") },
                        modifier = Modifier.testTag("lang_en_chip")
                    )
                    FilterChip(
                        selected = settings.language == AppLanguage.BN,
                        onClick = { secVm.setLanguage(AppLanguage.BN) },
                        label = { Text("বাংলা") },
                        modifier = Modifier.testTag("lang_bn_chip")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(s.currency, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("BDT" to "৳", "USD" to "$", "EUR" to "€", "GBP" to "£", "INR" to "₹").forEach { (code, sym) ->
                        FilterChip(
                            selected = settings.currencyCode == code,
                            onClick = { secVm.setCurrency(code, sym) },
                            label = { Text("$code ($sym)") }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(s.dateFormat, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppDateFormat.entries.forEach { df ->
                        FilterChip(
                            selected = settings.dateFormat == df,
                            onClick = { secVm.setDateFormat(df) },
                            label = { Text(df.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(s.appearanceTheme, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = settings.themeMode == ThemeMode.SYSTEM, onClick = { secVm.setThemeMode(ThemeMode.SYSTEM) }, label = { Text(s.themeSystem) })
                    FilterChip(selected = settings.themeMode == ThemeMode.LIGHT, onClick = { secVm.setThemeMode(ThemeMode.LIGHT) }, label = { Text(s.themeLight) })
                    FilterChip(selected = settings.themeMode == ThemeMode.DARK, onClick = { secVm.setThemeMode(ThemeMode.DARK) }, label = { Text(s.themeDark) })
                }
            }
        }

        // Security & Privacy
        item {
            FmaCard(modifier = Modifier.fillMaxWidth()) {
                Text(s.securityPrivacy, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.privacyMode, modifier = Modifier.weight(1f))
                    Switch(checked = settings.privacyMode, onCheckedChange = { secVm.setPrivacyMode(it) })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.appPinLock, modifier = Modifier.weight(1f))
                    if (settings.hasPin) {
                        Row {
                            TextButton(onClick = { showPinSetupDialog = true }) { Text(s.changePin) }
                            TextButton(onClick = { secVm.removePin() }) { Text(s.removePin) }
                        }
                    } else {
                        FilledTonalButton(onClick = { showPinSetupDialog = true }) { Text(s.setPin) }
                    }
                }
                if (settings.hasPin) {
                    val bioSupported = remember(context) { BiometricHelper.isBiometricAvailable(context) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.biometricLock, modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.biometricEnabled,
                            enabled = bioSupported,
                            onCheckedChange = { secVm.setBiometricEnabled(it) }
                        )
                    }
                    Text(s.autoLockDelay, style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Immediate", 60 to "60s", 300 to "5m").forEach { (sec, lbl) ->
                            FilterChip(
                                selected = settings.autoLockSeconds == sec,
                                onClick = { secVm.setAutoLockSeconds(sec) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.notificationsReminders, modifier = Modifier.weight(1f))
                    Switch(
                        checked = settings.notificationsEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                secVm.setNotificationsEnabled(enabled)
                            }
                        }
                    )
                }
            }
        }

        // Categories & Quick Actions
        item {
            FmaCard(modifier = Modifier.fillMaxWidth()) {
                Text("${s.categoryManagement} & ${s.quickActions}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { showCategoryManager = true }, modifier = Modifier.weight(1f)) {
                        Text(s.categoryManagement, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(onClick = { showQuickActionManager = true }, modifier = Modifier.weight(1f)) {
                        Text(s.manageShortcuts, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Encrypted Backup & Google Drive Sync
        item {
            val localMeta = secState.backupMetadata.firstOrNull { it.provider == BackupProvider.LOCAL }
            val driveMeta = secState.backupMetadata.firstOrNull { it.provider == BackupProvider.GOOGLE_DRIVE }
            FmaCard(modifier = Modifier.fillMaxWidth()) {
                Text(s.encryptedBackupSync, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = backupPassphrase,
                    onValueChange = { backupPassphrase = it },
                    label = { Text("${s.backupPassphrase} (min 4 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { launchSaf { createEncBackupLauncher.launch("fma_backup_${System.currentTimeMillis()}.fmaenc") } },
                        enabled = backupPassphrase.length >= 4 && !secState.isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.backupNowLocal, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { launchSaf { restoreEncBackupLauncher.launch(arrayOf("*/*")) } },
                        enabled = backupPassphrase.length >= 4 && !secState.isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.restoreFromFile, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (localMeta != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${s.lastBackupLabel} (Local): ${DateTimeUtils.formatDateTime(localMeta.lastBackupAt, settings.dateFormat, settings.use12Hour)} (${localMeta.recordCount} records)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.googleDriveSync, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (settings.driveAccountEmail.isNotBlank()) settings.driveAccountEmail else "Not linked yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { showDriveConfigDialog = true }) { Text(s.edit) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = { secVm.syncToGoogleDrive(backupPassphrase) },
                        enabled = backupPassphrase.length >= 4 && !secState.isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Drive Backup", maxLines = 1) }
                    OutlinedButton(
                        onClick = { secVm.restoreFromGoogleDrive(backupPassphrase) },
                        enabled = backupPassphrase.length >= 4 && !secState.isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Drive Restore", maxLines = 1) }
                }
                if (driveMeta != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Drive Status: ${driveMeta.status} • ${DateTimeUtils.formatDateTime(driveMeta.lastBackupAt, settings.dateFormat, settings.use12Hour)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (driveMeta.status == "SYNCED") fmaColors.income else fmaColors.warning
                    )
                }
            }
        }

        // Export & Import Reports
        item {
            FmaCard(modifier = Modifier.fillMaxWidth()) {
                Text(s.exportReports, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = exportTypeFilter == null, onClick = { exportTypeFilter = null }, label = { Text(s.all) })
                    FilterChip(selected = exportTypeFilter == TransactionType.INCOME, onClick = { exportTypeFilter = TransactionType.INCOME }, label = { Text(s.income) })
                    FilterChip(selected = exportTypeFilter == TransactionType.EXPENSE, onClick = { exportTypeFilter = TransactionType.EXPENSE }, label = { Text(s.expense) })
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(onClick = { launchSaf { exportPdfLauncher.launch("fma_statement.pdf") } }, modifier = Modifier.weight(1f)) {
                        Text(s.exportPdf, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(onClick = { launchSaf { exportXlsxLauncher.launch("fma_ledger.xlsx") } }, modifier = Modifier.weight(1f)) {
                        Text(s.exportExcel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { launchSaf { exportCsvLauncher.launch("fma_ledger.csv") } }, modifier = Modifier.weight(1f)) {
                        Text(s.exportCsv, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(onClick = { launchSaf { exportJsonLauncher.launch("fma_export.json") } }, modifier = Modifier.weight(1f)) {
                        Text(s.exportJson, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(onClick = { launchSaf { importJsonLauncher.launch(arrayOf("application/json", "*/*")) } }, modifier = Modifier.weight(1f)) {
                        Text(s.importData, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Demo Mode, About, Reset
        item {
            FmaCard(modifier = Modifier.fillMaxWidth()) {
                Text(s.demoMode, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(s.demoModeDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(onClick = { secVm.loadDemoSampleData() }, modifier = Modifier.weight(1f)) {
                        Text(s.loadSampleData, maxLines = 1)
                    }
                    OutlinedButton(onClick = { showAboutDialog = true }, modifier = Modifier.weight(1f)) {
                        Text(s.aboutApp, maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { showResetConfirm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(s.resetApp)
                }
            }
        }
    }

    if (showPinSetupDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            title = { Text(s.setPin) },
            text = {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) pin = it },
                    label = { Text("4-Digit PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        secVm.setPin(pin)
                        showPinSetupDialog = false
                    },
                    enabled = pin.length == 4
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showPinSetupDialog = false }) { Text(s.cancel) } }
        )
    }

    if (showDriveConfigDialog) {
        var email by remember { mutableStateOf(settings.driveAccountEmail) }
        var token by remember { mutableStateOf(settings.driveAccessToken) }
        var autoSync by remember { mutableStateOf(settings.autoDriveSyncEnabled) }
        AlertDialog(
            onDismissRequest = { showDriveConfigDialog = false },
            title = { Text(s.googleDriveSync) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Provide your authorized Google Drive OAuth2 access token (drive.appdata scope). Backups are always AES-256-GCM encrypted before upload.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Google Account Email") }, singleLine = true)
                    OutlinedTextField(value = token, onValueChange = { token = it }, label = { Text("OAuth2 Access Token") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = autoSync, onCheckedChange = { autoSync = it })
                        Text("Enable Auto Sync")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    secVm.saveDriveConfig(email, token, autoSync)
                    showDriveConfigDialog = false
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showDriveConfigDialog = false }) { Text(s.cancel) } }
        )
    }

    if (showCategoryManager) {
        var newEn by remember { mutableStateOf("") }
        var newBn by remember { mutableStateOf("") }
        var catType by remember { mutableStateOf(CategoryType.EXPENSE) }
        AlertDialog(
            onDismissRequest = { showCategoryManager = false },
            title = { Text(s.categoryManagement) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = catType == CategoryType.EXPENSE, onClick = { catType = CategoryType.EXPENSE }, label = { Text(s.expense) })
                        FilterChip(selected = catType == CategoryType.INCOME, onClick = { catType = CategoryType.INCOME }, label = { Text(s.income) })
                    }
                    OutlinedTextField(value = newEn, onValueChange = { newEn = it }, label = { Text("Name (English)") }, singleLine = true)
                    OutlinedTextField(value = newBn, onValueChange = { newBn = it }, label = { Text("Name (বাংলা)") }, singleLine = true)
                    Button(
                        onClick = {
                            onSaveCategory(null, newEn, newBn, catType, null, 0xFF0D6E4EL)
                            newEn = ""; newBn = ""
                        },
                        enabled = newEn.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(s.addCategory) }
                    HorizontalDivider()
                    dashState.categories.forEach { cat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${cat.nameEn} / ${cat.nameBn} (${cat.type.name})", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            if (!cat.isDefault) {
                                IconButton(onClick = { onDeleteCategory(cat.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCategoryManager = false }) { Text(s.close) } }
        )
    }

    if (showQuickActionManager) {
        var labelEn by remember { mutableStateOf("") }
        var labelBn by remember { mutableStateOf("") }
        var amtText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickActionManager = false },
            title = { Text(s.manageShortcuts) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = labelEn, onValueChange = { labelEn = it }, label = { Text("Label (EN)") }, singleLine = true)
                    OutlinedTextField(value = labelBn, onValueChange = { labelBn = it }, label = { Text("Label (বাংলা)") }, singleLine = true)
                    OutlinedTextField(
                        value = amtText,
                        onValueChange = { amtText = it },
                        label = { Text("${s.amount} (${settings.currencySymbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            val amt = CurrencyFormatter.parseInputToPoisha(amtText) ?: 0L
                            if (labelEn.isNotBlank() && amt > 0L) {
                                onSaveQuickAction(
                                    QuickActionEntity(
                                        id = "qa_${System.currentTimeMillis()}",
                                        labelEn = labelEn.trim(),
                                        labelBn = labelBn.trim().ifBlank { labelEn.trim() },
                                        amountPoisha = amt,
                                        categoryId = "cat_exp_other",
                                        sortOrder = dashState.quickActions.size + 1
                                    )
                                )
                                labelEn = ""; labelBn = ""; amtText = ""
                            }
                        },
                        enabled = labelEn.isNotBlank() && (CurrencyFormatter.parseInputToPoisha(amtText) ?: 0L) > 0L,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(s.addShortcut) }
                    HorizontalDivider()
                    dashState.quickActions.forEach { qa ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${qa.labelEn} — ${CurrencyFormatter.formatPoisha(qa.amountPoisha, settings.currencySymbol)}", style = MaterialTheme.typography.bodySmall)
                            IconButton(onClick = { onDeleteQuickAction(qa.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showQuickActionManager = false }) { Text(s.close) } }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(s.resetApp) },
            text = { Text(s.resetAppWarning) },
            confirmButton = {
                Button(
                    onClick = {
                        secVm.resetEntireApp()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(s.confirm) }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text(s.cancel) } }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("FMA — Personal Finance Manager") },
            text = {
                Text("Version 1.0 • Local-first encrypted personal accounting with multi-wallet tracking, budgets, loans, savings goals, DPS/FDR plans, and opt-in Gemini AI SMS & receipt capture.")
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text(s.close) } }
        )
    }
}
