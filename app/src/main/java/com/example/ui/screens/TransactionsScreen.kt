package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import com.example.core.AppLanguage
import com.example.core.CurrencyFormatter
import com.example.core.DateTimeUtils
import com.example.core.LocalStrings
import com.example.data.local.*
import com.example.ui.components.*
import com.example.ui.theme.LocalFmaColors

enum class TxSortOrder { NEWEST, OLDEST, HIGHEST, LOWEST }

@Composable
fun TransactionsScreen(
    state: com.example.ui.viewmodel.DashboardUiState,
    onSearchChange: (String) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDuplicateTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onAddTransaction: () -> Unit,
    onSaveRecurring: (
        existingId: String?,
        title: String,
        type: TransactionType,
        amountPoisha: Long,
        categoryId: String?,
        walletId: String,
        frequency: RecurrenceFrequency,
        nextDueDate: Long,
        notes: String
    ) -> Unit,
    onUpdateRecurringStatus: (RecurringTransactionEntity, RecurrenceStatus) -> Unit,
    onDeleteRecurring: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    var showRecurringTab by remember { mutableStateOf(false) }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var walletFilterId by remember { mutableStateOf<String?>(null) }
    var categoryFilterId by remember { mutableStateOf<String?>(null) }
    var sortOrder by remember { mutableStateOf(TxSortOrder.NEWEST) }

    var detailTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var showAddRecurring by remember { mutableStateOf(false) }

    val walletMap = remember(state.wallets) { state.wallets.associateBy { it.id } }
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode

    val displayedTransactions = remember(
        state.transactions, state.searchQuery, typeFilter, walletFilterId, categoryFilterId, sortOrder
    ) {
        state.transactions
            .filter { tx ->
                val matchesSearch = state.searchQuery.isBlank() ||
                    tx.description.contains(state.searchQuery, ignoreCase = true) ||
                    tx.notes.contains(state.searchQuery, ignoreCase = true) ||
                    tx.tags.contains(state.searchQuery, ignoreCase = true) ||
                    (tx.referenceId?.contains(state.searchQuery, ignoreCase = true) == true)
                val matchesType = typeFilter == null || tx.type == typeFilter
                val matchesWallet = walletFilterId == null || tx.walletId == walletFilterId || tx.targetWalletId == walletFilterId
                val matchesCat = categoryFilterId == null || tx.categoryId == categoryFilterId
                matchesSearch && matchesType && matchesWallet && matchesCat
            }
            .let { list ->
                when (sortOrder) {
                    TxSortOrder.NEWEST -> list.sortedByDescending { it.timestamp }
                    TxSortOrder.OLDEST -> list.sortedBy { it.timestamp }
                    TxSortOrder.HIGHEST -> list.sortedByDescending { it.amountPoisha }
                    TxSortOrder.LOWEST -> list.sortedBy { it.amountPoisha }
                }
            }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Sub-tab toggle: Ledger vs Recurring
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !showRecurringTab,
                onClick = { showRecurringTab = false },
                label = { Text(s.navTransactions) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = showRecurringTab,
                onClick = { showRecurringTab = true },
                label = { Text(s.recurringTransactions) },
                modifier = Modifier.weight(1f)
            )
        }

        if (!showRecurringTab) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(s.search) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = s.search) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = s.close)
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("tx_search_field")
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(selected = typeFilter == null, onClick = { typeFilter = null }, label = { Text(s.all) })
                }
                item {
                    FilterChip(selected = typeFilter == TransactionType.EXPENSE, onClick = { typeFilter = TransactionType.EXPENSE }, label = { Text(s.expense) })
                }
                item {
                    FilterChip(selected = typeFilter == TransactionType.INCOME, onClick = { typeFilter = TransactionType.INCOME }, label = { Text(s.income) })
                }
                item {
                    FilterChip(selected = typeFilter == TransactionType.TRANSFER, onClick = { typeFilter = TransactionType.TRANSFER }, label = { Text(s.transfer) })
                }
                item {
                    AssistChip(
                        onClick = {
                            sortOrder = TxSortOrder.entries[(sortOrder.ordinal + 1) % TxSortOrder.entries.size]
                        },
                        label = { Text("${s.sort}: ${sortOrder.name}") },
                        leadingIcon = { Icon(Icons.Rounded.Sort, contentDescription = s.sort, modifier = Modifier.size(16.dp)) }
                    )
                }
            }

            if (state.wallets.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterChip(
                            selected = walletFilterId == null,
                            onClick = { walletFilterId = null },
                            label = { Text("${s.wallet}: ${s.all}") }
                        )
                    }
                    items(state.wallets.filter { !it.isArchived }, key = { it.id }) { w ->
                        FilterChip(
                            selected = walletFilterId == w.id,
                            onClick = { walletFilterId = if (walletFilterId == w.id) null else w.id },
                            label = { Text(w.name) }
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (displayedTransactions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.ReceiptLong,
                            title = s.noDataYet,
                            subtitle = "Add an income, expense, or internal transfer to see your ledger here.",
                            actionLabel = s.addTransaction,
                            onAction = onAddTransaction
                        )
                    }
                } else {
                    items(displayedTransactions, key = { it.id }) { tx ->
                        TransactionRowCard(
                            tx = tx,
                            walletName = walletMap[tx.walletId]?.name ?: "",
                            targetWalletName = tx.targetWalletId?.let { walletMap[it]?.name },
                            category = categoryMap[tx.categoryId],
                            currencySymbol = sym,
                            privacyMode = privacy,
                            language = state.settings.language,
                            dateFormat = state.settings.dateFormat,
                            use12Hour = state.settings.use12Hour,
                            onClick = { detailTx = tx }
                        )
                    }
                }
            }
        } else {
            // Recurring Transactions View
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Button(
                        onClick = { showAddRecurring = true },
                        modifier = Modifier.fillMaxWidth().testTag("add_recurring_btn")
                    ) {
                        Icon(Icons.Rounded.Repeat, contentDescription = s.addRecurring)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.addRecurring)
                    }
                }
                if (state.recurringItems.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.EventRepeat,
                            title = s.recurringTransactions,
                            subtitle = "Automate monthly rent, internet bills, salary, or subscriptions without duplicates."
                        )
                    }
                } else {
                    items(state.recurringItems, key = { it.id }) { rec ->
                        FmaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${rec.frequency.name} • ${s.nextDueDate}: ${DateTimeUtils.formatDate(rec.nextDueDate, state.settings.dateFormat)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AmountText(poisha = rec.amountPoisha, currencySymbol = sym, privacyMode = privacy)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusBadge(
                                    label = rec.status.name,
                                    containerColor = if (rec.status == RecurrenceStatus.ACTIVE) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (rec.status == RecurrenceStatus.ACTIVE) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                if (rec.status == RecurrenceStatus.ACTIVE) {
                                    TextButton(onClick = { onUpdateRecurringStatus(rec, RecurrenceStatus.PAUSED) }) {
                                        Text(s.pause)
                                    }
                                } else if (rec.status == RecurrenceStatus.PAUSED) {
                                    TextButton(onClick = { onUpdateRecurringStatus(rec, RecurrenceStatus.ACTIVE) }) {
                                        Text(s.resume)
                                    }
                                }
                                IconButton(onClick = { onDeleteRecurring(rec.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Transaction Detail Sheet/Dialog
    detailTx?.let { tx ->
        val cat = categoryMap[tx.categoryId]
        val catLabel = cat?.let { if (state.settings.language == AppLanguage.BN) it.nameBn else it.nameEn } ?: "-"
        AlertDialog(
            onDismissRequest = { detailTx = null },
            title = { Text(s.transactionDetails) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tx.description.ifBlank { catLabel }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    AmountText(poisha = tx.amountPoisha, currencySymbol = sym, privacyMode = privacy, style = MaterialTheme.typography.headlineSmall)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("${s.status}: ${tx.type.name}")
                    Text("${s.wallet}: ${walletMap[tx.walletId]?.name ?: "-"}")
                    if (!tx.targetWalletId.isNullOrBlank()) {
                        Text("${s.transferTo}: ${walletMap[tx.targetWalletId]?.name ?: "-"}")
                    }
                    Text("${s.category}: $catLabel")
                    Text("${s.date}: ${DateTimeUtils.formatDateTime(tx.timestamp, state.settings.dateFormat, state.settings.use12Hour)}")
                    if (tx.tags.isNotBlank()) Text("${s.tags}: ${tx.tags}")
                    if (!tx.referenceId.isNullOrBlank()) Text("Ref: ${tx.referenceId}")
                    if (tx.notes.isNotBlank()) Text("${s.notes}: ${tx.notes}")
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        onDuplicateTransaction(tx)
                        detailTx = null
                    }) { Text(s.duplicate) }
                    TextButton(onClick = {
                        onEditTransaction(tx)
                        detailTx = null
                    }) { Text(s.edit) }
                    TextButton(
                        onClick = {
                            pendingDeleteId = tx.id
                            detailTx = null
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text(s.delete) }
                }
            },
            dismissButton = {
                TextButton(onClick = { detailTx = null }) { Text(s.close) }
            }
        )
    }

    pendingDeleteId?.let { id ->
        ConfirmDeleteDialog(
            onConfirm = {
                onDeleteTransaction(id)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null }
        )
    }

    if (showAddRecurring) {
        AddRecurringDialog(
            wallets = state.wallets.filter { !it.isArchived },
            categories = state.categories,
            currencySymbol = sym,
            language = state.settings.language,
            onSave = { title, type, amt, catId, wId, freq, due, notes ->
                onSaveRecurring(null, title, type, amt, catId, wId, freq, due, notes)
                showAddRecurring = false
            },
            onDismiss = { showAddRecurring = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddRecurringDialog(
    wallets: List<WalletEntity>,
    categories: List<CategoryEntity>,
    currencySymbol: String,
    language: AppLanguage,
    onSave: (String, TransactionType, Long, String?, String, RecurrenceFrequency, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var txType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var frequency by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
    var walletId by remember { mutableStateOf(wallets.firstOrNull()?.id ?: "") }
    val cats = categories.filter {
        it.type == if (txType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
    }
    var catId by remember(txType) { mutableStateOf(cats.firstOrNull()?.id) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.addRecurring) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (wallets.isEmpty()) {
                    Text("Please create a wallet first.", color = MaterialTheme.colorScheme.error)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = txType == TransactionType.EXPENSE, onClick = { txType = TransactionType.EXPENSE }, label = { Text(s.expense) })
                        FilterChip(selected = txType == TransactionType.INCOME, onClick = { txType = TransactionType.INCOME }, label = { Text(s.income) })
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(s.description) }, singleLine = true)
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("${s.amount} ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RecurrenceFrequency.entries.forEach { freq ->
                            FilterChip(
                                selected = frequency == freq,
                                onClick = { frequency = freq },
                                label = { Text(freq.name.take(1) + freq.name.drop(1).lowercase()) }
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        wallets.take(3).forEach { w ->
                            FilterChip(selected = walletId == w.id, onClick = { walletId = w.id }, label = { Text(w.name, maxLines = 1) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.notes) }, singleLine = true)
                }
            }
        },
        confirmButton = {
            val poisha = CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L
            Button(
                onClick = {
                    val nextDue = DateTimeUtils.addDays(System.currentTimeMillis(), 1)
                    onSave(title, txType, poisha, catId, walletId, frequency, nextDue, notes)
                },
                enabled = wallets.isNotEmpty() && title.isNotBlank() && poisha > 0L
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}
