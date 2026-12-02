package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.core.AppDateFormat
import com.example.core.DateTimeUtils
import com.example.core.NotificationHelper
import com.example.data.local.*
import com.example.domain.FinanceCalculator
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class FinanceRepository(
    private val context: Context,
    private val db: FmaDatabase
) {
    val walletsFlow: Flow<List<WalletEntity>> = db.walletDao().observeAll()
    val categoriesFlow: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val transactionsFlow: Flow<List<TransactionEntity>> = db.transactionDao().observeAll()
    val quickActionsFlow: Flow<List<QuickActionEntity>> = db.quickActionDao().observeAll()
    val budgetsFlow: Flow<List<BudgetEntity>> = db.budgetDao().observeAll()
    val loansFlow: Flow<List<LoanEntity>> = db.loanDao().observeLoans()
    val loanPaymentsFlow: Flow<List<LoanPaymentEntity>> = db.loanDao().observePayments()
    val savingsGoalsFlow: Flow<List<SavingsGoalEntity>> = db.savingsDao().observeGoals()
    val savingsContributionsFlow: Flow<List<SavingsContributionEntity>> = db.savingsDao().observeContributions()
    val depositPlansFlow: Flow<List<DepositPlanEntity>> = db.depositDao().observePlans()
    val depositInstallmentsFlow: Flow<List<DepositInstallmentEntity>> = db.depositDao().observeInstallments()
    val recurringFlow: Flow<List<RecurringTransactionEntity>> = db.automationDao().observeRecurring()
    val remindersFlow: Flow<List<ReminderEntity>> = db.automationDao().observeReminders()
    val backupMetadataFlow: Flow<List<BackupMetadataEntity>> = db.automationDao().observeBackupMetadata()

    suspend fun ensureDefaultsSeeded() {
        FmaDatabase.seedDefaults(db)
    }

    // Wallets
    suspend fun upsertWallet(wallet: WalletEntity) = db.walletDao().upsert(wallet)

    suspend fun adjustWalletBalance(
        wallet: WalletEntity,
        targetBalancePoisha: Long,
        currentTransactions: List<TransactionEntity>,
        adjustmentNote: String
    ) {
        val currentBal = FinanceCalculator.calculateWalletBalancePoisha(wallet, currentTransactions)
        val diff = targetBalancePoisha - currentBal
        if (diff == 0L) return
        val txType = if (diff > 0) TransactionType.INCOME else TransactionType.EXPENSE
        val catId = if (diff > 0) "cat_inc_other" else "cat_exp_other"
        db.transactionDao().upsert(
            TransactionEntity(
                id = "tx_${UUID.randomUUID()}",
                type = txType,
                amountPoisha = kotlin.math.abs(diff),
                walletId = wallet.id,
                categoryId = catId,
                timestamp = System.currentTimeMillis(),
                description = "Balance Adjustment",
                notes = adjustmentNote
            )
        )
    }

    // Categories
    suspend fun upsertCategory(category: CategoryEntity) = db.categoryDao().upsert(category)
    suspend fun deleteCustomCategory(id: String) = db.categoryDao().deleteCustomById(id)

    // Transactions
    suspend fun hasReferenceId(refId: String): Boolean {
        if (refId.isBlank()) return false
        return db.transactionDao().countByReferenceId(refId.trim()) > 0
    }

    suspend fun upsertTransaction(tx: TransactionEntity) = db.transactionDao().upsert(tx)
    suspend fun deleteTransaction(id: String) = db.transactionDao().deleteById(id)

    // Quick Actions
    suspend fun upsertQuickAction(action: QuickActionEntity) = db.quickActionDao().upsert(action)
    suspend fun deleteQuickAction(id: String) = db.quickActionDao().deleteById(id)

    // Budgets
    suspend fun upsertBudget(budget: BudgetEntity) = db.budgetDao().upsert(budget)
    suspend fun deleteBudget(id: String) = db.budgetDao().deleteById(id)

    // Loans & Atomic Repayment
    suspend fun upsertLoan(loan: LoanEntity) = db.loanDao().upsertLoan(loan)

    suspend fun deleteLoan(loanId: String) = db.withTransaction {
        db.loanDao().deletePaymentsForLoan(loanId)
        db.loanDao().deleteLoanById(loanId)
    }

    suspend fun recordLoanRepayment(
        loan: LoanEntity,
        amountPoisha: Long,
        walletId: String?,
        reflectInWallet: Boolean,
        paymentDate: Long,
        notes: String
    ) = db.withTransaction {
        val paymentId = "lp_${UUID.randomUUID()}"
        var linkedTxId: String? = null
        if (reflectInWallet && !walletId.isNullOrBlank()) {
            linkedTxId = "tx_${UUID.randomUUID()}"
            val isInflow = loan.direction == LoanDirection.LENT
            db.transactionDao().upsert(
                TransactionEntity(
                    id = linkedTxId,
                    type = TransactionType.LOAN_REPAYMENT,
                    amountPoisha = amountPoisha,
                    walletId = walletId,
                    categoryId = null,
                    timestamp = paymentDate,
                    description = "${if (isInflow) "Repayment from" else "Repaid to"} ${loan.contactName}",
                    notes = notes,
                    linkedEntityId = loan.id,
                    isLoanInflow = isInflow
                )
            )
        }
        db.loanDao().upsertPayment(
            LoanPaymentEntity(
                id = paymentId,
                loanId = loan.id,
                walletId = if (reflectInWallet) walletId else null,
                linkedTransactionId = linkedTxId,
                amountPoisha = amountPoisha,
                paymentDate = paymentDate,
                notes = notes
            )
        )
        val allPayments = db.loanDao().getAllPaymentsOnce()
        val summary = FinanceCalculator.calculateLoanSummary(loan, allPayments)
        if (summary.remainingPoisha == 0L) {
            db.loanDao().upsertLoan(loan.copy(status = LoanStatus.COMPLETED))
        }
    }

    // Savings Goals & Atomic Contribution/Withdrawal
    suspend fun upsertSavingsGoal(goal: SavingsGoalEntity) = db.savingsDao().upsertGoal(goal)

    suspend fun deleteSavingsGoal(goalId: String) = db.withTransaction {
        db.savingsDao().deleteContributionsForGoal(goalId)
        db.savingsDao().deleteGoalById(goalId)
    }

    suspend fun recordSavingsMovement(
        goal: SavingsGoalEntity,
        direction: SavingsDirection,
        amountPoisha: Long,
        walletId: String?,
        reflectInWallet: Boolean,
        date: Long,
        notes: String
    ) = db.withTransaction {
        val contribId = "sc_${UUID.randomUUID()}"
        var linkedTxId: String? = null
        if (reflectInWallet && !walletId.isNullOrBlank()) {
            linkedTxId = "tx_${UUID.randomUUID()}"
            val isInflow = direction == SavingsDirection.WITHDRAW
            db.transactionDao().upsert(
                TransactionEntity(
                    id = linkedTxId,
                    type = TransactionType.SAVINGS_TRANSFER,
                    amountPoisha = amountPoisha,
                    walletId = walletId,
                    timestamp = date,
                    description = "${if (direction == SavingsDirection.DEPOSIT) "Saved to" else "Withdrawn from"} ${goal.name}",
                    notes = notes,
                    linkedEntityId = goal.id,
                    isLoanInflow = isInflow
                )
            )
        }
        db.savingsDao().upsertContribution(
            SavingsContributionEntity(
                id = contribId,
                goalId = goal.id,
                walletId = if (reflectInWallet) walletId else null,
                linkedTransactionId = linkedTxId,
                direction = direction,
                amountPoisha = amountPoisha,
                date = date,
                notes = notes
            )
        )
        val contribs = db.savingsDao().getAllContributionsOnce()
        val summary = FinanceCalculator.calculateSavingsSummary(goal, contribs)
        val newStatus = if (summary.savedPoisha >= goal.targetAmountPoisha) GoalStatus.COMPLETED else GoalStatus.ACTIVE
        if (newStatus != goal.status) {
            db.savingsDao().upsertGoal(goal.copy(status = newStatus))
        }
    }

    // Deposit Plans & Installments
    suspend fun createDepositPlan(plan: DepositPlanEntity) = db.withTransaction {
        db.depositDao().upsertPlan(plan)
        val installments = if (plan.type == DepositType.FIXED_DEPOSIT) {
            listOf(
                DepositInstallmentEntity(
                    id = "di_${UUID.randomUUID()}",
                    planId = plan.id,
                    installmentNumber = 1,
                    dueDate = plan.startDate,
                    paidDate = plan.startDate,
                    amountPoisha = plan.principalPoisha,
                    isPaid = true
                )
            )
        } else {
            (1..plan.tenureMonths.coerceAtLeast(1)).map { idx ->
                DepositInstallmentEntity(
                    id = "di_${UUID.randomUUID()}",
                    planId = plan.id,
                    installmentNumber = idx,
                    dueDate = DateTimeUtils.addMonths(plan.startDate, idx - 1),
                    paidDate = null,
                    amountPoisha = plan.monthlyInstallmentPoisha,
                    isPaid = false
                )
            }
        }
        db.depositDao().upsertAllInstallments(installments)
    }

    suspend fun markDepositInstallmentPaid(
        installment: DepositInstallmentEntity,
        plan: DepositPlanEntity,
        walletId: String?
    ) = db.withTransaction {
        if (installment.isPaid) return@withTransaction
        val now = System.currentTimeMillis()
        var linkedTxId: String? = null
        if (!walletId.isNullOrBlank()) {
            linkedTxId = "tx_${UUID.randomUUID()}"
            db.transactionDao().upsert(
                TransactionEntity(
                    id = linkedTxId,
                    type = TransactionType.SAVINGS_TRANSFER,
                    amountPoisha = installment.amountPoisha,
                    walletId = walletId,
                    timestamp = now,
                    description = "${plan.institutionName} ${plan.type.name} #${installment.installmentNumber}",
                    linkedEntityId = plan.id,
                    isLoanInflow = false
                )
            )
        }
        db.depositDao().upsertInstallment(
            installment.copy(
                isPaid = true,
                paidDate = now,
                linkedTransactionId = linkedTxId
            )
        )
        val allInst = db.depositDao().getAllInstallmentsOnce().filter { it.planId == plan.id }
        if (allInst.isNotEmpty() && allInst.all { it.isPaid }) {
            db.depositDao().upsertPlan(plan.copy(status = DepositStatus.COMPLETED))
        }
    }

    suspend fun deleteDepositPlan(planId: String) = db.withTransaction {
        db.depositDao().deleteInstallmentsForPlan(planId)
        db.depositDao().deletePlanById(planId)
    }

    // Recurring & Reminders
    suspend fun upsertRecurring(item: RecurringTransactionEntity) = db.automationDao().upsertRecurring(item)
    suspend fun deleteRecurring(id: String) = db.automationDao().deleteRecurringById(id)
    suspend fun upsertReminder(reminder: ReminderEntity) = db.automationDao().upsertReminder(reminder)
    suspend fun deleteReminder(id: String) = db.automationDao().deleteReminderById(id)

    suspend fun processDueRecurringTransactions(
        notificationsEnabled: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val activeItems = db.automationDao().getAllRecurringOnce()
            .filter { it.status == RecurrenceStatus.ACTIVE && it.nextDueDate <= nowMillis }
        var createdCount = 0
        for (item in activeItems) {
            var nextDate = item.nextDueDate
            var lastKey = item.lastGeneratedKey
            var safetyCounter = 0
            while (nextDate <= nowMillis && safetyCounter < 12) {
                safetyCounter++
                val dateKey = DateTimeUtils.formatDate(nextDate, AppDateFormat.YYYY_MM_DD)
                val genKey = "${item.id}:$dateKey"
                if (lastKey != genKey && db.transactionDao().countByReferenceId(genKey) == 0) {
                    db.transactionDao().upsert(
                        TransactionEntity(
                            id = "tx_${UUID.randomUUID()}",
                            type = item.type,
                            amountPoisha = item.amountPoisha,
                            walletId = item.walletId,
                            categoryId = item.categoryId,
                            timestamp = nextDate,
                            description = item.title,
                            notes = item.notes,
                            referenceId = genKey,
                            linkedEntityId = item.id
                        )
                    )
                    createdCount++
                    lastKey = genKey
                    if (notificationsEnabled) {
                        NotificationHelper.showReminderNotification(
                            context = context,
                            id = item.id.hashCode(),
                            title = "FMA Auto-Recorded: ${item.title}",
                            message = "Recurring ${item.type.name.lowercase()} posted."
                        )
                    }
                }
                nextDate = when (item.frequency) {
                    RecurrenceFrequency.DAILY -> DateTimeUtils.addDays(nextDate, 1)
                    RecurrenceFrequency.WEEKLY -> DateTimeUtils.addDays(nextDate, 7)
                    RecurrenceFrequency.MONTHLY -> DateTimeUtils.addMonths(nextDate, 1)
                    RecurrenceFrequency.YEARLY -> DateTimeUtils.addMonths(nextDate, 12)
                }
            }
            db.automationDao().upsertRecurring(
                item.copy(nextDueDate = nextDate, lastGeneratedKey = lastKey)
            )
        }
        return createdCount
    }

    suspend fun resetAllData() = db.withTransaction {
        db.walletDao().deleteAll()
        db.categoryDao().deleteAll()
        db.transactionDao().deleteAll()
        db.quickActionDao().deleteAll()
        db.budgetDao().deleteAll()
        db.loanDao().deleteAllLoans()
        db.loanDao().deleteAllPayments()
        db.savingsDao().deleteAllGoals()
        db.savingsDao().deleteAllContributions()
        db.depositDao().deleteAllPlans()
        db.depositDao().deleteAllInstallments()
        db.automationDao().deleteAllRecurring()
        db.automationDao().deleteAllReminders()
        db.automationDao().deleteAllBackupMetadata()
        FmaDatabase.seedDefaults(db)
    }

    /**
     * Populates clearly-labeled sample data ONLY when user explicitly triggers Demo Mode in Settings.
     */
    suspend fun loadDemoModeData() = db.withTransaction {
        resetAllData()
        val now = System.currentTimeMillis()
        val monthStart = DateTimeUtils.resolveRange(com.example.core.DateRangeFilter.THIS_MONTH, nowMillis = now).first
        val monthEnd = DateTimeUtils.resolveRange(com.example.core.DateRangeFilter.THIS_MONTH, nowMillis = now).second

        val wCash = WalletEntity("w_cash", "Cash Wallet", WalletType.CASH, "", 850_000L, "BDT", 0L, 1, 15, "payments", 0xFF0D6E4EL)
        val wBkash = WalletEntity("w_bkash", "bKash Personal", WalletType.BKASH, "4821", 1_450_000L, "BDT", 0L, 1, 15, "phone_android", 0xFFE2136EL)
        val wBank = WalletEntity("w_bank", "DBBL Savings", WalletType.BANK_ACCOUNT, "9034", 8_500_000L, "BDT", 0L, 1, 15, "account_balance", 0xFF2563EBL)
        val wNagad = WalletEntity("w_nagad", "Nagad Account", WalletType.NAGAD, "7712", 420_000L, "BDT", 0L, 1, 15, "smartphone", 0xFFEA580CL)
        val wCard = WalletEntity("w_card", "City Amex Card", WalletType.CREDIT_CARD, "3109", -1_250_000L, "BDT", 15_000_000L, 5, 22, "credit_card", 0xFF475569L)
        db.walletDao().upsertAll(listOf(wCash, wBkash, wBank, wNagad, wCard))

        val txs = listOf(
            TransactionEntity("tx_d1", TransactionType.INCOME, 7_500_000L, wBank.id, null, "cat_inc_salary", now - 86_400_000L * 10, "[Sample] Monthly Salary", "Tech Corp BD"),
            TransactionEntity("tx_d2", TransactionType.EXPENSE, 2_200_000L, wBank.id, null, "cat_exp_rent", now - 86_400_000L * 9, "[Sample] Apartment Rent"),
            TransactionEntity("tx_d3", TransactionType.TRANSFER, 1_000_000L, wBank.id, wBkash.id, null, now - 86_400_000L * 8, "[Sample] Top-up bKash"),
            TransactionEntity("tx_d4", TransactionType.EXPENSE, 385_000L, wBkash.id, null, "cat_exp_food", now - 86_400_000L * 6, "[Sample] Weekly Groceries"),
            TransactionEntity("tx_d5", TransactionType.EXPENSE, 145_000L, wCard.id, null, "cat_exp_shopping", now - 86_400_000L * 5, "[Sample] Aarong Apparel"),
            TransactionEntity("tx_d6", TransactionType.EXPENSE, 260_000L, wNagad.id, null, "cat_exp_utilities", now - 86_400_000L * 4, "[Sample] DESCO & Fiber Internet"),
            TransactionEntity("tx_d7", TransactionType.INCOME, 1_800_000L, wBkash.id, null, "cat_inc_freelance", now - 86_400_000L * 3, "[Sample] UI Consulting"),
            TransactionEntity("tx_d8", TransactionType.CREDIT_PAYMENT, 500_000L, wBank.id, wCard.id, null, now - 86_400_000L * 2, "[Sample] Card Partial Payment"),
            TransactionEntity("tx_d9", TransactionType.EXPENSE, 65_000L, wCash.id, null, "cat_exp_transport", now - 86_400_000L, "[Sample] CNG & Metro Rail")
        )
        db.transactionDao().upsertAll(txs)

        db.budgetDao().upsertAll(
            listOf(
                BudgetEntity("b_overall", null, BudgetPeriod.MONTHLY, monthStart, monthEnd, 4_500_000L, 150_000L, 80),
                BudgetEntity("b_food", "cat_exp_food", BudgetPeriod.MONTHLY, monthStart, monthEnd, 1_000_000L, 35_000L, 80),
                BudgetEntity("b_shop", "cat_exp_shopping", BudgetPeriod.MONTHLY, monthStart, monthEnd, 400_000L, 15_000L, 80)
            )
        )

        val loan1 = LoanEntity("l_1", LoanDirection.LENT, "Tariq Hasan", "01711000000", 1_500_000L, 0, now - 86_400_000L * 20, now + 86_400_000L * 15, LoanStatus.ACTIVE, "[Sample] Short-term help", wBkash.id)
        val loan2 = LoanEntity("l_2", LoanDirection.BORROWED, "Nadia Rahman", "01819000000", 800_000L, 0, now - 86_400_000L * 12, now + 86_400_000L * 10, LoanStatus.ACTIVE, "[Sample] Camera gear split", wBank.id)
        db.loanDao().upsertAllLoans(listOf(loan1, loan2))
        db.loanDao().upsertPayment(LoanPaymentEntity("lp_1", loan1.id, wBkash.id, null, 500_000L, now - 86_400_000L * 5, "First installment"))

        val goal1 = SavingsGoalEntity("sg_1", "[Sample] Emergency Fund", 15_000_000L, DateTimeUtils.addMonths(now, 8), "shield", 0xFF0D6E4EL)
        val goal2 = SavingsGoalEntity("sg_2", "[Sample] Eid & Family Trip", 3_500_000L, DateTimeUtils.addMonths(now, 4), "flight", 0xFF2563EBL)
        db.savingsDao().upsertAllGoals(listOf(goal1, goal2))
        db.savingsDao().upsertAllContributions(
            listOf(
                SavingsContributionEntity("sc_1", goal1.id, wBank.id, null, SavingsDirection.DEPOSIT, 6_000_000L, now - 86_400_000L * 15, "Initial transfer"),
                SavingsContributionEntity("sc_2", goal2.id, wBkash.id, null, SavingsDirection.DEPOSIT, 1_200_000L, now - 86_400_000L * 6, "Bonus saved")
            )
        )

        val dpsPlan = DepositPlanEntity(
            id = "dp_1",
            institutionName = "[Sample] BRAC Bank DPS",
            type = DepositType.DPS,
            principalPoisha = 0L,
            monthlyInstallmentPoisha = 500_000L,
            interestRateBps = 850,
            tenureMonths = 24,
            startDate = DateTimeUtils.addMonths(now, -2),
            maturityDate = DateTimeUtils.addMonths(now, 22),
            status = DepositStatus.ACTIVE
        )
        createDepositPlan(dpsPlan)
        val dpsInst = db.depositDao().getAllInstallmentsOnce().filter { it.planId == dpsPlan.id }.take(2)
        db.depositDao().upsertAllInstallments(dpsInst.map { it.copy(isPaid = true, paidDate = now - 86_400_000L * 2) })

        db.automationDao().upsertRecurring(
            RecurringTransactionEntity(
                id = "rec_1",
                title = "[Sample] Fiber Internet Bill",
                type = TransactionType.EXPENSE,
                amountPoisha = 120_000L,
                categoryId = "cat_exp_utilities",
                walletId = wBkash.id,
                frequency = RecurrenceFrequency.MONTHLY,
                nextDueDate = DateTimeUtils.addDays(now, 5),
                status = RecurrenceStatus.ACTIVE
            )
        )
    }
}
