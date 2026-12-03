package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.DateRangeFilter
import com.example.core.DateTimeUtils
import com.example.core.NetworkUtils
import com.example.data.ai.ParsedReceiptResult
import com.example.data.ai.ParsedSmsResult
import com.example.data.local.*
import com.example.domain.BudgetProgress
import com.example.domain.FinanceCalculator
import com.example.domain.NetWorthBreakdown
import com.example.domain.SavingsGoalSummary
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T, val duplicateReferenceDetected: Boolean = false) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class DashboardUiState(
    val settings: AppSettings = AppSettings(),
    val dateFilter: DateRangeFilter = DateRangeFilter.THIS_MONTH,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val wallets: List<WalletEntity> = emptyList(),
    val walletBalances: Map<String, Long> = emptyMap(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val filteredTransactions: List<TransactionEntity> = emptyList(),
    val quickActions: List<QuickActionEntity> = emptyList(),
    val budgetsProgress: List<BudgetProgress> = emptyList(),
    val savingsSummaries: List<SavingsGoalSummary> = emptyList(),
    val recurringItems: List<RecurringTransactionEntity> = emptyList(),
    val netWorth: NetWorthBreakdown = NetWorthBreakdown(0, 0, 0, 0, 0, 0, 0),
    val periodIncomePoisha: Long = 0L,
    val periodExpensePoisha: Long = 0L,
    val remainingMonthlyBudgetPoisha: Long = 0L,
    val searchQuery: String = "",
    val toastMessage: String? = null
)

class MainAppViewModel(application: Application) : AndroidViewModel(application) {
    private val container = FmaAppContainer.get(application)
    private val repo = container.repository
    private val settingsStore = container.settingsStore
    private val aiService = container.aiService

    private val _dateFilter = MutableStateFlow(DateRangeFilter.THIS_MONTH)
    private val _customStart = MutableStateFlow<Long?>(null)
    private val _customEnd = MutableStateFlow<Long?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _toastMessage = MutableStateFlow<String?>(null)

    private val _smsState = MutableStateFlow<AiTaskState<ParsedSmsResult>>(AiTaskState.Idle)
    val smsState: StateFlow<AiTaskState<ParsedSmsResult>> = _smsState.asStateFlow()

    private val _receiptState = MutableStateFlow<AiTaskState<ParsedReceiptResult>>(AiTaskState.Idle)
    val receiptState: StateFlow<AiTaskState<ParsedReceiptResult>> = _receiptState.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureDefaultsSeeded()
            val settings = settingsStore.settingsFlow.first()
            repo.processDueRecurringTransactions(settings.notificationsEnabled)
        }
    }

    private val baseDataFlow = combine(
        settingsStore.settingsFlow,
        repo.walletsFlow,
        repo.categoriesFlow,
        repo.transactionsFlow,
        repo.quickActionsFlow
    ) { settings, wallets, categories, txs, quickActions ->
        Quintuple(settings, wallets, categories, txs, quickActions)
    }

    private val planningDataFlow = combine(
        repo.budgetsFlow,
        repo.loansFlow,
        repo.loanPaymentsFlow,
        repo.savingsGoalsFlow,
        repo.savingsContributionsFlow
    ) { budgets, loans, loanPayments, goals, contribs ->
        Quintuple(budgets, loans, loanPayments, goals, contribs)
    }

    private val extraDataFlow = combine(
        repo.depositPlansFlow,
        repo.depositInstallmentsFlow,
        repo.recurringFlow,
        _dateFilter,
        _searchQuery
    ) { plans, installments, recurring, filter, query ->
        Quintuple(plans, installments, recurring, filter, query)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        baseDataFlow,
        planningDataFlow,
        extraDataFlow,
        _customStart,
        _customEnd
    ) { base, plan, extra, customStart, customEnd ->
        val settings = base.first
        val wallets = base.second
        val categories = base.third
        val txs = base.fourth
        val quickActions = base.fifth

        val budgets = plan.first
        val loans = plan.second
        val loanPayments = plan.third
        val goals = plan.fourth
        val contribs = plan.fifth

        val depositPlans = extra.first
        val depositInstallments = extra.second
        val recurring = extra.third
        val filter = extra.fourth
        val query = extra.fifth

        val (startMs, endMs) = DateTimeUtils.resolveRange(
            filter = filter,
            customStart = customStart,
            customEnd = customEnd,
            timeZoneId = settings.timeZoneId
        )

        val balances = wallets.associate { it.id to FinanceCalculator.calculateWalletBalancePoisha(it, txs) }
        val periodIncome = FinanceCalculator.calculateIncomeInRange(txs, startMs, endMs)
        val periodExpense = FinanceCalculator.calculateExpenseInRange(txs, startMs, endMs)
        val filteredTxs = txs.filter { it.timestamp in startMs..endMs }

        val budgetProgressList = budgets.map { FinanceCalculator.calculateBudgetProgress(it, txs) }
        val overallBudget = budgetProgressList.firstOrNull { it.budget.categoryId == null }
        val remainingBudget = overallBudget?.remainingPoisha
            ?: (budgetProgressList.sumOf { it.budget.limitPoisha } - budgetProgressList.sumOf { it.spentPoisha })

        val savingsSummaries = goals.map { FinanceCalculator.calculateSavingsSummary(it, contribs) }
        val netWorth = FinanceCalculator.calculateNetWorth(
            wallets = wallets,
            transactions = txs,
            loans = loans,
            loanPayments = loanPayments,
            goals = goals,
            contributions = contribs,
            depositPlans = depositPlans,
            depositInstallments = depositInstallments
        )

        DashboardUiState(
            settings = settings,
            dateFilter = filter,
            customStartMillis = customStart,
            customEndMillis = customEnd,
            wallets = wallets,
            walletBalances = balances,
            categories = categories,
            transactions = txs,
            filteredTransactions = filteredTxs,
            quickActions = quickActions,
            budgetsProgress = budgetProgressList,
            savingsSummaries = savingsSummaries,
            recurringItems = recurring,
            netWorth = netWorth,
            periodIncomePoisha = periodIncome,
            periodExpensePoisha = periodExpense,
            remainingMonthlyBudgetPoisha = remainingBudget,
            searchQuery = query,
            toastMessage = _toastMessage.value
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    fun setDateFilter(filter: DateRangeFilter, customStart: Long? = null, customEnd: Long? = null) {
        _dateFilter.value = filter
        if (customStart != null) _customStart.value = customStart
        if (customEnd != null) _customEnd.value = customEnd
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun togglePrivacyMode() {
        viewModelScope.launch {
            val current = uiState.value.settings.privacyMode
            settingsStore.setPrivacyMode(!current)
        }
    }

    // Wallets
    fun saveWallet(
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
    ) {
        viewModelScope.launch {
            val existing = existingId?.let { id -> uiState.value.wallets.firstOrNull { it.id == id } }
            val wallet = WalletEntity(
                id = existingId ?: "w_${UUID.randomUUID()}",
                name = name.trim(),
                type = type,
                maskedNumber = maskedNumber.trim().take(4),
                openingBalancePoisha = openingBalancePoisha,
                currency = uiState.value.settings.currencyCode,
                creditLimitPoisha = creditLimitPoisha,
                billingCycleDay = billingCycleDay.coerceIn(1, 28),
                paymentDueDay = paymentDueDay.coerceIn(1, 28),
                iconKey = type.name.lowercase(),
                colorHex = colorHex,
                isArchived = existing?.isArchived ?: false,
                notes = notes.trim(),
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
            repo.upsertWallet(wallet)
        }
    }

    fun toggleArchiveWallet(wallet: WalletEntity) {
        viewModelScope.launch {
            repo.upsertWallet(wallet.copy(isArchived = !wallet.isArchived))
        }
    }

    fun adjustWalletBalance(wallet: WalletEntity, targetBalancePoisha: Long, note: String) {
        viewModelScope.launch {
            repo.adjustWalletBalance(wallet, targetBalancePoisha, uiState.value.transactions, note)
        }
    }

    // Transactions
    fun saveTransaction(
        existingId: String?,
        type: TransactionType,
        amountPoisha: Long,
        walletId: String,
        targetWalletId: String?,
        categoryId: String?,
        timestamp: Long,
        description: String,
        notes: String,
        tags: String,
        referenceId: String? = null
    ) {
        if (amountPoisha <= 0L) return
        viewModelScope.launch {
            val cleanRef = referenceId?.trim()?.takeIf { it.isNotBlank() }
            if (existingId == null && cleanRef != null && repo.hasReferenceId(cleanRef)) {
                _toastMessage.value = "Duplicate reference ID: $cleanRef"
                return@launch
            }
            val now = System.currentTimeMillis()
            val tx = TransactionEntity(
                id = existingId ?: "tx_${UUID.randomUUID()}",
                type = type,
                amountPoisha = amountPoisha,
                walletId = walletId,
                targetWalletId = if (type == TransactionType.TRANSFER || type == TransactionType.CREDIT_PAYMENT) targetWalletId else null,
                categoryId = if (type == TransactionType.TRANSFER || type == TransactionType.CREDIT_PAYMENT) null else categoryId,
                timestamp = timestamp,
                description = description.trim(),
                notes = notes.trim(),
                tags = tags.trim(),
                referenceId = cleanRef,
                createdAt = now,
                updatedAt = now
            )
            repo.upsertTransaction(tx)
        }
    }

    fun duplicateTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            repo.upsertTransaction(
                tx.copy(
                    id = "tx_${UUID.randomUUID()}",
                    timestamp = now,
                    referenceId = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            repo.deleteTransaction(id)
        }
    }

    // Quick Entry
    fun recordQuickAction(action: QuickActionEntity, fallbackWalletId: String?) {
        val targetWallet = action.walletId ?: fallbackWalletId ?: return
        viewModelScope.launch {
            val lang = uiState.value.settings.language
            val title = if (lang == com.example.core.AppLanguage.BN) action.labelBn else action.labelEn
            repo.upsertTransaction(
                TransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    type = TransactionType.EXPENSE,
                    amountPoisha = action.amountPoisha,
                    walletId = targetWallet,
                    categoryId = action.categoryId,
                    timestamp = System.currentTimeMillis(),
                    description = title,
                    notes = "Quick Entry"
                )
            )
        }
    }

    fun saveQuickAction(action: QuickActionEntity) {
        viewModelScope.launch { repo.upsertQuickAction(action) }
    }

    fun deleteQuickAction(id: String) {
        viewModelScope.launch { repo.deleteQuickAction(id) }
    }

    // Categories
    fun saveCategory(
        existingId: String?,
        nameEn: String,
        nameBn: String,
        type: CategoryType,
        parentId: String?,
        colorHex: Long
    ) {
        viewModelScope.launch {
            repo.upsertCategory(
                CategoryEntity(
                    id = existingId ?: "cat_${UUID.randomUUID()}",
                    nameEn = nameEn.trim(),
                    nameBn = nameBn.trim().ifBlank { nameEn.trim() },
                    type = type,
                    parentId = parentId,
                    iconKey = "category",
                    colorHex = colorHex,
                    isDefault = false,
                    sortOrder = 99
                )
            )
        }
    }

    fun deleteCustomCategory(id: String) {
        viewModelScope.launch { repo.deleteCustomCategory(id) }
    }

    // AI SMS Parser
    fun parseSmsWithAi(smsText: String) {
        if (smsText.isBlank()) return
        if (!NetworkUtils.isOnline(getApplication())) {
            val isBn = uiState.value.settings.language == AppLanguage.BN
            _smsState.value = AiTaskState.Error(
                if (isBn) "ইন্টারনেট সংযোগ নেই। এআই দিয়ে এসএমএস বিশ্লেষণ করতে ইন্টারনেট চালু করুন।"
                else "No internet connection. Connect to the internet to parse SMS with AI."
            )
            return
        }
        viewModelScope.launch {
            _smsState.value = AiTaskState.Loading
            val res = aiService.parseSms(
                rawSms = smsText,
                categories = uiState.value.categories,
                wallets = uiState.value.wallets
            )
            res.fold(
                onSuccess = { parsed ->
                    val isDupe = parsed.referenceId.isNotBlank() && repo.hasReferenceId(parsed.referenceId)
                    _smsState.value = AiTaskState.Success(parsed, duplicateReferenceDetected = isDupe)
                },
                onFailure = { err ->
                    _smsState.value = AiTaskState.Error(err.localizedMessage ?: "Failed to parse SMS.")
                }
            )
        }
    }

    fun resetSmsState() {
        _smsState.value = AiTaskState.Idle
    }

    // AI Receipt Scanner
    fun scanReceiptWithAi(bitmap: Bitmap) {
        if (!NetworkUtils.isOnline(getApplication())) {
            val isBn = uiState.value.settings.language == AppLanguage.BN
            _receiptState.value = AiTaskState.Error(
                if (isBn) "ইন্টারনেট সংযোগ নেই। রসিদ স্ক্যান করতে ইন্টারনেট চালু করুন।"
                else "No internet connection. Connect to the internet to scan receipts with AI."
            )
            return
        }
        viewModelScope.launch {
            _receiptState.value = AiTaskState.Loading
            val res = aiService.scanReceipt(bitmap, uiState.value.categories)
            res.fold(
                onSuccess = { parsed ->
                    _receiptState.value = AiTaskState.Success(parsed)
                },
                onFailure = { err ->
                    _receiptState.value = AiTaskState.Error(err.localizedMessage ?: "Failed to scan receipt.")
                }
            )
        }
    }

    fun resetReceiptState() {
        _receiptState.value = AiTaskState.Idle
    }
}

data class Quintuple<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)
