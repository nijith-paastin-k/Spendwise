package com.example.finvault

import com.example.finvault.presentation.utils.EmiPlan
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.model.Wallet
import com.example.finvault.domain.model.WalletCalculations
import com.example.finvault.domain.model.WalletType
import com.example.finvault.presentation.utils.EmiPayoffPlanner
import com.example.finvault.presentation.utils.PayoffStrategy
import com.example.finvault.presentation.utils.AdaptiveLayout
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase8FeaturesTest {

    @Test
    fun walletCalculations_computesBalancesUtilizationAndUnassigned() {
        val bank = Wallet("w1", "HDFC Bank", WalletType.BANK, openingBalance = BigDecimal("1000"))
        val card = Wallet(
            id = "w2",
            name = "Visa Card",
            type = WalletType.CREDIT_CARD,
            openingBalance = BigDecimal("200"),
            creditLimit = BigDecimal("1000"),
        )
        val wallets = listOf(bank, card)
        val txs = listOf(
            ImportedTransaction("t1", "2026-06-01", "Salary", BigDecimal("500"), ImportedTransactionType.CREDIT, walletId = "w1"),
            ImportedTransaction("t2", "2026-06-02", "Rent", BigDecimal("300"), ImportedTransactionType.DEBIT, walletId = "w1"),
            ImportedTransaction("t3", "2026-06-03", "Flight", BigDecimal("400"), ImportedTransactionType.DEBIT, walletId = "w2"),
            ImportedTransaction("t4", "2026-06-04", "Refund", BigDecimal("100"), ImportedTransactionType.CREDIT, walletId = "w2"),
            ImportedTransaction("t5", "2026-06-05", "Cash coffee", BigDecimal("25"), ImportedTransactionType.DEBIT, walletId = null),
        )

        val summaries = WalletCalculations.summarize(wallets, txs)
        assertEquals(2, summaries.size)

        val bankSummary = summaries.first { it.wallet.id == "w1" }
        assertEquals(BigDecimal("1200"), bankSummary.currentBalance)
        assertEquals(2, bankSummary.transactionCount)

        val cardSummary = summaries.first { it.wallet.id == "w2" }
        assertEquals(BigDecimal("500"), cardSummary.currentBalance)
        assertEquals(50, cardSummary.creditUtilizationPercent)

        assertEquals(BigDecimal("700"), WalletCalculations.totalNetBalance(summaries))
        assertEquals(1, WalletCalculations.unassignedCount(wallets, txs))
    }

    @Test
    fun emiPayoffPlanner_snowballVsAvalancheOrderAndExtraSavings() {
        val smallLowRate = EmiPlan(
            id = "p1",
            name = "Phone Loan",
            lender = "Store",
            monthlyAmount = BigDecimal("200"),
            totalInstallments = 12,
            paidInstallments = 0,
            nextDueDate = "2026-07-01",
            notes = "",
            currentOutstanding = BigDecimal("1000"),
            interestRatePerAnnum = BigDecimal("6"),
        )
        val largeHighRate = EmiPlan(
            id = "p2",
            name = "Credit Card EMI",
            lender = "Bank",
            monthlyAmount = BigDecimal("300"),
            totalInstallments = 24,
            paidInstallments = 0,
            nextDueDate = "2026-07-01",
            notes = "",
            currentOutstanding = BigDecimal("5000"),
            interestRatePerAnnum = BigDecimal("24"),
        )
        val plans = listOf(smallLowRate, largeHighRate)

        val snowball = EmiPayoffPlanner.simulate(plans, PayoffStrategy.SNOWBALL)
        val avalanche = EmiPayoffPlanner.simulate(plans, PayoffStrategy.AVALANCHE)
        assertNotNull(snowball)
        assertNotNull(avalanche)

        assertEquals(listOf("p1", "p2"), snowball!!.orderedPlans.map { it.planId })
        assertEquals(listOf("p2", "p1"), avalanche!!.orderedPlans.map { it.planId })

        val accelerated = EmiPayoffPlanner.simulate(
            plans = plans,
            strategy = PayoffStrategy.AVALANCHE,
            extraMonthlyPayment = BigDecimal("250"),
        )
        assertNotNull(accelerated)
        assertTrue(accelerated!!.monthsSaved > 0)
        assertTrue(accelerated.interestSaved > BigDecimal.ZERO)
        assertTrue(accelerated.totalInterestPaid <= snowball.totalInterestPaid)
    }

    @Test
    fun adaptiveLayout_twoPaneBreakpoint() {
        assertFalse(AdaptiveLayout.isTwoPaneWidth(600))
        assertFalse(AdaptiveLayout.isTwoPaneWidth(839))
        assertTrue(AdaptiveLayout.isTwoPaneWidth(840))
        assertTrue(AdaptiveLayout.isTwoPaneWidth(1200))
    }
}
