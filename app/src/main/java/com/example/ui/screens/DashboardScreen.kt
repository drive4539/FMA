package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.*
import com.example.data.local.*
import com.example.domain.BudgetHealthStatus
import com.example.domain.FinanceCalculator
import com.example.ui.components.*
import com.example.ui.theme.LocalFmaColors
import com.example.ui.theme.MonoFontFamily
import java.util.Calendar
import java.util.TimeZone

@Composable
fun DashboardScreen(
    state: com.example.ui.viewmodel.DashboardUiState,
    onSelectDateFilter: (DateRangeFilter, Long?, Long?) -> Unit,
    onOpenQuickEntry: () -> Unit,
    onOpenAddTransaction: (TransactionType) -> Unit,
    onOpenSmsParser: () -> Unit,
    onOpenReceiptScanner: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onNavigateToWallets: () -> Unit,
    onNavigateToBudgets: () -> Unit,
    onNavigateToSavings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val fmaColors = LocalFmaColors.current
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode
    val isBn = state.settings.language == AppLanguage.BN

    var showCustomRangeDialog by remember { mutableStateOf(false) }

    val activeWallets = remember(state.wallets) { state.wallets.filter { !it.isArchived } }
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val walletMap = remember(state.wallets) { state.wallets.associateBy { it.id } }

    // Chart 1: 4-month Income vs Expense comparison from real DB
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

    // Chart 2: Cash Flow running net points across filtered transactions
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

    // Chart 3: Expense Category Donut slices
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Date filter row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val filters = listOf(
                    DateRangeFilter.TODAY to s.filterToday,
                    DateRangeFilter.THIS_WEEK to s.filterThisWeek,
                    DateRangeFilter.THIS_MONTH to s.filterThisMonth,
                    DateRangeFilter.LAST_MONTH to s.filterLastMonth,
                    DateRangeFilter.THIS_YEAR to s.filterThisYear,
                    DateRangeFilter.CUSTOM to s.filterCustom
                )
                items(filters) { (filter, label) ->
                    FilterChip(
                        selected = state.dateFilter == filter,
                        onClick = {
                            if (filter == DateRangeFilter.CUSTOM) {
                                showCustomRangeDialog = true
                            } else {
                                onSelectDateFilter(filter, null, null)
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Hero Net Worth & Total Balance Card
        item {
            val heroGradient = Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)
                )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(heroGradient)
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = s.totalNetWorth,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                            Text(
                                text = CurrencyFormatter.formatPoisha(state.netWorth.netWorthPoisha, sym, privacy),
                                style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (state.settings.isDemoMode) {
                            Surface(
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "DEMO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = s.totalBalance,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                            )
                            Text(
                                text = CurrencyFormatter.formatPoisha(state.netWorth.totalWalletAssetsPoisha, sym, privacy),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = s.remainingBudget,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                            )
                            Text(
                                text = CurrencyFormatter.formatPoisha(state.remainingMonthlyBudgetPoisha, sym, privacy),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Quick Action Pill Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    FilledTonalButton(onClick = onOpenQuickEntry, modifier = Modifier.testTag("dash_quick_entry_btn")) {
                        Icon(Icons.Rounded.FlashOn, contentDescription = s.quickEntry, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.quickEntry)
                    }
                }
                item {
                    FilledTonalButton(onClick = { onOpenAddTransaction(TransactionType.EXPENSE) }, modifier = Modifier.testTag("dash_add_tx_btn")) {
                        Icon(Icons.Rounded.Add, contentDescription = s.addTransaction, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.addTransaction)
                    }
                }
                item {
                    FilledTonalButton(onClick = { onOpenAddTransaction(TransactionType.TRANSFER) }) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = s.transferMoney, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.transferMoney)
                    }
                }
                item {
                    FilledTonalButton(onClick = onOpenSmsParser, modifier = Modifier.testTag("dash_sms_parser_btn")) {
                        Icon(Icons.Rounded.Sms, contentDescription = s.smartSmsParser, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.smartSmsParser)
                    }
                }
                item {
                    FilledTonalButton(onClick = onOpenReceiptScanner, modifier = Modifier.testTag("dash_receipt_scan_btn")) {
                        Icon(Icons.Rounded.DocumentScanner, contentDescription = s.aiReceiptScanner, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.aiReceiptScanner)
                    }
                }
            }
        }

        // Financial Summary KPI Grid (Income, Expenses, Total Savings, Money Lent, Money Borrowed)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMiniCard(
                        title = s.monthlyIncome,
                        amountPoisha = state.periodIncomePoisha,
                        currencySymbol = sym,
                        privacyMode = privacy,
                        accent = fmaColors.income,
                        icon = Icons.Rounded.ArrowDownward,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMiniCard(
                        title = s.monthlyExpenses,
                        amountPoisha = state.periodExpensePoisha,
                        currencySymbol = sym,
                        privacyMode = privacy,
                        accent = fmaColors.expense,
                        icon = Icons.Rounded.ArrowUpward,
                        modifier = Modifier.weight(1f)
                    )
                }
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth < 400.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiMiniCard(
                                title = s.totalSavings,
                                amountPoisha = state.netWorth.totalSavingsPoisha + state.netWorth.totalDepositsPoisha,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                accent = fmaColors.savings,
                                icon = Icons.Rounded.Savings,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                KpiMiniCard(
                                    title = s.moneyLent,
                                    amountPoisha = state.netWorth.totalMoneyLentPoisha,
                                    currencySymbol = sym,
                                    privacyMode = privacy,
                                    accent = MaterialTheme.colorScheme.primary,
                                    icon = Icons.Rounded.CallMade,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiMiniCard(
                                    title = s.moneyBorrowed,
                                    amountPoisha = state.netWorth.totalMoneyBorrowedPoisha,
                                    currencySymbol = sym,
                                    privacyMode = privacy,
                                    accent = fmaColors.warning,
                                    icon = Icons.Rounded.CallReceived,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiMiniCard(
                                title = s.totalSavings,
                                amountPoisha = state.netWorth.totalSavingsPoisha + state.netWorth.totalDepositsPoisha,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                accent = fmaColors.savings,
                                icon = Icons.Rounded.Savings,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMiniCard(
                                title = s.moneyLent,
                                amountPoisha = state.netWorth.totalMoneyLentPoisha,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                accent = MaterialTheme.colorScheme.primary,
                                icon = Icons.Rounded.CallMade,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMiniCard(
                                title = s.moneyBorrowed,
                                amountPoisha = state.netWorth.totalMoneyBorrowedPoisha,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                accent = fmaColors.warning,
                                icon = Icons.Rounded.CallReceived,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Wallet Overview Carousel
        item {
            SectionHeader(title = s.walletOverview, actionLabel = s.navWallets, onAction = onNavigateToWallets)
            Spacer(modifier = Modifier.height(8.dp))
            if (activeWallets.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = s.navWallets,
                    subtitle = "Add Cash, Bank, bKash, Nagad, or Credit Card wallets to start tracking.",
                    actionLabel = s.createWallet,
                    onAction = onNavigateToWallets
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(activeWallets, key = { it.id }) { wallet ->
                        val bal = state.walletBalances[wallet.id] ?: 0L
                        FmaCard(
                            onClick = onNavigateToWallets,
                            modifier = Modifier.width(196.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(wallet.colorHex).copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = walletTypeIcon(wallet.type),
                                        contentDescription = wallet.name,
                                        tint = Color(wallet.colorHex),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = walletTypeLabel(wallet.type),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = wallet.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            AmountText(
                                poisha = bal,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (bal < 0) fmaColors.expense else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Income vs Expense Chart
        item {
            FmaCard(modifier = Modifier.fillMaxWidth()) {
                Text(s.incomeVsExpense, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(12.dp))
                if (state.transactions.isEmpty()) {
                    Text(s.noDataYet, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    IncomeExpenseBarChart(points = barPoints, currencySymbol = sym, privacyMode = privacy)
                }
            }
        }

        // Expense Category Donut + Cash Flow
        if (expenseSlices.isNotEmpty()) {
            item {
                FmaCard(modifier = Modifier.fillMaxWidth()) {
                    Text(s.expenseByCategory, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(12.dp))
                    ExpenseDonutChart(slices = expenseSlices, currencySymbol = sym, privacyMode = privacy)
                }
            }
        }

        if (cashFlowPoints.size >= 2) {
            item {
                FmaCard(modifier = Modifier.fillMaxWidth()) {
                    Text(s.monthlyCashFlow, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(12.dp))
                    CashFlowLineChart(valuesPoisha = cashFlowPoints, currencySymbol = sym, privacyMode = privacy)
                }
            }
        }

        // Budget Progress & Savings Goals
        if (state.budgetsProgress.isNotEmpty()) {
            item {
                SectionHeader(title = s.budgetProgress, actionLabel = s.navBudgets, onAction = onNavigateToBudgets)
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.budgetsProgress.take(3).forEach { bp ->
                        val cat = bp.budget.categoryId?.let { categoryMap[it] }
                        val title = if (cat == null) s.overallMonthlyBudget else if (isBn) cat.nameBn else cat.nameEn
                        val barColor = when (bp.status) {
                            BudgetHealthStatus.EXCEEDED -> fmaColors.expense
                            BudgetHealthStatus.NEAR_LIMIT -> fmaColors.warning
                            BudgetHealthStatus.NORMAL -> MaterialTheme.colorScheme.primary
                        }
                        FmaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${bp.utilizationPercent.toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = barColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { (bp.utilizationPercent / 100f).coerceIn(0f, 1f) },
                                color = barColor,
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${s.remaining}: ${CurrencyFormatter.formatPoisha(bp.remainingPoisha, sym, privacy)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = CurrencyFormatter.formatPoisha(bp.budget.limitPoisha, sym, privacy),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.savingsSummaries.isNotEmpty()) {
            item {
                SectionHeader(title = s.savingsProgress, actionLabel = s.navSavings, onAction = onNavigateToSavings)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.savingsSummaries.take(4), key = { it.goal.id }) { sg ->
                        FmaCard(onClick = onNavigateToSavings, modifier = Modifier.width(200.dp)) {
                            Text(sg.goal.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { (sg.progressPercent / 100f).coerceIn(0f, 1f) },
                                color = fmaColors.savings,
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${CurrencyFormatter.formatCompact(sg.savedPoisha, sym, privacy)} / ${CurrencyFormatter.formatCompact(sg.goal.targetAmountPoisha, sym, privacy)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Upcoming Payments (Active recurring)
        if (state.recurringItems.any { it.status == RecurrenceStatus.ACTIVE }) {
            item {
                Text(s.upcomingPayments, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.recurringItems.filter { it.status == RecurrenceStatus.ACTIVE }.take(3).forEach { rec ->
                        FmaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(rec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${s.nextDueDate}: ${DateTimeUtils.formatDate(rec.nextDueDate, state.settings.dateFormat)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AmountText(poisha = rec.amountPoisha, currencySymbol = sym, privacyMode = privacy)
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions
        item {
            SectionHeader(title = s.recentTransactions, actionLabel = s.all, onAction = onNavigateToTransactions)
            Spacer(modifier = Modifier.height(8.dp))
            if (state.filteredTransactions.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = s.noDataYet,
                    subtitle = "Record an expense, income, or parse a bKash/Nagad SMS.",
                    actionLabel = s.addTransaction,
                    onAction = { onOpenAddTransaction(TransactionType.EXPENSE) }
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.filteredTransactions.take(5).forEach { tx ->
                        TransactionRowCard(
                            tx = tx,
                            walletName = walletMap[tx.walletId]?.name ?: "",
                            targetWalletName = tx.targetWalletId?.let { walletMap[it]?.name },
                            category = categoryMap[tx.categoryId],
                            currencySymbol = sym,
                            privacyMode = privacy,
                            language = state.settings.language,
                            dateFormat = state.settings.dateFormat,
                            use12Hour = state.settings.use12Hour,
                            onClick = onNavigateToTransactions
                        )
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
private fun KpiMiniCard(
    title: String,
    amountPoisha: Long,
    currencySymbol: String,
    privacyMode: Boolean,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    FmaCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(15.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        AmountText(
            poisha = amountPoisha,
            currencySymbol = currencySymbol,
            privacyMode = privacyMode,
            style = MaterialTheme.typography.titleSmall,
            color = accent
        )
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
    val fmaColors = LocalFmaColors.current
    val amtColor = when (tx.type) {
        TransactionType.INCOME -> fmaColors.income
        TransactionType.EXPENSE -> fmaColors.expense
        TransactionType.TRANSFER, TransactionType.CREDIT_PAYMENT -> fmaColors.savings
        TransactionType.LOAN_REPAYMENT, TransactionType.SAVINGS_TRANSFER ->
            if (tx.isLoanInflow) fmaColors.income else fmaColors.savings
    }
    val signPrefix = when (tx.type) {
        TransactionType.INCOME -> true
        TransactionType.LOAN_REPAYMENT, TransactionType.SAVINGS_TRANSFER -> tx.isLoanInflow
        else -> false
    }
    val signedPoisha = when {
        tx.type == TransactionType.EXPENSE -> -tx.amountPoisha
        (tx.type == TransactionType.LOAN_REPAYMENT || tx.type == TransactionType.SAVINGS_TRANSFER) && !tx.isLoanInflow -> -tx.amountPoisha
        else -> tx.amountPoisha
    }

    val catName = category?.let { if (language == AppLanguage.BN) it.nameBn else it.nameEn }
    val subtitle = buildString {
        append(walletName)
        if (!targetWalletName.isNullOrBlank()) append(" → $targetWalletName")
        if (!catName.isNullOrBlank()) append(" • $catName")
        append(" • ${DateTimeUtils.formatDate(tx.timestamp, dateFormat)}")
    }

    FmaCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(amtColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category?.let { categoryIconForKey(it.iconKey) } ?: Icons.Rounded.SwapHoriz,
                    contentDescription = tx.description,
                    tint = amtColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.description.ifBlank { catName ?: tx.type.name },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            AmountText(
                poisha = signedPoisha,
                currencySymbol = currencySymbol,
                privacyMode = privacyMode,
                showSign = signPrefix,
                color = amtColor,
                style = MaterialTheme.typography.titleSmall
            )
        }
    }
}

@Composable
fun CustomDateRangeDialog(
    onApply: (Long, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    var startText by remember {
        mutableStateOf(DateTimeUtils.formatDate(DateTimeUtils.addDays(System.currentTimeMillis(), -30), AppDateFormat.YYYY_MM_DD))
    }
    var endText by remember {
        mutableStateOf(DateTimeUtils.formatDate(System.currentTimeMillis(), AppDateFormat.YYYY_MM_DD))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.filterCustom) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it },
                    label = { Text("Start (YYYY-MM-DD)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = endText,
                    onValueChange = { endText = it },
                    label = { Text("End (YYYY-MM-DD)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val startMs = DateTimeUtils.parseIsoDateOrFallback(startText)
                val endMs = DateTimeUtils.parseIsoDateOrFallback(endText) + 86_399_000L
                onApply(minOf(startMs, endMs), maxOf(startMs, endMs))
            }) { Text(s.confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
