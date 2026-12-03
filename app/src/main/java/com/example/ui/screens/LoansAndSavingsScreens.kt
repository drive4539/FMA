package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.theme.LocalFmaColors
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
    val fmaColors = LocalFmaColors.current
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode

    var activeDirection by remember { mutableStateOf(LoanDirection.LENT) }
    var showAddDialog by remember { mutableStateOf(false) }
    var repayTarget by remember { mutableStateOf<LoanSummary?>(null) }
    var historyTarget by remember { mutableStateOf<LoanSummary?>(null) }

    val filteredLoans = remember(state.loanSummaries, activeDirection) {
        state.loanSummaries.filter { it.loan.direction == activeDirection }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = activeDirection == LoanDirection.LENT,
                onClick = { activeDirection = LoanDirection.LENT },
                label = { Text(s.lentTab) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = activeDirection == LoanDirection.BORROWED,
                onClick = { activeDirection = LoanDirection.BORROWED },
                label = { Text(s.borrowedTab) },
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("add_loan_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = s.addLoan)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.addLoan)
                }
            }

            if (filteredLoans.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Handshake,
                        title = if (activeDirection == LoanDirection.LENT) s.lentTab else s.borrowedTab,
                        subtitle = "Track partial repayments, due dates, and remaining balances without double counting.",
                        actionLabel = s.addLoan,
                        onAction = { showAddDialog = true }
                    )
                }
            } else {
                items(filteredLoans, key = { it.loan.id }) { summary ->
                    val loan = summary.loan
                    val (badgeLbl, badgeBg, badgeFg) = when (summary.effectiveStatus) {
                        LoanStatus.COMPLETED -> Triple(s.completed, fmaColors.incomeContainer, fmaColors.income)
                        LoanStatus.OVERDUE -> Triple(s.overdue, fmaColors.expenseContainer, fmaColors.expense)
                        LoanStatus.ACTIVE -> Triple(s.active, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                    }

                    FmaCard(onClick = { historyTarget = summary }, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(loan.contactName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${s.dueDate}: ${DateTimeUtils.formatDate(loan.dueDate, state.settings.dateFormat)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(label = badgeLbl, containerColor = badgeBg, contentColor = badgeFg)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { summary.progressFraction },
                            color = badgeFg,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${s.remaining}: ${CurrencyFormatter.formatPoisha(summary.remainingPoisha, sym, privacy)}", style = MaterialTheme.typography.bodySmall)
                            Text("${s.principalAmount}: ${CurrencyFormatter.formatPoisha(summary.totalDuePoisha, sym, privacy)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (summary.remainingPoisha > 0L) {
                                FilledTonalButton(onClick = { repayTarget = summary }) {
                                    Text(s.recordRepayment)
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            TextButton(
                                onClick = { onDeleteLoan(loan.id) },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) { Text(s.delete) }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var principalText by remember { mutableStateOf("") }
        var interestText by remember { mutableStateOf("0") }
        var dueDaysText by remember { mutableStateOf("30") }
        var desc by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(s.addLoan) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.contactName) }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("${s.phoneNumber} (${s.optional})") }, singleLine = true)
                    OutlinedTextField(
                        value = principalText,
                        onValueChange = { principalText = it },
                        label = { Text("${s.principalAmount} ($sym)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = interestText,
                            onValueChange = { interestText = it },
                            label = { Text(s.interestRatePct) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dueDaysText,
                            onValueChange = { dueDaysText = it },
                            label = { Text("Due in days") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(s.description) }, singleLine = true)
                }
            },
            confirmButton = {
                val principal = CurrencyFormatter.parseInputToPoisha(principalText) ?: 0L
                val bps = ((interestText.toDoubleOrNull() ?: 0.0) * 100).toInt()
                Button(
                    onClick = {
                        val now = System.currentTimeMillis()
                        val due = DateTimeUtils.addDays(now, (dueDaysText.toIntOrNull() ?: 30).coerceAtLeast(1))
                        onSaveLoan(activeDirection, name, phone, principal, bps, now, due, desc, null)
                        showAddDialog = false
                    },
                    enabled = name.isNotBlank() && principal > 0L
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(s.cancel) } }
        )
    }

    repayTarget?.let { summary ->
        val activeWallets = state.wallets.filter { !it.isArchived }
        var amountText by remember { mutableStateOf(CurrencyFormatter.poishaToEditableString(summary.remainingPoisha)) }
        var walletId by remember { mutableStateOf(activeWallets.firstOrNull()?.id ?: "") }
        var reflect by remember { mutableStateOf(activeWallets.isNotEmpty()) }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { repayTarget = null },
            title = { Text("${s.recordRepayment} — ${summary.loan.contactName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("${s.amount} ($sym)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    if (activeWallets.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = reflect, onCheckedChange = { reflect = it })
                            Text(s.reflectInWallet, style = MaterialTheme.typography.bodySmall)
                        }
                        if (reflect) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                activeWallets.take(3).forEach { w ->
                                    FilterChip(selected = walletId == w.id, onClick = { walletId = w.id }, label = { Text(w.name, maxLines = 1) })
                                }
                            }
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.notes) }, singleLine = true)
                }
            },
            confirmButton = {
                val amt = CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L
                Button(
                    onClick = {
                        onRecordRepayment(summary.loan, amt, walletId.takeIf { it.isNotBlank() }, reflect, notes)
                        repayTarget = null
                    },
                    enabled = amt > 0L
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { repayTarget = null }) { Text(s.cancel) } }
        )
    }

    historyTarget?.let { summary ->
        val payments = state.loanPayments.filter { it.loanId == summary.loan.id }
        AlertDialog(
            onDismissRequest = { historyTarget = null },
            title = { Text("${summary.loan.contactName} — ${s.paymentHistory}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (payments.isEmpty()) {
                        Text(s.noDataYet)
                    } else {
                        payments.forEach { p ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(DateTimeUtils.formatDate(p.paymentDate, state.settings.dateFormat), style = MaterialTheme.typography.bodySmall)
                                AmountText(poisha = p.amountPoisha, currencySymbol = sym, privacyMode = privacy, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { historyTarget = null }) { Text(s.close) } }
        )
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
    val fmaColors = LocalFmaColors.current
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode

    var showCreate by remember { mutableStateOf(false) }
    var movementDialog by remember { mutableStateOf<Pair<SavingsGoalEntity, SavingsDirection>?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth().testTag("create_goal_btn")) {
                Icon(Icons.Rounded.Add, contentDescription = s.createGoal)
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.createGoal)
            }
        }

        if (state.savingsSummaries.isEmpty()) {
            item {
                EmptyStateCard(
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
                FmaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(sg.goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${s.targetDate}: ${DateTimeUtils.formatDate(sg.goal.targetDate, state.settings.dateFormat)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusBadge(
                            label = "${sg.progressPercent.toInt()}%",
                            containerColor = fmaColors.savingsContainer,
                            contentColor = fmaColors.savings
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (sg.progressPercent / 100f).coerceIn(0f, 1f) },
                        color = fmaColors.savings,
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${s.savedAmount}: ${CurrencyFormatter.formatPoisha(sg.savedPoisha, sym, privacy)}", style = MaterialTheme.typography.bodySmall)
                        Text("${s.targetAmount}: ${CurrencyFormatter.formatPoisha(sg.goal.targetAmountPoisha, sym, privacy)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (contribs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${s.contributionHistory}: ${contribs.size} entries",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        FilledTonalButton(onClick = { movementDialog = sg.goal to SavingsDirection.DEPOSIT }) {
                            Text(s.addContribution)
                        }
                        OutlinedButton(onClick = { movementDialog = sg.goal to SavingsDirection.WITHDRAW }) {
                            Text(s.withdrawContribution)
                        }
                        IconButton(onClick = { onDeleteGoal(sg.goal.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete)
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
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(s.createGoal) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.description) }, singleLine = true)
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        label = { Text("${s.targetAmount} ($sym)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = monthsText,
                        onValueChange = { monthsText = it },
                        label = { Text(s.tenureMonths) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                val target = CurrencyFormatter.parseInputToPoisha(targetText) ?: 0L
                Button(
                    onClick = {
                        val targetDate = DateTimeUtils.addMonths(System.currentTimeMillis(), monthsText.toIntOrNull() ?: 6)
                        onSaveGoal(null, name, target, targetDate, 0xFF2563EBL)
                        showCreate = false
                    },
                    enabled = name.isNotBlank() && target > 0L
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(s.cancel) } }
        )
    }

    movementDialog?.let { (goal, direction) ->
        val activeWallets = state.wallets.filter { !it.isArchived }
        var amountText by remember { mutableStateOf("") }
        var walletId by remember { mutableStateOf(activeWallets.firstOrNull()?.id ?: "") }
        var reflect by remember { mutableStateOf(activeWallets.isNotEmpty()) }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { movementDialog = null },
            title = { Text("${if (direction == SavingsDirection.DEPOSIT) s.addContribution else s.withdrawContribution} — ${goal.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("${s.amount} ($sym)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    if (activeWallets.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = reflect, onCheckedChange = { reflect = it })
                            Text(s.reflectInWallet, style = MaterialTheme.typography.bodySmall)
                        }
                        if (reflect) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                activeWallets.take(3).forEach { w ->
                                    FilterChip(selected = walletId == w.id, onClick = { walletId = w.id }, label = { Text(w.name, maxLines = 1) })
                                }
                            }
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.notes) }, singleLine = true)
                }
            },
            confirmButton = {
                val amt = CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L
                Button(
                    onClick = {
                        onRecordMovement(goal, direction, amt, walletId.takeIf { it.isNotBlank() }, reflect, notes)
                        movementDialog = null
                    },
                    enabled = amt > 0L
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { movementDialog = null }) { Text(s.cancel) } }
        )
    }
}
