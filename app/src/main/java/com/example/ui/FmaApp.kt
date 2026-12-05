package com.example.ui

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppLanguage
import com.example.core.DateTimeUtils
import com.example.core.LocalStrings
import com.example.core.stringsFor
import com.example.data.local.LoanDirection
import com.example.data.local.LoanStatus
import com.example.data.local.RecurrenceStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.ui.components.*
import com.example.ui.screens.*
import com.example.ui.theme.*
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

    // Prevent startup theme flash before DataStore emits initial user settings
    if (!secState.hasLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (systemInDark) BackgroundDark else BackgroundLight)
        )
        return
    }

    CompositionLocalProvider(LocalStrings provides strings) {
        FmaTheme(
            themeMode = settings.themeMode,
            isBengali = settings.language == AppLanguage.BN
        ) {
            val colors = MaterialTheme.fmaColors

            if (secState.isLocked) {
                PinLockScreen(
                    biometricEnabled = settings.biometricEnabled,
                    onVerifyPin = { secVm.verifyPinAndUnlock(it) },
                    onBiometricUnlock = { secVm.unlockViaBiometrics() }
                )
                return@FmaTheme
            }

            var currentRoute by remember { mutableStateOf(FmaRoute.DASHBOARD) }
            var planningSubTab by remember { mutableStateOf(FmaRoute.ANALYTICS) }

            var showQuickEntry by remember { mutableStateOf(false) }
            var showTxEditor by remember { mutableStateOf(false) }
            var txEditorInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }
            var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
            var showSmsParser by remember { mutableStateOf(false) }
            var showReceiptScanner by remember { mutableStateOf(false) }
            var showActionSheet by remember { mutableStateOf(false) }
            var showRemindersSheet by remember { mutableStateOf(false) }

            if (currentRoute != FmaRoute.DASHBOARD) {
                BackHandler { currentRoute = FmaRoute.DASHBOARD }
            }

            val planningRoutes = remember {
                setOf(FmaRoute.ANALYTICS, FmaRoute.BUDGETS, FmaRoute.LOANS, FmaRoute.SAVINGS, FmaRoute.DEPOSITS)
            }

            val routeTitle = when (currentRoute) {
                FmaRoute.DASHBOARD -> strings.appName
                FmaRoute.TRANSACTIONS -> strings.navActivity
                FmaRoute.WALLETS -> strings.navWallets
                FmaRoute.BUDGETS -> strings.navBudgets
                FmaRoute.ANALYTICS -> strings.navInsights
                FmaRoute.LOANS -> strings.navLoans
                FmaRoute.SAVINGS -> strings.navSavings
                FmaRoute.DEPOSITS -> strings.navDeposits
                FmaRoute.SETTINGS -> strings.navSettings
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize().background(colors.background)) {
                val isExpanded = maxWidth >= 840.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (isExpanded) {
                        NavigationRail(
                            containerColor = colors.surface,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                        ) {
                            val railItems = listOf(
                                Triple(FmaRoute.DASHBOARD, strings.navHome, Icons.Rounded.Dashboard),
                                Triple(FmaRoute.WALLETS, strings.navWallets, Icons.Rounded.AccountBalanceWallet),
                                Triple(FmaRoute.TRANSACTIONS, strings.navActivity, Icons.Rounded.ReceiptLong),
                                Triple(FmaRoute.ANALYTICS, strings.navInsights, Icons.Rounded.Insights),
                                Triple(FmaRoute.BUDGETS, strings.navBudgets, Icons.Rounded.PieChart),
                                Triple(FmaRoute.LOANS, strings.navLoans, Icons.Rounded.Handshake),
                                Triple(FmaRoute.SAVINGS, strings.navSavings, Icons.Rounded.Savings),
                                Triple(FmaRoute.DEPOSITS, strings.navDeposits, Icons.Rounded.AccountBalance),
                                Triple(FmaRoute.SETTINGS, strings.navSettings, Icons.Rounded.Settings)
                            )
                            Spacer(modifier = Modifier.height(FmaSpacing.sm))
                            railItems.forEach { (route, label, icon) ->
                                val selected = currentRoute == route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (route in planningRoutes) planningSubTab = route
                                        currentRoute = route
                                    },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = colors.accent,
                                        selectedTextColor = colors.accent,
                                        indicatorColor = colors.accentContainer,
                                        unselectedIconColor = colors.secondaryText,
                                        unselectedTextColor = colors.secondaryText
                                    )
                                )
                            }
                        }
                        VerticalDivider(color = colors.border)
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        containerColor = colors.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        topBar = {
                            if (currentRoute != FmaRoute.DASHBOARD) {
                                Surface(
                                    color = colors.surface,
                                    tonalElevation = 0.dp
                                ) {
                                    Column {
                                        TopAppBar(
                                            colors = TopAppBarDefaults.topAppBarColors(
                                                containerColor = colors.surface,
                                                titleContentColor = colors.primaryText
                                            ),
                                            title = {
                                                Text(
                                                    text = routeTitle,
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            },
                                            actions = {
                                                if (currentRoute != FmaRoute.TRANSACTIONS) {
                                                    IconButton(
                                                        onClick = { currentRoute = FmaRoute.TRANSACTIONS },
                                                        modifier = Modifier.testTag("topbar_search_btn")
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.Search,
                                                            contentDescription = strings.search,
                                                            tint = colors.primaryText
                                                        )
                                                    }
                                                }
                                                IconButton(
                                                    onClick = { showRemindersSheet = true },
                                                    modifier = Modifier.testTag("topbar_reminders_btn")
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.NotificationsNone,
                                                        contentDescription = strings.upcomingPayments,
                                                        tint = colors.primaryText
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { mainVm.togglePrivacyMode() },
                                                    modifier = Modifier.testTag("topbar_privacy_btn")
                                                ) {
                                                    Icon(
                                                        imageVector = if (settings.privacyMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = if (settings.privacyMode) strings.privacyModeOn else strings.privacyModeOff,
                                                        tint = colors.primaryText
                                                    )
                                                }
                                            }
                                        )
                                        HorizontalDivider(color = colors.border)
                                    }
                                }
                            }
                        },
                        bottomBar = {
                            if (!isExpanded) {
                                Surface(
                                    color = colors.surface,
                                    tonalElevation = 0.dp
                                ) {
                                    Column {
                                        HorizontalDivider(color = colors.border)
                                        NavigationBar(
                                            containerColor = colors.surface,
                                            tonalElevation = 0.dp
                                        ) {
                                            val navColors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = colors.accent,
                                                selectedTextColor = colors.accent,
                                                indicatorColor = colors.accentContainer,
                                                unselectedIconColor = colors.secondaryText,
                                                unselectedTextColor = colors.secondaryText
                                            )
                                            NavigationBarItem(
                                                selected = currentRoute == FmaRoute.DASHBOARD,
                                                onClick = { currentRoute = FmaRoute.DASHBOARD },
                                                icon = { Icon(Icons.Rounded.Dashboard, contentDescription = strings.navHome) },
                                                label = { Text(strings.navHome, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                                colors = navColors
                                            )
                                            NavigationBarItem(
                                                selected = currentRoute == FmaRoute.WALLETS,
                                                onClick = { currentRoute = FmaRoute.WALLETS },
                                                icon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = strings.navWallets) },
                                                label = { Text(strings.navWallets, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                                colors = navColors
                                            )
                                            NavigationBarItem(
                                                selected = currentRoute == FmaRoute.TRANSACTIONS,
                                                onClick = { currentRoute = FmaRoute.TRANSACTIONS },
                                                icon = { Icon(Icons.Rounded.ReceiptLong, contentDescription = strings.navActivity) },
                                                label = { Text(strings.navActivity, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                                colors = navColors
                                            )
                                            NavigationBarItem(
                                                selected = currentRoute in planningRoutes,
                                                onClick = { currentRoute = planningSubTab },
                                                icon = { Icon(Icons.Rounded.Insights, contentDescription = strings.navInsights) },
                                                label = { Text(strings.navInsights, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                                colors = navColors
                                            )
                                            NavigationBarItem(
                                                selected = currentRoute == FmaRoute.SETTINGS,
                                                onClick = { currentRoute = FmaRoute.SETTINGS },
                                                icon = { Icon(Icons.Rounded.Settings, contentDescription = strings.navSettings) },
                                                label = { Text(strings.navSettings, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                                colors = navColors
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        floatingActionButton = {
                            if (currentRoute != FmaRoute.SETTINGS) {
                                FloatingActionButton(
                                    onClick = { showActionSheet = true },
                                    containerColor = colors.accent,
                                    contentColor = colors.onAccent,
                                    shape = RoundedCornerShape(FmaRadius.md),
                                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                                    modifier = Modifier.testTag("main_fab")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = strings.addTransaction)
                                }
                            }
                        }
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (!isExpanded && currentRoute in planningRoutes) {
                                val planningOrder = listOf(
                                    FmaRoute.ANALYTICS to strings.navInsights,
                                    FmaRoute.BUDGETS to strings.navBudgets,
                                    FmaRoute.LOANS to strings.navLoans,
                                    FmaRoute.SAVINGS to strings.navSavings,
                                    FmaRoute.DEPOSITS to strings.navDeposits
                                )
                                Surface(color = colors.surface) {
                                    Column {
                                        ScrollableTabRow(
                                            selectedTabIndex = planningOrder.indexOfFirst { it.first == currentRoute }.coerceAtLeast(0),
                                            edgePadding = FmaSpacing.lg,
                                            containerColor = colors.surface,
                                            contentColor = colors.accent,
                                            divider = {}
                                        ) {
                                            planningOrder.forEach { (r, title) ->
                                                val isSel = currentRoute == r
                                                Tab(
                                                    selected = isSel,
                                                    onClick = {
                                                        planningSubTab = r
                                                        currentRoute = r
                                                    },
                                                    text = {
                                                        Text(
                                                            text = title,
                                                            maxLines = 1,
                                                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                                            color = if (isSel) colors.accent else colors.secondaryText
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = colors.border)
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
                                        loanSummaries = planState.loanSummaries,
                                        onTogglePrivacy = { mainVm.togglePrivacyMode() },
                                        onOpenSearch = { currentRoute = FmaRoute.TRANSACTIONS },
                                        onOpenReminders = { showRemindersSheet = true },
                                        onOpenSettings = { currentRoute = FmaRoute.SETTINGS },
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
                                        onNavigateToLoans = { planningSubTab = FmaRoute.LOANS; currentRoute = FmaRoute.LOANS },
                                        onNavigateToSavings = { planningSubTab = FmaRoute.SAVINGS; currentRoute = FmaRoute.SAVINGS }
                                    )
                                    FmaRoute.TRANSACTIONS -> TransactionsScreen(
                                        state = dashState,
                                        onSearchChange = { mainVm.setSearchQuery(it) },
                                        onSelectDateFilter = { f, s, e -> mainVm.setDateFilter(f, s, e) },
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

            if (showActionSheet) {
                FMABottomSheet(
                    title = strings.addTransaction,
                    onDismiss = { showActionSheet = false }
                ) {
                    ActionSheetTile(
                        icon = Icons.Rounded.ArrowUpward,
                        tint = colors.expense,
                        bg = colors.expenseContainer,
                        title = "${strings.add} ${strings.expense}",
                        subtitle = strings.expense,
                        onClick = {
                            showActionSheet = false
                            editingTx = null
                            txEditorInitialType = TransactionType.EXPENSE
                            showTxEditor = true
                        }
                    )
                    ActionSheetTile(
                        icon = Icons.Rounded.ArrowDownward,
                        tint = colors.income,
                        bg = colors.incomeContainer,
                        title = "${strings.add} ${strings.income}",
                        subtitle = strings.income,
                        onClick = {
                            showActionSheet = false
                            editingTx = null
                            txEditorInitialType = TransactionType.INCOME
                            showTxEditor = true
                        }
                    )
                    ActionSheetTile(
                        icon = Icons.Rounded.SwapHoriz,
                        tint = colors.savings,
                        bg = colors.savingsContainer,
                        title = strings.transferMoney,
                        subtitle = strings.transferNoteInternal,
                        onClick = {
                            showActionSheet = false
                            editingTx = null
                            txEditorInitialType = TransactionType.TRANSFER
                            showTxEditor = true
                        }
                    )
                    ActionSheetTile(
                        icon = Icons.Rounded.FlashOn,
                        tint = colors.warning,
                        bg = colors.warningContainer,
                        title = strings.quickEntry,
                        subtitle = strings.tapToRecord,
                        onClick = {
                            showActionSheet = false
                            showQuickEntry = true
                        }
                    )
                    ActionSheetTile(
                        icon = Icons.Rounded.Sms,
                        tint = colors.accent,
                        bg = colors.accentContainer,
                        title = strings.smartSmsParser,
                        subtitle = strings.pasteSmsHint,
                        onClick = {
                            showActionSheet = false
                            showSmsParser = true
                        }
                    )
                    ActionSheetTile(
                        icon = Icons.Rounded.DocumentScanner,
                        tint = colors.accent,
                        bg = colors.accentContainer,
                        title = strings.aiReceiptScanner,
                        subtitle = strings.scanReceiptWithAi,
                        onClick = {
                            showActionSheet = false
                            showReceiptScanner = true
                        }
                    )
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

            if (showRemindersSheet) {
                val activeRecurring = dashState.recurringItems.filter { it.status == RecurrenceStatus.ACTIVE }
                val dueLoans = planState.loanSummaries.filter { it.effectiveStatus != LoanStatus.COMPLETED }
                FMABottomSheet(
                    title = strings.upcomingPayments,
                    onDismiss = { showRemindersSheet = false }
                ) {
                    if (activeRecurring.isEmpty() && dueLoans.isEmpty()) {
                        FMAEmptyState(
                            icon = Icons.Rounded.NotificationsNone,
                            title = strings.noDataYet,
                            subtitle = strings.recurringTransactions
                        )
                    } else {
                        activeRecurring.forEach { rec ->
                            FMACard(containerColor = colors.elevatedSurface) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            rec.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.primaryText
                                        )
                                        Text(
                                            "${strings.nextDueDate}: ${DateTimeUtils.formatDate(rec.nextDueDate, settings.dateFormat)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                    FMAAmountText(
                                        poisha = rec.amountPoisha,
                                        currencySymbol = settings.currencySymbol,
                                        privacyMode = settings.privacyMode,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                        dueLoans.forEach { l ->
                            val isLent = l.loan.direction == LoanDirection.LENT
                            FMACard(containerColor = colors.elevatedSurface) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            l.loan.contactName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.primaryText
                                        )
                                        Text(
                                            "${if (isLent) strings.lentTab else strings.borrowedTab} • ${DateTimeUtils.formatDate(l.loan.dueDate, settings.dateFormat)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                    FMAAmountText(
                                        poisha = l.remainingPoisha,
                                        currencySymbol = settings.currencySymbol,
                                        privacyMode = settings.privacyMode,
                                        color = if (isLent) colors.income else colors.warning,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            dashState.toastMessage?.let { msg ->
                AlertDialog(
                    onDismissRequest = { mainVm.clearToast() },
                    containerColor = colors.surface,
                    title = { Text(strings.appName, color = colors.primaryText) },
                    text = { Text(msg, color = colors.secondaryText) },
                    confirmButton = {
                        TextButton(onClick = { mainVm.clearToast() }) {
                            Text(strings.close, color = colors.accent)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ActionSheetTile(
    icon: ImageVector,
    tint: Color,
    bg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.fmaColors
    FMACard(
        onClick = onClick,
        containerColor = colors.elevatedSurface,
        contentPadding = PaddingValues(horizontal = FmaSpacing.lg, vertical = FmaSpacing.md),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(FmaRadius.sm))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(FmaSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primaryText
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
