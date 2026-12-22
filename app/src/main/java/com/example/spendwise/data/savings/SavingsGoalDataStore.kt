package com.example.spendwise.data.savings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.data.preferences.settingsDataStore
import com.example.spendwise.domain.auth.AccountScopeKey
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.savings.SavingsGoal
import com.example.spendwise.domain.savings.SavingsGoalRepository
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
import org.json.JSONException
import org.json.JSONObject

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class SavingsGoalDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : SavingsGoalRepository {
    private val dataStore = context.settingsDataStore

    override val goals: Flow<List<SavingsGoal>> =
        authRepository.currentAccount.flatMapLatest { account ->
            if (account == null) {
                flowOf(emptyList())
            } else {
                val key = scopedKeyFor(account.id)
                dataStore.data.map { prefs -> decodeGoals(prefs[key]) }
            }
        }

    override suspend fun saveGoal(goal: SavingsGoal) {
        updateGoals { current ->
            val index = current.indexOfFirst { it.id == goal.id }
            if (index >= 0) {
                current.toMutableList().apply { set(index, goal) }
            } else {
                current + goal
            }
        }
    }

    override suspend fun contribute(goalId: String, amount: BigDecimal) {
        if (amount <= BigDecimal.ZERO) return
        updateGoals { current ->
            current.map { goal ->
                if (goal.id == goalId) {
                    goal.copy(savedAmount = goal.savedAmount + amount)
                } else {
                    goal
                }
            }
        }
    }

    override suspend fun deleteGoal(goalId: String) {
        updateGoals { current -> current.filterNot { it.id == goalId } }
    }

    private suspend fun updateGoals(transform: (List<SavingsGoal>) -> List<SavingsGoal>) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { prefs ->
            val updated = transform(decodeGoals(prefs[key]))
            prefs[key] = encodeGoals(updated)
        }
    }

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    companion object {
        private const val TAG = "SAVINGS GOALS"
        private const val BASE_KEY_NAME = "savings_goals_json"

        fun encodeGoals(goals: List<SavingsGoal>): String {
            val array = JSONArray()
            goals.forEach { goal ->
                array.put(
                    JSONObject().apply {
                        put("id", goal.id)
                        put("name", goal.name)
                        put("targetAmount", goal.targetAmount.toPlainString())
                        put("savedAmount", goal.savedAmount.toPlainString())
                        if (goal.targetDate.isNotBlank()) put("targetDate", goal.targetDate)
                    },
                )
            }
            return array.toString()
        }

        fun decodeGoals(raw: String?): List<SavingsGoal> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val array = JSONArray(raw)
                buildList {
                    for (index in 0 until array.length()) {
                        val obj = array.optJSONObject(index) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                        val target = obj.optString("targetAmount").toBigDecimalOrNull() ?: continue
                        val saved = obj.optString("savedAmount").toBigDecimalOrNull() ?: BigDecimal.ZERO
                        add(
                            SavingsGoal(
                                id = id,
                                name = name,
                                targetAmount = target,
                                savedAmount = saved,
                                targetDate = obj.optString("targetDate"),
                            ),
                        )
                    }
                }
            } catch (exception: JSONException) {
                AppLog.e(TAG, "decodeGoals :: Failed parsing savings goals", exception)
                emptyList()
            }
        }
    }
}
