package com.example.finvault

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.finvault.presentation.utils.EmiInstallmentEntity
import com.example.finvault.presentation.utils.EmiPlanEntity
import com.example.finvault.presentation.utils.NotificationMessageEntity
import com.example.finvault.presentation.utils.FinVaultDatabase
import com.example.finvault.presentation.utils.TransactionEntity
import java.math.BigDecimal
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FinVaultRoomDatabaseTest {

    private lateinit var database: FinVaultDatabase

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder<FinVaultDatabase>(context)
            .setDriver(AndroidSQLiteDriver())
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun transactionsAreStrictlyScopedByAccount() = runBlocking {
        val dao = database.transactionDao()
        dao.replaceSession(
            accountId = "acc-a",
            transactions = listOf(
                TransactionEntity(
                    accountId = "acc-a",
                    id = "tx-1",
                    date = "2026-12-20",
                    description = "Coffee",
                    amount = BigDecimal("250.00"),
                    type = "DEBIT",
                    tags = listOf("food", "morning"),
                ),
            ),
            sourceName = "a.csv",
            updatedAtMillis = 100L,
        )
        dao.replaceSession(
            accountId = "acc-b",
            transactions = listOf(
                TransactionEntity(
                    accountId = "acc-b",
                    id = "tx-1",
                    date = "2026-12-21",
                    description = "Salary",
                    amount = BigDecimal("85000.00"),
                    type = "CREDIT",
                ),
            ),
            sourceName = "b.csv",
            updatedAtMillis = 200L,
        )

        val accountA = dao.getTransactions("acc-a")
        val accountB = dao.getTransactions("acc-b")
        assertEquals(1, accountA.size)
        assertEquals("Coffee", accountA.first().description)
        assertEquals(listOf("food", "morning"), accountA.first().tags)
        assertEquals(1, accountB.size)
        assertEquals("Salary", accountB.first().description)
        assertEquals("a.csv", dao.getSession("acc-a")?.sourceName)
        assertEquals("b.csv", dao.getSession("acc-b")?.sourceName)
    }

    @Test
    fun deletingEmiPlanCascadesInstallments() = runBlocking {
        val dao = database.emiDao()
        val plan = EmiPlanEntity(
            accountId = "acc-a",
            id = "emi-1",
            name = "Laptop",
            lender = "ICICI",
            monthlyAmount = BigDecimal("5000.00"),
            totalInstallments = 2,
            paidInstallments = 0,
            nextDueDate = "2027-01-05",
            notes = "",
        )
        val rows = listOf(
            EmiInstallmentEntity("acc-a", "emi-1", 1, "2027-01-05", BigDecimal("5000.00")),
            EmiInstallmentEntity("acc-a", "emi-1", 2, "2027-02-05", BigDecimal("5000.00")),
        )
        dao.savePlanWithInstallments(plan, rows)
        assertEquals(2, dao.getInstallmentsForPlan("acc-a", "emi-1").size)

        dao.deletePlan("acc-a", "emi-1")
        assertEquals(0, dao.countPlans("acc-a"))
        assertTrue(dao.getInstallmentsForPlan("acc-a", "emi-1").isEmpty())
    }

    @Test
    fun notificationsTrimOverflowKeepsNewest() = runBlocking {
        val dao = database.notificationDao()
        val messages = (1..5).map { idx ->
            NotificationMessageEntity(
                accountId = "acc-a",
                id = "n-$idx",
                title = "Title $idx",
                body = "Body $idx",
                category = "INBOX",
                timestampMillis = idx * 1000L,
            )
        }
        dao.upsertMessages(messages)
        dao.trimOverflow("acc-a", maxCount = 3)

        val remaining = dao.getMessages("acc-a")
        assertEquals(listOf("n-5", "n-4", "n-3"), remaining.map(NotificationMessageEntity::id))
    }
}
