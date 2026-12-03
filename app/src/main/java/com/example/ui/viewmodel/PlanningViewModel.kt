package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.DateRangeFilter
import com.example.core.DateTimeUtils
import com.example.core.NetworkUtils
import com.example.data.ai.BudgetSuggestionItem
import com.example.data.local.*
import com.example.domain.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

data class PlanningUiState(
    val settings: AppSettings = AppSettings(),
    val wallets: List<WalletEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val budgetProgress: List<BudgetProgress> = emptyList(),
    val loanSummaries: List<LoanSummary> = emptyList(),
    val loanPayments: List<LoanPaymentEntity> = emptyList(),
    val savingsSummaries: List<SavingsGoalSummary> = emptyList(),
    val savingsContributions: List<SavingsContributionEntity> = emptyList(),
    val depositPlans: List<DepositPlanEntity> = emptyList(),
    val depositInstallments: List<DepositInstallmentEntity> = emptyList(),
    val depositEstimates: Map<String, DepositMaturityEstimate> = emptyMap(),
    val recurringItems: List<RecurringTransactionEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList()
)

class PlanningViewModel(application: Application) : AndroidViewModel(application) {
    private val container = FmaAppContainer.get(application)
    private val repo = container.repository
    private val settingsStore = container.settingsStore
    private val aiService = container.aiService

    private val _aiBudgetState = MutableStateFlow<AiTaskState<List<BudgetSuggestionItem>>>(AiTaskState.Idle)
    val aiBudgetState: StateFlow<AiTaskState<List<BudgetSuggestionItem>>> = _aiBudgetState.asStateFlow()

    private val coreFlow = combine(
        settingsStore.settingsFlow,
        repo.walletsFlow,
        repo.categoriesFlow,
        repo.transactionsFlow,
        repo.budgetsFlow
    ) { settings, wallets, categories, txs, budgets ->
        Quintuple(settings, wallets, categories, txs, budgets)
    }

    private val debtSavingsFlow = combine(
        repo.loansFlow,
        repo.loanPaymentsFlow,
        repo.savingsGoalsFlow,
        repo.savingsContributionsFlow,
        repo.depositPlansFlow
    ) { loans, loanPayments, goals, contribs, plans ->
        Quintuple(loans, loanPayments, goals, contribs, plans)
    }

