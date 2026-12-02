package com.example.domain

import com.example.data.local.BudgetEntity
import com.example.data.local.DepositInstallmentEntity
import com.example.data.local.DepositPlanEntity
import com.example.data.local.DepositType
import com.example.data.local.LoanDirection
import com.example.data.local.LoanEntity
import com.example.data.local.LoanPaymentEntity
import com.example.data.local.LoanStatus
import com.example.data.local.SavingsContributionEntity
import com.example.data.local.SavingsDirection
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.local.WalletEntity
import com.example.data.local.WalletType
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToLong

enum class BudgetHealthStatus {
    NORMAL, NEAR_LIMIT, EXCEEDED
}

data class CreditCardSummary(
    val creditLimitPoisha: Long,
    val outstandingPoisha: Long,
    val availableCreditPoisha: Long
)

data class BudgetProgress(
    val budget: BudgetEntity,
    val spentPoisha: Long,
    val remainingPoisha: Long,
    val utilizationPercent: Float,
    val dailyAllowancePoisha: Long,
    val status: BudgetHealthStatus
)

data class LoanSummary(
    val loan: LoanEntity,
    val totalDuePoisha: Long,
    val paidPoisha: Long,
    val remainingPoisha: Long,
    val progressFraction: Float,
    val effectiveStatus: LoanStatus
)

data class SavingsGoalSummary(
    val goal: SavingsGoalEntity,
    val savedPoisha: Long,
    val progressPercent: Float
)

data class DepositMaturityEstimate(
    val totalDepositedPoisha: Long,
    val estimatedProfitPoisha: Long,
    val estimatedMaturityPoisha: Long
)

data class NetWorthBreakdown(
    val totalWalletAssetsPoisha: Long,
    val totalSavingsPoisha: Long,
    val totalDepositsPoisha: Long,
    val totalMoneyLentPoisha: Long,
    val totalCreditCardDebtPoisha: Long,
    val totalMoneyBorrowedPoisha: Long,
    val netWorthPoisha: Long
)

object FinanceCalculator {

    /**
     * Wallet Balance = Opening Balance + Income - Expenses + Transfers In - Transfers Out
     * (plus Credit Card payments received / sent, Loan repayments, and Savings transfers).
     */
    fun calculateWalletBalancePoisha(
        wallet: WalletEntity,
        transactions: List<TransactionEntity>
    ): Long {
        var balance = wallet.openingBalancePoisha
        for (tx in transactions) {
            when (tx.type) {
                TransactionType.INCOME -> {
                    if (tx.walletId == wallet.id) balance += tx.amountPoisha
                }
                TransactionType.EXPENSE -> {
                    if (tx.walletId == wallet.id) balance -= tx.amountPoisha
                }
                TransactionType.TRANSFER, TransactionType.CREDIT_PAYMENT -> {
                    if (tx.walletId == wallet.id) balance -= tx.amountPoisha
                    if (tx.targetWalletId == wallet.id) balance += tx.amountPoisha
                }
                TransactionType.LOAN_REPAYMENT -> {
                    if (tx.walletId == wallet.id) {
                        balance += if (tx.isLoanInflow) tx.amountPoisha else -tx.amountPoisha
                    }
                }
                TransactionType.SAVINGS_TRANSFER -> {
                    if (tx.walletId == wallet.id) {
                        // isLoanInflow == true represents withdrawal back to wallet; false = deposit out of wallet
                        balance += if (tx.isLoanInflow) tx.amountPoisha else -tx.amountPoisha
                    }
                }
            }
        }
        return balance
    }

    fun calculateCreditCardSummary(
        wallet: WalletEntity,
        transactions: List<TransactionEntity>
    ): CreditCardSummary {
        val rawBalance = calculateWalletBalancePoisha(wallet, transactions)
        val outstanding = max(0L, -rawBalance)
        val available = max(0L, wallet.creditLimitPoisha - outstanding)
        return CreditCardSummary(
            creditLimitPoisha = wallet.creditLimitPoisha,
            outstandingPoisha = outstanding,
            availableCreditPoisha = available
        )
    }

