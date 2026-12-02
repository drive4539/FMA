package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FmaTypeConverters {
    @TypeConverter fun fromWalletType(v: WalletType): String = v.name
    @TypeConverter fun toWalletType(v: String): WalletType = WalletType.valueOf(v)

    @TypeConverter fun fromCategoryType(v: CategoryType): String = v.name
    @TypeConverter fun toCategoryType(v: String): CategoryType = CategoryType.valueOf(v)

    @TypeConverter fun fromTxType(v: TransactionType): String = v.name
    @TypeConverter fun toTxType(v: String): TransactionType = TransactionType.valueOf(v)

    @TypeConverter fun fromBudgetPeriod(v: BudgetPeriod): String = v.name
    @TypeConverter fun toBudgetPeriod(v: String): BudgetPeriod = BudgetPeriod.valueOf(v)

    @TypeConverter fun fromLoanDir(v: LoanDirection): String = v.name
    @TypeConverter fun toLoanDir(v: String): LoanDirection = LoanDirection.valueOf(v)

    @TypeConverter fun fromLoanStatus(v: LoanStatus): String = v.name
    @TypeConverter fun toLoanStatus(v: String): LoanStatus = LoanStatus.valueOf(v)

    @TypeConverter fun fromSavingsDir(v: SavingsDirection): String = v.name
    @TypeConverter fun toSavingsDir(v: String): SavingsDirection = SavingsDirection.valueOf(v)

    @TypeConverter fun fromGoalStatus(v: GoalStatus): String = v.name
    @TypeConverter fun toGoalStatus(v: String): GoalStatus = GoalStatus.valueOf(v)

    @TypeConverter fun fromDepositType(v: DepositType): String = v.name
    @TypeConverter fun toDepositType(v: String): DepositType = DepositType.valueOf(v)

    @TypeConverter fun fromDepositStatus(v: DepositStatus): String = v.name
    @TypeConverter fun toDepositStatus(v: String): DepositStatus = DepositStatus.valueOf(v)

    @TypeConverter fun fromRecurrenceFreq(v: RecurrenceFrequency): String = v.name
    @TypeConverter fun toRecurrenceFreq(v: String): RecurrenceFrequency = RecurrenceFrequency.valueOf(v)

    @TypeConverter fun fromRecurrenceStatus(v: RecurrenceStatus): String = v.name
    @TypeConverter fun toRecurrenceStatus(v: String): RecurrenceStatus = RecurrenceStatus.valueOf(v)

    @TypeConverter fun fromBackupProvider(v: BackupProvider): String = v.name
    @TypeConverter fun toBackupProvider(v: String): BackupProvider = BackupProvider.valueOf(v)
}

