package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import com.example.ui.theme.LocalFmaColors
import com.example.ui.viewmodel.DashboardUiState
import java.util.Calendar
import java.util.TimeZone

@Composable
fun AnalyticsScreen(
    state: DashboardUiState,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val fmaColors = LocalFmaColors.current
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode
    val isBn = state.settings.language == AppLanguage.BN

    var selectedFilter by remember { mutableStateOf(DateRangeFilter.THIS_MONTH) }
    var selectedWalletId by remember { mutableStateOf<String?>(null) }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }

    val (startMs, endMs) = remember(selectedFilter, state.settings.timeZoneId) {
        DateTimeUtils.resolveRange(selectedFilter, timeZoneId = state.settings.timeZoneId)
    }

    val filtered = remember(state.transactions, startMs, endMs, selectedWalletId, selectedCategoryId) {
        state.transactions.filter { tx ->
            tx.timestamp in startMs..endMs &&
                (selectedWalletId == null || tx.walletId == selectedWalletId || tx.targetWalletId == selectedWalletId) &&
                (selectedCategoryId == null || tx.categoryId == selectedCategoryId)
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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = listOf(
                    DateRangeFilter.TODAY to s.filterToday,
                    DateRangeFilter.THIS_WEEK to s.filterThisWeek,
                    DateRangeFilter.THIS_MONTH to s.filterThisMonth,
                    DateRangeFilter.LAST_MONTH to s.filterLastMonth,
                    DateRangeFilter.THIS_YEAR to s.filterThisYear
                )
                items(options) { (f, lbl) ->
                    FilterChip(selected = selectedFilter == f, onClick = { selectedFilter = f }, label = { Text(lbl) })
                }
            }
            if (state.wallets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selected = selectedWalletId == null, onClick = { selectedWalletId = null }, label = { Text("${s.wallet}: ${s.all}") })
                    }
                    items(state.wallets.filter { !it.isArchived }, key = { it.id }) { w ->
                        FilterChip(
                            selected = selectedWalletId == w.id,
                            onClick = { selectedWalletId = if (selectedWalletId == w.id) null else w.id },
                            label = { Text(w.name) }
                        )
                    }
                }
            }
        }

        // Income / Expense / Net Cash Flow Summary
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FmaCard(modifier = Modifier.weight(1f)) {
                    Text(s.incomeReport, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    AmountText(poisha = totalIncome, currencySymbol = sym, privacyMode = privacy, color = fmaColors.income)
                }
                FmaCard(modifier = Modifier.weight(1f)) {
                    Text(s.expenseReport, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    AmountText(poisha = totalExpense, currencySymbol = sym, privacyMode = privacy, color = fmaColors.expense)
                }
            }
        }

        // Net Worth Breakdown Report
        item {
            FmaCard(modifier = Modifier.fillMaxWidth()) {
                Text(s.netWorthReport, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                ReportLine(s.totalBalance, state.netWorth.totalWalletAssetsPoisha, sym, privacy, fmaColors.income)
                ReportLine(s.totalSavings, state.netWorth.totalSavingsPoisha + state.netWorth.totalDepositsPoisha, sym, privacy, fmaColors.savings)
                ReportLine(s.moneyLent, state.netWorth.totalMoneyLentPoisha, sym, privacy, MaterialTheme.colorScheme.primary)
                ReportLine(s.outstandingBalance, -state.netWorth.totalCreditCardDebtPoisha, sym, privacy, fmaColors.expense)
                ReportLine(s.moneyBorrowed, -state.netWorth.totalMoneyBorrowedPoisha, sym, privacy, fmaColors.warning)
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                ReportLine(s.totalNetWorth, state.netWorth.netWorthPoisha, sym, privacy, MaterialTheme.colorScheme.onSurface)
            }
        }

        if (state.transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.BarChart,
                    title = s.navAnalytics,
                    subtitle = "Record transactions to unlock monthly comparisons, daily trends, and category reports."
                )
            }
        } else {
            item {
                FmaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("6-Month Comparison", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(10.dp))
                    IncomeExpenseBarChart(points = monthlyBars, currencySymbol = sym, privacyMode = privacy)
                }
            }

            if (expenseSlices.isNotEmpty()) {
                item {
                    FmaCard(modifier = Modifier.fillMaxWidth()) {
                        Text(s.categoryReport, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(10.dp))
                        ExpenseDonutChart(slices = expenseSlices, currencySymbol = sym, privacyMode = privacy)
                        Spacer(modifier = Modifier.height(10.dp))
                        expenseSlices.forEach { slice ->
                            ReportLine(slice.label, slice.amountPoisha, sym, privacy, slice.color)
                        }
                    }
                }
            }

            if (dailyTrend.size >= 2) {
                item {
                    FmaCard(modifier = Modifier.fillMaxWidth()) {
                        Text(s.cashFlowAnalysis, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(10.dp))
                        CashFlowLineChart(valuesPoisha = dailyTrend, currencySymbol = sym, privacyMode = privacy)
                    }
                }
            }

            item {
                FmaCard(modifier = Modifier.fillMaxWidth()) {
                    Text(s.walletReport, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    state.wallets.filter { !it.isArchived }.forEach { w ->
                        val bal = state.walletBalances[w.id] ?: 0L
                        ReportLine(w.name, bal, sym, privacy, if (bal < 0) fmaColors.expense else MaterialTheme.colorScheme.onSurface)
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
    color: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        AmountText(poisha = amountPoisha, currencySymbol = sym, privacyMode = privacy, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}
