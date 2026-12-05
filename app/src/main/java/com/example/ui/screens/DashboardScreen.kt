package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.*
import com.example.data.local.*
import com.example.domain.BudgetHealthStatus
import com.example.domain.FinanceCalculator
import com.example.domain.LoanSummary
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.DashboardUiState
import java.util.Calendar
import java.util.TimeZone

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    loanSummaries: List<LoanSummary> = emptyList(),
    onTogglePrivacy: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onSelectDateFilter: (DateRangeFilter, Long?, Long?) -> Unit,
    onOpenQuickEntry: () -> Unit,
    onOpenAddTransaction: (TransactionType) -> Unit,
    onOpenSmsParser: () -> Unit,
    onOpenReceiptScanner: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onNavigateToWallets: () -> Unit,
    onNavigateToBudgets: () -> Unit,
    onNavigateToLoans: () -> Unit = {},
    onNavigateToSavings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode
    val isBn = state.settings.language == AppLanguage.BN

    var showCustomRangeDialog by remember { mutableStateOf(false) }

    val activeWallets = remember(state.wallets) { state.wallets.filter { !it.isArchived } }
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val walletMap = remember(state.wallets) { state.wallets.associateBy { it.id } }

    val hourOfDay = remember(state.settings.timeZoneId) {
        DateTimeUtils.currentHourOfDay(state.settings.timeZoneId)
    }
    val greeting = when {
        hourOfDay in 5..11 -> s.goodMorning
        hourOfDay in 12..17 -> s.goodAfternoon
        else -> s.goodEvening
    }
    val todayFormatted = remember(state.settings.timeZoneId) {
        DateTimeUtils.formatHeaderDate(timeZoneId = state.settings.timeZoneId)
    }

    // 4-month Income vs Expense comparison
    val barPoints = remember(state.transactions, state.settings.timeZoneId) {
        val tz = TimeZone.getTimeZone(state.settings.timeZoneId)
        val now = System.currentTimeMillis()
        (3 downTo 0).map { offset ->
            val cal = Calendar.getInstance(tz).apply {
                timeInMillis = now
                add(Calendar.MONTH, -offset)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }
            val start = cal.timeInMillis
            cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
            cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59); cal.set(Calendar.SECOND, 59)
            val end = cal.timeInMillis
            val inc = FinanceCalculator.calculateIncomeInRange(state.transactions, start, end)
            val exp = FinanceCalculator.calculateExpenseInRange(state.transactions, start, end)
            BarComparisonPoint(
                label = DateTimeUtils.formatMonthYear(start, state.settings.timeZoneId).take(3),
                incomePoisha = inc,
                expensePoisha = exp
            )
        }
    }

    // Cash Flow trend across filtered transactions
    val cashFlowPoints = remember(state.filteredTransactions, state.settings.timeZoneId) {
        val sorted = state.filteredTransactions.sortedBy { it.timestamp }
        if (sorted.isEmpty()) emptyList()
        else {
            var running = 0L
            sorted.takeLast(10).map { tx ->
                when (tx.type) {
                    TransactionType.INCOME -> running += tx.amountPoisha
                    TransactionType.EXPENSE -> running -= tx.amountPoisha
                    else -> Unit
                }
                DateTimeUtils.formatDayMonth(tx.timestamp, state.settings.timeZoneId) to running
            }
        }
    }

    // Expense category breakdown
    val expenseSlices = remember(state.filteredTransactions, categoryMap, isBn) {
        state.filteredTransactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryId ?: "cat_exp_other" }
            .entries
            .mapIndexed { idx, (catId, list) ->
                val cat = categoryMap[catId]
                val label = if (isBn) (cat?.nameBn ?: s.expense) else (cat?.nameEn ?: s.expense)
                val color = cat?.let { Color(it.colorHex) } ?: chartColorAt(idx)
                DonutSlice(catId, label, list.sumOf { it.amountPoisha }, color)
            }
            .sortedByDescending { it.amountPoisha }
    }

    val activeLoansCount = remember(loanSummaries) {
        loanSummaries.count { it.effectiveStatus != LoanStatus.COMPLETED }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = FmaSpacing.screenHorizontal,
            end = FmaSpacing.screenHorizontal,
            top = FmaSpacing.md,
            bottom = FmaSpacing.bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FmaSpacing.lg)
    ) {
        // A. HEADER (Greeting, Current Date, Search, Reminders, Settings Avatar)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)
                    ) {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.settings.isDemoMode) {
                            StatusBadge(
                                label = "DEMO",
                                containerColor = colors.warningContainer,
                                contentColor = colors.warning
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = todayFormatted,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier
                            .size(FmaDimensions.minTouchTarget)
                            .testTag("topbar_search_btn")
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = s.search,
                            tint = colors.primaryText
                        )
                    }
                    IconButton(
                        onClick = onOpenReminders,
                        modifier = Modifier
                            .size(FmaDimensions.minTouchTarget)
                            .testTag("topbar_reminders_btn")
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsNone,
                            contentDescription = s.upcomingPayments,
                            tint = colors.primaryText
                        )
                    }
                    IconButton(
                        onClick = onTogglePrivacy,
                        modifier = Modifier
                            .size(FmaDimensions.minTouchTarget)
                            .testTag("topbar_privacy_btn")
                    ) {
                        Icon(
                            imageVector = if (privacy) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (privacy) s.privacyModeOn else s.privacyModeOff,
                            tint = colors.primaryText
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    Surface(
                        onClick = onOpenSettings,
                        shape = CircleShape,
                        color = colors.navySurface,
                        contentColor = colors.onNavySurface,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("dash_settings_avatar")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "F",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // B. HERO BALANCE CARD
        item {
            FMABalanceCard(
                title = s.totalBalance,
                balancePoisha = state.netWorth.totalWalletAssetsPoisha,
                currencySymbol = sym,
                currencyCode = state.settings.currencyCode,
                privacyMode = privacy,
                onTogglePrivacy = onTogglePrivacy,
                periodIncomePoisha = state.periodIncomePoisha,
                periodExpensePoisha = state.periodExpensePoisha,
                netWorthPoisha = state.netWorth.netWorthPoisha
            )
        }

        // Date Range Filter Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                val filters = listOf(
                    DateRangeFilter.TODAY to s.filterToday,
                    DateRangeFilter.THIS_WEEK to s.filterThisWeek,
                    DateRangeFilter.THIS_MONTH to s.filterThisMonth,
                    DateRangeFilter.LAST_MONTH to s.filterLastMonth,
                    DateRangeFilter.THIS_YEAR to s.filterThisYear,
                    DateRangeFilter.CUSTOM to s.filterCustom
                )
                items(filters) { (filter, label) ->
                    val selected = state.dateFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (filter == DateRangeFilter.CUSTOM) {
                                showCustomRangeDialog = true
                            } else {
                                onSelectDateFilter(filter, null, null)
                            }
                        },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (colors.isDark) colors.accent else MaterialTheme.colorScheme.primary,
                            selectedLabelColor = if (colors.isDark) colors.onAccent else MaterialTheme.colorScheme.onPrimary,
                            containerColor = colors.surface,
                            labelColor = colors.secondaryText
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = colors.border,
                            selectedBorderColor = Color.Transparent
                        )
                    )
                }
            }
        }

        // C. INCOME & EXPENSE SUMMARY ROW
        item {
            Column(verticalArrangement = Arrangement.spacedBy(FmaSpacing.md)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)
                ) {
                    SummaryMetricCard(
                        title = s.monthlyIncome,
                        amountPoisha = state.periodIncomePoisha,
                        currencySymbol = sym,
                        privacyMode = privacy,
                        accent = colors.income,
                        containerBg = colors.incomeContainer,
                        icon = Icons.Rounded.ArrowDownward,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCard(
                        title = s.monthlyExpenses,
                        amountPoisha = state.periodExpensePoisha,
                        currencySymbol = sym,
                        privacyMode = privacy,
                        accent = colors.expense,
                        containerBg = colors.expenseContainer,
                        icon = Icons.Rounded.ArrowUpward,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Budget Health Strip if user configured budgets
                if (state.budgetsProgress.isNotEmpty()) {
                    val primaryBudget = state.budgetsProgress.firstOrNull { it.budget.categoryId == null }
                        ?: state.budgetsProgress.first()
                    val statusColor = when (primaryBudget.status) {
                        BudgetHealthStatus.EXCEEDED -> colors.expense
                        BudgetHealthStatus.NEAR_LIMIT -> colors.warning
                        BudgetHealthStatus.NORMAL -> colors.accent
                    }
                    FMACard(onClick = onNavigateToBudgets) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = s.remainingBudget,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.secondaryText
                            )
                            FMAAmountText(
                                poisha = state.remainingMonthlyBudgetPoisha,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = statusColor
                            )
                        }
                        Spacer(modifier = Modifier.height(FmaSpacing.sm))
                        LinearProgressIndicator(
                            progress = { (primaryBudget.utilizationPercent / 100f).coerceIn(0f, 1f) },
                            color = statusColor,
                            trackColor = colors.elevatedSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            }
        }

        // D. QUICK ACTIONS ROW
        item {
            Column(verticalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                FMASectionHeader(title = s.quickActions)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)) {
                    item {
                        QuickActionTile(
                            icon = Icons.Rounded.ArrowUpward,
                            label = s.expense,
                            tint = colors.expense,
                            bg = colors.expenseContainer,
                            onClick = { onOpenAddTransaction(TransactionType.EXPENSE) },
                            modifier = Modifier.testTag("dash_add_tx_btn")
                        )
                    }
                    item {
                        QuickActionTile(
                            icon = Icons.Rounded.ArrowDownward,
                            label = s.income,
                            tint = colors.income,
                            bg = colors.incomeContainer,
                            onClick = { onOpenAddTransaction(TransactionType.INCOME) }
                        )
                    }
                    item {
                        QuickActionTile(
                            icon = Icons.Rounded.SwapHoriz,
                            label = s.transferMoney,
                            tint = colors.savings,
                            bg = colors.savingsContainer,
                            onClick = { onOpenAddTransaction(TransactionType.TRANSFER) }
                        )
                    }
                    item {
                        QuickActionTile(
                            icon = Icons.Rounded.FlashOn,
                            label = s.quickEntry,
                            tint = colors.warning,
                            bg = colors.warningContainer,
                            onClick = onOpenQuickEntry,
                            modifier = Modifier.testTag("dash_quick_entry_btn")
                        )
                    }
                    item {
                        QuickActionTile(
                            icon = Icons.Rounded.Sms,
                            label = s.smartSmsParser,
                            tint = colors.accent,
                            bg = colors.accentContainer,
                            onClick = onOpenSmsParser,
                            modifier = Modifier.testTag("dash_sms_parser_btn")
                        )
                    }
                    item {
                        QuickActionTile(
                            icon = Icons.Rounded.DocumentScanner,
                            label = s.aiReceiptScanner,
                            tint = colors.accent,
                            bg = colors.accentContainer,
                            onClick = onOpenReceiptScanner,
                            modifier = Modifier.testTag("dash_receipt_scan_btn")
                        )
                    }
                }
            }
        }

        // E. WALLET OVERVIEW CAROUSEL
        item {
            Column(verticalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                FMASectionHeader(
                    title = s.walletOverview,
                    actionLabel = s.viewAll,
                    onAction = onNavigateToWallets
                )
                if (activeWallets.isEmpty()) {
                    FMAEmptyState(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = s.navWallets,
                        subtitle = s.selectWalletPrompt,
                        actionLabel = s.createWallet,
                        onAction = onNavigateToWallets
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)) {
                        items(activeWallets, key = { it.id }) { wallet ->
                            FMAWalletCard(
                                wallet = wallet,
                                balancePoisha = state.walletBalances[wallet.id] ?: 0L,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                onClick = onNavigateToWallets,
                                compact = true,
                                modifier = Modifier.width(204.dp)
                            )
                        }
                    }
                }
            }
        }

        // F. SPENDING ANALYTICS
        item {
            Column(verticalArrangement = Arrangement.spacedBy(FmaSpacing.md)) {
                FMACard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = s.incomeVsExpense,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primaryText
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    if (state.transactions.isEmpty()) {
                        Text(
                            text = s.noDataYet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondaryText
                        )
                    } else {
                        IncomeExpenseBarChart(
                            points = barPoints,
                            currencySymbol = sym,
                            privacyMode = privacy
                        )
                    }
                }

                if (expenseSlices.isNotEmpty()) {
                    FMACard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = s.expenseByCategory,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primaryText
                        )
                        Spacer(modifier = Modifier.height(FmaSpacing.md))
                        ExpenseDonutChart(
                            slices = expenseSlices,
                            currencySymbol = sym,
                            privacyMode = privacy
                        )
                    }
                }

                if (cashFlowPoints.size >= 2) {
                    FMACard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = s.monthlyCashFlow,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primaryText
                        )
                        Spacer(modifier = Modifier.height(FmaSpacing.md))
                        CashFlowLineChart(
                            valuesPoisha = cashFlowPoints,
                            currencySymbol = sym,
                            privacyMode = privacy
                        )
                    }
                }
            }
        }

        // G. LOANS & SAVINGS SUMMARY CARDS
        item {
            Column(verticalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                FMASectionHeader(title = s.loansAndSavings)
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stackCards = maxWidth < 360.dp
                    val savingsCard: @Composable (Modifier) -> Unit = { mod ->
                        FMACard(onClick = onNavigateToSavings, modifier = mod) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(FmaRadius.xs))
                                        .background(colors.savingsContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Savings,
                                        contentDescription = s.totalSavings,
                                        tint = colors.savings,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(FmaSpacing.sm))
                                Text(
                                    text = s.totalSavings,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(FmaSpacing.md))
                            FMAAmountText(
                                poisha = state.netWorth.totalSavingsPoisha + state.netWorth.totalDepositsPoisha,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${state.savingsSummaries.size} ${s.navSavings}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                    }

                    val loansCard: @Composable (Modifier) -> Unit = { mod ->
                        FMACard(onClick = onNavigateToLoans, modifier = mod) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(FmaRadius.xs))
                                        .background(colors.warningContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Handshake,
                                        contentDescription = s.navLoans,
                                        tint = colors.warning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(FmaSpacing.sm))
                                Text(
                                    text = s.navLoans,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(FmaSpacing.md))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = s.moneyLent,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText
                                    )
                                    FMAAmountText(
                                        poisha = state.netWorth.totalMoneyLentPoisha,
                                        currencySymbol = sym,
                                        privacyMode = privacy,
                                        compact = true,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.income
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = s.moneyBorrowed,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText
                                    )
                                    FMAAmountText(
                                        poisha = state.netWorth.totalMoneyBorrowedPoisha,
                                        currencySymbol = sym,
                                        privacyMode = privacy,
                                        compact = true,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.expense
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$activeLoansCount ${s.active}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                    }

                    if (stackCards) {
                        Column(verticalArrangement = Arrangement.spacedBy(FmaSpacing.md)) {
                            savingsCard(Modifier.fillMaxWidth())
                            loansCard(Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)
                        ) {
                            savingsCard(Modifier.weight(1f))
                            loansCard(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // H. RECENT TRANSACTIONS
        item {
            Column(verticalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                FMASectionHeader(
                    title = s.recentTransactions,
                    actionLabel = s.viewAll,
                    onAction = onNavigateToTransactions
                )
                if (state.filteredTransactions.isEmpty()) {
                    FMAEmptyState(
                        icon = Icons.Rounded.ReceiptLong,
                        title = s.noTransactionsTitle,
                        subtitle = s.noTransactionsSubtitle,
                        actionLabel = s.addTransaction,
                        onAction = { onOpenAddTransaction(TransactionType.EXPENSE) }
                    )
                } else {
                    val recent = state.filteredTransactions.take(5)
                    FMACard(contentPadding = PaddingValues(0.dp)) {
                        recent.forEachIndexed { idx, tx ->
                            FMATransactionItem(
                                tx = tx,
                                category = categoryMap[tx.categoryId],
                                wallet = walletMap[tx.walletId],
                                targetWallet = tx.targetWalletId?.let { walletMap[it] },
                                isBengali = isBn,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                use12Hour = state.settings.use12Hour,
                                timeZoneId = state.settings.timeZoneId,
                                onClick = onNavigateToTransactions,
                                showCardContainer = false
                            )
                            if (idx < recent.lastIndex) {
                                HorizontalDivider(
                                    color = colors.border,
                                    modifier = Modifier.padding(horizontal = FmaSpacing.lg)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomRangeDialog) {
        CustomDateRangeDialog(
            onApply = { startMs, endMs ->
                onSelectDateFilter(DateRangeFilter.CUSTOM, startMs, endMs)
                showCustomRangeDialog = false
            },
            onDismiss = { showCustomRangeDialog = false }
        )
    }
}

@Composable
private fun SummaryMetricCard(
    title: String,
    amountPoisha: Long,
    currencySymbol: String,
    privacyMode: Boolean,
    accent: Color,
    containerBg: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.fmaColors
    FMACard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(FmaRadius.xs))
                    .background(containerBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(FmaSpacing.sm))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(FmaSpacing.sm))
        FMAAmountText(
            poisha = amountPoisha,
            currencySymbol = currencySymbol,
            privacyMode = privacyMode,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = accent
        )
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.fmaColors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(FmaRadius.md),
        color = colors.surface,
        border = BorderStroke(FmaDimensions.borderThin, colors.border),
        modifier = modifier.widthIn(min = 86.dp, max = 112.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = FmaSpacing.md, vertical = FmaSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FmaSpacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(FmaRadius.sm))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.primaryText,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionEntity,
    walletName: String,
    targetWalletName: String?,
    category: CategoryEntity?,
    currencySymbol: String,
    privacyMode: Boolean,
    language: AppLanguage,
    dateFormat: AppDateFormat,
    use12Hour: Boolean,
    onClick: () -> Unit
) {
    val dummyWallet = if (walletName.isNotBlank()) WalletEntity(id = tx.walletId, name = walletName, type = WalletType.CASH) else null
    val dummyTarget = if (!targetWalletName.isNullOrBlank()) WalletEntity(id = tx.targetWalletId ?: "", name = targetWalletName, type = WalletType.CASH) else null
    FMATransactionItem(
        tx = tx,
        category = category,
        wallet = dummyWallet,
        targetWallet = dummyTarget,
        isBengali = language == AppLanguage.BN,
        currencySymbol = currencySymbol,
        privacyMode = privacyMode,
        use12Hour = use12Hour,
        timeZoneId = "Asia/Dhaka",
        onClick = onClick
    )
}

@Composable
fun CustomDateRangeDialog(
    onApply: (Long, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    var startText by remember {
        mutableStateOf(DateTimeUtils.formatDate(DateTimeUtils.addDays(System.currentTimeMillis(), -30), AppDateFormat.YYYY_MM_DD))
    }
    var endText by remember {
        mutableStateOf(DateTimeUtils.formatDate(System.currentTimeMillis(), AppDateFormat.YYYY_MM_DD))
    }
    FMABottomSheet(
        title = s.filterCustom,
        onDismiss = onDismiss
    ) {
        FMAInputField(
            value = startText,
            onValueChange = { startText = it },
            label = "Start (YYYY-MM-DD)"
        )
        FMAInputField(
            value = endText,
            onValueChange = { endText = it },
            label = "End (YYYY-MM-DD)"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)
        ) {
            FMAOutlinedButton(
                text = s.cancel,
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            FMAButton(
                text = s.confirm,
                onClick = {
                    val startMs = DateTimeUtils.parseIsoDateOrFallback(startText)
                    val endMs = DateTimeUtils.parseIsoDateOrFallback(endText) + 86_399_000L
                    onApply(minOf(startMs, endMs), maxOf(startMs, endMs))
                },
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