    fun calculateIncomeInRange(
        transactions: List<TransactionEntity>,
        startMillis: Long,
        endMillis: Long,
        walletId: String? = null
    ): Long {
        return transactions.sumOf { tx ->
            if (tx.type == TransactionType.INCOME &&
                tx.timestamp in startMillis..endMillis &&
                (walletId == null || tx.walletId == walletId)
            ) tx.amountPoisha else 0L
        }
    }

    fun calculateExpenseInRange(
        transactions: List<TransactionEntity>,
        startMillis: Long,
        endMillis: Long,
        walletId: String? = null
    ): Long {
        return transactions.sumOf { tx ->
            if (tx.type == TransactionType.EXPENSE &&
                tx.timestamp in startMillis..endMillis &&
                (walletId == null || tx.walletId == walletId)
            ) tx.amountPoisha else 0L
        }
    }

    fun calculateBudgetProgress(
        budget: BudgetEntity,
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): BudgetProgress {
        val spent = transactions.sumOf { tx ->
            val matchesCategory = budget.categoryId == null || tx.categoryId == budget.categoryId
            if (tx.type == TransactionType.EXPENSE &&
                matchesCategory &&
                tx.timestamp in budget.startDate..budget.endDate
            ) tx.amountPoisha else 0L
        }
        val remaining = budget.limitPoisha - spent
        val utilization = if (budget.limitPoisha > 0L) {
            (spent.toDouble() / budget.limitPoisha.toDouble() * 100.0).toFloat()
        } else 0f

        val remainingDays = ((budget.endDate - max(nowMillis, budget.startDate)) / 86_400_000L + 1L)
            .coerceAtLeast(1L)
        val dailyAllowance = if (remaining > 0L) remaining / remainingDays else 0L

        val status = when {
            utilization > 100f -> BudgetHealthStatus.EXCEEDED
            utilization >= budget.warningThresholdPercent.toFloat() -> BudgetHealthStatus.NEAR_LIMIT
            else -> BudgetHealthStatus.NORMAL
        }

        return BudgetProgress(
            budget = budget,
            spentPoisha = spent,
            remainingPoisha = remaining,
            utilizationPercent = utilization,
            dailyAllowancePoisha = dailyAllowance,
            status = status
        )
    }

    fun calculateLoanSummary(
        loan: LoanEntity,
        payments: List<LoanPaymentEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): LoanSummary {
        val interestPoisha = (loan.principalPoisha * (loan.interestRateBps / 10_000.0)).roundToLong()
        val totalDue = loan.principalPoisha + interestPoisha
        val paid = payments.filter { it.loanId == loan.id }.sumOf { it.amountPoisha }
        val remaining = max(0L, totalDue - paid)
        val progress = if (totalDue > 0L) (paid.toFloat() / totalDue.toFloat()).coerceIn(0f, 1f) else 1f
        val status = when {
            remaining == 0L -> LoanStatus.COMPLETED
            nowMillis > loan.dueDate -> LoanStatus.OVERDUE
            else -> LoanStatus.ACTIVE
        }
        return LoanSummary(
            loan = loan,
            totalDuePoisha = totalDue,
            paidPoisha = paid,
            remainingPoisha = remaining,
            progressFraction = progress,
            effectiveStatus = status
        )
    }

    fun calculateSavingsSummary(
        goal: SavingsGoalEntity,
        contributions: List<SavingsContributionEntity>
    ): SavingsGoalSummary {
        val goalContribs = contributions.filter { it.goalId == goal.id }
        val saved = goalContribs.sumOf {
            if (it.direction == SavingsDirection.DEPOSIT) it.amountPoisha else -it.amountPoisha
        }.coerceAtLeast(0L)
        val pct = if (goal.targetAmountPoisha > 0L) {
            (saved.toDouble() / goal.targetAmountPoisha.toDouble() * 100.0).toFloat().coerceIn(0f, 100f)
        } else 0f
        return SavingsGoalSummary(
            goal = goal,
            savedPoisha = saved,
            progressPercent = pct
        )
    }

