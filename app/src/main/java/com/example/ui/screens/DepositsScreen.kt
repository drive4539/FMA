package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyFormatter
import com.example.core.DateTimeUtils
import com.example.core.LocalStrings
import com.example.data.local.*
import com.example.domain.FinanceCalculator
import com.example.ui.components.*
import com.example.ui.theme.LocalFmaColors
import com.example.ui.viewmodel.PlanningUiState

@Composable
fun DepositsScreen(
    state: PlanningUiState,
    onCreatePlan: (String, DepositType, Long, Long, Int, Int, Long, String) -> Unit,
    onMarkInstallmentPaid: (DepositInstallmentEntity, DepositPlanEntity, String?) -> Unit,
    onDeletePlan: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val fmaColors = LocalFmaColors.current
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode

    var showCreate by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }
    var checklistPlan by remember { mutableStateOf<DepositPlanEntity?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showCreate = true },
                    modifier = Modifier.weight(1f).testTag("add_deposit_plan_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = s.addDepositPlan)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.addDepositPlan, maxLines = 1)
                }
                FilledTonalButton(onClick = { showCalculator = true }) {
                    Icon(Icons.Rounded.Calculate, contentDescription = s.maturityCalculator, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.maturityCalculator, maxLines = 1)
                }
            }
        }

        item {
            Surface(
                color = fmaColors.savingsContainer.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = s.maturityDisclaimer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (state.depositPlans.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalance,
                    title = s.navDeposits,
                    subtitle = "Track bank DPS, Fixed Deposits (FDR), and Monthly Savings Schemes with installment checklists.",
                    actionLabel = s.addDepositPlan,
                    onAction = { showCreate = true }
                )
            }
        } else {
            items(state.depositPlans, key = { it.id }) { plan ->
                val est = state.depositEstimates[plan.id]
                val planInst = state.depositInstallments.filter { it.planId == plan.id }
                val paidCount = planInst.count { it.isPaid }

                FmaCard(onClick = { checklistPlan = plan }, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(plan.institutionName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${plan.type.name} • ${plan.interestRateBps / 100.0}% • ${plan.tenureMonths} mo",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusBadge(
                            label = if (plan.status == DepositStatus.COMPLETED) s.completed else s.active,
                            containerColor = if (plan.status == DepositStatus.COMPLETED) fmaColors.incomeContainer else fmaColors.savingsContainer,
                            contentColor = if (plan.status == DepositStatus.COMPLETED) fmaColors.income else fmaColors.savings
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    if (est != null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Deposited", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                AmountText(poisha = est.totalDepositedPoisha, currencySymbol = sym, privacyMode = privacy, style = MaterialTheme.typography.titleSmall)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(s.expectedReturn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                AmountText(poisha = est.estimatedProfitPoisha, currencySymbol = sym, privacyMode = privacy, color = fmaColors.income, style = MaterialTheme.typography.titleSmall)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(s.estimatedMaturityValue, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                AmountText(poisha = est.estimatedMaturityPoisha, currencySymbol = sym, privacyMode = privacy, color = fmaColors.savings, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${s.installmentChecklist}: $paidCount / ${planInst.size}  •  ${s.maturityDate}: ${DateTimeUtils.formatDate(plan.maturityDate, state.settings.dateFormat)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(onClick = { onDeletePlan(plan.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete)
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var inst by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(DepositType.DPS) }
        var amountText by remember { mutableStateOf("") }
        var rateText by remember { mutableStateOf("8.5") }
        var tenureText by remember { mutableStateOf("24") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(s.addDepositPlan) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = inst, onValueChange = { inst = it }, label = { Text(s.institutionName) }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(DepositType.DPS, DepositType.FIXED_DEPOSIT).forEach { dt ->
                            FilterChip(selected = type == dt, onClick = { type = dt }, label = { Text(dt.name) })
                        }
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = {
                            Text(if (type == DepositType.FIXED_DEPOSIT) "${s.principalAmount} ($sym)" else "${s.monthlyInstallment} ($sym)")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { rateText = it },
                            label = { Text(s.interestRatePct) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = tenureText,
                            onValueChange = { tenureText = it },
                            label = { Text(s.tenureMonths) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.notes) }, singleLine = true)
                }
            },
            confirmButton = {
                val amtPoisha = CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L
                val bps = ((rateText.toDoubleOrNull() ?: 0.0) * 100).toInt()
                val tenure = tenureText.toIntOrNull() ?: 12
                Button(
                    onClick = {
                        onCreatePlan(
                            inst,
                            type,
                            if (type == DepositType.FIXED_DEPOSIT) amtPoisha else 0L,
                            if (type == DepositType.FIXED_DEPOSIT) 0L else amtPoisha,
                            bps,
                            tenure,
                            System.currentTimeMillis(),
                            notes
                        )
                        showCreate = false
                    },
                    enabled = inst.isNotBlank() && amtPoisha > 0L
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(s.cancel) } }
        )
    }

    checklistPlan?.let { plan ->
        val activeWallets = state.wallets.filter { !it.isArchived }
        var selectedWalletId by remember { mutableStateOf<String?>(activeWallets.firstOrNull()?.id) }
        val instList = state.depositInstallments.filter { it.planId == plan.id }

        AlertDialog(
            onDismissRequest = { checklistPlan = null },
            title = { Text("${plan.institutionName} — ${s.installmentChecklist}") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (activeWallets.isNotEmpty()) {
                        Text("Deduct installment from:", style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = selectedWalletId == null, onClick = { selectedWalletId = null }, label = { Text("Track Only") })
                            activeWallets.take(2).forEach { w ->
                                FilterChip(selected = selectedWalletId == w.id, onClick = { selectedWalletId = w.id }, label = { Text(w.name, maxLines = 1) })
                            }
                        }
                    }
                    instList.forEach { inst ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("#${inst.installmentNumber} • ${DateTimeUtils.formatDate(inst.dueDate, state.settings.dateFormat)}", style = MaterialTheme.typography.bodyMedium)
                                AmountText(poisha = inst.amountPoisha, currencySymbol = sym, privacyMode = privacy, style = MaterialTheme.typography.bodySmall)
                            }
                            if (inst.isPaid) {
                                StatusBadge(label = s.completed, containerColor = fmaColors.incomeContainer, contentColor = fmaColors.income)
                            } else {
                                FilledTonalButton(onClick = { onMarkInstallmentPaid(inst, plan, selectedWalletId) }) {
                                    Text(s.markPaid)
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = { TextButton(onClick = { checklistPlan = null }) { Text(s.close) } }
        )
    }

    if (showCalculator) {
        var type by remember { mutableStateOf(DepositType.DPS) }
        var amountText by remember { mutableStateOf("5000") }
        var rateText by remember { mutableStateOf("8.5") }
        var tenureText by remember { mutableStateOf("24") }

        val amtPoisha = CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L
        val dummyPlan = DepositPlanEntity(
            id = "calc",
            institutionName = "Calculator",
            type = type,
            principalPoisha = if (type == DepositType.FIXED_DEPOSIT) amtPoisha else 0L,
            monthlyInstallmentPoisha = if (type == DepositType.FIXED_DEPOSIT) 0L else amtPoisha,
            interestRateBps = ((rateText.toDoubleOrNull() ?: 0.0) * 100).toInt(),
            tenureMonths = (tenureText.toIntOrNull() ?: 12).coerceAtLeast(1),
            startDate = 0L,
            maturityDate = 0L
        )
        val calcEst = FinanceCalculator.calculateDepositMaturity(dummyPlan, emptyList())

        AlertDialog(
            onDismissRequest = { showCalculator = false },
            title = { Text(s.maturityCalculator) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = type == DepositType.DPS, onClick = { type = DepositType.DPS }, label = { Text("DPS") })
                        FilterChip(selected = type == DepositType.FIXED_DEPOSIT, onClick = { type = DepositType.FIXED_DEPOSIT }, label = { Text("Fixed Deposit") })
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text(if (type == DepositType.FIXED_DEPOSIT) s.principalAmount else s.monthlyInstallment) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { rateText = it },
                            label = { Text(s.interestRatePct) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = tenureText,
                            onValueChange = { tenureText = it },
                            label = { Text(s.tenureMonths) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider()
                    Text("${s.expectedReturn}: ${CurrencyFormatter.formatPoisha(calcEst.estimatedProfitPoisha, sym, false)}", color = fmaColors.income)
                    Text("${s.estimatedMaturityValue}: ${CurrencyFormatter.formatPoisha(calcEst.estimatedMaturityPoisha, sym, false)}", fontWeight = FontWeight.Bold, color = fmaColors.savings)
                }
            },
            confirmButton = { TextButton(onClick = { showCalculator = false }) { Text(s.close) } }
        )
    }
}
