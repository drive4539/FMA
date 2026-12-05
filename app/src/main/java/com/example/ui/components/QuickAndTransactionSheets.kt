package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import com.example.ui.theme.*
import kotlin.math.roundToLong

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
    val colors = MaterialTheme.fmaColors
    val haptic = LocalHapticFeedback.current
    val activeWallets = wallets.filter { !it.isArchived }
    var selectedWalletId by remember(activeWallets) { mutableStateOf(activeWallets.firstOrNull()?.id ?: "") }
    val expenseCats = categories.filter { it.type == CategoryType.EXPENSE }
    var selectedCatId by remember(expenseCats) { mutableStateOf(expenseCats.firstOrNull()?.id ?: "cat_exp_food") }
    var showCalc by remember { mutableStateOf(false) }

    FMABottomSheet(
        title = s.quickEntry,
        subtitle = s.tapToRecord,
        onDismiss = onDismiss,
        scrollable = showCalc
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = s.wallet,
                style = MaterialTheme.typography.labelMedium,
                color = colors.secondaryText
            )
            FilterChip(
                selected = showCalc,
                onClick = { showCalc = !showCalc },
                label = { Text(s.quickCalculator) },
                leadingIcon = {
                    Icon(Icons.Rounded.Calculate, contentDescription = s.quickCalculator, modifier = Modifier.size(18.dp))
                },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.accentContainer,
                    selectedLabelColor = colors.accent,
                    selectedLeadingIconColor = colors.accent
                )
            )
        }

        if (activeWallets.isEmpty()) {
            FMAErrorState(message = s.selectWalletPrompt)
            return@FMABottomSheet
        }

        FMASelectorRow(
            items = activeWallets.map { it.id to it.name },
            selectedKey = selectedWalletId,
            onSelect = { selectedWalletId = it }
        )

        if (!showCalc) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FmaSpacing.md),
                modifier = Modifier.heightIn(max = 280.dp)
            ) {
                items(quickActions, key = { it.id }) { qa ->
                    val title = if (language == AppLanguage.BN) qa.labelBn else qa.labelEn
                    FMACard(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onQuickActionTap(qa, selectedWalletId)
                            onDismiss()
                        },
                        containerColor = colors.elevatedSurface,
                        contentPadding = PaddingValues(FmaSpacing.md)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.primaryText,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = CurrencyFormatter.formatPoisha(qa.amountPoisha, currencySymbol),
                                    style = MaterialTheme.typography.bodyMedium.merge(TabularFigureStyle),
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(FmaRadius.xs))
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

            FMAInputField(
                value = calcDesc,
                onValueChange = { calcDesc = it },
                label = s.description
            )
            FMASelectorRow(
                items = expenseCats.take(6).map { it.id to (if (language == AppLanguage.BN) it.nameBn else it.nameEn) },
                selectedKey = selectedCatId,
                onSelect = { selectedCatId = it }
            )
            FMACard(containerColor = colors.elevatedSurface) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    Text(
                        text = expr.ifBlank { "0" },
                        style = MaterialTheme.typography.titleMedium.merge(TabularFigureStyle),
                        color = colors.secondaryText
                    )
                    Text(
                        text = "= ${currencySymbol}${String.format("%.2f", evaluated ?: 0.0)}",
                        style = MaterialTheme.typography.headlineSmall.merge(TabularFigureStyle),
                        fontWeight = FontWeight.Bold,
                        color = colors.accent
                    )
                }
            }
            val calcRows = listOf(
                listOf("7", "8", "9", "/"),
                listOf("4", "5", "6", "*"),
                listOf("1", "2", "3", "-"),
                listOf("C", "0", ".", "+")
            )
            Column(verticalArrangement = Arrangement.spacedBy(FmaSpacing.xs)) {
                calcRows.forEach { r ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FmaSpacing.xs)
                    ) {
                        r.forEach { k ->
                            val isOp = k in listOf("/", "*", "-", "+", "C")
                            FilledTonalButton(
                                onClick = { if (k == "C") expr = "" else expr += k },
                                shape = RoundedCornerShape(FmaRadius.sm),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (isOp) colors.accentContainer else colors.elevatedSurface,
                                    contentColor = if (isOp) colors.accent else colors.primaryText
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(k, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            FMAButton(
                text = s.save,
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
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                modifier = Modifier.fillMaxWidth()
            )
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
    val colors = MaterialTheme.fmaColors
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
    var attemptedSave by remember { mutableStateOf(false) }

    val parsedPoisha = CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L
    val validTransfer = (txType != TransactionType.TRANSFER && txType != TransactionType.CREDIT_PAYMENT) ||
        (targetWalletId.isNotBlank() && targetWalletId != walletId)

    FMABottomSheet(
        title = if (initialTx == null) s.addTransaction else s.edit,
        onDismiss = onDismiss
    ) {
        if (activeWallets.isEmpty()) {
            FMAErrorState(message = s.selectWalletPrompt)
        } else {
            // 1. Transaction Type Selector Row
            FMASelectorRow(
                items = listOf(
                    TransactionType.EXPENSE.name to s.expense,
                    TransactionType.INCOME.name to s.income,
                    TransactionType.TRANSFER.name to s.transfer,
                    TransactionType.CREDIT_PAYMENT.name to s.creditPayment
                ),
                selectedKey = txType.name,
                onSelect = { txType = TransactionType.valueOf(it) }
            )

            // 2. Amount Input (Primary Focus)
            FMAInputField(
                value = amountText,
                onValueChange = { amountText = it },
                label = "${s.amount} ($currencySymbol)",
                placeholder = "0.00",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                errorText = if (attemptedSave && parsedPoisha <= 0L) s.invalidAmount else null,
                modifier = Modifier.testTag("tx_amount_input")
            )

            // 3. Source Wallet
            var walletExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = walletExpanded, onExpandedChange = { walletExpanded = it }) {
                OutlinedTextField(
                    value = activeWallets.firstOrNull { it.id == walletId }?.name ?: s.wallet,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(if (txType == TransactionType.TRANSFER || txType == TransactionType.CREDIT_PAYMENT) s.transferFrom else s.wallet) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(walletExpanded) },
                    shape = RoundedCornerShape(FmaRadius.sm),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.border
                    ),
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth()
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

            // 4. Target Wallet OR Category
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
                        shape = RoundedCornerShape(FmaRadius.sm),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border
                        ),
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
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
                    color = colors.secondaryText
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
                        shape = RoundedCornerShape(FmaRadius.sm),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.border
                        ),
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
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

            // 5. Description
            FMAInputField(
                value = description,
                onValueChange = { description = it },
                label = s.description,
                modifier = Modifier.testTag("tx_description_input")
            )

            // 6. Date Quick Selection
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                    AssistChip(
                        onClick = { timestamp = System.currentTimeMillis() },
                        label = { Text(s.todayLabel) },
                        shape = CircleShape
                    )
                    AssistChip(
                        onClick = { timestamp = DateTimeUtils.addDays(System.currentTimeMillis(), -1) },
                        label = { Text(s.yesterdayLabel) },
                        shape = CircleShape
                    )
                }
                Text(
                    text = DateTimeUtils.formatDateTime(timestamp),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.secondaryText
                )
            }

            // 7. Tags & Notes
            FMAInputField(
                value = tags,
                onValueChange = { tags = it },
                label = "${s.tags} (${s.optional})"
            )

            FMAInputField(
                value = notes,
                onValueChange = { notes = it },
                label = "${s.notes} (${s.optional})",
                singleLine = false,
                minLines = 2,
                maxLines = 3
            )

            // 8. Save & Cancel Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)
            ) {
                FMAOutlinedButton(
                    text = s.cancel,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                FMAButton(
                    text = s.save,
                    onClick = {
                        attemptedSave = true
                        if (activeWallets.isNotEmpty() && parsedPoisha > 0L && walletId.isNotBlank() && validTransfer) {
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
                        }
                    },
                    enabled = activeWallets.isNotEmpty() && parsedPoisha > 0L && walletId.isNotBlank() && validTransfer,
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tx_save_btn")
                )
            }
        }
    }
}
