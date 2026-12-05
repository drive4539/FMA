package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.CurrencyFormatter
import com.example.core.DateRangeFilter
import com.example.core.DateTimeUtils
import com.example.core.LocalStrings
import com.example.data.local.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.DashboardUiState

enum class TxSortOrder { NEWEST, OLDEST, HIGHEST, LOWEST }

@Composable
fun TransactionsScreen(
    state: DashboardUiState,
    onSearchChange: (String) -> Unit,
    onSelectDateFilter: (DateRangeFilter, Long?, Long?) -> Unit = { _, _, _ -> },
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
    val colors = MaterialTheme.fmaColors
    val isBn = state.settings.language == AppLanguage.BN
    var showRecurringTab by remember { mutableStateOf(false) }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var walletFilterId by remember { mutableStateOf<String?>(null) }
    var applyDateFilter by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(TxSortOrder.NEWEST) }
    var showCustomRangeSheet by remember { mutableStateOf(false) }

    var detailTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var showAddRecurring by remember { mutableStateOf(false) }

    val walletMap = remember(state.wallets) { state.wallets.associateBy { it.id } }
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val sym = state.settings.currencySymbol
    val privacy = state.settings.privacyMode

    val sourceList = remember(state.transactions, state.filteredTransactions, applyDateFilter) {
        if (applyDateFilter) state.filteredTransactions else state.transactions
    }

    val displayedTransactions = remember(
        sourceList, state.searchQuery, typeFilter, walletFilterId, sortOrder
    ) {
        sourceList
            .filter { tx ->
                val matchesSearch = state.searchQuery.isBlank() ||
                    tx.description.contains(state.searchQuery, ignoreCase = true) ||
                    tx.notes.contains(state.searchQuery, ignoreCase = true) ||
                    tx.tags.contains(state.searchQuery, ignoreCase = true) ||
                    (tx.referenceId?.contains(state.searchQuery, ignoreCase = true) == true)
                val matchesType = typeFilter == null || tx.type == typeFilter
                val matchesWallet = walletFilterId == null || tx.walletId == walletFilterId || tx.targetWalletId == walletFilterId
                matchesSearch && matchesType && matchesWallet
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

    val groupedByDate = remember(displayedTransactions, sortOrder, state.settings.timeZoneId) {
        if (sortOrder == TxSortOrder.NEWEST || sortOrder == TxSortOrder.OLDEST) {
            displayedTransactions.groupBy { tx ->
                DateTimeUtils.startOfDayMillis(tx.timestamp, state.settings.timeZoneId)
            }
        } else {
            emptyMap()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Segmented Sub-Tab Toggle: Activity vs Recurring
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
                SegmentedTabPill(
                    label = s.navActivity,
                    selected = !showRecurringTab,
                    onClick = { showRecurringTab = false },
                    modifier = Modifier.weight(1f)
                )
                SegmentedTabPill(
                    label = s.recurringTransactions,
                    selected = showRecurringTab,
                    onClick = { showRecurringTab = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (!showRecurringTab) {
            FMAInputField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                label = s.search,
                placeholder = s.searchTransactionsHint,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = s.search, tint = colors.secondaryText) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = s.close, tint = colors.secondaryText)
                        }
                    }
                },
                modifier = Modifier
                    .padding(horizontal = FmaSpacing.screenHorizontal)
                    .testTag("tx_search_field")
            )

            Spacer(modifier = Modifier.height(FmaSpacing.sm))

            // Type + Date + Sort Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = FmaSpacing.screenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)
            ) {
                item {
                    TxFilterChip(
                        selected = typeFilter == null,
                        onClick = { typeFilter = null },
                        label = s.all
                    )
                }
                item {
                    TxFilterChip(
                        selected = typeFilter == TransactionType.EXPENSE,
                        onClick = { typeFilter = TransactionType.EXPENSE },
                        label = s.expense
                    )
                }
                item {
                    TxFilterChip(
                        selected = typeFilter == TransactionType.INCOME,
                        onClick = { typeFilter = TransactionType.INCOME },
                        label = s.income
                    )
                }
                item {
                    TxFilterChip(
                        selected = typeFilter == TransactionType.TRANSFER,
                        onClick = { typeFilter = TransactionType.TRANSFER },
                        label = s.transfer
                    )
                }
                item {
                    val periodText = when (state.dateFilter) {
                        DateRangeFilter.TODAY -> s.filterToday
                        DateRangeFilter.THIS_WEEK -> s.filterThisWeek
                        DateRangeFilter.THIS_MONTH -> s.filterThisMonth
                        DateRangeFilter.LAST_MONTH -> s.filterLastMonth
                        DateRangeFilter.THIS_YEAR -> s.filterThisYear
                        DateRangeFilter.CUSTOM -> s.filterCustom
                    }
                    TxFilterChip(
                        selected = applyDateFilter,
                        onClick = {
                            if (!applyDateFilter) applyDateFilter = true else showCustomRangeSheet = true
                        },
                        label = if (applyDateFilter) periodText else s.date
                    )
                }
                if (applyDateFilter) {
                    item {
                        AssistChip(
                            onClick = { applyDateFilter = false },
                            label = { Text(s.all) },
                            shape = CircleShape
                        )
                    }
                }
                item {
                    AssistChip(
                        onClick = {
                            sortOrder = TxSortOrder.entries[(sortOrder.ordinal + 1) % TxSortOrder.entries.size]
                        },
                        label = { Text("${s.sort}: ${sortOrder.name.lowercase().replaceFirstChar { it.uppercase() }}") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Sort, contentDescription = s.sort, modifier = Modifier.size(16.dp))
                        },
                        shape = CircleShape
                    )
                }
            }

            if (state.wallets.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = FmaSpacing.screenHorizontal, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(FmaSpacing.xs)
                ) {
                    item {
                        TxFilterChip(
                            selected = walletFilterId == null,
                            onClick = { walletFilterId = null },
                            label = "${s.wallet}: ${s.all}"
                        )
                    }
                    items(state.wallets.filter { !it.isArchived }, key = { it.id }) { w ->
                        TxFilterChip(
                            selected = walletFilterId == w.id,
                            onClick = { walletFilterId = if (walletFilterId == w.id) null else w.id },
                            label = w.name
                        )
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
                if (displayedTransactions.isEmpty()) {
                    item {
                        FMAEmptyState(
                            icon = Icons.Rounded.ReceiptLong,
                            title = s.noTransactionsTitle,
                            subtitle = s.noTransactionsSubtitle,
                            actionLabel = s.addTransaction,
                            onAction = onAddTransaction
                        )
                    }
                } else if (groupedByDate.isNotEmpty()) {
                    groupedByDate.forEach { (dayKey, dayTxs) ->
                        item(key = "header_$dayKey") {
                            val headerLabel = DateTimeUtils.formatDayGroupHeader(
                                dayStartMillis = dayKey,
                                todayLabel = s.todayLabel,
                                yesterdayLabel = s.yesterdayLabel,
                                timeZoneId = state.settings.timeZoneId
                            )
                            val dailyNet = dayTxs.sumOf { tx ->
                                when (tx.type) {
                                    TransactionType.INCOME -> tx.amountPoisha
                                    TransactionType.EXPENSE -> -tx.amountPoisha
                                    else -> 0L
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = headerLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.secondaryText
                                )
                                if (dailyNet != 0L) {
                                    FMAAmountText(
                                        poisha = dailyNet,
                                        currencySymbol = sym,
                                        privacyMode = privacy,
                                        showSign = true,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (dailyNet > 0L) colors.income else colors.expense
                                    )
                                }
                            }
                        }

                        item(key = "group_$dayKey") {
                            FMACard(contentPadding = PaddingValues(0.dp)) {
                                dayTxs.forEachIndexed { idx, tx ->
                                    FMATransactionItem(
                                        tx = tx,
                                        category = categoryMap[tx.categoryId],
                                        wallet = walletMap[tx.walletId],
                                        targetWallet = tx.targetWalletId?.let { walletMap[it] },
                                        isBengali = isBn,
                                        currencySymbol = sym,
                                        privacyMode = privacy,
                                        use12Hour = state.settings.use12Hour,
                                        timeZoneId = state.settings.timeZoneId,
                                        onClick = { detailTx = tx },
                                        showCardContainer = false
                                    )
                                    if (idx < dayTxs.lastIndex) {
                                        HorizontalDivider(
                                            color = colors.border,
                                            modifier = Modifier.padding(horizontal = FmaSpacing.lg)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(displayedTransactions, key = { it.id }) { tx ->
                        FMATransactionItem(
                            tx = tx,
                            category = categoryMap[tx.categoryId],
                            wallet = walletMap[tx.walletId],
                            targetWallet = tx.targetWalletId?.let { walletMap[it] },
                            isBengali = isBn,
                            currencySymbol = sym,
                            privacyMode = privacy,
                            use12Hour = state.settings.use12Hour,
                            timeZoneId = state.settings.timeZoneId,
                            onClick = { detailTx = tx }
                        )
                    }
                }
            }
        } else {
            // Recurring Transactions Tab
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
                        text = s.addRecurring,
                        icon = Icons.Rounded.Repeat,
                        onClick = { showAddRecurring = true },
                        containerColor = colors.accent,
                        contentColor = colors.onAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_recurring_btn")
                    )
                }
                if (state.recurringItems.isEmpty()) {
                    item {
                        FMAEmptyState(
                            icon = Icons.Rounded.EventRepeat,
                            title = s.recurringTransactions,
                            subtitle = "Automate monthly rent, internet bills, salary, or subscriptions without duplicates."
                        )
                    }
                } else {
                    items(state.recurringItems, key = { it.id }) { rec ->
                        FMACard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rec.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.primaryText
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${rec.frequency.name} • ${s.nextDueDate}: ${DateTimeUtils.formatDate(rec.nextDueDate, state.settings.dateFormat)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText
                                    )
                                }
                                FMAAmountText(
                                    poisha = rec.amountPoisha,
                                    currencySymbol = sym,
                                    privacyMode = privacy,
                                    color = if (rec.type == TransactionType.INCOME) colors.income else colors.expense,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Spacer(modifier = Modifier.height(FmaSpacing.md))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)
                            ) {
                                StatusBadge(
                                    label = rec.status.name,
                                    containerColor = if (rec.status == RecurrenceStatus.ACTIVE) colors.accentContainer else colors.elevatedSurface,
                                    contentColor = if (rec.status == RecurrenceStatus.ACTIVE) colors.accent else colors.secondaryText
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                if (rec.status == RecurrenceStatus.ACTIVE) {
                                    TextButton(onClick = { onUpdateRecurringStatus(rec, RecurrenceStatus.PAUSED) }) {
                                        Text(s.pause, color = colors.secondaryText)
                                    }
                                } else if (rec.status == RecurrenceStatus.PAUSED) {
                                    TextButton(onClick = { onUpdateRecurringStatus(rec, RecurrenceStatus.ACTIVE) }) {
                                        Text(s.resume, color = colors.accent)
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteRecurring(rec.id) },
                                    modifier = Modifier.size(FmaDimensions.minTouchTarget)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = s.delete,
                                        tint = colors.expense
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Transaction Detail Bottom Sheet
    detailTx?.let { tx ->
        val cat = categoryMap[tx.categoryId]
        val catLabel = cat?.let { if (isBn) it.nameBn else it.nameEn } ?: "-"
        val amtColor = when (tx.type) {
            TransactionType.INCOME -> colors.income
            TransactionType.EXPENSE -> colors.expense
            else -> colors.savings
        }

        FMABottomSheet(
            title = s.transactionDetails,
            onDismiss = { detailTx = null }
        ) {
            FMACard(containerColor = colors.elevatedSurface) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tx.description.ifBlank { catLabel },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.primaryText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        StatusBadge(
                            label = tx.type.name.replace("_", " "),
                            containerColor = amtColor.copy(alpha = 0.14f),
                            contentColor = amtColor
                        )
                    }
                    FMAAmountText(
                        poisha = tx.amountPoisha,
                        currencySymbol = sym,
                        privacyMode = privacy,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = amtColor
                    )
                }
            }

            FMACard {
                DetailRow(label = s.wallet, value = walletMap[tx.walletId]?.name ?: "-")
                if (!tx.targetWalletId.isNullOrBlank()) {
                    HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                    DetailRow(label = s.transferTo, value = walletMap[tx.targetWalletId]?.name ?: "-")
                }
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                DetailRow(label = s.category, value = catLabel)
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                DetailRow(
                    label = s.date,
                    value = DateTimeUtils.formatDateTime(
                        tx.timestamp,
                        state.settings.dateFormat,
                        state.settings.use12Hour,
                        state.settings.timeZoneId
                    )
                )
                if (tx.tags.isNotBlank()) {
                    HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                    DetailRow(label = s.tags, value = tx.tags)
                }
                if (!tx.referenceId.isNullOrBlank()) {
                    HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                    DetailRow(label = "Ref", value = tx.referenceId)
                }
                if (tx.notes.isNotBlank()) {
                    HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                    DetailRow(label = s.notes, value = tx.notes)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)
            ) {
                FMAOutlinedButton(
                    text = s.duplicate,
                    onClick = {
                        onDuplicateTransaction(tx)
                        detailTx = null
                    },
                    modifier = Modifier.weight(1f)
                )
                FMAButton(
                    text = s.edit,
                    onClick = {
                        onEditTransaction(tx)
                        detailTx = null
                    },
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier.weight(1f)
                )
            }
            FMAOutlinedButton(
                text = s.delete,
                icon = Icons.Rounded.DeleteOutline,
                contentColor = colors.expense,
                onClick = {
                    pendingDeleteId = tx.id
                    detailTx = null
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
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

    if (showCustomRangeSheet) {
        CustomDateRangeDialog(
            onApply = { startMs, endMs ->
                onSelectDateFilter(DateRangeFilter.CUSTOM, startMs, endMs)
                applyDateFilter = true
                showCustomRangeSheet = false
            },
            onDismiss = { showCustomRangeSheet = false }
        )
    }

    if (showAddRecurring) {
        AddRecurringSheet(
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

@Composable
private fun SegmentedTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.fmaColors
    Surface(
        onClick = onClick,
        color = if (selected) colors.surface else Color.Transparent,
        shape = RoundedCornerShape(FmaRadius.sm),
        shadowElevation = if (selected && !colors.isDark) 1.dp else 0.dp,
        modifier = modifier.heightIn(min = 40.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) colors.primaryText else colors.secondaryText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TxFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String
) {
    val colors = MaterialTheme.fmaColors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = if (colors.isDark) colors.accent else MaterialTheme.colorScheme.primary,
            selectedLabelColor = if (colors.isDark) colors.onAccent else MaterialTheme.colorScheme.onPrimary,
            containerColor = colors.surface,
            labelColor = colors.secondaryText
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.border,
            selectedBorderColor = Color.Transparent
        )
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    val colors = MaterialTheme.fmaColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText,
            modifier = Modifier.padding(end = FmaSpacing.md)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = colors.primaryText
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddRecurringSheet(
    wallets: List<WalletEntity>,
    categories: List<CategoryEntity>,
    currencySymbol: String,
    language: AppLanguage,
    onSave: (String, TransactionType, Long, String?, String, RecurrenceFrequency, Long, String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val colors = MaterialTheme.fmaColors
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
    var attempted by remember { mutableStateOf(false) }

    val poisha = CurrencyFormatter.parseInputToPoisha(amountText) ?: 0L

    FMABottomSheet(
        title = s.addRecurring,
        onDismiss = onDismiss
    ) {
        if (wallets.isEmpty()) {
            FMAErrorState(message = s.selectWalletPrompt)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                TxFilterChip(selected = txType == TransactionType.EXPENSE, onClick = { txType = TransactionType.EXPENSE }, label = s.expense)
                TxFilterChip(selected = txType == TransactionType.INCOME, onClick = { txType = TransactionType.INCOME }, label = s.income)
            }
            FMAInputField(
                value = title,
                onValueChange = { title = it },
                label = s.description,
                errorText = if (attempted && title.isBlank()) s.requiredField else null
            )
            FMAInputField(
                value = amountText,
                onValueChange = { amountText = it },
                label = "${s.amount} ($currencySymbol)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                errorText = if (attempted && poisha <= 0L) s.invalidAmount else null
            )
            Text(s.status, style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                RecurrenceFrequency.entries.forEach { freq ->
                    TxFilterChip(
                        selected = frequency == freq,
                        onClick = { frequency = freq },
                        label = freq.name.take(1) + freq.name.drop(1).lowercase()
                    )
                }
            }
            Text(s.wallet, style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                wallets.take(4).forEach { w ->
                    TxFilterChip(selected = walletId == w.id, onClick = { walletId = w.id }, label = w.name)
                }
            }
            if (cats.isNotEmpty()) {
                Text(s.category, style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(FmaSpacing.sm)) {
                    cats.take(6).forEach { c ->
                        val cLabel = if (language == AppLanguage.BN) c.nameBn else c.nameEn
                        TxFilterChip(selected = catId == c.id, onClick = { catId = c.id }, label = cLabel)
                    }
                }
            }
            FMAInputField(
                value = notes,
                onValueChange = { notes = it },
                label = "${s.notes} (${s.optional})"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FmaSpacing.md)
            ) {
                FMAOutlinedButton(text = s.cancel, onClick = onDismiss, modifier = Modifier.weight(1f))
                FMAButton(
                    text = s.save,
                    onClick = {
                        attempted = true
                        if (title.isNotBlank() && poisha > 0L) {
                            val nextDue = DateTimeUtils.addDays(System.currentTimeMillis(), 1)
                            onSave(title, txType, poisha, catId, walletId, frequency, nextDue, notes)
                        }
                    },
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
