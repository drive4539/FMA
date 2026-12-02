package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets ORDER BY isArchived ASC, createdAt ASC")
    fun observeAll(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets ORDER BY isArchived ASC, createdAt ASC")
    suspend fun getAllOnce(): List<WalletEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(wallet: WalletEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(wallets: List<WalletEntity>)

    @Query("DELETE FROM wallets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM wallets")
    suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY type ASC, sortOrder ASC, nameEn ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY type ASC, sortOrder ASC")
    suspend fun getAllOnce(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE id = :id AND isDefault = 0")
    suspend fun deleteCustomById(id: String)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, createdAt DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE referenceId = :refId")
    suspend fun countByReferenceId(refId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tx: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(txs: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}

@Dao
interface QuickActionDao {
    @Query("SELECT * FROM quick_actions ORDER BY sortOrder ASC")
    fun observeAll(): Flow<List<QuickActionEntity>>

    @Query("SELECT * FROM quick_actions ORDER BY sortOrder ASC")
    suspend fun getAllOnce(): List<QuickActionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(action: QuickActionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(actions: List<QuickActionEntity>)

    @Query("DELETE FROM quick_actions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM quick_actions")
    suspend fun deleteAll()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets")
    suspend fun getAllOnce(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(budgets: List<BudgetEntity>)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM budgets")
    suspend fun deleteAll()
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans ORDER BY dueDate ASC")
    fun observeLoans(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loan_payments ORDER BY paymentDate DESC")
    fun observePayments(): Flow<List<LoanPaymentEntity>>

    @Query("SELECT * FROM loans")
    suspend fun getAllLoansOnce(): List<LoanEntity>

    @Query("SELECT * FROM loan_payments")
    suspend fun getAllPaymentsOnce(): List<LoanPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoan(loan: LoanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllLoans(loans: List<LoanEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayment(payment: LoanPaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllPayments(payments: List<LoanPaymentEntity>)

    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteLoanById(id: String)

    @Query("DELETE FROM loan_payments WHERE loanId = :loanId")
    suspend fun deletePaymentsForLoan(loanId: String)

    @Query("DELETE FROM loans")
    suspend fun deleteAllLoans()

    @Query("DELETE FROM loan_payments")
    suspend fun deleteAllPayments()
}

@Dao
interface SavingsDao {
    @Query("SELECT * FROM savings_goals ORDER BY createdAt DESC")
    fun observeGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_contributions ORDER BY date DESC")
    fun observeContributions(): Flow<List<SavingsContributionEntity>>

    @Query("SELECT * FROM savings_goals")
    suspend fun getAllGoalsOnce(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_contributions")
    suspend fun getAllContributionsOnce(): List<SavingsContributionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: SavingsGoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllGoals(goals: List<SavingsGoalEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContribution(contribution: SavingsContributionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllContributions(contributions: List<SavingsContributionEntity>)

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteGoalById(id: String)

    @Query("DELETE FROM savings_contributions WHERE goalId = :goalId")
    suspend fun deleteContributionsForGoal(goalId: String)

    @Query("DELETE FROM savings_goals")
    suspend fun deleteAllGoals()

    @Query("DELETE FROM savings_contributions")
    suspend fun deleteAllContributions()
}

@Dao
interface DepositDao {
    @Query("SELECT * FROM deposit_plans ORDER BY startDate DESC")
    fun observePlans(): Flow<List<DepositPlanEntity>>

    @Query("SELECT * FROM deposit_installments ORDER BY installmentNumber ASC")
    fun observeInstallments(): Flow<List<DepositInstallmentEntity>>

    @Query("SELECT * FROM deposit_plans")
    suspend fun getAllPlansOnce(): List<DepositPlanEntity>

    @Query("SELECT * FROM deposit_installments")
    suspend fun getAllInstallmentsOnce(): List<DepositInstallmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: DepositPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllPlans(plans: List<DepositPlanEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInstallment(installment: DepositInstallmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllInstallments(installments: List<DepositInstallmentEntity>)

    @Query("DELETE FROM deposit_plans WHERE id = :id")
    suspend fun deletePlanById(id: String)

    @Query("DELETE FROM deposit_installments WHERE planId = :planId")
    suspend fun deleteInstallmentsForPlan(planId: String)

    @Query("DELETE FROM deposit_plans")
    suspend fun deleteAllPlans()

    @Query("DELETE FROM deposit_installments")
    suspend fun deleteAllInstallments()
}

@Dao
interface AutomationDao {
    @Query("SELECT * FROM recurring_transactions ORDER BY nextDueDate ASC")
    fun observeRecurring(): Flow<List<RecurringTransactionEntity>>

    @Query("SELECT * FROM reminders ORDER BY dueTimestamp ASC")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM backup_metadata ORDER BY lastBackupAt DESC")
    fun observeBackupMetadata(): Flow<List<BackupMetadataEntity>>

    @Query("SELECT * FROM recurring_transactions")
    suspend fun getAllRecurringOnce(): List<RecurringTransactionEntity>

    @Query("SELECT * FROM reminders")
    suspend fun getAllRemindersOnce(): List<ReminderEntity>

    @Query("SELECT * FROM backup_metadata")
    suspend fun getAllBackupMetadataOnce(): List<BackupMetadataEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurring(item: RecurringTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllRecurring(items: List<RecurringTransactionEntity>)

    @Query("DELETE FROM recurring_transactions WHERE id = :id")
    suspend fun deleteRecurringById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: ReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllReminders(reminders: List<ReminderEntity>)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminderById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBackupMetadata(meta: BackupMetadataEntity)

    @Query("DELETE FROM recurring_transactions")
    suspend fun deleteAllRecurring()

    @Query("DELETE FROM reminders")
    suspend fun deleteAllReminders()

    @Query("DELETE FROM backup_metadata")
    suspend fun deleteAllBackupMetadata()
}
