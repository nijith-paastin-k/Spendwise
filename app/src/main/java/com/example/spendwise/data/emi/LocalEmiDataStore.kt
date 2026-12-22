package com.example.spendwise.data.emi

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.spendwise.domain.auth.AccountScopeKey
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.emi.EmiRepository
import com.example.spendwise.domain.emi.EmiScheduleCalculations
import com.example.spendwise.ui.widget.SpendwiseWidgetUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.emiDataStore by preferencesDataStore(name = "emi_store")

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class LocalEmiDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : EmiRepository {
    private val appContext = context.applicationContext
    private val dataStore = context.emiDataStore

    override val plans: Flow<List<EmiPlan>> = authRepository.currentAccount.flatMapLatest { account ->
        if (account == null) {
            flowOf(emptyList())
        } else {
            val key = scopedKeyFor(account.id)
            dataStore.data.map { preferences ->
                readWithLegacyMigration(preferences, key, account.id)
            }
        }
    }

    override suspend fun savePlan(plan: EmiPlan) {
        val accountId = activeAccountIdOrNull() ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { preferences ->
            val current = readWithLegacyMigration(preferences, key, accountId).toMutableList()
            val existingIndex = current.indexOfFirst { it.id == plan.id }
            if (existingIndex >= 0) {
                current[existingIndex] = plan
            } else {
                current.add(0, plan)
            }
            preferences[key] = encodePlans(current)
            claimLegacyOwner(preferences, accountId)
        }
        SpendwiseWidgetUpdater.requestUpdate(appContext)
    }

    override suspend fun replaceAllPlans(plans: List<EmiPlan>) {
        val accountId = activeAccountIdOrNull() ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { preferences ->
            preferences[key] = encodePlans(plans)
            claimLegacyOwner(preferences, accountId)
        }
        SpendwiseWidgetUpdater.requestUpdate(appContext)
    }

    override suspend fun deletePlan(id: String) {
        val accountId = activeAccountIdOrNull() ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { preferences ->
            val updated = readWithLegacyMigration(preferences, key, accountId).filterNot { it.id == id }
            preferences[key] = encodePlans(updated)
            claimLegacyOwner(preferences, accountId)
        }
        SpendwiseWidgetUpdater.requestUpdate(appContext)
    }

    override suspend fun markInstallmentPaid(id: String) {
        val accountId = activeAccountIdOrNull() ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { preferences ->
            val updated = readWithLegacyMigration(preferences, key, accountId).map { plan ->
                if (plan.id == id && plan.paidInstallments < plan.totalInstallments) {
                    val completedInstallments = plan.paidInstallments + 1
                    plan.copy(
                        paidInstallments = completedInstallments,
                        nextDueDate = plan.nextDueDateFor(completedInstallments),
                    )
                } else {
                    plan
                }
            }
            preferences[key] = encodePlans(updated)
            claimLegacyOwner(preferences, accountId)
        }
        SpendwiseWidgetUpdater.requestUpdate(appContext)
    }

    private suspend fun activeAccountIdOrNull(): String? =
        AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id)

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    private fun readWithLegacyMigration(
        preferences: Preferences,
        scopedKey: Preferences.Key<String>,
        accountId: String,
    ): List<EmiPlan> {
        val scopedRaw = preferences[scopedKey]
        if (scopedRaw != null) return decodePlans(scopedRaw)
        val allowLegacy = AccountScopeKey.shouldReadLegacyValue(
            legacyOwner = preferences[LEGACY_OWNER_KEY],
            accountId = accountId,
        )
        return if (allowLegacy) decodePlans(preferences[LEGACY_PLANS_JSON_KEY]) else emptyList()
    }

    private fun claimLegacyOwner(
        preferences: androidx.datastore.preferences.core.MutablePreferences,
        accountId: String,
    ) {
        if (preferences[LEGACY_OWNER_KEY] == null) {
            preferences[LEGACY_OWNER_KEY] = accountId
        }
        if (AccountScopeKey.shouldReadLegacyValue(preferences[LEGACY_OWNER_KEY], accountId)) {
            preferences.remove(LEGACY_PLANS_JSON_KEY)
        }
    }

    private fun encodePlans(plans: List<EmiPlan>): String {
        val array = JSONArray()
        plans.forEach { plan ->
            array.put(
                JSONObject().apply {
                    put("id", plan.id)
                    put("name", plan.name)
                    put("emiType", plan.emiType)
                    put("lender", plan.lender)
                    put("totalLoanAmount", plan.totalLoanAmount.toPlainString())
                    put("currentOutstanding", plan.currentOutstanding.toPlainString())
                    put("monthlyAmount", plan.monthlyAmount.toPlainString())
                    put("interestRatePerMonth", plan.interestRatePerMonth.toPlainString())
                    put("interestRatePerAnnum", plan.interestRatePerAnnum.toPlainString())
                    put("totalInstallments", plan.totalInstallments)
                    put("paidInstallments", plan.paidInstallments)
                    put("startedDate", plan.startedDate)
                    put("nextDueDate", plan.nextDueDate)
                    put("notes", plan.notes)
                    put("scheduleDocumentId", plan.scheduleDocumentId)
                    put("scheduleDocumentName", plan.scheduleDocumentName)
                    if (plan.scheduleInstallments.isNotEmpty()) {
                        put("scheduleInstallments", encodeScheduleInstallments(plan.scheduleInstallments))
                    }
                },
            )
        }
        return array.toString()
    }

    private fun decodePlans(raw: String?): List<EmiPlan> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val monthlyAmount = obj.optString("monthlyAmount").toBigDecimalOrNull()
                        ?.takeIf { it > BigDecimal.ZERO } ?: continue
                    val total = obj.optInt("totalInstallments", 0).coerceAtLeast(1)
                    val paid = obj.optInt("paidInstallments", 0).coerceIn(0, total)
                    add(
                        EmiPlan(
                            id = id,
                            name = name,
                            emiType = obj.optString("emiType"),
                            lender = obj.optString("lender"),
                            totalLoanAmount = obj.optString("totalLoanAmount")
                                .toBigDecimalOrNull() ?: BigDecimal.ZERO,
                            currentOutstanding = obj.optString("currentOutstanding")
                                .toBigDecimalOrNull() ?: BigDecimal.ZERO,
                            monthlyAmount = monthlyAmount,
                            interestRatePerMonth = obj.optString("interestRatePerMonth")
                                .toBigDecimalOrNull() ?: BigDecimal.ZERO,
                            interestRatePerAnnum = obj.optString("interestRatePerAnnum")
                                .toBigDecimalOrNull() ?: BigDecimal.ZERO,
                            totalInstallments = total,
                            paidInstallments = paid,
                            startedDate = obj.optString("startedDate")
                                .ifBlank {
                                    EmiScheduleCalculations.firstDateFromMonthYear(
                                        obj.optString("startedMonthYear"),
                                    )
                                },
                            nextDueDate = obj.optString("nextDueDate"),
                            notes = obj.optString("notes"),
                            scheduleInstallments = decodeScheduleInstallments(
                                obj.optJSONArray("scheduleInstallments"),
                            ),
                            scheduleDocumentId = obj.optString("scheduleDocumentId"),
                            scheduleDocumentName = obj.optString("scheduleDocumentName"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    internal companion object {
        const val BASE_KEY_NAME = "emi_plans_json"
        val LEGACY_PLANS_JSON_KEY = stringPreferencesKey(BASE_KEY_NAME)
        private val LEGACY_OWNER_KEY = stringPreferencesKey("emi_legacy_owner")

        fun encodeScheduleInstallments(
            installments: List<com.example.spendwise.domain.emi.EmiScheduleInstallment>,
        ): JSONArray = JSONArray().apply {
            installments.forEach { row ->
                put(
                    JSONObject().apply {
                        put("number", row.number)
                        put("dueDate", row.dueDate)
                        row.payment?.let { put("payment", it.toPlainString()) }
                        row.principal?.let { put("principal", it.toPlainString()) }
                        row.interest?.let { put("interest", it.toPlainString()) }
                        row.remainingBalance?.let { put("remainingBalance", it.toPlainString()) }
                        row.isPaid?.let { put("isPaid", it) }
                    },
                )
            }
        }

        fun decodeScheduleInstallments(
            array: JSONArray?,
        ): List<com.example.spendwise.domain.emi.EmiScheduleInstallment> {
            if (array == null) return emptyList()
            return buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val number = obj.optInt("number", 0)
                    if (number <= 0) continue
                    val dueDate = obj.optString("dueDate")
                    add(
                        com.example.spendwise.domain.emi.EmiScheduleInstallment(
                            number = number,
                            dueDate = dueDate,
                            payment = obj.optString("payment").takeIf { it.isNotBlank() }?.toBigDecimalOrNull(),
                            principal = obj.optString("principal").takeIf { it.isNotBlank() }?.toBigDecimalOrNull(),
                            interest = obj.optString("interest").takeIf { it.isNotBlank() }?.toBigDecimalOrNull(),
                            remainingBalance = obj.optString("remainingBalance")
                                .takeIf { it.isNotBlank() }
                                ?.toBigDecimalOrNull(),
                            isPaid = if (obj.has("isPaid") && !obj.isNull("isPaid")) {
                                obj.optBoolean("isPaid")
                            } else {
                                null
                            },
                        ),
                    )
                }
            }.sortedBy { it.number }
        }
    }
}