@Database(
    entities = [
        WalletEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        QuickActionEntity::class,
        BudgetEntity::class,
        LoanEntity::class,
        LoanPaymentEntity::class,
        SavingsGoalEntity::class,
        SavingsContributionEntity::class,
        DepositPlanEntity::class,
        DepositInstallmentEntity::class,
        RecurringTransactionEntity::class,
        ReminderEntity::class,
        BackupMetadataEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(FmaTypeConverters::class)
abstract class FmaDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun quickActionDao(): QuickActionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun loanDao(): LoanDao
    abstract fun savingsDao(): SavingsDao
    abstract fun depositDao(): DepositDao
    abstract fun automationDao(): AutomationDao

    companion object {
        @Volatile
        private var INSTANCE: FmaDatabase? = null

        fun getInstance(context: Context): FmaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): FmaDatabase {
            return Room.databaseBuilder(
                context,
                FmaDatabase::class.java,
                "fma_finance.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedDefaults(getInstance(context))
                        }
                    }
                })
                .build()
        }

        suspend fun seedDefaults(db: FmaDatabase) {
            if (db.categoryDao().getAllOnce().isEmpty()) {
                db.categoryDao().upsertAll(defaultCategories())
            }
            if (db.quickActionDao().getAllOnce().isEmpty()) {
                db.quickActionDao().upsertAll(defaultQuickActions())
            }
        }

        fun defaultCategories(): List<CategoryEntity> = listOf(
            // Income (7)
            CategoryEntity("cat_inc_salary", "Salary", "বেতন", CategoryType.INCOME, null, "work", 0xFF15803DL, true, 1),
            CategoryEntity("cat_inc_business", "Business Income", "ব্যবসা", CategoryType.INCOME, null, "store", 0xFF0D6E4EL, true, 2),
            CategoryEntity("cat_inc_freelance", "Freelance", "ফ্রিল্যান্সিং", CategoryType.INCOME, null, "laptop", 0xFF0891B2L, true, 3),
            CategoryEntity("cat_inc_invest", "Investment Return", "বিনিয়োগ মুনাফা", CategoryType.INCOME, null, "trending_up", 0xFF2563EBL, true, 4),
            CategoryEntity("cat_inc_gift", "Gift", "উপহার", CategoryType.INCOME, null, "gift", 0xFF7C3AEDL, true, 5),
            CategoryEntity("cat_inc_rental", "Rental Income", "ভাড়া আয়", CategoryType.INCOME, null, "home", 0xFF059669L, true, 6),
            CategoryEntity("cat_inc_other", "Other Income", "অন্যান্য আয়", CategoryType.INCOME, null, "attach_money", 0xFF64748BL, true, 7),
            // Expense (13)
            CategoryEntity("cat_exp_food", "Food", "খাবার", CategoryType.EXPENSE, null, "restaurant", 0xFFE14D43L, true, 1),
            CategoryEntity("cat_exp_transport", "Transportation", "যাতায়াত", CategoryType.EXPENSE, null, "commute", 0xFFD97706L, true, 2),
            CategoryEntity("cat_exp_shopping", "Shopping", "কেনাকাটা", CategoryType.EXPENSE, null, "shopping_bag", 0xFFDB2777L, true, 3),
            CategoryEntity("cat_exp_rent", "Rent", "বাড়ি ভাড়া", CategoryType.EXPENSE, null, "home", 0xFF4F46E5L, true, 4),
            CategoryEntity("cat_exp_utilities", "Utilities", "ইউটিলিটি বিল", CategoryType.EXPENSE, null, "bolt", 0xFF0891B2L, true, 5),
            CategoryEntity("cat_exp_health", "Healthcare", "চিকিৎসা", CategoryType.EXPENSE, null, "medical", 0xFFDC2626L, true, 6),
            CategoryEntity("cat_exp_edu", "Education", "শিক্ষা", CategoryType.EXPENSE, null, "school", 0xFF2563EBL, true, 7),
            CategoryEntity("cat_exp_ent", "Entertainment", "বিনোদন", CategoryType.EXPENSE, null, "movie", 0xFF7C3AEDL, true, 8),
            CategoryEntity("cat_exp_family", "Family", "পরিবার", CategoryType.EXPENSE, null, "family", 0xFF059669L, true, 9),
            CategoryEntity("cat_exp_travel", "Travel", "ভ্রমণ", CategoryType.EXPENSE, null, "flight", 0xFF0284C7L, true, 10),
            CategoryEntity("cat_exp_bills", "Bills", "বিল", CategoryType.EXPENSE, null, "receipt", 0xFFEA580CL, true, 11),
            CategoryEntity("cat_exp_personal", "Personal Care", "ব্যক্তিগত যত্ন", CategoryType.EXPENSE, null, "spa", 0xFF9333EAL, true, 12),
            CategoryEntity("cat_exp_other", "Other Expenses", "অন্যান্য ব্যয়", CategoryType.EXPENSE, null, "more", 0xFF64748BL, true, 13)
        )

        fun defaultQuickActions(): List<QuickActionEntity> = listOf(
            QuickActionEntity("qa_tea", "Tea", "চা", 2000L, "cat_exp_food", null, "cafe", 0xFFD97706L, 1),
            QuickActionEntity("qa_lunch", "Lunch", "দুপুরের খাবার", 12000L, "cat_exp_food", null, "restaurant", 0xFFE14D43L, 2),
            QuickActionEntity("qa_rickshaw", "Rickshaw", "রিকশা", 5000L, "cat_exp_transport", null, "commute", 0xFF0891B2L, 3),
            QuickActionEntity("qa_snacks", "Snacks", "নাস্তা", 3000L, "cat_exp_food", null, "fastfood", 0xFF7C3AEDL, 4)
        )
    }
}
