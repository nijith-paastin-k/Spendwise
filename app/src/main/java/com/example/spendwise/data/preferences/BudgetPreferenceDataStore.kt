package com.example.spendwise.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.domain.auth.AccountScopeKey
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.preferences.BudgetPreferenceRepository
import com.example.spendwise.domain.preferences.BudgetPreferences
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
import org.json.JSONException
import org.json.JSONObject

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class BudgetPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : BudgetPreferenceRepository {
    private val appContext = context.applicationContext
    private val dataStore = context.settingsDataStore

    override val budgetPreferences: Flow<BudgetPreferences> =
        authRepository.currentAccount.flatMapLatest { account ->
            if (account == null) {
                flowOf(BudgetPreferences.DEFAULT)
            } else {
                val key = scopedKeyFor(account.id)
                dataStore.data.map { prefs ->
                    val raw = prefs[key] ?: if (
                        AccountScopeKey.shouldReadLegacyValue(prefs[LEGACY_OWNER_KEY], account.id)
                    ) {
                        prefs[BUDGET_PREFERENCES_KEY]
                    } else {
                        null
                    }
                    decodePreferences(raw)
                }
            }
        }

    override suspend fun setBudgetPreferences(preferences: BudgetPreferences) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { prefs ->
            prefs[key] = encodePreferences(preferences)
            if (prefs[LEGACY_OWNER_KEY] == null) {
                prefs[LEGACY_OWNER_KEY] = accountId
            }
            if (AccountScopeKey.shouldReadLegacyValue(prefs[LEGACY_OWNER_KEY], accountId)) {
                prefs.remove(BUDGET_PREFERENCES_KEY)
            }
        }
        SpendwiseWidgetUpdater.requestUpdate(appContext)
    }

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    companion object {
        private const val TAG = "BUDGET PREFS"
        private const val BASE_KEY_NAME = "budget_preferences_json"
        private val BUDGET_PREFERENCES_KEY = stringPreferencesKey(BASE_KEY_NAME)
        private val LEGACY_OWNER_KEY = stringPreferencesKey("budget_legacy_owner")

        fun encodePreferences(preferences: BudgetPreferences): String =
            JSONObject().apply {
                preferences.monthlyOverallBudget?.let {
                    put("monthlyOverall", it.toPlainString())
                }
                put("cycleStartDay", preferences.normalizedCycleStartDay)
                val categoriesObject = JSONObject()
                preferences.categoryBudgets.forEach { [category, limit] ->
                    categoriesObject.put(category, limit.toPlainString())
                }
                put("categoryBudgets", categoriesObject)
            }.toString()

        fun decodePreferences(raw: String?): BudgetPreferences {
            if (raw.isNullOrBlank()) return BudgetPreferences.DEFAULT
            return try {
                val root = JSONObject(raw)
                val overall = root.optString("monthlyOverall")
                    .toBigDecimalOrNull()
                    ?.takeIf { it > BigDecimal.ZERO }
                val cycleStartDay = root.optInt("cycleStartDay", BudgetPreferences.MIN_CYCLE_DAY)
                    .coerceIn(BudgetPreferences.MIN_CYCLE_DAY, BudgetPreferences.MAX_CYCLE_DAY)
                val categoriesObj = root.optJSONObject("categoryBudgets")
                val categories = buildMap {
                    if (categoriesObj != null) {
                        val keys = categoriesObj.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            val value = categoriesObj.optString(key)
                                .toBigDecimalOrNull()
                                ?.takeIf { it > BigDecimal.ZERO }
                                ?: continue
                            put(key, value)
                        }
                    }
                }
                BudgetPreferences(
                    monthlyOverallBudget = overall,
                    categoryBudgets = categories,
                    cycleStartDay = cycleStartDay,
                )
            } catch (exception: JSONException) {
                AppLog.e(TAG, "decodePreferences :: Corrupt budget preferences payload", exception)
                BudgetPreferences.DEFAULT
            }
        }
    }
}