    fun calculateDepositMaturity(
        plan: DepositPlanEntity,
        installments: List<DepositInstallmentEntity>
    ): DepositMaturityEstimate {
        val annualRate = plan.interestRateBps / 10_000.0
        val paidInstallmentsSum = installments.filter { it.planId == plan.id && it.isPaid }
            .sumOf { it.amountPoisha }

        return if (plan.type == DepositType.FIXED_DEPOSIT) {
            val years = plan.tenureMonths / 12.0
            val maturity = (plan.principalPoisha * (1.0 + annualRate).pow(years)).roundToLong()
            val profit = max(0L, maturity - plan.principalPoisha)
            val deposited = max(plan.principalPoisha, paidInstallmentsSum)
            DepositMaturityEstimate(
                totalDepositedPoisha = deposited,
                estimatedProfitPoisha = profit,
                estimatedMaturityPoisha = maturity
            )
        } else {
            val n = plan.tenureMonths.coerceAtLeast(1)
            val p = plan.monthlyInstallmentPoisha.toDouble()
            val monthlyRate = annualRate / 12.0
            val maturity = if (monthlyRate <= 0.0) {
                (p * n).roundToLong()
            } else {
                val factor = ((1.0 + monthlyRate).pow(n.toDouble()) - 1.0) / monthlyRate
                (p * factor * (1.0 + monthlyRate)).roundToLong()
            }
            val totalInstallmentsExpected = plan.monthlyInstallmentPoisha * n
            val profit = max(0L, maturity - totalInstallmentsExpected)
            DepositMaturityEstimate(
                totalDepositedPoisha = paidInstallmentsSum,
                estimatedProfitPoisha = profit,
                estimatedMaturityPoisha = maturity
            )
        }
    }

    fun calculateNetWorth(
        wallets: List<WalletEntity>,
        transactions: List<TransactionEntity>,
        loans: List<LoanEntity>,
        loanPayments: List<LoanPaymentEntity>,
        goals: List<SavingsGoalEntity>,
        contributions: List<SavingsContributionEntity>,
        depositPlans: List<DepositPlanEntity>,
        depositInstallments: List<DepositInstallmentEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): NetWorthBreakdown {
        var walletAssets = 0L
        var creditCardDebt = 0L

        for (w in wallets.filter { !it.isArchived }) {
            val bal = calculateWalletBalancePoisha(w, transactions)
            if (w.type == WalletType.CREDIT_CARD) {
                creditCardDebt += max(0L, -bal)
            } else {
                walletAssets += bal
            }
        }

        val totalSavings = goals.sumOf { calculateSavingsSummary(it, contributions).savedPoisha }
        val totalDeposits = depositPlans.sumOf { plan ->
            if (plan.type == DepositType.FIXED_DEPOSIT) plan.principalPoisha
            else depositInstallments.filter { it.planId == plan.id && it.isPaid }.sumOf { it.amountPoisha }
        }

        var moneyLent = 0L
        var moneyBorrowed = 0L
        for (loan in loans) {
            val summary = calculateLoanSummary(loan, loanPayments, nowMillis)
            if (loan.direction == LoanDirection.LENT) {
                moneyLent += summary.remainingPoisha
            } else {
                moneyBorrowed += summary.remainingPoisha
            }
        }

        val totalAssets = walletAssets + totalSavings + totalDeposits + moneyLent
        val totalLiabilities = creditCardDebt + moneyBorrowed
        return NetWorthBreakdown(
            totalWalletAssetsPoisha = walletAssets,
            totalSavingsPoisha = totalSavings,
            totalDepositsPoisha = totalDeposits,
            totalMoneyLentPoisha = moneyLent,
            totalCreditCardDebtPoisha = creditCardDebt,
            totalMoneyBorrowedPoisha = moneyBorrowed,
            netWorthPoisha = totalAssets - totalLiabilities
        )
    }
}
