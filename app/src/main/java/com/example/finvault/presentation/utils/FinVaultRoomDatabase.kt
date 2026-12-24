package com.example.finvault.presentation.utils

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.room3.ColumnInfo
import androidx.room3.ColumnTypeConverter
import androidx.room3.ColumnTypeConverters
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.RoomDatabase
import androidx.room3.Transaction
import com.example.finvault.domain.model.EmiPlan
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
import dagger.hilt.android.qualifiers.ApplicationContext
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

@Database(
    entities = [
        TransactionEntity::class,
        TransactionSessionEntity::class,
        EmiPlanEntity::class,
        EmiInstallmentEntity::class,
        WalletEntity::class,
        SavingsGoalEntity::class,
        TrackedBillStateEntity::class,
        NotificationMessageEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@ColumnTypeConverters(RoomConverters::class)
abstract class FinVaultDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun emiDao(): EmiDao
    abstract fun walletDao(): WalletDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun trackedBillDao(): TrackedBillDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        const val DATABASE_NAME = "finvault.db"
    }
}

@Entity(
    tableName = "transactions",
    primaryKeys = ["account_id", "id"],
    indices = [
        Index(value = ["account_id", "date"]),
        Index(value = ["account_id", "wallet_id"]),
        Index(value = ["account_id", "type", "date"]),
    ],
)
data class TransactionEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    val id: String,
    val date: String,
    val description: String,
    val amount: BigDecimal,
    val type: String,
    val notes: String = "",
    val tags: List<String> = emptyList(),
    @ColumnInfo(name = "payment_method") val paymentMethod: String? = null,
    @ColumnInfo(name = "category_override") val categoryOverride: String? = null,
    @ColumnInfo(name = "wallet_id") val walletId: String? = null,
) {
    fun toDomain(): ImportedTransaction = ImportedTransaction(
        id = id,
        date = date,
        description = description,
        amount = amount,
        type = runCatching { ImportedTransactionType.valueOf(type) }
            .getOrDefault(ImportedTransactionType.DEBIT),
        notes = notes,
        tags = tags,
        paymentMethod = paymentMethod?.takeIf { it.isNotBlank() },
        categoryOverride = categoryOverride?.takeIf { it.isNotBlank() },
        walletId = walletId?.takeIf { it.isNotBlank() },
    )

    companion object {
        fun fromDomain(accountId: String, tx: ImportedTransaction): TransactionEntity =
            TransactionEntity(
                accountId = accountId,
                id = tx.id,
                date = tx.date,
                description = tx.description,
                amount = tx.amount,
                type = tx.type.name,
                notes = tx.notes,
                tags = tx.tags,
                paymentMethod = tx.paymentMethod?.takeIf { it.isNotBlank() },
                categoryOverride = tx.categoryOverride?.takeIf { it.isNotBlank() },
                walletId = tx.walletId?.takeIf { it.isNotBlank() },
            )
    }
}

@Entity(
    tableName = "transaction_sessions",
    primaryKeys = ["account_id"],
)
data class TransactionSessionEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "source_name") val sourceName: String?,
    @ColumnInfo(name = "updated_at_millis") val updatedAtMillis: Long,
)

