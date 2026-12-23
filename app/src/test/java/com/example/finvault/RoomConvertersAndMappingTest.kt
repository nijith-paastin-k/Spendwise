package com.example.finvault

import com.example.finvault.presentation.utils.EmiInstallmentEntity
import com.example.finvault.presentation.utils.EmiPlanEntity
import com.example.finvault.presentation.utils.NotificationMessageEntity
import com.example.finvault.presentation.utils.RoomConverters
import com.example.finvault.presentation.utils.SavingsGoalEntity
import com.example.finvault.presentation.utils.TrackedBillStateEntity
import com.example.finvault.presentation.utils.TransactionEntity
import com.example.finvault.presentation.utils.WalletEntity
import com.example.finvault.presentation.utils.EmiPlan
import com.example.finvault.domain.model.EmiScheduleInstallment
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationMessage
import com.example.finvault.domain.model.SavingsGoal
import com.example.finvault.domain.model.TrackedBillState
import com.example.finvault.domain.model.TrackedBillStatus
import com.example.finvault.domain.model.Wallet
import com.example.finvault.domain.model.WalletType
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomConvertersAndMappingTest {

    private val converters = RoomConverters()

    @Test
    fun bigDecimalConverterPreservesExactPrecision() {
        val original = BigDecimal("1234567890.00450")
        val encoded = converters.fromBigDecimal(original)
        assertEquals("1234567890.00450", encoded)
        assertEquals(0, original.compareTo(converters.toBigDecimal(encoded)))
        assertNull(converters.fromBigDecimal(null))
        assertNull(converters.toBigDecimal(null))
        assertNull(converters.toBigDecimal("  "))
    }

    @Test
    fun stringListConverterRoundTripsSpecialCharacters() {
        val tags = listOf("groceries, weekly", "a\\b\\c", "tag\u001Fwith\u001Fdelim", "café ☕")
        val encoded = converters.fromStringList(tags)
        assertEquals(tags, converters.toStringList(encoded))
        assertTrue(converters.toStringList("").isEmpty())
        assertTrue(converters.toStringList(null).isEmpty())
    }

    @Test
    fun transactionEntityRoundTripsAllFields() {
        val domain = ImportedTransaction(
            id = "tx-1",
            date = "2026-12-20",
            description = "Supermarket",
            amount = BigDecimal("1499.50"),
            type = ImportedTransactionType.DEBIT,
            notes = "Monthly stock-up",
            tags = listOf("food", "home"),
            paymentMethod = "UPI",
            categoryOverride = "Groceries",
            walletId = "wallet-1",
        )
        val roundTripped = TransactionEntity.fromDomain("acc-1", domain).toDomain()
        assertEquals(domain, roundTripped)
    }

    @Test
    fun emiPlanAndInstallmentEntitiesRoundTrip() {
        val installments = listOf(
            EmiScheduleInstallment(
                number = 1,
                dueDate = "2026-01-10",
                payment = BigDecimal("5000.00"),
                principal = BigDecimal("4200.00"),
                interest = BigDecimal("800.00"),
                remainingBalance = BigDecimal("45800.00"),
                isPaid = true,
            ),
        )
        val domain = EmiPlan(
            id = "emi-1",
            name = "Phone EMI",
            lender = "HDFC",
            monthlyAmount = BigDecimal("5000.00"),
            totalInstallments = 12,
            paidInstallments = 1,
            nextDueDate = "2026-02-10",
            notes = "No-cost",
            emiType = "Consumer",
            totalLoanAmount = BigDecimal("60000.00"),
            currentOutstanding = BigDecimal("45800.00"),
            interestRatePerMonth = BigDecimal("1.00"),
            interestRatePerAnnum = BigDecimal("12.00"),
            startedDate = "2026-01-10",
            scheduleInstallments = installments,
            scheduleDocumentId = "doc-1",
            scheduleDocumentName = "schedule.pdf",
        )
        val planEntity = EmiPlanEntity.fromDomain("acc-1", domain, sortOrder = 0)
        val rowEntities = installments.map { EmiInstallmentEntity.fromDomain("acc-1", domain.id, it) }
        assertEquals(domain, planEntity.toDomain(rowEntities.map(EmiInstallmentEntity::toDomain)))
    }

    @Test
    fun walletGoalBillAndNotificationEntitiesRoundTrip() {
        val wallet = Wallet(
            id = "w-1",
            name = "Primary Card",
            type = WalletType.CREDIT_CARD,
            openingBalance = BigDecimal("12000.00"),
            creditLimit = BigDecimal("100000.00"),
            billingDay = 15,
        )
        assertEquals(wallet, WalletEntity.fromDomain("acc-1", wallet, sortOrder = 0).toDomain())

        val goal = SavingsGoal(
            id = "g-1",
            name = "Emergency Fund",
            targetAmount = BigDecimal("200000.00"),
            savedAmount = BigDecimal("55000.00"),
            targetDate = "2027-12-31",
        )
        assertEquals(goal, SavingsGoalEntity.fromDomain("acc-1", goal, sortOrder = 0).toDomain())

        val bill = TrackedBillState(
            merchantKey = "netflix",
            status = TrackedBillStatus.PAID,
            lastUpdatedDate = "2026-12-05",
        )
        assertEquals(bill, TrackedBillStateEntity.fromDomain("acc-1", bill).toDomain())

        val message = NotificationMessage(
            id = "n-1",
            title = "Budget alert",
            body = "You reached 80% of your budget.",
            category = NotificationCategory.INBOX,
            timestampMillis = 1766480000000L,
            isRead = false,
        )
        assertEquals(message, NotificationMessageEntity.fromDomain("acc-1", message).toDomain())
    }
}
