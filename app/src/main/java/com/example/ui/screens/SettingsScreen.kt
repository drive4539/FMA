package com.example.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.*
import com.example.data.local.*
import com.example.ui.components.*
import com.example.ui.theme.*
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
    val colors = MaterialTheme.fmaColors

    var backupPassphrase by remember { mutableStateOf("") }
    var showPassphrase by remember { mutableStateOf(false) }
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

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = FmaDimensions.maxContentWidth),
            contentPadding = PaddingValues(
                start = FmaSpacing.screenHorizontal,
                end = FmaSpacing.screenHorizontal,
                top = FmaSpacing.lg,
                bottom = FmaSpacing.bottomContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(FmaSpacing.lg)
        ) {
            if (secState.isBusy) {
                item {
                    FMALoadingState(message = s.loadingLabel)
                }
            }

            if (secState.statusMessage != null) {
                item {
                    val msg = secState.statusMessage ?: ""
                    val isError = msg.contains("fail", ignoreCase = true) ||
                        msg.contains("error", ignoreCase = true) ||
                        msg.contains("unable", ignoreCase = true) ||
                        msg.contains("wrong", ignoreCase = true)
                    FMACard(
                        containerColor = if (isError) colors.expenseContainer else colors.accentContainer,
                        borderColor = (if (isError) colors.expense else colors.accent).copy(alpha = 0.35f),
                        contentPadding = PaddingValues(horizontal = FmaSpacing.lg, vertical = FmaSpacing.md),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)
                        ) {
                            Icon(
                                imageVector = if (isError) Icons.Rounded.Warning else Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (isError) colors.expense else colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primaryText,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { secVm.clearStatusMessage() },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = s.close,
                                    tint = colors.secondaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 1. Appearance & Theme
            item {
                FMASectionHeader(title = s.appearanceTheme)
                Spacer(modifier = Modifier.height(FmaSpacing.sm))
                FMACard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)
                    ) {
                        listOf(
                            ThemeMode.SYSTEM to s.themeSystem,
                            ThemeMode.LIGHT to s.themeLight,
                            ThemeMode.DARK to s.themeDark
                        ).forEach { (mode, label) ->
                            val selected = settings.themeMode == mode
                            Surface(
                                onClick = { secVm.setThemeMode(mode) },
                                shape = RoundedCornerShape(FmaRadius.sm),
                                color = if (selected) {
                                    if (colors.isDark) colors.accent else MaterialTheme.colorScheme.primary
                                } else {
                                    colors.elevatedSurface
                                },
                                border = if (selected) null else androidx.compose.foundation.BorderStroke(
                                    FmaDimensions.borderThin,
                                    colors.border
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = FmaDimensions.minTouchTarget)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) {
                                            if (colors.isDark) colors.onAccent else MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            colors.primaryText
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Language & Region
            item {
                FMASectionHeader(title = "${s.language} & ${s.currency}")
                Spacer(modifier = Modifier.height(FmaSpacing.sm))
                FMACard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = s.language,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primaryText
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.xs))
                    Row(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                        FilterChip(
                            selected = settings.language == AppLanguage.EN,
                            onClick = { secVm.setLanguage(AppLanguage.EN) },
                            label = { Text("English") },
                            shape = CircleShape,
                            colors = fmaChipColors(),
                            modifier = Modifier.testTag("lang_en_chip")
                        )
                        FilterChip(
                            selected = settings.language == AppLanguage.BN,
                            onClick = { secVm.setLanguage(AppLanguage.BN) },
                            label = { Text("বাংলা") },
                            shape = CircleShape,
                            colors = fmaChipColors(),
                            modifier = Modifier.testTag("lang_bn_chip")
                        )
                    }

                    HorizontalDivider(
                        color = colors.border,
                        modifier = Modifier.padding(vertical = FmaSpacing.md)
                    )

                    Text(
                        text = s.currency,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primaryText
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.xs))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                        listOf("BDT" to "৳", "USD" to "$", "EUR" to "€", "GBP" to "£", "INR" to "₹").forEach { (code, sym) ->
                            FilterChip(
                                selected = settings.currencyCode == code,
                                onClick = { secVm.setCurrency(code, sym) },
                                label = { Text("$code ($sym)") },
                                shape = CircleShape,
                                colors = fmaChipColors()
                            )
                        }
                    }

                    HorizontalDivider(
                        color = colors.border,
                        modifier = Modifier.padding(vertical = FmaSpacing.md)
                    )

                    Text(
                        text = s.dateFormat,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primaryText
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.xs))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                        AppDateFormat.entries.forEach { df ->
                            FilterChip(
                                selected = settings.dateFormat == df,
                                onClick = { secVm.setDateFormat(df) },
                                label = { Text(df.label) },
                                shape = CircleShape,
                                colors = fmaChipColors()
                            )
                        }
                    }
                }
            }

            // 3. Security & Privacy
            item {
                FMASectionHeader(title = s.securityPrivacy)
                Spacer(modifier = Modifier.height(FmaSpacing.sm))
                FMACard(
                    contentPadding = PaddingValues(vertical = FmaSpacing.xs),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.VisibilityOff,
                        title = s.privacyMode,
                        checked = settings.privacyMode,
                        onCheckedChange = { secVm.setPrivacyMode(it) }
                    )

                    HorizontalDivider(
                        color = colors.border,
                        modifier = Modifier.padding(horizontal = FmaSpacing.lg)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = FmaSpacing.lg, vertical = FmaSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)
                    ) {
                        SettingsRowIconBadge(icon = Icons.Rounded.Lock)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.appPinLock,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = colors.primaryText
                            )
                            Text(
                                text = if (settings.hasPin) "4-digit PIN active" else "Not configured",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        if (settings.hasPin) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { showPinSetupDialog = true }) {
                                    Text(s.changePin, color = colors.accent)
                                }
                                TextButton(onClick = { secVm.removePin() }) {
                                    Text(s.removePin, color = colors.expense)
                                }
                            }
                        } else {
                            FilledTonalButton(
                                onClick = { showPinSetupDialog = true },
                                shape = RoundedCornerShape(FmaRadius.sm)
                            ) {
                                Text(s.setPin)
                            }
                        }
                    }

                    if (settings.hasPin) {
                        val bioSupported = remember(context) { BiometricHelper.isBiometricAvailable(context) }
                        HorizontalDivider(
                            color = colors.border,
                            modifier = Modifier.padding(horizontal = FmaSpacing.lg)
                        )
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Fingerprint,
                            title = s.biometricLock,
                            checked = settings.biometricEnabled,
                            enabled = bioSupported,
                            onCheckedChange = { secVm.setBiometricEnabled(it) }
                        )
                        HorizontalDivider(
                            color = colors.border,
                            modifier = Modifier.padding(horizontal = FmaSpacing.lg)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = FmaSpacing.lg, vertical = FmaSpacing.md)
                        ) {
                            Text(
                                text = s.autoLockDelay,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.primaryText
                            )
                            Spacer(modifier = Modifier.height(FmaSpacing.xs))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                                listOf(0 to "Immediate", 60 to "60s", 300 to "5m").forEach { (sec, lbl) ->
                                    FilterChip(
                                        selected = settings.autoLockSeconds == sec,
                                        onClick = { secVm.setAutoLockSeconds(sec) },
                                        label = { Text(lbl) },
                                        shape = CircleShape,
                                        colors = fmaChipColors()
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        color = colors.border,
                        modifier = Modifier.padding(horizontal = FmaSpacing.lg)
                    )

                    SettingsSwitchRow(
                        icon = Icons.Rounded.NotificationsNone,
                        title = s.notificationsReminders,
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

            // 4. Categories & Quick Shortcuts
            item {
                FMASectionHeader(title = "${s.categoryManagement} & ${s.quickActions}")
                Spacer(modifier = Modifier.height(FmaSpacing.sm))
                FMACard(
                    contentPadding = PaddingValues(vertical = FmaSpacing.xs),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SettingsNavRow(
                        icon = Icons.Rounded.Category,
                        title = s.categoryManagement,
                        subtitle = "${dashState.categories.size} categories",
                        onClick = { showCategoryManager = true }
                    )
                    HorizontalDivider(
                        color = colors.border,
                        modifier = Modifier.padding(horizontal = FmaSpacing.lg)
                    )
                    SettingsNavRow(
                        icon = Icons.Rounded.FlashOn,
                        title = s.manageShortcuts,
                        subtitle = "${dashState.quickActions.size} quick entry tiles",
                        onClick = { showQuickActionManager = true }
                    )
                }
            }

            // 5. Encrypted Backup & Google Drive Sync
            item {
                val localMeta = secState.backupMetadata.firstOrNull { it.provider == BackupProvider.LOCAL }
                val driveMeta = secState.backupMetadata.firstOrNull { it.provider == BackupProvider.GOOGLE_DRIVE }
                FMASectionHeader(title = s.encryptedBackupSync)
                Spacer(modifier = Modifier.height(FmaSpacing.sm))
                FMACard(modifier = Modifier.fillMaxWidth()) {
                    FMAInputField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it },
                        label = "${s.backupPassphrase} (min 4 chars)",
                        visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassphrase = !showPassphrase }) {
                                Icon(
                                    imageVector = if (showPassphrase) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassphrase) s.hideBalance else s.showBalance,
                                    tint = colors.secondaryText
                                )
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FMAButton(
                            text = s.backupNowLocal,
                            onClick = { launchSaf { createEncBackupLauncher.launch("fma_backup_${System.currentTimeMillis()}.fmaenc") } },
                            enabled = backupPassphrase.length >= 4 && !secState.isBusy,
                            containerColor = colors.accent,
                            contentColor = colors.onAccent,
                            modifier = Modifier.weight(1f)
                        )
                        FMAOutlinedButton(
                            text = s.restoreFromFile,
                            onClick = { launchSaf { restoreEncBackupLauncher.launch(arrayOf("*/*")) } },
                            enabled = backupPassphrase.length >= 4 && !secState.isBusy,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (localMeta != null) {
                        Spacer(modifier = Modifier.height(FmaSpacing.sm))
                        Text(
                            text = "${s.lastBackupLabel} (Local): ${DateTimeUtils.formatDateTime(localMeta.lastBackupAt, settings.dateFormat, settings.use12Hour)} (${localMeta.recordCount} records)",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }

                    HorizontalDivider(
                        color = colors.border,
                        modifier = Modifier.padding(vertical = FmaSpacing.lg)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.googleDriveSync,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primaryText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (settings.driveAccountEmail.isNotBlank()) settings.driveAccountEmail else "Not linked yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        TextButton(onClick = { showDriveConfigDialog = true }) {
                            Text(s.edit, color = colors.accent)
                        }
                    }

                    Spacer(modifier = Modifier.height(FmaSpacing.sm))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FMAButton(
                            text = "Drive Backup",
                            onClick = { secVm.syncToGoogleDrive(backupPassphrase) },
                            enabled = backupPassphrase.length >= 4 && !secState.isBusy,
                            modifier = Modifier.weight(1f)
                        )
                        FMAOutlinedButton(
                            text = "Drive Restore",
                            onClick = { secVm.restoreFromGoogleDrive(backupPassphrase) },
                            enabled = backupPassphrase.length >= 4 && !secState.isBusy,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (driveMeta != null) {
                        Spacer(modifier = Modifier.height(FmaSpacing.sm))
                        StatusBadge(
                            label = "Drive: ${driveMeta.status} • ${DateTimeUtils.formatDateTime(driveMeta.lastBackupAt, settings.dateFormat, settings.use12Hour)}",
                            containerColor = if (driveMeta.status == "SYNCED") colors.incomeContainer else colors.warningContainer,
                            contentColor = if (driveMeta.status == "SYNCED") colors.income else colors.warning
                        )
                    }
                }
            }

            // 6. Export Statements
            item {
                FMASectionHeader(title = s.exportReports)
                Spacer(modifier = Modifier.height(FmaSpacing.sm))
                FMACard(modifier = Modifier.fillMaxWidth()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                        FilterChip(
                            selected = exportTypeFilter == null,
                            onClick = { exportTypeFilter = null },
                            label = { Text(s.all) },
                            shape = CircleShape,
                            colors = fmaChipColors()
                        )
                        FilterChip(
                            selected = exportTypeFilter == TransactionType.INCOME,
                            onClick = { exportTypeFilter = TransactionType.INCOME },
                            label = { Text(s.income) },
                            shape = CircleShape,
                            colors = fmaChipColors()
                        )
                        FilterChip(
                            selected = exportTypeFilter == TransactionType.EXPENSE,
                            onClick = { exportTypeFilter = TransactionType.EXPENSE },
                            label = { Text(s.expense) },
                            shape = CircleShape,
                            colors = fmaChipColors()
                        )
                    }
                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FMAButton(
                            text = s.exportPdf,
                            onClick = { launchSaf { exportPdfLauncher.launch("fma_statement.pdf") } },
                            icon = Icons.Rounded.ReceiptLong,
                            modifier = Modifier.weight(1f)
                        )
                        FMAButton(
                            text = s.exportExcel,
                            onClick = { launchSaf { exportXlsxLauncher.launch("fma_ledger.xlsx") } },
                            containerColor = colors.accent,
                            contentColor = colors.onAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(FmaSpacing.sm))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FMAOutlinedButton(
                            text = s.exportCsv,
                            onClick = { launchSaf { exportCsvLauncher.launch("fma_ledger.csv") } },
                            modifier = Modifier.weight(1f)
                        )
                        FMAOutlinedButton(
                            text = s.exportJson,
                            onClick = { launchSaf { exportJsonLauncher.launch("fma_export.json") } },
                            modifier = Modifier.weight(1f)
                        )
                        FMAOutlinedButton(
                            text = s.importData,
                            onClick = { launchSaf { importJsonLauncher.launch(arrayOf("application/json", "*/*")) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 7. Demo Mode, About & Reset
            item {
                FMASectionHeader(title = s.demoMode)
                Spacer(modifier = Modifier.height(FmaSpacing.sm))
                FMACard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = s.demoModeDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FMAButton(
                            text = s.loadSampleData,
                            onClick = { secVm.loadDemoSampleData() },
                            containerColor = colors.accent,
                            contentColor = colors.onAccent,
                            modifier = Modifier.weight(1f)
                        )
                        FMAOutlinedButton(
                            text = s.aboutApp,
                            onClick = { showAboutDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    HorizontalDivider(color = colors.border)
                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    FMAButton(
                        text = s.resetApp,
                        onClick = { showResetConfirm = true },
                        containerColor = colors.expense,
                        contentColor = Color.White,
                        icon = Icons.Rounded.DeleteOutline,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    // PIN Setup Bottom Sheet
    if (showPinSetupDialog) {
        var pin by remember { mutableStateOf("") }
        FMABottomSheet(
            title = s.setPin,
            subtitle = "Choose a 4-digit PIN to protect your financial records.",
            onDismiss = { showPinSetupDialog = false }
        ) {
            FMAInputField(
                value = pin,
                onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) pin = it },
                label = "4-Digit PIN",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                errorText = if (pin.isNotEmpty() && pin.length < 4) "Enter 4 digits" else null
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm),
                modifier = Modifier.fillMaxWidth()
            ) {
                FMAOutlinedButton(
                    text = s.cancel,
                    onClick = { showPinSetupDialog = false },
                    modifier = Modifier.weight(1f)
                )
                FMAButton(
                    text = s.save,
                    onClick = {
                        secVm.setPin(pin)
                        showPinSetupDialog = false
                    },
                    enabled = pin.length == 4,
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Drive Config Bottom Sheet
    if (showDriveConfigDialog) {
        var email by remember { mutableStateOf(settings.driveAccountEmail) }
        var token by remember { mutableStateOf(settings.driveAccessToken) }
        var autoSync by remember { mutableStateOf(settings.autoDriveSyncEnabled) }
        FMABottomSheet(
            title = s.googleDriveSync,
            subtitle = "Backups are always AES-256-GCM encrypted before upload.",
            onDismiss = { showDriveConfigDialog = false }
        ) {
            FMAInputField(
                value = email,
                onValueChange = { email = it },
                label = "Google Account Email"
            )
            FMAInputField(
                value = token,
                onValueChange = { token = it },
                label = "OAuth2 Access Token (drive.appdata)"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Enable Auto Sync",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.primaryText
                )
                Switch(checked = autoSync, onCheckedChange = { autoSync = it })
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm),
                modifier = Modifier.fillMaxWidth()
            ) {
                FMAOutlinedButton(
                    text = s.cancel,
                    onClick = { showDriveConfigDialog = false },
                    modifier = Modifier.weight(1f)
                )
                FMAButton(
                    text = s.save,
                    onClick = {
                        secVm.saveDriveConfig(email, token, autoSync)
                        showDriveConfigDialog = false
                    },
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Category Manager Bottom Sheet
    if (showCategoryManager) {
        var newEn by remember { mutableStateOf("") }
        var newBn by remember { mutableStateOf("") }
        var catType by remember { mutableStateOf(CategoryType.EXPENSE) }
        FMABottomSheet(
            title = s.categoryManagement,
            onDismiss = { showCategoryManager = false }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                FilterChip(
                    selected = catType == CategoryType.EXPENSE,
                    onClick = { catType = CategoryType.EXPENSE },
                    label = { Text(s.expense) },
                    shape = CircleShape,
                    colors = fmaChipColors()
                )
                FilterChip(
                    selected = catType == CategoryType.INCOME,
                    onClick = { catType = CategoryType.INCOME },
                    label = { Text(s.income) },
                    shape = CircleShape,
                    colors = fmaChipColors()
                )
            }
            FMAInputField(value = newEn, onValueChange = { newEn = it }, label = "Name (English)")
            FMAInputField(value = newBn, onValueChange = { newBn = it }, label = "Name (বাংলা)")
            FMAButton(
                text = s.addCategory,
                onClick = {
                    onSaveCategory(null, newEn, newBn, catType, null, 0xFF16A779L)
                    newEn = ""
                    newBn = ""
                },
                enabled = newEn.isNotBlank(),
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(color = colors.border)
            dashState.categories.forEach { cat ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(FmaRadius.xs))
                                .background(Color(cat.colorHex).copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = categoryIconForKey(cat.iconKey),
                                contentDescription = cat.nameEn,
                                tint = Color(cat.colorHex),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${cat.nameEn} / ${cat.nameBn}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = cat.type.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryText
                            )
                        }
                    }
                    if (!cat.isDefault) {
                        IconButton(onClick = { onDeleteCategory(cat.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = s.delete,
                                tint = colors.expense
                            )
                        }
                    }
                }
            }
        }
    }

    // Quick Action Manager Bottom Sheet
    if (showQuickActionManager) {
        var labelEn by remember { mutableStateOf("") }
        var labelBn by remember { mutableStateOf("") }
        var amtText by remember { mutableStateOf("") }
        FMABottomSheet(
            title = s.manageShortcuts,
            onDismiss = { showQuickActionManager = false }
        ) {
            FMAInputField(value = labelEn, onValueChange = { labelEn = it }, label = "Label (EN)")
            FMAInputField(value = labelBn, onValueChange = { labelBn = it }, label = "Label (বাংলা)")
            FMAInputField(
                value = amtText,
                onValueChange = { amtText = it },
                label = "${s.amount} (${settings.currencySymbol})",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            val parsedAmt = CurrencyFormatter.parseInputToPoisha(amtText) ?: 0L
            FMAButton(
                text = s.addShortcut,
                onClick = {
                    if (labelEn.isNotBlank() && parsedAmt > 0L) {
                        onSaveQuickAction(
                            QuickActionEntity(
                                id = "qa_${System.currentTimeMillis()}",
                                labelEn = labelEn.trim(),
                                labelBn = labelBn.trim().ifBlank { labelEn.trim() },
                                amountPoisha = parsedAmt,
                                categoryId = "cat_exp_other",
                                sortOrder = dashState.quickActions.size + 1
                            )
                        )
                        labelEn = ""
                        labelBn = ""
                        amtText = ""
                    }
                },
                enabled = labelEn.isNotBlank() && parsedAmt > 0L,
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                modifier = Modifier.fillMaxWidth()
            )
            HorizontalDivider(color = colors.border)
            dashState.quickActions.forEach { qa ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = qa.labelEn,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.primaryText
                        )
                        FMAAmountText(
                            poisha = qa.amountPoisha,
                            currencySymbol = settings.currencySymbol,
                            privacyMode = settings.privacyMode,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }
                    IconButton(onClick = { onDeleteQuickAction(qa.id) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = s.delete,
                            tint = colors.expense
                        )
                    }
                }
            }
        }
    }

    // Destructive Reset Confirmation Dialog
    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = colors.surface,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = s.resetApp,
                    tint = colors.expense
                )
            },
            title = { Text(s.resetApp, color = colors.primaryText) },
            text = { Text(s.resetAppWarning, color = colors.secondaryText) },
            confirmButton = {
                Button(
                    onClick = {
                        secVm.resetEntireApp()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.expense, contentColor = Color.White),
                    shape = RoundedCornerShape(FmaRadius.sm)
                ) {
                    Text(s.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(s.cancel, color = colors.secondaryText)
                }
            }
        )
    }

    // About Bottom Sheet
    if (showAboutDialog) {
        FMABottomSheet(
            title = "FMA — Personal Finance",
            subtitle = "Version 1.0 • Built for speed, privacy, and clarity",
            onDismiss = { showAboutDialog = false }
        ) {
            FMACard(containerColor = colors.elevatedSurface) {
                Text(
                    text = "Local-first encrypted personal accounting with multi-wallet tracking, budgets, loans, savings goals, DPS/FDR plans, encrypted AES-256-GCM backups, and opt-in Gemini AI SMS & receipt capture.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.primaryText
                )
            }
            FMAButton(
                text = s.close,
                onClick = { showAboutDialog = false },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SettingsRowIconBadge(icon: ImageVector) {
    val colors = MaterialTheme.fmaColors
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(FmaRadius.sm))
            .background(colors.elevatedSurface),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.fmaColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = FmaSpacing.lg, vertical = FmaSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsRowIconBadge(icon = icon)
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = if (enabled) colors.primaryText else colors.secondaryText,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.fmaColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = FmaSpacing.lg, vertical = FmaSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsRowIconBadge(icon = icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.primaryText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.secondaryText,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun fmaChipColors(): SelectableChipColors {
    val colors = MaterialTheme.fmaColors
    return FilterChipDefaults.filterChipColors(
        selectedContainerColor = if (colors.isDark) colors.accent else MaterialTheme.colorScheme.primary,
        selectedLabelColor = if (colors.isDark) colors.onAccent else MaterialTheme.colorScheme.onPrimary,
        containerColor = colors.elevatedSurface,
        labelColor = colors.secondaryText
    )
}
