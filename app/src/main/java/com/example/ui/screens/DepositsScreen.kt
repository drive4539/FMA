package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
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
import com.example.ui.theme.*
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
    val colors = MaterialTheme.fmaColors
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode

    var showCreate by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }
    var checklistPlan by remember { mutableStateOf<DepositPlanEntity?>(null) }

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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                FMAButton(
                    text = s.addDepositPlan,
                    icon = Icons.Rounded.Add,
                    onClick = { showCreate = true },
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_deposit_plan_btn")
                )
                FMAOutlinedButton(
                    text = s.maturityCalculator,
                    icon = Icons.Rounded.Calculate,
                    onClick = { showCalculator = true }
                )
            }
        }

        item {
            FMACard(
                containerColor = colors.savingsContainer,
                borderColor = colors.savings.copy(alpha = 0.25f)
            ) {
                Text(
                    text = s.maturityDisclaimer,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primaryText
                )
            }
        }

        if (state.depositPlans.isEmpty()) {
            item {
                FMAEmptyState(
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

                FMACard(onClick = { checklistPlan = plan }, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = plan.institutionName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primaryText
                            )
                            Text(
                                text = "${plan.type.name} • ${plan.interestRateBps / 100.0}% • ${plan.tenureMonths} mo",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        StatusBadge(
                            label = if (plan.status == DepositStatus.COMPLETED) s.completed else s.active,
                            containerColor = if (plan.status == DepositStatus.COMPLETED) colors.incomeContainer else colors.savingsContainer,
                            contentColor = if (plan.status == DepositStatus.COMPLETED) colors.income else colors.savings
                        )
                    }

                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    if (est != null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Deposited", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                FMAAmountText(poisha = est.totalDepositedPoisha, currencySymbol = sym, privacyMode = privacy, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(s.expectedReturn, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                FMAAmountText(poisha = est.estimatedProfitPoisha, currencySymbol = sym, privacyMode = privacy, color = colors.income, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(s.estimatedMaturityValue, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                FMAAmountText(poisha = est.estimatedMaturityPoisha, currencySymbol = sym, privacyMode = privacy, color = colors.savings, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(FmaSpacing.sm))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${s.installmentChecklist}: $paidCount / ${planInst.size}  •  ${s.maturityDate}: ${DateTimeUtils.formatDate(plan.maturityDate, state.settings.dateFormat)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDeletePlan(plan.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, tint = colors.expense)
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
        val amtPoisha = CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L
        val bps = ((rateText.toDoubleOrNull() ?: 0.0) * 100).toInt()
        val tenure = tenureText.toIntOrNull() ?: 12

        FMABottomSheet(title = s.addDepositPlan, onDismiss = { showCreate = false }) {
            FMAInputField(value = inst, onValueChange = { inst = it }, label = s.institutionName)
            FMASelectorRow(
                items = listOf(DepositType.DPS.name to "DPS", DepositType.FIXED_DEPOSIT.name to "Fixed Deposit"),
                selectedKey = type.name,
                onSelect = { type = DepositType.valueOf(it) }
            )
            FMAInputField(
                value = amountText,
                onValueChange = { amountText = it },
                label = if (type == DepositType.FIXED_DEPOSIT) "${s.principalAmount} ($sym)" else "${s.monthlyInstallment} ($sym)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                FMAInputField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = s.interestRatePct,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                FMAInputField(
                    value = tenureText,
                    onValueChange = { tenureText = it },
                    label = s.tenureMonths,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            FMAInputField(value = notes, onValueChange = { notes = it }, label = s.notes)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)) {
                FMAOutlinedButton(text = s.cancel, onClick = { showCreate = false }, modifier = Modifier.weight(1f))
                FMAButton(
                    text = s.save,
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
                    enabled = inst.isNotBlank() && amtPoisha > 0L,
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    checklistPlan?.let { plan ->
        val activeWallets = state.wallets.filter { !it.isArchived }
        var selectedWalletId by remember { mutableStateOf<String?>(activeWallets.firstOrNull()?.id) }
        val instList = state.depositInstallments.filter { it.planId == plan.id }

        FMABottomSheet(
            title = s.installmentChecklist,
            subtitle = plan.institutionName,
            onDismiss = { checklistPlan = null }
        ) {
            if (activeWallets.isNotEmpty()) {
                Text("Deduct installment from:", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
                FMASelectorRow(
                    items = listOf("" to "Track Only") + activeWallets.map { it.id to it.name },
                    selectedKey = selectedWalletId ?: "",
                    onSelect = { selectedWalletId = it.takeIf { id -> id.isNotBlank() } }
                )
            }
            FMACard {
                instList.forEachIndexed { idx, inst ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "#${inst.installmentNumber} • ${DateTimeUtils.formatDate(inst.dueDate, state.settings.dateFormat)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.primaryText
                            )
                            FMAAmountText(
                                poisha = inst.amountPoisha,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (inst.isPaid) {
                            StatusBadge(label = s.completed, containerColor = colors.incomeContainer, contentColor = colors.income)
                        } else {
                            FilledTonalButton(
                                onClick = { onMarkInstallmentPaid(inst, plan, selectedWalletId) },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = colors.accentContainer,
                                    contentColor = colors.accent
                                )
                            ) {
                                Text(s.markPaid)
                            }
                        }
                    }
                    if (idx < instList.lastIndex) HorizontalDivider(color = colors.border)
                }
            }
        }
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

        FMABottomSheet(title = s.maturityCalculator, onDismiss = { showCalculator = false }) {
            FMASelectorRow(
                items = listOf(DepositType.DPS.name to "DPS", DepositType.FIXED_DEPOSIT.name to "Fixed Deposit"),
                selectedKey = type.name,
                onSelect = { type = DepositType.valueOf(it) }
            )
            FMAInputField(
                value = amountText,
                onValueChange = { amountText = it },
                label = if (type == DepositType.FIXED_DEPOSIT) s.principalAmount else s.monthlyInstallment,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                FMAInputField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = s.interestRatePct,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                FMAInputField(
                    value = tenureText,
                    onValueChange = { tenureText = it },
                    label = s.tenureMonths,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            FMACard(containerColor = colors.elevatedSurface) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(s.expectedReturn, style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
                    FMAAmountText(poisha = calcEst.estimatedProfitPoisha, currencySymbol = sym, privacyMode = false, color = colors.income, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(s.estimatedMaturityValue, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, fontWeight = FontWeight.SemiBold)
                    FMAAmountText(poisha = calcEst.estimatedMaturityPoisha, currencySymbol = sym, privacyMode = false, color = colors.savings, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}
