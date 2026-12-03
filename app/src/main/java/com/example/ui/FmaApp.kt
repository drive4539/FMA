package com.example.ui

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.DateTimeUtils
import com.example.core.LocalStrings
import com.example.core.stringsFor
import com.example.ui.theme.ThemeMode
import com.example.data.local.LoanStatus
import com.example.data.local.RecurrenceStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.ui.components.*
import com.example.ui.screens.*
import com.example.ui.theme.FmaTheme
import com.example.ui.viewmodel.MainAppViewModel
import com.example.ui.viewmodel.PlanningViewModel
import com.example.ui.viewmodel.SettingsSecurityViewModel

enum class FmaRoute {
    DASHBOARD,
    TRANSACTIONS,
    WALLETS,
    BUDGETS,
    ANALYTICS,
    LOANS,
    SAVINGS,
    DEPOSITS,
    SETTINGS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FmaApp(
    mainVm: MainAppViewModel,
    planVm: PlanningViewModel,
    secVm: SettingsSecurityViewModel
) {
    val dashState by mainVm.uiState.collectAsStateWithLifecycle()
    val planState by planVm.uiState.collectAsStateWithLifecycle()
    val secState by secVm.uiState.collectAsStateWithLifecycle()
    val smsState by mainVm.smsState.collectAsStateWithLifecycle()
    val receiptState by mainVm.receiptState.collectAsStateWithLifecycle()
    val aiBudgetState by planVm.aiBudgetState.collectAsStateWithLifecycle()

    val settings = secState.settings
    val strings = stringsFor(settings.language)
    val context = LocalContext.current
    val systemInDark = isSystemInDarkTheme()
    val useDarkSystemBars = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemInDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    DisposableEffect(context, useDarkSystemBars) {
        val activity = context as? ComponentActivity
        activity?.enableEdgeToEdge(
            statusBarStyle = if (useDarkSystemBars) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            },
            navigationBarStyle = if (useDarkSystemBars) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            }
        )
        onDispose {}
    }

    CompositionLocalProvider(LocalStrings provides strings) {
        FmaTheme(
            themeMode = settings.themeMode,
            isBengali = settings.language == com.example.core.AppLanguage.BN
        ) {
            if (secState.isLocked) {
                PinLockScreen(
                    biometricEnabled = settings.biometricEnabled,
                    onVerifyPin = { secVm.verifyPinAndUnlock(it) },
                    onBiometricUnlock = { secVm.unlockViaBiometrics() }
                )
                return@FmaTheme
            }

            var currentRoute by remember { mutableStateOf(FmaRoute.DASHBOARD) }
            var planningSubTab by remember { mutableStateOf(FmaRoute.BUDGETS) }

            var showQuickEntry by remember { mutableStateOf(false) }
            var showTxEditor by remember { mutableStateOf(false) }
            var txEditorInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }
            var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
            var showSmsParser by remember { mutableStateOf(false) }
            var showReceiptScanner by remember { mutableStateOf(false) }
            var showActionMenu by remember { mutableStateOf(false) }
            var showRemindersDialog by remember { mutableStateOf(false) }

            if (currentRoute != FmaRoute.DASHBOARD) {
                BackHandler { currentRoute = FmaRoute.DASHBOARD }
            }

            val routeTitle = when (currentRoute) {
                FmaRoute.DASHBOARD -> strings.appName
                FmaRoute.TRANSACTIONS -> strings.navTransactions
                FmaRoute.WALLETS -> strings.navWallets
                FmaRoute.BUDGETS -> strings.navBudgets
                FmaRoute.ANALYTICS -> strings.navAnalytics
                FmaRoute.LOANS -> strings.navLoans
                FmaRoute.SAVINGS -> strings.navSavings
                FmaRoute.DEPOSITS -> strings.navDeposits
                FmaRoute.SETTINGS -> strings.navSettings
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isExpanded = maxWidth >= 840.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (isExpanded) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing)
                        ) {
                            val railItems = listOf(
                                Triple(FmaRoute.DASHBOARD, strings.navDashboard, Icons.Rounded.Dashboard),
                                Triple(FmaRoute.TRANSACTIONS, strings.navTransactions, Icons.Rounded.ReceiptLong),
                                Triple(FmaRoute.WALLETS, strings.navWallets, Icons.Rounded.AccountBalanceWallet),
                                Triple(FmaRoute.BUDGETS, strings.navBudgets, Icons.Rounded.PieChart),
                                Triple(FmaRoute.ANALYTICS, strings.navAnalytics, Icons.Rounded.BarChart),
                                Triple(FmaRoute.LOANS, strings.navLoans, Icons.Rounded.Handshake),
                                Triple(FmaRoute.SAVINGS, strings.navSavings, Icons.Rounded.Savings),
                                Triple(FmaRoute.DEPOSITS, strings.navDeposits, Icons.Rounded.AccountBalance),
                                Triple(FmaRoute.SETTINGS, strings.navSettings, Icons.Rounded.Settings)
                            )
                            railItems.forEach { (route, label, icon) ->
                                NavigationRailItem(
                                    selected = currentRoute == route,
                                    onClick = { currentRoute = route },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentWindowInsets = WindowInsets.safeDrawing,
                        topBar = {
                            TopAppBar(
                                title = {
                                    Text(
                                        text = routeTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                actions = {
                                    IconButton(
                                        onClick = { currentRoute = FmaRoute.TRANSACTIONS },
                                        modifier = Modifier.testTag("topbar_search_btn")
                                    ) {
                                        Icon(Icons.Rounded.Search, contentDescription = strings.search)
                                    }
                                    IconButton(
                                        onClick = { showRemindersDialog = true },
                                        modifier = Modifier.testTag("topbar_reminders_btn")
                                    ) {
                                        Icon(Icons.Rounded.NotificationsNone, contentDescription = strings.upcomingPayments)
                                    }
                                    IconButton(
                                        onClick = { mainVm.togglePrivacyMode() },
                                        modifier = Modifier.testTag("topbar_privacy_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (settings.privacyMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (settings.privacyMode) strings.privacyModeOn else strings.privacyModeOff
                                        )
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            if (!isExpanded) {
                                val planningRoutes = setOf(
                                    FmaRoute.BUDGETS, FmaRoute.ANALYTICS, FmaRoute.LOANS, FmaRoute.SAVINGS, FmaRoute.DEPOSITS
                                )
                                NavigationBar {
                                    NavigationBarItem(
                                        selected = currentRoute == FmaRoute.DASHBOARD,
                                        onClick = { currentRoute = FmaRoute.DASHBOARD },
                                        icon = { Icon(Icons.Rounded.Dashboard, contentDescription = strings.navDashboard) },
                                        label = { Text(strings.navDashboard, maxLines = 1) }
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == FmaRoute.TRANSACTIONS,
                                        onClick = { currentRoute = FmaRoute.TRANSACTIONS },
                                        icon = { Icon(Icons.Rounded.ReceiptLong, contentDescription = strings.navTransactions) },
                                        label = { Text(strings.navTransactions, maxLines = 1) }
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == FmaRoute.WALLETS,
                                        onClick = { currentRoute = FmaRoute.WALLETS },
                                        icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = strings.navWallets) },
                                        label = { Text(strings.navWallets, maxLines = 1) }
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute in planningRoutes,
                                        onClick = { currentRoute = planningSubTab },
                                        icon = { Icon(Icons.Rounded.Insights, contentDescription = strings.navPlanning) },
                                        label = { Text(strings.navPlanning, maxLines = 1) }
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == FmaRoute.SETTINGS,
                                        onClick = { currentRoute = FmaRoute.SETTINGS },
                                        icon = { Icon(Icons.Rounded.Settings, contentDescription = strings.navSettings) },
                                        label = { Text(strings.navSettings, maxLines = 1) }
                                    )
                                }
                            }
                        },
                        floatingActionButton = {
                            Box {
                                FloatingActionButton(
                                    onClick = { showActionMenu = true },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("main_fab")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = strings.addTransaction)
                                }
                                DropdownMenu(expanded = showActionMenu, onDismissRequest = { showActionMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text(strings.quickEntry) },
                                        leadingIcon = { Icon(Icons.Rounded.FlashOn, contentDescription = null) },
                                        onClick = { showActionMenu = false; showQuickEntry = true }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.addTransaction) },
                                        leadingIcon = { Icon(Icons.Rounded.EditNote, contentDescription = null) },
                                        onClick = {
                                            showActionMenu = false
                                            editingTx = null
                                            txEditorInitialType = TransactionType.EXPENSE
                                            showTxEditor = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.transferMoney) },
                                        leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                                        onClick = {
                                            showActionMenu = false
                                            editingTx = null
                                            txEditorInitialType = TransactionType.TRANSFER
                                            showTxEditor = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.smartSmsParser) },
                                        leadingIcon = { Icon(Icons.Rounded.Sms, contentDescription = null) },
                                        onClick = { showActionMenu = false; showSmsParser = true }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.aiReceiptScanner) },
                                        leadingIcon = { Icon(Icons.Rounded.DocumentScanner, contentDescription = null) },
                                        onClick = { showActionMenu = false; showReceiptScanner = true }
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        val planningRoutes = setOf(
                            FmaRoute.BUDGETS, FmaRoute.ANALYTICS, FmaRoute.LOANS, FmaRoute.SAVINGS, FmaRoute.DEPOSITS
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (!isExpanded && currentRoute in planningRoutes) {
                                ScrollableTabRow(
                                    selectedTabIndex = planningRoutes.indexOf(currentRoute),
                                    edgePadding = 12.dp
                                ) {
                                    val tabs = listOf(
                                        FmaRoute.BUDGETS to strings.navBudgets,
                                        FmaRoute.ANALYTICS to strings.navAnalytics,
                                        FmaRoute.LOANS to strings.navLoans,
                                        FmaRoute.SAVINGS to strings.navSavings,
                                        FmaRoute.DEPOSITS to strings.navDeposits
                                    )
                                    tabs.forEach { (r, title) ->
                                        Tab(
                                            selected = currentRoute == r,
                                            onClick = {
                                                planningSubTab = r
                                                currentRoute = r
                                            },
                                            text = { Text(title, maxLines = 1) }
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 1040.dp)
                                    .align(Alignment.CenterHorizontally)
                            ) {
                                when (currentRoute) {
                                    FmaRoute.DASHBOARD -> DashboardScreen(
                                        state = dashState,
                                        onSelectDateFilter = { f, s, e -> mainVm.setDateFilter(f, s, e) },
                                        onOpenQuickEntry = { showQuickEntry = true },
                                        onOpenAddTransaction = { type ->
                                            editingTx = null
                                            txEditorInitialType = type
                                            showTxEditor = true
                                        },
                                        onOpenSmsParser = { showSmsParser = true },
                                        onOpenReceiptScanner = { showReceiptScanner = true },
                                        onNavigateToTransactions = { currentRoute = FmaRoute.TRANSACTIONS },
                                        onNavigateToWallets = { currentRoute = FmaRoute.WALLETS },
                                        onNavigateToBudgets = { planningSubTab = FmaRoute.BUDGETS; currentRoute = FmaRoute.BUDGETS },
                                        onNavigateToSavings = { planningSubTab = FmaRoute.SAVINGS; currentRoute = FmaRoute.SAVINGS }
                                    )
                                    FmaRoute.TRANSACTIONS -> TransactionsScreen(
                                        state = dashState,
                                        onSearchChange = { mainVm.setSearchQuery(it) },
                                        onEditTransaction = { tx ->
                                            editingTx = tx
                                            txEditorInitialType = tx.type
                                            showTxEditor = true
                                        },
                                        onDuplicateTransaction = { mainVm.duplicateTransaction(it) },
                                        onDeleteTransaction = { mainVm.deleteTransaction(it) },
                                        onAddTransaction = {
                                            editingTx = null
                                            txEditorInitialType = TransactionType.EXPENSE
                                            showTxEditor = true
                                        },
                                        onSaveRecurring = { id, title, type, amt, catId, wId, freq, due, notes ->
                                            planVm.saveRecurring(id, title, type, amt, catId, wId, freq, due, notes)
                                        },
                                        onUpdateRecurringStatus = { rec, st -> planVm.updateRecurringStatus(rec, st) },
                                        onDeleteRecurring = { planVm.deleteRecurring(it) }
                                    )
                                    FmaRoute.WALLETS -> WalletsScreen(
                                        state = dashState,
                                        onSaveWallet = { id, name, type, masked, opening, limit, cycle, due, color, notes ->
                                            mainVm.saveWallet(id, name, type, masked, opening, limit, cycle, due, color, notes)
                                        },
                                        onToggleArchive = { mainVm.toggleArchiveWallet(it) },
                                        onAdjustBalance = { w, target, note -> mainVm.adjustWalletBalance(w, target, note) },
                                        onOpenTransfer = {
                                            editingTx = null
                                            txEditorInitialType = TransactionType.TRANSFER
                                            showTxEditor = true
                                        },
                                        onOpenCardPayment = {
                                            editingTx = null
                                            txEditorInitialType = TransactionType.CREDIT_PAYMENT
                                            showTxEditor = true
                                        }
                                    )
                                    FmaRoute.BUDGETS -> BudgetsScreen(
                                        state = planState,
                                        aiBudgetState = aiBudgetState,
                                        onSaveBudget = { id, cat, period, start, end, limit, daily, warn ->
                                            planVm.saveBudget(id, cat, period, start, end, limit, daily, warn)
                                        },
                                        onDeleteBudget = { planVm.deleteBudget(it) },
                                        onRequestAiSuggestions = { planVm.generateAiBudgetSuggestions() },
                                        onResetAiSuggestions = { planVm.resetAiBudgetState() }
                                    )
                                    FmaRoute.ANALYTICS -> AnalyticsScreen(state = dashState)
                                    FmaRoute.LOANS -> LoansScreen(
                                        state = planState,
                                        onSaveLoan = { dir, name, phone, p, bps, start, due, desc, wId ->
                                            planVm.saveLoan(dir, name, phone, p, bps, start, due, desc, wId)
                                        },
                                        onRecordRepayment = { loan, amt, wId, reflect, notes ->
                                            planVm.recordLoanRepayment(loan, amt, wId, reflect, notes)
                                        },
                                        onDeleteLoan = { planVm.deleteLoan(it) }
                                    )
                                    FmaRoute.SAVINGS -> SavingsScreen(
                                        state = planState,
                                        onSaveGoal = { id, name, target, date, color ->
                                            planVm.saveSavingsGoal(id, name, target, date, color)
                                        },
                                        onRecordMovement = { goal, dir, amt, wId, reflect, notes ->
                                            planVm.recordSavingsMovement(goal, dir, amt, wId, reflect, notes)
                                        },
                                        onDeleteGoal = { planVm.deleteSavingsGoal(it) }
                                    )
                                    FmaRoute.DEPOSITS -> DepositsScreen(
                                        state = planState,
                                        onCreatePlan = { inst, type, p, monthly, bps, tenure, start, notes ->
                                            planVm.createDepositPlan(inst, type, p, monthly, bps, tenure, start, notes)
                                        },
                                        onMarkInstallmentPaid = { inst, plan, wId ->
                                            planVm.markInstallmentPaid(inst, plan, wId)
                                        },
                                        onDeletePlan = { planVm.deleteDepositPlan(it) }
                                    )
                                    FmaRoute.SETTINGS -> SettingsScreen(
                                        dashState = dashState,
                                        secState = secState,
                                        secVm = secVm,
                                        onSaveCategory = { id, en, bn, type, parent, color ->
                                            mainVm.saveCategory(id, en, bn, type, parent, color)
                                        },
                                        onDeleteCategory = { mainVm.deleteCustomCategory(it) },
                                        onSaveQuickAction = { mainVm.saveQuickAction(it) },
                                        onDeleteQuickAction = { mainVm.deleteQuickAction(it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showQuickEntry) {
                QuickEntrySheet(
                    quickActions = dashState.quickActions,
                    wallets = dashState.wallets,
                    categories = dashState.categories,
                    currencySymbol = settings.currencySymbol,
                    language = settings.language,
                    onQuickActionTap = { qa, wId -> mainVm.recordQuickAction(qa, wId) },
                    onSaveCalculatorExpense = { amt, wId, catId, desc ->
                        mainVm.saveTransaction(
                            null, TransactionType.EXPENSE, amt, wId, null, catId,
                            System.currentTimeMillis(), desc, "Quick Calculator", ""
                        )
                    },
                    onDismiss = { showQuickEntry = false }
                )
            }

            if (showTxEditor) {
                TransactionEditorDialog(
                    initialTx = editingTx,
                    initialType = txEditorInitialType,
                    wallets = dashState.wallets,
                    categories = dashState.categories,
                    language = settings.language,
                    currencySymbol = settings.currencySymbol,
                    onSave = { id, type, amt, wId, targetWId, catId, ts, desc, notes, tags ->
                        mainVm.saveTransaction(id, type, amt, wId, targetWId, catId, ts, desc, notes, tags)
                    },
                    onDismiss = { showTxEditor = false; editingTx = null }
                )
            }

            if (showSmsParser) {
                SmartSmsParserDialog(
                    smsState = smsState,
                    wallets = dashState.wallets,
                    categories = dashState.categories,
                    language = settings.language,
                    currencySymbol = settings.currencySymbol,
                    onParseSms = { mainVm.parseSmsWithAi(it) },
                    onConfirmSave = { type, amt, wId, catId, ts, desc, notes, refId ->
                        mainVm.saveTransaction(null, type, amt, wId, null, catId, ts, desc, notes, "SMS", refId)
                    },
                    onReset = { mainVm.resetSmsState() },
                    onDismiss = { showSmsParser = false }
                )
            }

            if (showReceiptScanner) {
                AiReceiptScannerDialog(
                    receiptState = receiptState,
                    wallets = dashState.wallets,
                    categories = dashState.categories,
                    currencySymbol = settings.currencySymbol,
                    onScanBitmap = { mainVm.scanReceiptWithAi(it) },
                    onConfirmSave = { amt, wId, catId, ts, desc, notes ->
                        mainVm.saveTransaction(null, TransactionType.EXPENSE, amt, wId, null, catId, ts, desc, notes, "Receipt")
                    },
                    onReset = { mainVm.resetReceiptState() },
                    onDismiss = { showReceiptScanner = false }
                )
            }

            if (showRemindersDialog) {
                val activeRecurring = dashState.recurringItems.filter { it.status == RecurrenceStatus.ACTIVE }
                val dueLoans = planState.loanSummaries.filter { it.effectiveStatus != LoanStatus.COMPLETED }
                AlertDialog(
                    onDismissRequest = { showRemindersDialog = false },
                    title = { Text(strings.upcomingPayments) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (activeRecurring.isEmpty() && dueLoans.isEmpty()) {
                                Text(strings.noDataYet)
                            } else {
                                activeRecurring.forEach { rec ->
                                    Text("• ${rec.title} — ${DateTimeUtils.formatDate(rec.nextDueDate, settings.dateFormat)}")
                                }
                                dueLoans.forEach { l ->
                                    Text("• ${l.loan.contactName} (${l.loan.direction.name}) — ${DateTimeUtils.formatDate(l.loan.dueDate, settings.dateFormat)}")
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showRemindersDialog = false }) { Text(strings.close) } }
                )
            }

            dashState.toastMessage?.let { msg ->
                AlertDialog(
                    onDismissRequest = { mainVm.clearToast() },
                    title = { Text(strings.appName) },
                    text = { Text(msg) },
                    confirmButton = { TextButton(onClick = { mainVm.clearToast() }) { Text(strings.close) } }
                )
            }
        }
    }
}
