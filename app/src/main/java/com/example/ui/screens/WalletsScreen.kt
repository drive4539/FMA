package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.LocalFmaColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletsScreen(
    state: com.example.ui.viewmodel.DashboardUiState,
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
    val fmaColors = LocalFmaColors.current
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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.weight(1f).testTag("create_wallet_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = s.createWallet)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.createWallet)
                }
                FilledTonalButton(onClick = onOpenTransfer) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = s.transferMoney)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.transferMoney)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.showArchived, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.width(8.dp))
                Switch(checked = showArchived, onCheckedChange = { showArchived = it })
            }
        }

        if (displayedWallets.isEmpty()) {
            item {
                EmptyStateCard(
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

                FmaCard(onClick = { detailWallet = wallet }, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(wallet.colorHex).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = walletTypeIcon(wallet.type),
                                contentDescription = wallet.name,
                                tint = Color(wallet.colorHex)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(wallet.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            val maskSuffix = if (wallet.maskedNumber.isNotBlank()) " •••• ${wallet.maskedNumber}" else ""
                            Text(
                                text = "${walletTypeLabel(wallet.type)}$maskSuffix",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AmountText(
                            poisha = if (isCard) (cardStats?.outstandingPoisha ?: 0L) else bal,
                            currencySymbol = sym,
                            privacyMode = privacy,
                            color = if (isCard || bal < 0) fmaColors.expense else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (isCard && cardStats != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val utilFrac = if (cardStats.creditLimitPoisha > 0L) {
                            (cardStats.outstandingPoisha.toFloat() / cardStats.creditLimitPoisha.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        LinearProgressIndicator(
                            progress = { utilFrac },
                            color = if (utilFrac > 0.8f) fmaColors.expense else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${s.availableCredit}: ${CurrencyFormatter.formatPoisha(cardStats.availableCreditPoisha, sym, privacy)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = fmaColors.income
                            )
                            Text(
                                text = "Due Day ${wallet.paymentDueDay}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextButton(onClick = { editingWallet = wallet }) { Text(s.edit) }
                        TextButton(onClick = { adjustingWallet = wallet }) { Text(s.adjustBalance) }
                        if (isCard) {
                            TextButton(onClick = onOpenCardPayment) { Text(s.payCreditCard) }
                        }
                        TextButton(onClick = { onToggleArchive(wallet) }) {
                            Text(if (wallet.isArchived) s.unarchiveWallet else s.archiveWallet)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingWallet != null) {
        WalletEditorDialog(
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
        AlertDialog(
            onDismissRequest = { adjustingWallet = null },
            title = { Text("${s.adjustBalance} — ${w.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        label = { Text("${s.currentBalance} ($sym)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(s.notes) },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                val targetPoisha = CurrencyFormatter.parseInputToPoisha(targetText)
                Button(
                    onClick = {
                        if (targetPoisha != null) {
                            onAdjustBalance(w, targetPoisha, note)
                            adjustingWallet = null
                        }
                    },
                    enabled = targetPoisha != null
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { adjustingWallet = null }) { Text(s.cancel) } }
        )
    }

    // Wallet Detail & Analytics Sheet
    detailWallet?.let { w ->
        val walletTxs = state.transactions.filter { it.walletId == w.id || it.targetWalletId == w.id }
        val wIncome = walletTxs.filter { it.type == TransactionType.INCOME && it.walletId == w.id }.sumOf { it.amountPoisha }
        val wExpense = walletTxs.filter { it.type == TransactionType.EXPENSE && it.walletId == w.id }.sumOf { it.amountPoisha }
        AlertDialog(
            onDismissRequest = { detailWallet = null },
            title = { Text(w.name) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("${s.income}: ${CurrencyFormatter.formatPoisha(wIncome, sym, privacy)}", color = fmaColors.income)
                    Text("${s.expense}: ${CurrencyFormatter.formatPoisha(wExpense, sym, privacy)}", color = fmaColors.expense)
                    if (w.notes.isNotBlank()) Text("${s.notes}: ${w.notes}")
                    HorizontalDivider()
                    Text("${s.navTransactions} (${walletTxs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (walletTxs.isEmpty()) {
                        Text(s.noDataYet, style = MaterialTheme.typography.bodySmall)
                    } else {
                        walletTxs.take(8).forEach { tx ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(tx.description.ifBlank { tx.type.name }, modifier = Modifier.weight(1f), maxLines = 1)
                                AmountText(poisha = tx.amountPoisha, currencySymbol = sym, privacyMode = privacy, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { detailWallet = null }) { Text(s.close) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WalletEditorDialog(
    initial: WalletEntity?,
    currencySymbol: String,
    onSave: (String?, String, WalletType, String, Long, Long, Int, Int, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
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
    var selectedColorHex by remember { mutableStateOf(initial?.colorHex ?: 0xFF0D6E4EL) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var typeExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) s.createWallet else s.editWallet) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(s.walletName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("wallet_name_input")
                )

                ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = it }) {
                    OutlinedTextField(
                        value = walletTypeLabel(type),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(s.walletType) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(typeExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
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

                OutlinedTextField(
                    value = masked,
                    onValueChange = { if (it.length <= 4) masked = it },
                    label = { Text(s.accountNumberMasked) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = openingText,
                    onValueChange = { openingText = it },
                    label = { Text(if (type == WalletType.CREDIT_CARD) "${s.outstandingBalance} ($currencySymbol)" else "${s.openingBalance} ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("wallet_opening_input")
                )

                if (type == WalletType.CREDIT_CARD) {
                    OutlinedTextField(
                        value = creditLimitText,
                        onValueChange = { creditLimitText = it },
                        label = { Text("${s.creditLimit} ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cycleDay,
                            onValueChange = { cycleDay = it },
                            label = { Text(s.billingCycleDay) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dueDay,
                            onValueChange = { dueDay = it },
                            label = { Text(s.paymentDueDay) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChartPalette.take(6).forEach { color ->
                        val hex = (color.value shr 32).toLong()
                        Box(
                            modifier = Modifier
                                .size(28.dp)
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

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(s.notes) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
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
                modifier = Modifier.testTag("wallet_save_btn")
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}
