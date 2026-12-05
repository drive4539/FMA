package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyFormatter
import com.example.core.DateTimeUtils
import com.example.core.LocalStrings
import com.example.data.local.*
import com.example.domain.LoanSummary
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.PlanningUiState

@Composable
fun LoansScreen(
    state: PlanningUiState,
    onSaveLoan: (LoanDirection, String, String, Long, Int, Long, Long, String, String?) -> Unit,
    onRecordRepayment: (LoanEntity, Long, String?, Boolean, String) -> Unit,
    onDeleteLoan: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode

    var activeDirection by remember { mutableStateOf(LoanDirection.LENT) }
    var showAddSheet by remember { mutableStateOf(false) }
    var repayTarget by remember { mutableStateOf<LoanSummary?>(null) }
    var historyTarget by remember { mutableStateOf<LoanSummary?>(null) }

    val filteredLoans = remember(state.loanSummaries, activeDirection) {
        state.loanSummaries.filter { it.loan.direction == activeDirection }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = colors.elevatedSurface,
            shape = RoundedCornerShape(FmaRadius.md),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FmaSpacing.screenHorizontal, vertical = FmaSpacing.sm)
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(LoanDirection.LENT to s.lentTab, LoanDirection.BORROWED to s.borrowedTab).forEach { (dir, label) ->
                    val selected = activeDirection == dir
                    Surface(
                        onClick = { activeDirection = dir },
                        color = if (selected) colors.surface else Color.Transparent,
                        shape = RoundedCornerShape(FmaRadius.sm),
                        shadowElevation = if (selected && !colors.isDark) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) colors.primaryText else colors.secondaryText
                            )
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = FmaSpacing.screenHorizontal,
                end = FmaSpacing.screenHorizontal,
                top = FmaSpacing.sm,
                bottom = FmaSpacing.bottomContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(FmaSpacing.md)
        ) {
            item {
                FMAButton(
                    text = s.addLoan,
                    icon = Icons.Rounded.Add,
                    onClick = { showAddSheet = true },
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_loan_btn")
                )
            }

            if (filteredLoans.isEmpty()) {
                item {
                    FMAEmptyState(
                        icon = Icons.Rounded.Handshake,
                        title = if (activeDirection == LoanDirection.LENT) s.lentTab else s.borrowedTab,
                        subtitle = "Track partial repayments, due dates, and remaining balances without double counting.",
                        actionLabel = s.addLoan,
                        onAction = { showAddSheet = true }
                    )
                }
            } else {
                items(filteredLoans, key = { it.loan.id }) { summary ->
                    val loan = summary.loan
                    val (badgeLbl, badgeBg, badgeFg) = when (summary.effectiveStatus) {
                        LoanStatus.COMPLETED -> Triple(s.completed, colors.incomeContainer, colors.income)
                        LoanStatus.OVERDUE -> Triple(s.overdue, colors.expenseContainer, colors.expense)
                        LoanStatus.ACTIVE -> Triple(s.active, colors.savingsContainer, colors.savings)
                    }

                    FMACard(onClick = { historyTarget = summary }, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = loan.contactName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.primaryText
                                )
                                Text(
                                    text = "${s.dueDate}: ${DateTimeUtils.formatDate(loan.dueDate, state.settings.dateFormat)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
                                )
                            }
                            StatusBadge(label = badgeLbl, containerColor = badgeBg, contentColor = badgeFg)
                        }
                        Spacer(modifier = Modifier.height(FmaSpacing.md))
                        LinearProgressIndicator(
                            progress = { summary.progressFraction },
                            color = badgeFg,
                            trackColor = colors.elevatedSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(FmaSpacing.sm))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "${s.remaining}: ${CurrencyFormatter.formatPoisha(summary.remainingPoisha, sym, privacy)}",
                                style = MaterialTheme.typography.bodySmall.merge(TabularFigureStyle),
                                color = colors.primaryText,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${s.principalAmount}: ${CurrencyFormatter.formatPoisha(summary.totalDuePoisha, sym, privacy)}",
                                style = MaterialTheme.typography.bodySmall.merge(TabularFigureStyle),
                                color = colors.secondaryText
                            )
                        }
                        Spacer(modifier = Modifier.height(FmaSpacing.sm))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (summary.remainingPoisha > 0L) {
                                FilledTonalButton(
                                    onClick = { repayTarget = summary },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = colors.accentContainer,
                                        contentColor = colors.accent
                                    )
                                ) {
                                    Text(s.recordRepayment)
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(
                                onClick = { onDeleteLoan(loan.id) },
                                colors = ButtonDefaults.textButtonColors(contentColor = colors.expense)
                            ) { Text(s.delete) }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var principalText by remember { mutableStateOf("") }
        var interestText by remember { mutableStateOf("0") }
        var dueDaysText by remember { mutableStateOf("30") }
        var desc by remember { mutableStateOf("") }
        val principal = CurrencyFormatter.parseInputToPoisha(principalText) ?: 0L
        val bps = ((interestText.toDoubleOrNull() ?: 0.0) * 100).toInt()

        FMABottomSheet(title = s.addLoan, onDismiss = { showAddSheet = false }) {
            FMAInputField(value = name, onValueChange = { name = it }, label = s.contactName)
            FMAInputField(value = phone, onValueChange = { phone = it }, label = "${s.phoneNumber} (${s.optional})")
            FMAInputField(
                value = principalText,
                onValueChange = { principalText = it },
                label = "${s.principalAmount} ($sym)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                FMAInputField(
                    value = interestText,
                    onValueChange = { interestText = it },
                    label = s.interestRatePct,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                FMAInputField(
                    value = dueDaysText,
                    onValueChange = { dueDaysText = it },
                    label = "Due in days",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            FMAInputField(value = desc, onValueChange = { desc = it }, label = s.description)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)) {
                FMAOutlinedButton(text = s.cancel, onClick = { showAddSheet = false }, modifier = Modifier.weight(1f))
                FMAButton(
                    text = s.save,
                    onClick = {
                        val now = System.currentTimeMillis()
                        val due = DateTimeUtils.addDays(now, (dueDaysText.toIntOrNull() ?: 30).coerceAtLeast(1))
                        onSaveLoan(activeDirection, name, phone, principal, bps, now, due, desc, null)
                        showAddSheet = false
                    },
                    enabled = name.isNotBlank() && principal > 0L,
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    repayTarget?.let { summary ->
        val activeWallets = state.wallets.filter { !it.isArchived }
        var amountText by remember { mutableStateOf(CurrencyFormatter.poishaToEditableString(summary.remainingPoisha)) }
        var walletId by remember { mutableStateOf(activeWallets.firstOrNull()?.id ?: "") }
        var reflect by remember { mutableStateOf(activeWallets.isNotEmpty()) }
        var notes by remember { mutableStateOf("") }
        val amt = CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L

        FMABottomSheet(
            title = s.recordRepayment,
            subtitle = summary.loan.contactName,
            onDismiss = { repayTarget = null }
        ) {
            FMAInputField(
                value = amountText,
                onValueChange = { amountText = it },
                label = "${s.amount} ($sym)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            if (activeWallets.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = reflect, onCheckedChange = { reflect = it })
                    Text(s.reflectInWallet, style = MaterialTheme.typography.bodySmall, color = colors.primaryText)
                }
                if (reflect) {
                    FMASelectorRow(
                        items = activeWallets.map { it.id to it.name },
                        selectedKey = walletId,
                        onSelect = { walletId = it }
                    )
                }
            }
            FMAInputField(value = notes, onValueChange = { notes = it }, label = s.notes)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)) {
                FMAOutlinedButton(text = s.cancel, onClick = { repayTarget = null }, modifier = Modifier.weight(1f))
                FMAButton(
                    text = s.save,
                    onClick = {
                        onRecordRepayment(summary.loan, amt, walletId.takeIf { it.isNotBlank() }, reflect, notes)
                        repayTarget = null
                    },
                    enabled = amt > 0L,
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    historyTarget?.let { summary ->
        val payments = state.loanPayments.filter { it.loanId == summary.loan.id }
        FMABottomSheet(
            title = s.paymentHistory,
            subtitle = summary.loan.contactName,
            onDismiss = { historyTarget = null }
        ) {
            if (payments.isEmpty()) {
                FMAEmptyState(
                    icon = Icons.Rounded.ReceiptLong,
                    title = s.noDataYet,
                    subtitle = s.paymentHistory
                )
            } else {
                FMACard {
                    payments.forEachIndexed { idx, p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(DateTimeUtils.formatDate(p.paymentDate, state.settings.dateFormat), style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                            FMAAmountText(poisha = p.amountPoisha, currencySymbol = sym, privacyMode = privacy, color = colors.income, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        }
                        if (idx < payments.lastIndex) HorizontalDivider(color = colors.border)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavingsScreen(
    state: PlanningUiState,
    onSaveGoal: (String?, String, Long, Long, Long) -> Unit,
    onRecordMovement: (SavingsGoalEntity, SavingsDirection, Long, String?, Boolean, String) -> Unit,
    onDeleteGoal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode

    var showCreate by remember { mutableStateOf(false) }
    var movementDialog by remember { mutableStateOf<Pair<SavingsGoalEntity, SavingsDirection>?>(null) }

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
            FMAButton(
                text = s.createGoal,
                icon = Icons.Rounded.Add,
                onClick = { showCreate = true },
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_goal_btn")
            )
        }

        if (state.savingsSummaries.isEmpty()) {
            item {
                FMAEmptyState(
                    icon = Icons.Rounded.Savings,
                    title = s.navSavings,
                    subtitle = "Create Emergency Fund, Eid Shopping, Travel, or Home Purchase savings goals.",
                    actionLabel = s.createGoal,
                    onAction = { showCreate = true }
                )
            }
        } else {
            items(state.savingsSummaries, key = { it.goal.id }) { sg ->
                val contribs = state.savingsContributions.filter { it.goalId == sg.goal.id }
                FMACard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sg.goal.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primaryText
                            )
                            Text(
                                text = "${s.targetDate}: ${DateTimeUtils.formatDate(sg.goal.targetDate, state.settings.dateFormat)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        StatusBadge(
                            label = "${sg.progressPercent.toInt()}%",
                            containerColor = colors.savingsContainer,
                            contentColor = colors.savings
                        )
                    }
                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    LinearProgressIndicator(
                        progress = { (sg.progressPercent / 100f).coerceIn(0f, 1f) },
                        color = colors.savings,
                        trackColor = colors.elevatedSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.height(FmaSpacing.sm))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "${s.savedAmount}: ${CurrencyFormatter.formatPoisha(sg.savedPoisha, sym, privacy)}",
                            style = MaterialTheme.typography.bodySmall.merge(TabularFigureStyle),
                            color = colors.primaryText,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${s.targetAmount}: ${CurrencyFormatter.formatPoisha(sg.goal.targetAmountPoisha, sym, privacy)}",
                            style = MaterialTheme.typography.bodySmall.merge(TabularFigureStyle),
                            color = colors.secondaryText
                        )
                    }
                    if (contribs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${s.contributionHistory}: ${contribs.size} entries",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText
                        )
                    }
                    Spacer(modifier = Modifier.height(FmaSpacing.sm))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm),
                        verticalArrangement = Arrangement.Center
                    ) {
                        FilledTonalButton(
                            onClick = { movementDialog = sg.goal to SavingsDirection.DEPOSIT },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = colors.accentContainer,
                                contentColor = colors.accent
                            )
                        ) {
                            Text(s.addContribution)
                        }
                        OutlinedButton(onClick = { movementDialog = sg.goal to SavingsDirection.WITHDRAW }) {
                            Text(s.withdrawContribution, color = colors.primaryText)
                        }
                        IconButton(onClick = { onDeleteGoal(sg.goal.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, tint = colors.expense)
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var targetText by remember { mutableStateOf("") }
        var monthsText by remember { mutableStateOf("6") }
        val target = CurrencyFormatter.parseInputToPoisha(targetText) ?: 0L

        FMABottomSheet(title = s.createGoal, onDismiss = { showCreate = false }) {
            FMAInputField(value = name, onValueChange = { name = it }, label = s.description)
            FMAInputField(
                value = targetText,
                onValueChange = { targetText = it },
                label = "${s.targetAmount} ($sym)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            FMAInputField(
                value = monthsText,
                onValueChange = { monthsText = it },
                label = s.tenureMonths,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)) {
                FMAOutlinedButton(text = s.cancel, onClick = { showCreate = false }, modifier = Modifier.weight(1f))
                FMAButton(
                    text = s.save,
                    onClick = {
                        val targetDate = DateTimeUtils.addMonths(System.currentTimeMillis(), monthsText.toIntOrNull() ?: 6)
                        onSaveGoal(null, name, target, targetDate, 0xFF2E6CE6L)
                        showCreate = false
                    },
                    enabled = name.isNotBlank() && target > 0L,
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    movementDialog?.let { (goal, direction) ->
        val activeWallets = state.wallets.filter { !it.isArchived }
        var amountText by remember { mutableStateOf("") }
        var walletId by remember { mutableStateOf(activeWallets.firstOrNull()?.id ?: "") }
        var reflect by remember { mutableStateOf(activeWallets.isNotEmpty()) }
        var notes by remember { mutableStateOf("") }
        val amt = CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L

        FMABottomSheet(
            title = if (direction == SavingsDirection.DEPOSIT) s.addContribution else s.withdrawContribution,
            subtitle = goal.name,
            onDismiss = { movementDialog = null }
        ) {
            FMAInputField(
                value = amountText,
                onValueChange = { amountText = it },
                label = "${s.amount} ($sym)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            if (activeWallets.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = reflect, onCheckedChange = { reflect = it })
                    Text(s.reflectInWallet, style = MaterialTheme.typography.bodySmall, color = colors.primaryText)
                }
                if (reflect) {
                    FMASelectorRow(
                        items = activeWallets.map { it.id to it.name },
                        selectedKey = walletId,
                        onSelect = { walletId = it }
                    )
                }
            }
            FMAInputField(value = notes, onValueChange = { notes = it }, label = s.notes)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)) {
                FMAOutlinedButton(text = s.cancel, onClick = { movementDialog = null }, modifier = Modifier.weight(1f))
                FMAButton(
                    text = s.save,
                    onClick = {
                        onRecordMovement(goal, direction, amt, walletId.takeIf { it.isNotBlank() }, reflect, notes)
                        movementDialog = null
                    },
                    enabled = amt > 0L,
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
