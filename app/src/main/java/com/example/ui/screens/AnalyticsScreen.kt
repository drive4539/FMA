package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.*
import com.example.data.local.TransactionType
import com.example.domain.FinanceCalculator
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.DashboardUiState
import java.util.Calendar
import java.util.TimeZone

@Composable
fun AnalyticsScreen(
    state: DashboardUiState,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode
    val isBn = state.settings.language == AppLanguage.BN

    var selectedFilter by remember { mutableStateOf(DateRangeFilter.THIS_MONTH) }
    var selectedWalletId by remember { mutableStateOf<String?>(null) }

    val (startMs, endMs) = remember(selectedFilter, state.settings.timeZoneId) {
        DateTimeUtils.resolveRange(selectedFilter, timeZoneId = state.settings.timeZoneId)
    }

    val filtered = remember(state.transactions, startMs, endMs, selectedWalletId) {
        state.transactions.filter { tx ->
            tx.timestamp in startMs..endMs &&
                (selectedWalletId == null || tx.walletId == selectedWalletId || tx.targetWalletId == selectedWalletId)
        }
    }

    val totalIncome = remember(filtered) { filtered.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPoisha } }
    val totalExpense = remember(filtered) { filtered.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPoisha } }
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }

    val expenseSlices = remember(filtered, categoryMap, isBn) {
        filtered.filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryId ?: "cat_exp_other" }
            .entries
            .mapIndexed { idx, (cid, list) ->
                val cat = categoryMap[cid]
                val lbl = if (isBn) (cat?.nameBn ?: s.expense) else (cat?.nameEn ?: s.expense)
                DonutSlice(cid, lbl, list.sumOf { it.amountPoisha }, cat?.let { Color(it.colorHex) } ?: chartColorAt(idx))
            }
            .sortedByDescending { it.amountPoisha }
    }

    val monthlyBars = remember(state.transactions, selectedWalletId, state.settings.timeZoneId) {
        val tz = TimeZone.getTimeZone(state.settings.timeZoneId)
        val now = System.currentTimeMillis()
        (5 downTo 0).map { offset ->
            val cal = Calendar.getInstance(tz).apply {
                timeInMillis = now
                add(Calendar.MONTH, -offset)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }
            val msStart = cal.timeInMillis
            cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
            cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59); cal.set(Calendar.SECOND, 59)
            val msEnd = cal.timeInMillis
            BarComparisonPoint(
                label = DateTimeUtils.formatMonthYear(msStart, state.settings.timeZoneId).take(3),
                incomePoisha = FinanceCalculator.calculateIncomeInRange(state.transactions, msStart, msEnd, selectedWalletId),
                expensePoisha = FinanceCalculator.calculateExpenseInRange(state.transactions, msStart, msEnd, selectedWalletId)
            )
        }
    }

    val dailyTrend = remember(filtered, state.settings.timeZoneId) {
        filtered.filter { it.type == TransactionType.EXPENSE }
            .groupBy { DateTimeUtils.formatDayMonth(it.timestamp, state.settings.timeZoneId) }
            .entries
            .take(12)
            .map { (day, list) -> day to list.sumOf { it.amountPoisha } }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = FmaSpacing.screenHorizontal,
            end = FmaSpacing.screenHorizontal,
            top = FmaSpacing.md,
            bottom = FmaSpacing.bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(FmaSpacing.md)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                val options = listOf(
                    DateRangeFilter.TODAY to s.filterToday,
                    DateRangeFilter.THIS_WEEK to s.filterThisWeek,
                    DateRangeFilter.THIS_MONTH to s.filterThisMonth,
                    DateRangeFilter.LAST_MONTH to s.filterLastMonth,
                    DateRangeFilter.THIS_YEAR to s.filterThisYear
                )
                items(options) { (f, lbl) ->
                    val selected = selectedFilter == f
                    FilterChip(
                        selected = selected,
                        onClick = { selectedFilter = f },
                        label = {
                            Text(
                                text = lbl,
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
            if (state.wallets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(FmaSpacing.xs))
                FMASelectorRow(
                    items = listOf("" to "${s.wallet}: ${s.all}") +
                        state.wallets.filter { !it.isArchived }.map { it.id to it.name },
                    selectedKey = selectedWalletId ?: "",
                    onSelect = { key -> selectedWalletId = key.takeIf { it.isNotBlank() } }
                )
            }
        }

        // Income & Expense Report KPI Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)) {
                FMACard(containerColor = colors.incomeContainer, borderColor = colors.income.copy(alpha = 0.25f), modifier = Modifier.weight(1f)) {
                    Text(s.incomeReport, style = MaterialTheme.typography.labelSmall, color = colors.income)
                    Spacer(modifier = Modifier.height(4.dp))
                    FMAAmountText(
                        poisha = totalIncome,
                        currencySymbol = sym,
                        privacyMode = privacy,
                        color = colors.income,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
                FMACard(containerColor = colors.expenseContainer, borderColor = colors.expense.copy(alpha = 0.25f), modifier = Modifier.weight(1f)) {
                    Text(s.expenseReport, style = MaterialTheme.typography.labelSmall, color = colors.expense)
                    Spacer(modifier = Modifier.height(4.dp))
                    FMAAmountText(
                        poisha = totalExpense,
                        currencySymbol = sym,
                        privacyMode = privacy,
                        color = colors.expense,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // Net Worth Breakdown Card
        item {
            FMACard(modifier = Modifier.fillMaxWidth()) {
                Text(s.netWorthReport, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.primaryText)
                Spacer(modifier = Modifier.height(FmaSpacing.md))
                ReportLine(s.totalBalance, state.netWorth.totalWalletAssetsPoisha, sym, privacy, colors.income)
                ReportLine(s.totalSavings, state.netWorth.totalSavingsPoisha + state.netWorth.totalDepositsPoisha, sym, privacy, colors.savings)
                ReportLine(s.moneyLent, state.netWorth.totalMoneyLentPoisha, sym, privacy, colors.accent)
                ReportLine(s.outstandingBalance, -state.netWorth.totalCreditCardDebtPoisha, sym, privacy, colors.expense)
                ReportLine(s.moneyBorrowed, -state.netWorth.totalMoneyBorrowedPoisha, sym, privacy, colors.warning)
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = FmaSpacing.sm))
                ReportLine(s.totalNetWorth, state.netWorth.netWorthPoisha, sym, privacy, colors.primaryText, bold = true)
            }
        }

        if (state.transactions.isEmpty()) {
            item {
                FMAEmptyState(
                    icon = Icons.Rounded.BarChart,
                    title = s.navInsights,
                    subtitle = "Record transactions to unlock monthly comparisons, daily trends, and category reports."
                )
            }
        } else {
            item {
                FMACard(modifier = Modifier.fillMaxWidth()) {
                    Text("6-Month Comparison", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.primaryText)
                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    IncomeExpenseBarChart(points = monthlyBars, currencySymbol = sym, privacyMode = privacy)
                }
            }

            if (expenseSlices.isNotEmpty()) {
                item {
                    FMACard(modifier = Modifier.fillMaxWidth()) {
                        Text(s.categoryReport, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.primaryText)
                        Spacer(modifier = Modifier.height(FmaSpacing.md))
                        ExpenseDonutChart(slices = expenseSlices, currencySymbol = sym, privacyMode = privacy)
                        Spacer(modifier = Modifier.height(FmaSpacing.md))
                        HorizontalDivider(color = colors.border)
                        Spacer(modifier = Modifier.height(FmaSpacing.sm))
                        expenseSlices.forEach { slice ->
                            ReportLine(slice.label, slice.amountPoisha, sym, privacy, slice.color)
                        }
                    }
                }
            }

            if (dailyTrend.size >= 2) {
                item {
                    FMACard(modifier = Modifier.fillMaxWidth()) {
                        Text(s.cashFlowAnalysis, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.primaryText)
                        Spacer(modifier = Modifier.height(FmaSpacing.md))
                        CashFlowLineChart(valuesPoisha = dailyTrend, currencySymbol = sym, privacyMode = privacy)
                    }
                }
            }

            item {
                FMACard(modifier = Modifier.fillMaxWidth()) {
                    Text(s.walletReport, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.primaryText)
                    Spacer(modifier = Modifier.height(FmaSpacing.sm))
                    state.wallets.filter { !it.isArchived }.forEach { w ->
                        val bal = state.walletBalances[w.id] ?: 0L
                        ReportLine(w.name, bal, sym, privacy, if (bal < 0) colors.expense else colors.primaryText)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportLine(
    label: String,
    amountPoisha: Long,
    sym: String,
    privacy: Boolean,
    color: Color,
    bold: Boolean = false
) {
    val colors = MaterialTheme.fmaColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = if (bold) colors.primaryText else colors.secondaryText
        )
        FMAAmountText(
            poisha = amountPoisha,
            currencySymbol = sym,
            privacyMode = privacy,
            color = color,
            style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
                .copy(fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold)
        )
    }
}
