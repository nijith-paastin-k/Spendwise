package com.example.spendwise.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.domain.auth.AccountScopeKey
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.preferences.CategoryPreferenceRepository
import com.example.spendwise.domain.preferences.CategoryPreferences
import com.example.spendwise.domain.preferences.CategoryRuleOverride
import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.ui.theme.AppToast
import dagger.hilt.android.qualifiers.ApplicationContext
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
class CategoryPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : CategoryPreferenceRepository {
    private val dataStore = context.settingsDataStore

    override val categoryPreferences: Flow<CategoryPreferences> =
        authRepository.currentAccount.flatMapLatest { account ->
            if (account == null) {
                flowOf(CategoryPreferences.DEFAULT)
            } else {
                val key = scopedKeyFor(account.id)
                dataStore.data.map { prefs ->
                    val raw = prefs[key] ?: if (
                        AccountScopeKey.shouldReadLegacyValue(prefs[LEGACY_OWNER_KEY], account.id)
                    ) {
                        prefs[CATEGORY_PREFERENCES_KEY]
                    } else {
                        null
                    }
                    decodePreferences(raw)
                }
            }
        }

    override suspend fun setCategoryPreferences(preferences: CategoryPreferences) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { prefs ->
            prefs[key] = encodePreferences(preferences)
            if (prefs[LEGACY_OWNER_KEY] == null) {
                prefs[LEGACY_OWNER_KEY] = accountId
            }
            if (AccountScopeKey.shouldReadLegacyValue(prefs[LEGACY_OWNER_KEY], accountId)) {
                prefs.remove(CATEGORY_PREFERENCES_KEY)
            }
        }
    }

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    companion object {
        private const val TAG = "CATEGORY PREFS"
        private const val BASE_KEY_NAME = "category_preferences_json"
        private val CATEGORY_PREFERENCES_KEY = stringPreferencesKey(BASE_KEY_NAME)
        private val LEGACY_OWNER_KEY = stringPreferencesKey("category_legacy_owner")

        fun encodePreferences(preferences: CategoryPreferences): String =
            JSONObject().apply {
                put("customDebit", JSONArray(preferences.customDebitCategories))
                put("customCredit", JSONArray(preferences.customCreditCategories))
                val rulesArray = JSONArray()
                preferences.merchantRules.forEach { rule ->
                    rulesArray.put(
                        JSONObject().apply {
                            put("keyword", rule.keyword)
                            put("category", rule.category)
                            put("type", rule.type.name)
                        },
                    )
                }
                put("rules", rulesArray)
            }.toString()

        fun decodePreferences(raw: String?): CategoryPreferences {
            if (raw.isNullOrBlank()) return CategoryPreferences.DEFAULT
            return try {
                val root = JSONObject(raw)
                val customDebit = root.optJSONArray("customDebit").toStringList()
                val customCredit = root.optJSONArray("customCredit").toStringList()
                val rulesArray = root.optJSONArray("rules")
                val rules = buildList {
                    if (rulesArray != null) {
                        for (index in 0 until rulesArray.length()) {
                            val obj = rulesArray.optJSONObject(index) ?: continue
                            val keyword = obj.optString("keyword").trim()
                            val category = obj.optString("category").trim()
                            val type = runCatching {
                                ImportedTransactionType.valueOf(obj.optString("type"))
                            }.getOrNull() ?: continue
                            if (keyword.isNotEmpty() && category.isNotEmpty()) {
                                add(CategoryRuleOverride(keyword, category, type))
                            }
                        }
                    }
                }
                CategoryPreferences(
                    customDebitCategories = customDebit,
                    customCreditCategories = customCredit,
                    merchantRules = rules,
                )
            } catch (exception: JSONException) {
                AppLog.e(TAG, "decodePreferences :: Corrupt category preferences payload", exception)
                AppToast.showError(message = exception.message)
                CategoryPreferences.DEFAULT
            }
        }

        private fun JSONArray?.toStringList(): List<String> {
            if (this == null) return emptyList()
            return buildList {
                for (index in 0 until length()) {
                    val value = optString(index).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }
    }
}