@Entity(
    tableName = "emi_plans",
    primaryKeys = ["account_id", "id"],
)
data class EmiPlanEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    val id: String,
    val name: String,
    val lender: String,
    @ColumnInfo(name = "monthly_amount") val monthlyAmount: BigDecimal,
    @ColumnInfo(name = "total_installments") val totalInstallments: Int,
    @ColumnInfo(name = "paid_installments") val paidInstallments: Int,
    @ColumnInfo(name = "next_due_date") val nextDueDate: String,
    val notes: String,
    @ColumnInfo(name = "emi_type") val emiType: String = "",
    @ColumnInfo(name = "total_loan_amount") val totalLoanAmount: BigDecimal = BigDecimal.ZERO,
    @ColumnInfo(name = "current_outstanding") val currentOutstanding: BigDecimal = BigDecimal.ZERO,
    @ColumnInfo(name = "interest_rate_per_month") val interestRatePerMonth: BigDecimal = BigDecimal.ZERO,
    @ColumnInfo(name = "interest_rate_per_annum") val interestRatePerAnnum: BigDecimal = BigDecimal.ZERO,
    @ColumnInfo(name = "started_date") val startedDate: String = "",
    @ColumnInfo(name = "schedule_document_id") val scheduleDocumentId: String = "",
    @ColumnInfo(name = "schedule_document_name") val scheduleDocumentName: String = "",
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
) {
    fun toDomain(installments: List<EmiScheduleInstallment>): EmiPlan = EmiPlan(
        id = id,
        name = name,
        lender = lender,
        monthlyAmount = monthlyAmount,
        totalInstallments = totalInstallments,
        paidInstallments = paidInstallments,
        nextDueDate = nextDueDate,
        notes = notes,
        emiType = emiType,
        totalLoanAmount = totalLoanAmount,
        currentOutstanding = currentOutstanding,
        interestRatePerMonth = interestRatePerMonth,
        interestRatePerAnnum = interestRatePerAnnum,
        startedDate = startedDate,
        scheduleInstallments = installments,
        scheduleDocumentId = scheduleDocumentId,
        scheduleDocumentName = scheduleDocumentName,
    )

    companion object {
        fun fromDomain(accountId: String, plan: EmiPlan, sortOrder: Int): EmiPlanEntity =
            EmiPlanEntity(
                accountId = accountId,
                id = plan.id,
                name = plan.name,
                lender = plan.lender,
                monthlyAmount = plan.monthlyAmount,
                totalInstallments = plan.totalInstallments,
                paidInstallments = plan.paidInstallments,
                nextDueDate = plan.nextDueDate,
                notes = plan.notes,
                emiType = plan.emiType,
                totalLoanAmount = plan.totalLoanAmount,
                currentOutstanding = plan.currentOutstanding,
                interestRatePerMonth = plan.interestRatePerMonth,
                interestRatePerAnnum = plan.interestRatePerAnnum,
                startedDate = plan.startedDate,
                scheduleDocumentId = plan.scheduleDocumentId,
                scheduleDocumentName = plan.scheduleDocumentName,
                sortOrder = sortOrder,
            )
    }
}

@Entity(
    tableName = "emi_installments",
    primaryKeys = ["account_id", "emi_plan_id", "number"],
    foreignKeys = [
        ForeignKey(
            entity = EmiPlanEntity::class,
            parentColumns = ["account_id", "id"],
            childColumns = ["account_id", "emi_plan_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["account_id", "emi_plan_id"]),
    ],
)
data class EmiInstallmentEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "emi_plan_id") val emiPlanId: String,
    val number: Int,
    @ColumnInfo(name = "due_date") val dueDate: String,
    val payment: BigDecimal? = null,
    val principal: BigDecimal? = null,
    val interest: BigDecimal? = null,
    @ColumnInfo(name = "remaining_balance") val remainingBalance: BigDecimal? = null,
    @ColumnInfo(name = "is_paid") val isPaid: Boolean? = null,
) {
    fun toDomain(): EmiScheduleInstallment = EmiScheduleInstallment(
        number = number,
        dueDate = dueDate,
        payment = payment,
        principal = principal,
        interest = interest,
        remainingBalance = remainingBalance,
        isPaid = isPaid,
    )

    companion object {
        fun fromDomain(
            accountId: String,
            emiPlanId: String,
            row: EmiScheduleInstallment,
        ): EmiInstallmentEntity = EmiInstallmentEntity(
            accountId = accountId,
            emiPlanId = emiPlanId,
            number = row.number,
            dueDate = row.dueDate,
            payment = row.payment,
            principal = row.principal,
            interest = row.interest,
            remainingBalance = row.remainingBalance,
            isPaid = row.isPaid,
        )
    }
}

