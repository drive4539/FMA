package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.example.core.LocalStrings
import com.example.data.local.*
import com.example.domain.FinanceCalculator
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.DashboardUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletsScreen(
    state: DashboardUiState,
    onSaveWallet: (
        existingId: String?,
        name: String,
        type: WalletType,
        maskedNumber: String,
        openingBalancePoisha: Long,
        creditLimitPoisha: Long,
        billingCycleDay: Int,
        paymentDueDay: Int,
        colorHex: Long,
        notes: String
    ) -> Unit,
    onToggleArchive: (WalletEntity) -> Unit,
    onAdjustBalance: (WalletEntity, Long, String) -> Unit,
    onOpenTransfer: () -> Unit,
    onOpenCardPayment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode

    var showArchived by remember { mutableStateOf(false) }
    var editingWallet by remember { mutableStateOf<WalletEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var adjustingWallet by remember { mutableStateOf<WalletEntity?>(null) }
    var detailWallet by remember { mutableStateOf<WalletEntity?>(null) }

    val displayedWallets = remember(state.wallets, showArchived) {
        if (showArchived) state.wallets else state.wallets.filter { !it.isArchived }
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
        // Total Wallet Assets Banner
        item {
            FMACard(containerColor = colors.navySurface, borderColor = colors.navySurfaceElevated) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = s.totalBalance,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FMAAmountText(
                            poisha = state.netWorth.totalWalletAssetsPoisha,
                            currencySymbol = sym,
                            privacyMode = privacy,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.12f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "${displayedWallets.size} ${s.navWallets}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Action Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FMAButton(
                    text = s.createWallet,
                    icon = Icons.Rounded.Add,
                    onClick = { showCreateDialog = true },
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("create_wallet_btn")
                )
                FMAOutlinedButton(
                    text = s.transferMoney,
                    icon = Icons.Rounded.SwapHoriz,
                    onClick = onOpenTransfer
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.showArchived, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                Spacer(modifier = Modifier.width(FmaSpacing.sm))
                Switch(checked = showArchived, onCheckedChange = { showArchived = it })
            }
        }

        if (displayedWallets.isEmpty()) {
            item {
                FMAEmptyState(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = s.navWallets,
                    subtitle = "Create Cash, Bank, bKash, Nagad, Rocket, or Credit Card wallets.",
                    actionLabel = s.createWallet,
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            items(displayedWallets, key = { it.id }) { wallet ->
                val bal = state.walletBalances[wallet.id] ?: 0L
                val isCard = wallet.type == WalletType.CREDIT_CARD
                val cardStats = if (isCard) FinanceCalculator.calculateCreditCardSummary(wallet, state.transactions) else null

                FMACard(onClick = { detailWallet = wallet }, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(FmaRadius.sm))
                                .background(Color(wallet.colorHex).copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = walletTypeIcon(wallet.type),
                                contentDescription = wallet.name,
                                tint = Color(wallet.colorHex),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(FmaSpacing.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = wallet.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primaryText
                            )
                            val maskSuffix = if (wallet.maskedNumber.isNotBlank()) " •••• ${wallet.maskedNumber}" else ""
                            Text(
                                text = "${walletTypeLabel(wallet.type)}$maskSuffix",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            FMAAmountText(
                                poisha = if (isCard) (cardStats?.outstandingPoisha ?: 0L) else bal,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isCard && (cardStats?.outstandingPoisha ?: 0L) > 0L || bal < 0) colors.expense else colors.primaryText
                            )
                            if (isCard) {
                                Text(
                                    text = s.outstandingBalance,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText
                                )
                            }
                        }
                    }

                    if (isCard && cardStats != null) {
                        Spacer(modifier = Modifier.height(FmaSpacing.md))
                        val utilFrac = if (cardStats.creditLimitPoisha > 0L) {
                            (cardStats.outstandingPoisha.toFloat() / cardStats.creditLimitPoisha.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        LinearProgressIndicator(
                            progress = { utilFrac },
                            color = if (utilFrac > 0.8f) colors.expense else colors.accent,
                            trackColor = colors.elevatedSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${s.availableCredit}: ${CurrencyFormatter.formatPoisha(cardStats.availableCreditPoisha, sym, privacy)}",
                                style = MaterialTheme.typography.bodySmall.merge(TabularFigureStyle),
                                color = colors.income
                            )
                            Text(
                                text = "${s.paymentDueDay}: ${wallet.paymentDueDay}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(FmaSpacing.md))
                    HorizontalDivider(color = colors.border)
                    Spacer(modifier = Modifier.height(FmaSpacing.xs))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)
                    ) {
                        TextButton(onClick = { editingWallet = wallet }) {
                            Text(s.edit, color = colors.accent)
                        }
                        TextButton(onClick = { adjustingWallet = wallet }) {
                            Text(s.adjustBalance, color = colors.primaryText)
                        }
                        if (isCard) {
                            TextButton(onClick = onOpenCardPayment) {
                                Text(s.payCreditCard, color = colors.savings)
                            }
                        }
                        TextButton(onClick = { onToggleArchive(wallet) }) {
                            Text(if (wallet.isArchived) s.unarchiveWallet else s.archiveWallet, color = colors.secondaryText)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingWallet != null) {
        WalletEditorSheet(
            initial = editingWallet,
            currencySymbol = sym,
            onSave = { id, name, type, masked, opening, limit, cycle, due, colorHex, notes ->
                onSaveWallet(id, name, type, masked, opening, limit, cycle, due, colorHex, notes)
                showCreateDialog = false
                editingWallet = null
            },
            onDismiss = {
                showCreateDialog = false
                editingWallet = null
            }
        )
    }

    adjustingWallet?.let { w ->
        val currentBal = state.walletBalances[w.id] ?: 0L
        var targetText by remember { mutableStateOf(CurrencyFormatter.poishaToEditableString(currentBal)) }
        var note by remember { mutableStateOf("Manual reconciliation") }
        val targetPoisha = CurrencyFormatter.parseInputToPoisha(targetText)

        FMABottomSheet(
            title = "${s.adjustBalance} — ${w.name}",
            onDismiss = { adjustingWallet = null }
        ) {
            FMAInputField(
                value = targetText,
                onValueChange = { targetText = it },
                label = "${s.currentBalance} ($sym)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                errorText = if (targetPoisha == null) s.invalidAmount else null
            )
            FMAInputField(
                value = note,
                onValueChange = { note = it },
                label = s.notes
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)
            ) {
                FMAOutlinedButton(
                    text = s.cancel,
                    onClick = { adjustingWallet = null },
                    modifier = Modifier.weight(1f)
                )
                FMAButton(
                    text = s.save,
                    onClick = {
                        if (targetPoisha != null) {
                            onAdjustBalance(w, targetPoisha, note)
                            adjustingWallet = null
                        }
                    },
                    enabled = targetPoisha != null,
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Wallet Detail Sheet
    detailWallet?.let { w ->
        val walletTxs = state.transactions.filter { it.walletId == w.id || it.targetWalletId == w.id }
        val wIncome = walletTxs.filter { it.type == TransactionType.INCOME && it.walletId == w.id }.sumOf { it.amountPoisha }
        val wExpense = walletTxs.filter { it.type == TransactionType.EXPENSE && it.walletId == w.id }.sumOf { it.amountPoisha }
        FMABottomSheet(
            title = w.name,
            subtitle = walletTypeLabel(w.type),
            onDismiss = { detailWallet = null }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)
            ) {
                FMACard(containerColor = colors.incomeContainer, modifier = Modifier.weight(1f)) {
                    Text(s.income, style = MaterialTheme.typography.labelSmall, color = colors.income)
                    Spacer(modifier = Modifier.height(2.dp))
                    FMAAmountText(
                        poisha = wIncome,
                        currencySymbol = sym,
                        privacyMode = privacy,
                        color = colors.income,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                FMACard(containerColor = colors.expenseContainer, modifier = Modifier.weight(1f)) {
                    Text(s.expense, style = MaterialTheme.typography.labelSmall, color = colors.expense)
                    Spacer(modifier = Modifier.height(2.dp))
                    FMAAmountText(
                        poisha = wExpense,
                        currencySymbol = sym,
                        privacyMode = privacy,
                        color = colors.expense,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
            if (w.notes.isNotBlank()) {
                Text("${s.notes}: ${w.notes}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            }
            Text(
                "${s.navTransactions} (${walletTxs.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.primaryText
            )
            if (walletTxs.isEmpty()) {
                Text(s.noDataYet, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            } else {
                FMACard(contentPadding = PaddingValues(FmaSpacing.md)) {
                    walletTxs.take(8).forEachIndexed { idx, tx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tx.description.ifBlank { tx.type.name },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.primaryText,
                                modifier = Modifier.weight(1f),
                                maxLines = 1
                            )
                            FMAAmountText(
                                poisha = tx.amountPoisha,
                                currencySymbol = sym,
                                privacyMode = privacy,
                                color = if (tx.type == TransactionType.INCOME) colors.income else colors.expense,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        if (idx < walletTxs.take(8).lastIndex) {
                            HorizontalDivider(color = colors.border)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalletEditorSheet(
    initial: WalletEntity?,
    currencySymbol: String,
    onSave: (String?, String, WalletType, String, Long, Long, Int, Int, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: WalletType.CASH) }
    var masked by remember { mutableStateOf(initial?.maskedNumber ?: "") }
    var openingText by remember {
        mutableStateOf(
            if (initial == null) "0"
            else if (initial.type == WalletType.CREDIT_CARD) CurrencyFormatter.poishaToEditableString(-initial.openingBalancePoisha)
            else CurrencyFormatter.poishaToEditableString(initial.openingBalancePoisha)
        )
    }
    var creditLimitText by remember {
        mutableStateOf(initial?.creditLimitPoisha?.let { CurrencyFormatter.poishaToEditableString(it) } ?: "50000")
    }
    var cycleDay by remember { mutableStateOf(initial?.billingCycleDay?.toString() ?: "1") }
    var dueDay by remember { mutableStateOf(initial?.paymentDueDay?.toString() ?: "15") }
    var selectedColorHex by remember { mutableStateOf(initial?.colorHex ?: 0xFF16A779L) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var typeExpanded by remember { mutableStateOf(false) }

    FMABottomSheet(
        title = if (initial == null) s.createWallet else s.editWallet,
        onDismiss = onDismiss
    ) {
        FMAInputField(
            value = name,
            onValueChange = { name = it },
            label = s.walletName,
            modifier = Modifier.testTag("wallet_name_input")
        )

        ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = it }) {
            OutlinedTextField(
                value = walletTypeLabel(type),
                onValueChange = {},
                readOnly = true,
                label = { Text(s.walletType) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(typeExpanded) },
                shape = RoundedCornerShape(FmaRadius.sm),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.border
                ),
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                WalletType.entries.forEach { wt ->
                    DropdownMenuItem(
                        text = { Text(walletTypeLabel(wt)) },
                        onClick = {
                            type = wt
                            typeExpanded = false
                        }
                    )
                }
            }
        }

        FMAInputField(
            value = masked,
            onValueChange = { if (it.length <= 4) masked = it },
            label = s.accountNumberMasked,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        FMAInputField(
            value = openingText,
            onValueChange = { openingText = it },
            label = if (type == WalletType.CREDIT_CARD) "${s.outstandingBalance} ($currencySymbol)" else "${s.openingBalance} ($currencySymbol)",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.testTag("wallet_opening_input")
        )

        if (type == WalletType.CREDIT_CARD) {
            FMAInputField(
                value = creditLimitText,
                onValueChange = { creditLimitText = it },
                label = "${s.creditLimit} ($currencySymbol)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                FMAInputField(
                    value = cycleDay,
                    onValueChange = { cycleDay = it },
                    label = s.billingCycleDay,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                FMAInputField(
                    value = dueDay,
                    onValueChange = { dueDay = it },
                    label = s.paymentDueDay,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
            ChartPalette.take(6).forEach { color ->
                val hex = (color.value shr 32).toLong()
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(color)
                        .clickable { selectedColorHex = hex },
                    contentAlignment = Alignment.Center
                ) {
                    if (selectedColorHex == hex) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        FMAInputField(
            value = notes,
            onValueChange = { notes = it },
            label = s.notes,
            singleLine = false,
            minLines = 2,
            maxLines = 3
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)
        ) {
            FMAOutlinedButton(text = s.cancel, onClick = onDismiss, modifier = Modifier.weight(1f))
            FMAButton(
                text = s.save,
                onClick = {
                    val rawOpening = CurrencyFormatter.parseInputToPoisha(openingText) ?: 0L
                    val opening = if (type == WalletType.CREDIT_CARD) -kotlin.math.abs(rawOpening) else rawOpening
                    val limit = if (type == WalletType.CREDIT_CARD) (CurrencyFormatter.parseInputToPoisha(creditLimitText) ?: 0L) else 0L
                    onSave(
                        initial?.id,
                        name,
                        type,
                        masked,
                        opening,
                        limit,
                        cycleDay.toIntOrNull() ?: 1,
                        dueDay.toIntOrNull() ?: 15,
                        selectedColorHex,
                        notes
                    )
                },
                enabled = name.isNotBlank(),
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                modifier = Modifier
                    .weight(1f)
                    .testTag("wallet_save_btn")
            )
        }
    }
}