    val uiState: StateFlow<PlanningUiState> = combine(
        coreFlow,
        debtSavingsFlow,
        repo.depositInstallmentsFlow,
        repo.recurringFlow,
        repo.remindersFlow
    ) { core, ds, installments, recurring, reminders ->
        val txs = core.fourth
        val budgets = core.fifth
        val loans = ds.first
        val loanPayments = ds.second
        val goals = ds.third
        val contribs = ds.fourth
        val plans = ds.fifth

        val budgetProgress = budgets.map { FinanceCalculator.calculateBudgetProgress(it, txs) }
        val loanSummaries = loans.map { FinanceCalculator.calculateLoanSummary(it, loanPayments) }
        val savingsSummaries = goals.map { FinanceCalculator.calculateSavingsSummary(it, contribs) }
        val depositEstimates = plans.associate { it.id to FinanceCalculator.calculateDepositMaturity(it, installments) }

        PlanningUiState(
            settings = core.first,
            wallets = core.second,
            categories = core.third,
            transactions = txs,
            budgetProgress = budgetProgress,
            loanSummaries = loanSummaries,
            loanPayments = loanPayments,
            savingsSummaries = savingsSummaries,
            savingsContributions = contribs,
            depositPlans = plans,
            depositInstallments = installments,
            depositEstimates = depositEstimates,
            recurringItems = recurring,
            reminders = reminders
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanningUiState())

    // Budgets
    fun saveBudget(
        existingId: String?,
        categoryId: String?,
        period: BudgetPeriod,
        startDate: Long,
        endDate: Long,
        limitPoisha: Long,
        dailyLimitPoisha: Long,
        warningThreshold: Int
    ) {
        if (limitPoisha <= 0L) return
        viewModelScope.launch {
            repo.upsertBudget(
                BudgetEntity(
                    id = existingId ?: "b_${UUID.randomUUID()}",
                    categoryId = categoryId,
                    period = period,
                    startDate = startDate,
                    endDate = endDate,
                    limitPoisha = limitPoisha,
                    dailyLimitPoisha = dailyLimitPoisha,
                    warningThresholdPercent = warningThreshold.coerceIn(50, 99)
                )
            )
        }
    }

    fun deleteBudget(id: String) {
        viewModelScope.launch { repo.deleteBudget(id) }
    }

    fun generateAiBudgetSuggestions() {
        if (!NetworkUtils.isOnline(getApplication())) {
            val isBn = uiState.value.settings.language == AppLanguage.BN
            _aiBudgetState.value = AiTaskState.Error(
                if (isBn) "ইন্টারনেট সংযোগ নেই। এআই বাজেট পরামর্শ পেতে ইন্টারনেট চালু করুন।"
                else "No internet connection. Connect to the internet to generate AI budget suggestions."
            )
            return
        }
        viewModelScope.launch {
            _aiBudgetState.value = AiTaskState.Loading
            val state = uiState.value
            val (startMs, endMs) = DateTimeUtils.resolveRange(DateRangeFilter.THIS_MONTH)
            val incomeTaka = FinanceCalculator.calculateIncomeInRange(state.transactions, startMs, endMs) / 100.0
            val catMap = state.categories.associateBy { it.id }
            val spendByCat = state.transactions
                .filter { it.type == TransactionType.EXPENSE }
                .groupBy { catMap[it.categoryId]?.nameEn ?: "Other Expenses" }
                .mapValues { (_, list) -> list.sumOf { it.amountPoisha } / 100.0 }
                .ifEmpty {
                    state.categories
                        .filter { it.type == CategoryType.EXPENSE }
                        .take(5)
                        .associate { it.nameEn to 0.0 }
                }

            val result = aiService.suggestBudgets(
                categorySpendSummary = spendByCat,
                monthlyIncomeTaka = incomeTaka,
                language = state.settings.language
            )
            result.fold(
                onSuccess = { items -> _aiBudgetState.value = AiTaskState.Success(items) },
                onFailure = { err -> _aiBudgetState.value = AiTaskState.Error(err.localizedMessage ?: "Failed to generate budget suggestions.") }
            )
        }
    }

    fun resetAiBudgetState() {
        _aiBudgetState.value = AiTaskState.Idle
    }

    // Loans & Debts
    fun saveLoan(
        direction: LoanDirection,
        contactName: String,
        phone: String,
        principalPoisha: Long,
        interestRateBps: Int,
        startDate: Long,
        dueDate: Long,
        description: String,
        walletId: String?
    ) {
        if (principalPoisha <= 0L || contactName.isBlank()) return
        viewModelScope.launch {
            repo.upsertLoan(
                LoanEntity(
                    id = "loan_${UUID.randomUUID()}",
                    direction = direction,
                    contactName = contactName.trim(),
                    phone = phone.trim(),
                    principalPoisha = principalPoisha,
                    interestRateBps = interestRateBps.coerceAtLeast(0),
                    startDate = startDate,
                    dueDate = dueDate,
                    status = LoanStatus.ACTIVE,
                    description = description.trim(),
                    walletId = walletId
                )
            )
        }
    }

    fun recordLoanRepayment(
        loan: LoanEntity,
        amountPoisha: Long,
        walletId: String?,
        reflectInWallet: Boolean,
        notes: String
    ) {
        if (amountPoisha <= 0L) return
        viewModelScope.launch {
            repo.recordLoanRepayment(
                loan = loan,
                amountPoisha = amountPoisha,
                walletId = walletId,
                reflectInWallet = reflectInWallet,
                paymentDate = System.currentTimeMillis(),
                notes = notes.trim()
            )
        }
    }

    fun deleteLoan(loanId: String) {
        viewModelScope.launch { repo.deleteLoan(loanId) }
    }

    // Savings Goals
    fun saveSavingsGoal(
        existingId: String?,
        name: String,
        targetAmountPoisha: Long,
        targetDate: Long,
        colorHex: Long
    ) {
        if (name.isBlank() || targetAmountPoisha <= 0L) return
        viewModelScope.launch {
            repo.upsertSavingsGoal(
                SavingsGoalEntity(
                    id = existingId ?: "sg_${UUID.randomUUID()}",
                    name = name.trim(),
                    targetAmountPoisha = targetAmountPoisha,
                    targetDate = targetDate,
                    colorHex = colorHex
                )
            )
        }
    }

    fun recordSavingsMovement(
        goal: SavingsGoalEntity,
        direction: SavingsDirection,
        amountPoisha: Long,
        walletId: String?,
        reflectInWallet: Boolean,
        notes: String
    ) {
        if (amountPoisha <= 0L) return
        viewModelScope.launch {
            repo.recordSavingsMovement(
                goal = goal,
                direction = direction,
                amountPoisha = amountPoisha,
                walletId = walletId,
                reflectInWallet = reflectInWallet,
                date = System.currentTimeMillis(),
                notes = notes.trim()
            )
        }
    }

    fun deleteSavingsGoal(goalId: String) {
        viewModelScope.launch { repo.deleteSavingsGoal(goalId) }
    }

    // Deposit Plans (DPS / Fixed Deposit)
    fun createDepositPlan(
        institutionName: String,
        type: DepositType,
        principalPoisha: Long,
        monthlyInstallmentPoisha: Long,
        interestRateBps: Int,
        tenureMonths: Int,
        startDate: Long,
        notes: String
    ) {
        if (institutionName.isBlank()) return
        viewModelScope.launch {
            val tenure = tenureMonths.coerceAtLeast(1)
            val maturity = DateTimeUtils.addMonths(startDate, tenure)
            repo.createDepositPlan(
                DepositPlanEntity(
                    id = "dp_${UUID.randomUUID()}",
                    institutionName = institutionName.trim(),
                    type = type,
                    principalPoisha = principalPoisha,
                    monthlyInstallmentPoisha = monthlyInstallmentPoisha,
                    interestRateBps = interestRateBps.coerceAtLeast(0),
                    tenureMonths = tenure,
                    startDate = startDate,
                    maturityDate = maturity,
                    status = DepositStatus.ACTIVE,
                    notes = notes.trim()
                )
            )
        }
    }

    fun markInstallmentPaid(
        installment: DepositInstallmentEntity,
        plan: DepositPlanEntity,
        walletId: String?
    ) {
        viewModelScope.launch {
            repo.markDepositInstallmentPaid(installment, plan, walletId)
        }
    }

    fun deleteDepositPlan(planId: String) {
        viewModelScope.launch { repo.deleteDepositPlan(planId) }
    }

    // Recurring Rules & Reminders
    fun saveRecurring(
        existingId: String?,
        title: String,
        type: TransactionType,
        amountPoisha: Long,
        categoryId: String?,
        walletId: String,
        frequency: RecurrenceFrequency,
        nextDueDate: Long,
        notes: String
    ) {
        if (title.isBlank() || amountPoisha <= 0L) return
        viewModelScope.launch {
            repo.upsertRecurring(
                RecurringTransactionEntity(
                    id = existingId ?: "rec_${UUID.randomUUID()}",
                    title = title.trim(),
                    type = type,
                    amountPoisha = amountPoisha,
                    categoryId = categoryId,
                    walletId = walletId,
                    frequency = frequency,
                    nextDueDate = nextDueDate,
                    status = RecurrenceStatus.ACTIVE,
                    notes = notes.trim()
                )
            )
        }
    }

    fun updateRecurringStatus(item: RecurringTransactionEntity, status: RecurrenceStatus) {
        viewModelScope.launch { repo.upsertRecurring(item.copy(status = status)) }
    }

    fun deleteRecurring(id: String) {
        viewModelScope.launch { repo.deleteRecurring(id) }
    }
}