@Entity(
    tableName = "wallets",
    primaryKeys = ["account_id", "id"],
)
data class WalletEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    val id: String,
    val name: String,
    val type: String,
    @ColumnInfo(name = "opening_balance") val openingBalance: BigDecimal,
    @ColumnInfo(name = "credit_limit") val creditLimit: BigDecimal? = null,
    @ColumnInfo(name = "billing_day") val billingDay: Int? = null,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
) {
    fun toDomain(): Wallet = Wallet(
        id = id,
        name = name,
        type = WalletType.fromStored(type),
        openingBalance = openingBalance,
        creditLimit = creditLimit,
        billingDay = billingDay,
    )

    companion object {
        fun fromDomain(accountId: String, wallet: Wallet, sortOrder: Int): WalletEntity =
            WalletEntity(
                accountId = accountId,
                id = wallet.id,
                name = wallet.name,
                type = wallet.type.name,
                openingBalance = wallet.openingBalance,
                creditLimit = wallet.creditLimit,
                billingDay = wallet.billingDay,
                sortOrder = sortOrder,
            )
    }
}

@Entity(
    tableName = "savings_goals",
    primaryKeys = ["account_id", "id"],
)
data class SavingsGoalEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    val id: String,
    val name: String,
    @ColumnInfo(name = "target_amount") val targetAmount: BigDecimal,
    @ColumnInfo(name = "saved_amount") val savedAmount: BigDecimal,
    @ColumnInfo(name = "target_date") val targetDate: String = "",
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
) {
    fun toDomain(): SavingsGoal = SavingsGoal(
        id = id,
        name = name,
        targetAmount = targetAmount,
        savedAmount = savedAmount,
        targetDate = targetDate,
    )

    companion object {
        fun fromDomain(accountId: String, goal: SavingsGoal, sortOrder: Int): SavingsGoalEntity =
            SavingsGoalEntity(
                accountId = accountId,
                id = goal.id,
                name = goal.name,
                targetAmount = goal.targetAmount,
                savedAmount = goal.savedAmount,
                targetDate = goal.targetDate,
                sortOrder = sortOrder,
            )
    }
}

@Entity(
    tableName = "tracked_bill_states",
    primaryKeys = ["account_id", "merchant_key"],
)
data class TrackedBillStateEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "merchant_key") val merchantKey: String,
    val status: String,
    @ColumnInfo(name = "last_updated_date") val lastUpdatedDate: String = "",
) {
    fun toDomain(): TrackedBillState = TrackedBillState(
        merchantKey = merchantKey,
        status = TrackedBillStatus.fromStored(status),
        lastUpdatedDate = lastUpdatedDate,
    )

    companion object {
        fun fromDomain(accountId: String, state: TrackedBillState): TrackedBillStateEntity =
            TrackedBillStateEntity(
                accountId = accountId,
                merchantKey = state.merchantKey,
                status = state.status.name,
                lastUpdatedDate = state.lastUpdatedDate,
            )
    }
}

