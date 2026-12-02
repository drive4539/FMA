package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.CurrencyFormatter
import com.example.core.DateTimeUtils
import com.example.core.LocalStrings
import com.example.data.local.*
import com.example.ui.theme.MonoFontFamily
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickEntrySheet(
    quickActions: List<QuickActionEntity>,
    wallets: List<WalletEntity>,
    categories: List<CategoryEntity>,
    currencySymbol: String,
    language: AppLanguage,
    onQuickActionTap: (QuickActionEntity, String) -> Unit,
    onSaveCalculatorExpense: (amountPoisha: Long, walletId: String, categoryId: String, description: String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val haptic = LocalHapticFeedback.current
    val activeWallets = wallets.filter { !it.isArchived }
    var selectedWalletId by remember(activeWallets) { mutableStateOf(activeWallets.firstOrNull()?.id ?: "") }
    val expenseCats = categories.filter { it.type == CategoryType.EXPENSE }
    var selectedCatId by remember(expenseCats) { mutableStateOf(expenseCats.firstOrNull()?.id ?: "cat_exp_food") }
    var showCalc by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(s.quickEntry, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(s.tapToRecord, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilterChip(
                    selected = showCalc,
                    onClick = { showCalc = !showCalc },
                    label = { Text(s.quickCalculator) },
                    leadingIcon = { Icon(Icons.Rounded.Calculate, contentDescription = s.quickCalculator, modifier = Modifier.size(18.dp)) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (activeWallets.isEmpty()) {
                Text(
                    text = "Create a wallet first in the Wallets tab to record quick expenses.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                return@ModalBottomSheet
            }

            // Wallet selector pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activeWallets.take(4).forEach { wallet ->
                    FilterChip(
                        selected = wallet.id == selectedWalletId,
                        onClick = { selectedWalletId = wallet.id },
                        label = { Text(wallet.name, maxLines = 1) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!showCalc) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.heightIn(max = 260.dp)
                ) {
                    items(quickActions, key = { it.id }) { qa ->
                        val title = if (language == AppLanguage.BN) qa.labelBn else qa.labelEn
                        FmaCard(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onQuickActionTap(qa, selectedWalletId)
                                onDismiss()
                            },
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = CurrencyFormatter.formatPoisha(qa.amountPoisha, currencySymbol),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(MaterialTheme.shapes.small)
                                        .background(Color(qa.colorHex).copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = categoryIconForKey(qa.iconKey),
                                        contentDescription = title,
                                        tint = Color(qa.colorHex),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                var expr by remember { mutableStateOf("") }
                var calcDesc by remember { mutableStateOf("") }
                val evaluated = remember(expr) { evalSimpleMath(expr) }

                OutlinedTextField(
                    value = calcDesc,
                    onValueChange = { calcDesc = it },
                    label = { Text(s.description) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    expenseCats.take(4).forEach { cat ->
                        FilterChip(
                            selected = selectedCatId == cat.id,
                            onClick = { selectedCatId = cat.id },
                            label = { Text(if (language == AppLanguage.BN) cat.nameBn else cat.nameEn, maxLines = 1) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.End) {
                        Text(expr.ifBlank { "0" }, style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily))
                        Text(
                            text = "= ${currencySymbol}${String.format("%.2f", evaluated ?: 0.0)}",
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                val calcRows = listOf(
                    listOf("7", "8", "9", "/"),
                    listOf("4", "5", "6", "*"),
                    listOf("1", "2", "3", "-"),
                    listOf("C", "0", ".", "+")
                )
                calcRows.forEach { r ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        r.forEach { k ->
                            FilledTonalButton(
                                onClick = {
                                    if (k == "C") expr = "" else expr += k
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(k, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        val valTaka = evaluated ?: 0.0
                        if (valTaka > 0.0) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSaveCalculatorExpense(
                                (valTaka * 100.0).roundToLong(),
                                selectedWalletId,
                                selectedCatId,
                                calcDesc.ifBlank { "Quick Calc Expense" }
                            )
                            onDismiss()
                        }
                    },
                    enabled = (evaluated ?: 0.0) > 0.0,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(s.save)
                }
            }
        }
    }
}

private fun evalSimpleMath(expr: String): Double? {
    val clean = expr.trim()
    if (clean.isEmpty()) return null
    return try {
        val tokens = Regex("([0-9]+\\.?[0-9]*|[+\\-*/])").findAll(clean).map { it.value }.toList()
        if (tokens.isEmpty()) return null
        val nums = mutableListOf<Double>()
        val ops = mutableListOf<String>()
        var i = 0
        nums.add(tokens[i++].toDoubleOrNull() ?: return null)
        while (i + 1 < tokens.size) {
            val op = tokens[i++]
            val rhs = tokens[i++].toDoubleOrNull() ?: return null
            if (op == "*" || op == "/") {
                val lhs = nums.removeAt(nums.lastIndex)
                nums.add(if (op == "*") lhs * rhs else if (rhs != 0.0) lhs / rhs else return null)
            } else {
                ops.add(op)
                nums.add(rhs)
            }
        }
        var acc = nums[0]
        for (j in ops.indices) {
            acc = if (ops[j] == "+") acc + nums[j + 1] else acc - nums[j + 1]
        }
        acc
    } catch (_: Exception) {
        null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorDialog(
    initialTx: TransactionEntity? = null,
    initialType: TransactionType = TransactionType.EXPENSE,
    wallets: List<WalletEntity>,
    categories: List<CategoryEntity>,
    language: AppLanguage,
    currencySymbol: String,
    onSave: (
        existingId: String?,
        type: TransactionType,
        amountPoisha: Long,
        walletId: String,
        targetWalletId: String?,
        categoryId: String?,
        timestamp: Long,
        description: String,
        notes: String,
        tags: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val activeWallets = wallets.filter { !it.isArchived }

    var txType by remember { mutableStateOf(initialTx?.type ?: initialType) }
    var amountText by remember {
        mutableStateOf(initialTx?.let { CurrencyFormatter.poishaToEditableString(it.amountPoisha) } ?: "")
    }
    var walletId by remember { mutableStateOf(initialTx?.walletId ?: activeWallets.firstOrNull()?.id ?: "") }
    var targetWalletId by remember {
        mutableStateOf(
            initialTx?.targetWalletId
                ?: activeWallets.firstOrNull { it.id != walletId }?.id
                ?: ""
        )
    }
    val filteredCats = remember(categories, txType) {
        when (txType) {
            TransactionType.INCOME -> categories.filter { it.type == CategoryType.INCOME }
            TransactionType.EXPENSE -> categories.filter { it.type == CategoryType.EXPENSE }
            else -> emptyList()
        }
    }
    var categoryId by remember(filteredCats) {
        mutableStateOf(
            initialTx?.categoryId?.takeIf { id -> filteredCats.any { it.id == id } }
                ?: filteredCats.firstOrNull()?.id
        )
    }
    var description by remember { mutableStateOf(initialTx?.description ?: "") }
    var notes by remember { mutableStateOf(initialTx?.notes ?: "") }
    var tags by remember { mutableStateOf(initialTx?.tags ?: "") }
    var timestamp by remember { mutableStateOf(initialTx?.timestamp ?: System.currentTimeMillis()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialTx == null) s.addTransaction else s.edit) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeWallets.isEmpty()) {
                    Text(
                        text = "Please create a wallet first.",
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    val types = listOf(
                        TransactionType.EXPENSE to s.expense,
                        TransactionType.INCOME to s.income,
                        TransactionType.TRANSFER to s.transfer,
                        TransactionType.CREDIT_PAYMENT to s.creditPayment
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        types.take(3).forEach { (t, label) ->
                            FilterChip(
                                selected = txType == t,
                                onClick = { txType = t },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    FilterChip(
                        selected = txType == TransactionType.CREDIT_PAYMENT,
                        onClick = { txType = TransactionType.CREDIT_PAYMENT },
                        label = { Text(s.creditPayment) }
                    )

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("${s.amount} ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
                    )

                    // Source wallet
                    var walletExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = walletExpanded, onExpandedChange = { walletExpanded = it }) {
                        OutlinedTextField(
                            value = activeWallets.firstOrNull { it.id == walletId }?.name ?: s.wallet,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(if (txType == TransactionType.TRANSFER || txType == TransactionType.CREDIT_PAYMENT) s.transferFrom else s.wallet) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(walletExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = walletExpanded, onDismissRequest = { walletExpanded = false }) {
                            activeWallets.forEach { w ->
                                DropdownMenuItem(
                                    text = { Text(w.name) },
                                    onClick = {
                                        walletId = w.id
                                        walletExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (txType == TransactionType.TRANSFER || txType == TransactionType.CREDIT_PAYMENT) {
                        var targetExpanded by remember { mutableStateOf(false) }
                        val candidates = if (txType == TransactionType.CREDIT_PAYMENT) {
                            activeWallets.filter { it.type == WalletType.CREDIT_CARD && it.id != walletId }
                                .ifEmpty { activeWallets.filter { it.id != walletId } }
                        } else {
                            activeWallets.filter { it.id != walletId }
                        }
                        ExposedDropdownMenuBox(expanded = targetExpanded, onExpandedChange = { targetExpanded = it }) {
                            OutlinedTextField(
                                value = candidates.firstOrNull { it.id == targetWalletId }?.name ?: s.transferTo,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(s.transferTo) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(targetExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = targetExpanded, onDismissRequest = { targetExpanded = false }) {
                                candidates.forEach { w ->
                                    DropdownMenuItem(
                                        text = { Text(w.name) },
                                        onClick = {
                                            targetWalletId = w.id
                                            targetExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        Text(
                            text = s.transferNoteInternal,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (filteredCats.isNotEmpty()) {
                        var catExpanded by remember { mutableStateOf(false) }
                        val selectedCat = filteredCats.firstOrNull { it.id == categoryId } ?: filteredCats.first()
                        ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                            OutlinedTextField(
                                value = if (language == AppLanguage.BN) selectedCat.nameBn else selectedCat.nameEn,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(s.category) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(catExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                                filteredCats.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text(if (language == AppLanguage.BN) c.nameBn else c.nameEn) },
                                        onClick = {
                                            categoryId = c.id
                                            catExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(s.description) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("tx_description_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = { timestamp = System.currentTimeMillis() },
                            label = { Text(s.filterToday) }
                        )
                        AssistChip(
                            onClick = { timestamp = DateTimeUtils.addDays(System.currentTimeMillis(), -1) },
                            label = { Text("Yesterday") }
                        )
                    }
                    Text(
                        text = DateTimeUtils.formatDateTime(timestamp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = tags,
                        onValueChange = { tags = it },
                        label = { Text("${s.tags} (${s.optional})") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("${s.notes} (${s.optional})") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            val parsedPoisha = CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L
            val validTransfer = (txType != TransactionType.TRANSFER && txType != TransactionType.CREDIT_PAYMENT) ||
                (targetWalletId.isNotBlank() && targetWalletId != walletId)
            Button(
                onClick = {
                    onSave(
                        initialTx?.id,
                        txType,
                        parsedPoisha,
                        walletId,
                        targetWalletId.takeIf { it.isNotBlank() },
                        categoryId,
                        timestamp,
                        description.ifBlank { s.transactionDetails },
                        notes,
                        tags
                    )
                    onDismiss()
                },
                enabled = activeWallets.isNotEmpty() && parsedPoisha > 0L && walletId.isNotBlank() && validTransfer,
                modifier = Modifier.testTag("tx_save_btn")
            ) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
