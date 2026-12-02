package com.example

import com.example.core.CurrencyFormatter
import com.example.data.local.*
import com.example.domain.BudgetHealthStatus
import com.example.domain.FinanceCalculator
import org.junit.Assert.*
import org.junit.Test

class FinanceCalculatorTest {

    @Test
    fun `wallet balance and transfer invariant do not inflate income or expenses`() {
        val cash = WalletEntity("w1", "Cash", WalletType.CASH, openingBalancePoisha = 100_000L) // 1,000.00
        val bkash = WalletEntity("w2", "bKash", WalletType.BKASH, openingBalancePoisha = 50_000L) // 500.00

        val txs = listOf(
            TransactionEntity("t1", TransactionType.INCOME, 200_000L, cash.id, null, "cat_inc_salary", 1000L, "Salary"),
            TransactionEntity("t2", TransactionType.EXPENSE, 30_000L, cash.id, null, "cat_exp_food", 2000L, "Lunch"),
            TransactionEntity("t3", TransactionType.TRANSFER, 50_000L, cash.id, bkash.id, null, 3000L, "Top-up")
        )

        val cashBal = FinanceCalculator.calculateWalletBalancePoisha(cash, txs)
        val bkashBal = FinanceCalculator.calculateWalletBalancePoisha(bkash, txs)

        // Cash = 1000 + 2000 - 300 - 500 = 2200 (220,000 poisha)
        assertEquals(220_000L, cashBal)
        // bKash = 500 + 500 = 1000 (100,000 poisha)
        assertEquals(100_000L, bkashBal)

        // Transfer must NOT count as income or expense
        assertEquals(200_000L, FinanceCalculator.calculateIncomeInRange(txs, 0L, 10_000L))
        assertEquals(30_000L, FinanceCalculator.calculateExpenseInRange(txs, 0L, 10_000L))
    }

    @Test
    fun `credit card outstanding and available credit reconcile with payments`() {
        val bank = WalletEntity("w_bank", "Bank", WalletType.BANK_ACCOUNT, openingBalancePoisha = 500_000L)
        val card = WalletEntity("w_card", "Card", WalletType.CREDIT_CARD, openingBalancePoisha = -100_000L, creditLimitPoisha = 1_000_000L)

        val txs = listOf(
            TransactionEntity("t1", TransactionType.EXPENSE, 150_000L, card.id, null, "cat_exp_shopping", 1000L, "Shopping"),
            TransactionEntity("t2", TransactionType.CREDIT_PAYMENT, 80_000L, bank.id, card.id, null, 2000L, "Card Bill")
        )

        val stats = FinanceCalculator.calculateCreditCardSummary(card, txs)
        // Outstanding = 1000 + 1500 - 800 = 1700 (170,000 poisha)
        assertEquals(170_000L, stats.outstandingPoisha)
        // Available = 10000 - 1700 = 8300 (830,000 poisha)
        assertEquals(830_000L, stats.availableCreditPoisha)
        // Bank = 5000 - 800 = 4200
        assertEquals(420_000L, FinanceCalculator.calculateWalletBalancePoisha(bank, txs))
        // Credit payment is not counted as an extra expense
        assertEquals(150_000L, FinanceCalculator.calculateExpenseInRange(txs, 0L, 5000L))
    }

    @Test
    fun `loan outstanding calculates principal plus interest minus repayments`() {
        val loan = LoanEntity(
            id = "l1",
            direction = LoanDirection.LENT,
            contactName = "Rahim",
            principalPoisha = 1_000_000L, // 10,000
            interestRateBps = 1000, // 10%
            startDate = 1000L,
            dueDate = 100_000L
        )
        val payments = listOf(
            LoanPaymentEntity("p1", "l1", null, null, 400_000L, 2000L),
            LoanPaymentEntity("p2", "l1", null, null, 200_000L, 3000L)
        )

        val summary = FinanceCalculator.calculateLoanSummary(loan, payments, nowMillis = 50_000L)
        assertEquals(1_100_000L, summary.totalDuePoisha)
        assertEquals(600_000L, summary.paidPoisha)
        assertEquals(500_000L, summary.remainingPoisha)
        assertEquals(LoanStatus.ACTIVE, summary.effectiveStatus)
    }

    @Test
    fun `budget progress flags normal, near limit, and exceeded`() {
        val budget = BudgetEntity("b1", "cat_exp_food", BudgetPeriod.MONTHLY, 0L, 10_000L, 100_000L, 0L, 80)
        val normalTxs = listOf(TransactionEntity("t1", TransactionType.EXPENSE, 50_000L, "w1", null, "cat_exp_food", 500L, "Food"))
        val nearTxs = listOf(TransactionEntity("t1", TransactionType.EXPENSE, 85_000L, "w1", null, "cat_exp_food", 500L, "Food"))
        val overTxs = listOf(TransactionEntity("t1", TransactionType.EXPENSE, 120_000L, "w1", null, "cat_exp_food", 500L, "Food"))

        assertEquals(BudgetHealthStatus.NORMAL, FinanceCalculator.calculateBudgetProgress(budget, normalTxs).status)
        assertEquals(BudgetHealthStatus.NEAR_LIMIT, FinanceCalculator.calculateBudgetProgress(budget, nearTxs).status)
        assertEquals(BudgetHealthStatus.EXCEEDED, FinanceCalculator.calculateBudgetProgress(budget, overTxs).status)
    }

    @Test
    fun `dps and fdr maturity estimator returns reasonable profit`() {
        val dps = DepositPlanEntity("dp1", "Bank", DepositType.DPS, 0L, 500_000L, 850, 12, 0L, 100L)
        val est = FinanceCalculator.calculateDepositMaturity(dps, emptyList())
        assertTrue(est.estimatedMaturityPoisha > 6_000_000L)
        assertTrue(est.estimatedProfitPoisha > 0L)
    }

    @Test
    fun `currency formatting and bengali digit parsing are exact`() {
        assertEquals("৳1,25,000.50", CurrencyFormatter.formatPoisha(12_500_050L, "৳", privacyMode = false))
        assertEquals("৳ •••••", CurrencyFormatter.formatPoisha(12_500_050L, "৳", privacyMode = true))
        assertEquals(125_050L, CurrencyFormatter.parseInputToPoisha("৳১,২৫০.৫০"))
    }
}