@Entity(
    tableName = "notifications",
    primaryKeys = ["account_id", "id"],
    indices = [
        Index(value = ["account_id", "category", "timestamp_millis"]),
    ],
)
data class NotificationMessageEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    val id: String,
    val title: String,
    val body: String,
    val category: String,
    @ColumnInfo(name = "timestamp_millis") val timestampMillis: Long,
    @ColumnInfo(name = "is_read") val isRead: Boolean = false,
) {
    fun toDomain(): NotificationMessage = NotificationMessage(
        id = id,
        title = title,
        body = body,
        category = NotificationCategory.fromStored(category) ?: NotificationCategory.INBOX,
        timestampMillis = timestampMillis,
        isRead = isRead,
    )

    companion object {
        fun fromDomain(accountId: String, message: NotificationMessage): NotificationMessageEntity =
            NotificationMessageEntity(
                accountId = accountId,
                id = message.id,
                title = message.title,
                body = message.body,
                category = message.category.name,
                timestampMillis = message.timestampMillis,
                isRead = message.isRead,
            )
    }
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE account_id = :accountId ORDER BY date DESC, rowid ASC")
    fun observeTransactions(accountId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE account_id = :accountId ORDER BY date DESC, rowid ASC")
    suspend fun getTransactions(accountId: String): List<TransactionEntity>

    @Query("SELECT * FROM transaction_sessions WHERE account_id = :accountId LIMIT 1")
    fun observeSession(accountId: String): Flow<TransactionSessionEntity?>

    @Query("SELECT * FROM transaction_sessions WHERE account_id = :accountId LIMIT 1")
    suspend fun getSession(accountId: String): TransactionSessionEntity?

    @Query("SELECT COUNT(*) FROM transactions WHERE account_id = :accountId")
    suspend fun countTransactions(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(item: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(items: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: TransactionSessionEntity)

    @Query("DELETE FROM transactions WHERE account_id = :accountId AND id IN (:ids)")
    suspend fun deleteTransactionsByIds(accountId: String, ids: List<String>)

    @Query("DELETE FROM transactions WHERE account_id = :accountId")
    suspend fun deleteAllForAccount(accountId: String)

    @Query("DELETE FROM transaction_sessions WHERE account_id = :accountId")
    suspend fun deleteSessionForAccount(accountId: String)

    @Query(
        """
        UPDATE transactions
        SET category_override = :category
        WHERE account_id = :accountId AND id IN (:ids)
        """,
    )
    suspend fun updateCategoryForIds(accountId: String, ids: List<String>, category: String?)

    @Transaction
    suspend fun replaceSession(
        accountId: String,
        transactions: List<TransactionEntity>,
        sourceName: String?,
        updatedAtMillis: Long,
    ) {
        deleteAllForAccount(accountId)
        if (transactions.isEmpty()) {
            deleteSessionForAccount(accountId)
        } else {
            upsertTransactions(transactions)
            upsertSession(
                TransactionSessionEntity(
                    accountId = accountId,
                    sourceName = sourceName,
                    updatedAtMillis = updatedAtMillis,
                ),
            )
        }
    }
}

@Dao
interface EmiDao {
    @Query("SELECT * FROM emi_plans WHERE account_id = :accountId ORDER BY sort_order ASC, rowid ASC")
    fun observePlans(accountId: String): Flow<List<EmiPlanEntity>>

    @Query("SELECT * FROM emi_plans WHERE account_id = :accountId ORDER BY sort_order ASC, rowid ASC")
    suspend fun getPlans(accountId: String): List<EmiPlanEntity>

    @Query(
        """
        SELECT * FROM emi_installments
        WHERE account_id = :accountId
        ORDER BY emi_plan_id ASC, number ASC
        """,
    )
    fun observeInstallments(accountId: String): Flow<List<EmiInstallmentEntity>>

    @Query(
        """
        SELECT * FROM emi_installments
        WHERE account_id = :accountId AND emi_plan_id = :planId
        ORDER BY number ASC
        """,
    )
    suspend fun getInstallmentsForPlan(accountId: String, planId: String): List<EmiInstallmentEntity>

    @Query("SELECT COUNT(*) FROM emi_plans WHERE account_id = :accountId")
    suspend fun countPlans(accountId: String): Int

    @Query("SELECT COALESCE(MIN(sort_order), 0) FROM emi_plans WHERE account_id = :accountId")
    suspend fun minSortOrder(accountId: String): Int

    @Query("SELECT * FROM emi_plans WHERE account_id = :accountId AND id = :id LIMIT 1")
    suspend fun getPlanById(accountId: String, id: String): EmiPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: EmiPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlans(plans: List<EmiPlanEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInstallments(installments: List<EmiInstallmentEntity>)

    @Query("DELETE FROM emi_plans WHERE account_id = :accountId AND id = :id")
    suspend fun deletePlan(accountId: String, id: String)

    @Query("DELETE FROM emi_installments WHERE account_id = :accountId AND emi_plan_id = :planId")
    suspend fun deleteInstallmentsForPlan(accountId: String, planId: String)

    @Query("DELETE FROM emi_plans WHERE account_id = :accountId")
    suspend fun deleteAllPlansForAccount(accountId: String)

    @Transaction
    suspend fun savePlanWithInstallments(
        plan: EmiPlanEntity,
        installments: List<EmiInstallmentEntity>,
    ) {
        upsertPlan(plan)
        deleteInstallmentsForPlan(plan.accountId, plan.id)
        if (installments.isNotEmpty()) {
            upsertInstallments(installments)
        }
    }

    @Transaction
    suspend fun replaceAllForAccount(
        accountId: String,
        plans: List<EmiPlanEntity>,
        installments: List<EmiInstallmentEntity>,
    ) {
        deleteAllPlansForAccount(accountId)
        if (plans.isNotEmpty()) {
            upsertPlans(plans)
        }
        if (installments.isNotEmpty()) {
            upsertInstallments(installments)
        }
    }
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE account_id = :accountId ORDER BY sort_order ASC, rowid ASC")
    fun observeWallets(accountId: String): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets WHERE account_id = :accountId ORDER BY sort_order ASC, rowid ASC")
    suspend fun getWallets(accountId: String): List<WalletEntity>

    @Query("SELECT * FROM wallets WHERE account_id = :accountId AND id = :id LIMIT 1")
    suspend fun getWalletById(accountId: String, id: String): WalletEntity?

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM wallets WHERE account_id = :accountId")
    suspend fun nextSortOrder(accountId: String): Int

    @Query("SELECT COUNT(*) FROM wallets WHERE account_id = :accountId")
    suspend fun countWallets(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallet(wallet: WalletEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallets(wallets: List<WalletEntity>)

    @Query("DELETE FROM wallets WHERE account_id = :accountId AND id = :id")
    suspend fun deleteWallet(accountId: String, id: String)
}

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals WHERE account_id = :accountId ORDER BY sort_order ASC, rowid ASC")
    fun observeGoals(accountId: String): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals WHERE account_id = :accountId ORDER BY sort_order ASC, rowid ASC")
    suspend fun getGoals(accountId: String): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE account_id = :accountId AND id = :id LIMIT 1")
    suspend fun getGoalById(accountId: String, id: String): SavingsGoalEntity?

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM savings_goals WHERE account_id = :accountId")
    suspend fun nextSortOrder(accountId: String): Int

    @Query("SELECT COUNT(*) FROM savings_goals WHERE account_id = :accountId")
    suspend fun countGoals(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: SavingsGoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoals(goals: List<SavingsGoalEntity>)

    @Query("DELETE FROM savings_goals WHERE account_id = :accountId AND id = :id")
    suspend fun deleteGoal(accountId: String, id: String)
}

@Dao
interface TrackedBillDao {
    @Query("SELECT * FROM tracked_bill_states WHERE account_id = :accountId")
    fun observeStates(accountId: String): Flow<List<TrackedBillStateEntity>>

    @Query("SELECT * FROM tracked_bill_states WHERE account_id = :accountId")
    suspend fun getStates(accountId: String): List<TrackedBillStateEntity>

    @Query("SELECT COUNT(*) FROM tracked_bill_states WHERE account_id = :accountId")
    suspend fun countStates(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertState(state: TrackedBillStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStates(states: List<TrackedBillStateEntity>)

    @Query("DELETE FROM tracked_bill_states WHERE account_id = :accountId AND merchant_key = :merchantKey")
    suspend fun deleteState(accountId: String, merchantKey: String)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE account_id = :accountId ORDER BY timestamp_millis DESC")
    fun observeMessages(accountId: String): Flow<List<NotificationMessageEntity>>

    @Query("SELECT * FROM notifications WHERE account_id = :accountId ORDER BY timestamp_millis DESC")
    suspend fun getMessages(accountId: String): List<NotificationMessageEntity>

    @Query("SELECT id FROM notifications WHERE account_id = :accountId AND id IN (:ids)")
    suspend fun getExistingIds(accountId: String, ids: List<String>): List<String>

    @Query("SELECT COUNT(*) FROM notifications WHERE account_id = :accountId")
    suspend fun countMessages(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: NotificationMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<NotificationMessageEntity>)

    @Query("UPDATE notifications SET is_read = 1 WHERE account_id = :accountId AND id = :id")
    suspend fun markAsRead(accountId: String, id: String)

    @Query("UPDATE notifications SET is_read = 1 WHERE account_id = :accountId")
    suspend fun markAllAsRead(accountId: String)

    @Query("UPDATE notifications SET is_read = 1 WHERE account_id = :accountId AND category = :category")
    suspend fun markCategoryAsRead(accountId: String, category: String)

    @Query(
        """
        UPDATE notifications
        SET category = :category, is_read = 1
        WHERE account_id = :accountId AND id = :id
        """,
    )
    suspend fun moveToCategory(accountId: String, id: String, category: String)

    @Query("DELETE FROM notifications WHERE account_id = :accountId AND id = :id")
    suspend fun deleteMessage(accountId: String, id: String)

    @Query("DELETE FROM notifications WHERE account_id = :accountId AND category = :category")
    suspend fun clearCategory(accountId: String, category: String)

    @Query(
        """
        DELETE FROM notifications
        WHERE account_id = :accountId
          AND id NOT IN (
              SELECT id FROM notifications
              WHERE account_id = :accountId
              ORDER BY timestamp_millis DESC
              LIMIT :maxCount
          )
        """,
    )
    suspend fun trimOverflow(accountId: String, maxCount: Int)
}

class RoomConverters {
    @ColumnTypeConverter
    fun fromBigDecimal(value: BigDecimal?): String? = value?.toPlainString()

    @ColumnTypeConverter
    fun toBigDecimal(value: String?): BigDecimal? = value?.takeIf { it.isNotBlank() }?.toBigDecimalOrNull()

    @ColumnTypeConverter
    fun fromStringList(values: List<String>?): String {
        if (values.isNullOrEmpty()) return ""
        return values.joinToString(separator = TAG_DELIMITER.toString()) { item ->
            item.replace(ESCAPE_CHAR.toString(), "$ESCAPE_CHAR$ESCAPE_CHAR")
                .replace(TAG_DELIMITER.toString(), "$ESCAPE_CHAR$ESCAPED_DELIMITER")
        }
    }

    @ColumnTypeConverter
    fun toStringList(raw: String?): List<String> {
        if (raw.isNullOrEmpty()) return emptyList()
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var escaping = false
        for (ch in raw) {
            when {
                escaping -> {
                    if (ch == ESCAPED_DELIMITER) {
                        current.append(TAG_DELIMITER)
                    } else {
                        current.append(ch)
                    }
                    escaping = false
                }
                ch == ESCAPE_CHAR -> escaping = true
                ch == TAG_DELIMITER -> {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        current.clear()
                    }
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) {
            result.add(current.toString())
        }
        return result
    }

    private companion object {
        const val TAG_DELIMITER = '\u001F'
        const val ESCAPE_CHAR = '\\'
        const val ESCAPED_DELIMITER = 'u'
    }
}

@Singleton
class RoomLegacyMigrationFlags @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val dataStore = context.settingsDataStore

    suspend fun isMigrated(domain: String, accountId: String): Boolean {
        val key = keyFor(domain, accountId)
        return dataStore.data.first()[key] == true
    }

    suspend fun markMigrated(domain: String, accountId: String) {
        val key = keyFor(domain, accountId)
        dataStore.edit { prefs -> prefs[key] = true }
    }

    private fun keyFor(domain: String, accountId: String) =
        booleanPreferencesKey(
            AccountScopeKey.scopedPreferenceKey("room_migrated_$domain", accountId),
        )

    companion object {
        const val DOMAIN_TRANSACTIONS = "transactions"
        const val DOMAIN_EMIS = "emis"
        const val DOMAIN_WALLETS = "wallets"
        const val DOMAIN_SAVINGS_GOALS = "savings_goals"
        const val DOMAIN_TRACKED_BILLS = "tracked_bills"
        const val DOMAIN_NOTIFICATIONS = "notifications"
    }
}
