package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

enum class WalletType {
    CASH,
    BANK_ACCOUNT,
    BKASH,
    NAGAD,
    ROCKET,
    CREDIT_CARD,
    DEBIT_CARD,
    PREPAID_CARD,
    OTHER
}

enum class CategoryType {
    INCOME,
    EXPENSE
}

enum class TransactionType {
    INCOME,
    EXPENSE,
    TRANSFER,
    CREDIT_PAYMENT,
    LOAN_REPAYMENT,
    SAVINGS_TRANSFER
}

enum class BudgetPeriod {
    MONTHLY,
    CUSTOM
}

enum class LoanDirection {
    LENT,
    BORROWED
}

enum class LoanStatus {
    ACTIVE,
    COMPLETED,
    OVERDUE
}

enum class SavingsDirection {
    DEPOSIT,
    WITHDRAW
}

enum class GoalStatus {
    ACTIVE,
    COMPLETED
}

enum class DepositType {
    DPS,
    FIXED_DEPOSIT,
    MONTHLY_SCHEME,
    RECURRING_DEPOSIT
}

enum class DepositStatus {
    ACTIVE,
    COMPLETED
}

enum class RecurrenceFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY
}

enum class RecurrenceStatus {
    ACTIVE,
    PAUSED,
    CANCELLED
}

enum class BackupProvider {
    LOCAL,
    GOOGLE_DRIVE
}

@JsonClass(generateAdapter = true)
@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: WalletType,
    val maskedNumber: String = "",
    val openingBalancePoisha: Long = 0L,
    val currency: String = "BDT",
    val creditLimitPoisha: Long = 0L,
    val billingCycleDay: Int = 1,
    val paymentDueDay: Int = 15,
    val iconKey: String = "wallet",
    val colorHex: Long = 0xFF0D6E4EL,
    val isArchived: Boolean = false,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val nameEn: String,
    val nameBn: String,
    val type: CategoryType,
    val parentId: String? = null,
    val iconKey: String = "category",
    val colorHex: Long = 0xFF0D6E4EL,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["walletId"]),
        Index(value = ["categoryId"]),
        Index(value = ["timestamp"]),
        Index(value = ["referenceId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val type: TransactionType,
    val amountPoisha: Long,
    val walletId: String,
    val targetWalletId: String? = null,
    val categoryId: String? = null,
    val timestamp: Long,
    val description: String,
    val notes: String = "",
    val tags: String = "",
    val referenceId: String? = null,
    val linkedEntityId: String? = null,
    val isLoanInflow: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "quick_actions")
data class QuickActionEntity(
    @PrimaryKey val id: String,
    val labelEn: String,
    val labelBn: String,
    val amountPoisha: Long,
    val categoryId: String,
    val walletId: String? = null,
    val iconKey: String = "flash",
    val colorHex: Long = 0xFF0D6E4EL,
    val sortOrder: Int = 0
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val id: String,
    val categoryId: String? = null, // null = Overall Monthly Budget
    val period: BudgetPeriod = BudgetPeriod.MONTHLY,
    val startDate: Long,
    val endDate: Long,
    val limitPoisha: Long,
    val dailyLimitPoisha: Long = 0L,
    val warningThresholdPercent: Int = 80,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey val id: String,
    val direction: LoanDirection,
    val contactName: String,
    val phone: String = "",
    val principalPoisha: Long,
    val interestRateBps: Int = 0, // basis points, e.g. 500 = 5.00%
    val startDate: Long,
    val dueDate: Long,
    val status: LoanStatus = LoanStatus.ACTIVE,
    val description: String = "",
    val walletId: String? = null
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "loan_payments",
    indices = [Index(value = ["loanId"])]
)
data class LoanPaymentEntity(
    @PrimaryKey val id: String,
    val loanId: String,
    val walletId: String?,
    val linkedTransactionId: String?,
    val amountPoisha: Long,
    val paymentDate: Long,
    val notes: String = ""
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val targetAmountPoisha: Long,
    val targetDate: Long,
    val iconKey: String = "savings",
    val colorHex: Long = 0xFF2563EBL,
    val status: GoalStatus = GoalStatus.ACTIVE,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "savings_contributions",
    indices = [Index(value = ["goalId"])]
)
data class SavingsContributionEntity(
    @PrimaryKey val id: String,
    val goalId: String,
    val walletId: String?,
    val linkedTransactionId: String?,
    val direction: SavingsDirection,
    val amountPoisha: Long,
    val date: Long,
    val notes: String = ""
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "deposit_plans")
data class DepositPlanEntity(
    @PrimaryKey val id: String,
    val institutionName: String,
    val type: DepositType,
    val principalPoisha: Long,
    val monthlyInstallmentPoisha: Long,
    val interestRateBps: Int, // 850 = 8.50%
    val tenureMonths: Int,
    val startDate: Long,
    val maturityDate: Long,
    val status: DepositStatus = DepositStatus.ACTIVE,
    val notes: String = ""
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "deposit_installments",
    indices = [Index(value = ["planId"])]
)
data class DepositInstallmentEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val installmentNumber: Int,
    val dueDate: Long,
    val paidDate: Long? = null,
    val amountPoisha: Long,
    val linkedTransactionId: String? = null,
    val isPaid: Boolean = false
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "recurring_transactions")
data class RecurringTransactionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val type: TransactionType,
    val amountPoisha: Long,
    val categoryId: String?,
    val walletId: String,
    val frequency: RecurrenceFrequency,
    val nextDueDate: Long,
    val lastGeneratedKey: String? = null,
    val status: RecurrenceStatus = RecurrenceStatus.ACTIVE,
    val notes: String = ""
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val linkedType: String,
    val linkedId: String?,
    val dueTimestamp: Long,
    val isEnabled: Boolean = true,
    val isCompleted: Boolean = false
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "backup_metadata")
data class BackupMetadataEntity(
    @PrimaryKey val id: String,
    val provider: BackupProvider,
    val lastBackupAt: Long,
    val status: String,
    val recordCount: Int,
    val checksum: String,
    val errorMessage: String? = null
)
