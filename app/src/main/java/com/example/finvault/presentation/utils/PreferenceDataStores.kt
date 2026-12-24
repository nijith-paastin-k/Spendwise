package com.example.finvault.presentation.utils

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.finvault.domain.model.AppLockPreferenceRepository
import com.example.finvault.domain.model.AppLockPreferences
import com.example.finvault.domain.model.AppearanceMode
import com.example.finvault.domain.model.AuthRepository
import com.example.finvault.domain.model.BudgetPreferenceRepository
import com.example.finvault.domain.model.BudgetPreferences
import com.example.finvault.domain.model.CategoryPreferenceRepository
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.domain.model.CategoryRuleOverride
import com.example.finvault.domain.model.CurrencyPreferenceRepository
import com.example.finvault.domain.model.CurrencyPreferences
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationPreferenceRepository
import com.example.finvault.domain.model.NotificationPreferences
import com.example.finvault.domain.model.NumberGroupingStyle
import com.example.finvault.domain.model.PaymentMethodPreferenceRepository
import com.example.finvault.domain.model.PaymentMethodPreferences
import com.example.finvault.domain.model.PaymentMethodType
import com.example.finvault.domain.model.SupportedCurrency
import com.example.finvault.domain.repository.ThemePreferenceRepository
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

internal val Context.settingsDataStore by preferencesDataStore(name = "settings")

@Singleton
class ThemePreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context
) : ThemePreferenceRepository {
    private val dataStore = context.settingsDataStore

    override val themeMode: Flow<AppearanceMode> = dataStore.data.map { preferences ->
        appearanceModeFromStoredValue(preferences[THEME_MODE_KEY])
    }

    override suspend fun setThemeMode(mode: AppearanceMode) {
        dataStore.edit { preferences -> preferences[THEME_MODE_KEY] = mode.name }
    }

    private companion object {
        val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
    }
}

internal fun appearanceModeFromStoredValue(value: String?): AppearanceMode =
    value?.let { storedMode -> AppearanceMode.entries.firstOrNull { it.name == storedMode } }
        ?: AppearanceMode.SYSTEM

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
        FinVaultWidgetUpdater.requestUpdate(appContext)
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

@Singleton
class CurrencyPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : CurrencyPreferenceRepository {
    private val appContext = context.applicationContext
    private val dataStore = context.settingsDataStore

    override val currencyPreferences: Flow<CurrencyPreferences> = dataStore.data.map { prefs ->
        val currency = SupportedCurrency.fromCode(prefs[CURRENCY_CODE_KEY])
        val baseCurrency = SupportedCurrency.fromCode(prefs[BASE_CURRENCY_CODE_KEY])
        val grouping = NumberGroupingStyle.fromStored(prefs[GROUPING_STYLE_KEY])
            ?: currency.defaultGrouping
        CurrencyPreferences(
            currency = currency,
            groupingStyle = grouping,
            showDecimals = prefs[SHOW_DECIMALS_KEY] ?: true,
            compactSummaries = prefs[COMPACT_SUMMARIES_KEY] ?: false,
            baseCurrency = baseCurrency,
            convertAmounts = prefs[CONVERT_AMOUNTS_KEY] ?: true,
            exchangeRates = decodeRates(prefs[EXCHANGE_RATES_JSON_KEY]),
            ratesUpdatedAtMillis = prefs[RATES_UPDATED_AT_KEY],
        )
    }

    override suspend fun setCurrencyPreferences(preferences: CurrencyPreferences) {
        dataStore.edit { prefs ->
            prefs[CURRENCY_CODE_KEY] = preferences.currency.code
            prefs[BASE_CURRENCY_CODE_KEY] = preferences.baseCurrency.code
            prefs[GROUPING_STYLE_KEY] = preferences.groupingStyle.name
            prefs[SHOW_DECIMALS_KEY] = preferences.showDecimals
            prefs[COMPACT_SUMMARIES_KEY] = preferences.compactSummaries
            prefs[CONVERT_AMOUNTS_KEY] = preferences.convertAmounts
            if (preferences.exchangeRates.isEmpty()) {
                prefs.remove(EXCHANGE_RATES_JSON_KEY)
            } else {
                prefs[EXCHANGE_RATES_JSON_KEY] = encodeRates(preferences.exchangeRates)
            }
            val updatedAt = preferences.ratesUpdatedAtMillis
            if (updatedAt == null) {
                prefs.remove(RATES_UPDATED_AT_KEY)
            } else {
                prefs[RATES_UPDATED_AT_KEY] = updatedAt
            }
        }
        FinVaultWidgetUpdater.requestUpdate(appContext)
    }

    private fun encodeRates(rates: Map<String, Double>): String {
        val json = JSONObject()
        rates.forEach { [code, value] ->
            if (value.isFinite() && value > 0.0) {
                json.put(code, value)
            }
        }
        return json.toString()
    }

    private fun decodeRates(raw: String?): Map<String, Double> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val json = JSONObject(raw)
            buildMap {
                val keys = json.keys()
                while (keys.hasNext()) {
                    val code = keys.next().uppercase()
                    val value = json.optDouble(code, Double.NaN)
                    if (value.isFinite() && value > 0.0) {
                        put(code, value)
                    }
                }
            }
        } catch (parseException: Exception) {
            AppLog.e("CURRENCY PREFS", "decodeRates :: Failed to parse stored exchange rates", parseException)
            emptyMap()
        }
    }

    private companion object {
        val CURRENCY_CODE_KEY = stringPreferencesKey("currency_code")
        val BASE_CURRENCY_CODE_KEY = stringPreferencesKey("currency_base_code")
        val GROUPING_STYLE_KEY = stringPreferencesKey("currency_grouping_style")
        val SHOW_DECIMALS_KEY = booleanPreferencesKey("currency_show_decimals")
        val COMPACT_SUMMARIES_KEY = booleanPreferencesKey("currency_compact_summaries")
        val CONVERT_AMOUNTS_KEY = booleanPreferencesKey("currency_convert_amounts")
        val EXCHANGE_RATES_JSON_KEY = stringPreferencesKey("currency_exchange_rates_json")
        val RATES_UPDATED_AT_KEY = longPreferencesKey("currency_rates_updated_at")
    }
}

@Singleton
class NotificationPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : NotificationPreferenceRepository {
    private val dataStore = context.settingsDataStore

    override val notificationPreferences: Flow<NotificationPreferences> =
        dataStore.data.map { prefs ->
            val initialized = prefs[INITIALIZED_KEY] ?: false
            val enabled = if (!initialized) {
                NotificationPreferences.DEFAULT_ENABLED
            } else {
                prefs[ENABLED_CATEGORIES_KEY]
                    ?.mapNotNull(NotificationCategory::fromStored)
                    ?.toSet()
                    .orEmpty()
            }
            NotificationPreferences(enabledCategories = enabled)
        }

    override suspend fun setNotificationPreferences(preferences: NotificationPreferences) {
        dataStore.edit { prefs ->
            prefs[INITIALIZED_KEY] = true
            prefs[ENABLED_CATEGORIES_KEY] = preferences.enabledCategories.map { it.name }.toSet()
        }
    }

    private companion object {
        val INITIALIZED_KEY = booleanPreferencesKey("notification_categories_initialized")
        val ENABLED_CATEGORIES_KEY = stringSetPreferencesKey("notification_categories_enabled")
    }
}

@Singleton
class PaymentMethodPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : PaymentMethodPreferenceRepository {
    private val dataStore = context.settingsDataStore

    override val paymentMethodPreferences: Flow<PaymentMethodPreferences> =
        dataStore.data.map { prefs ->
            val storedEnabled = prefs[ENABLED_METHODS_KEY]
                ?.mapNotNull(PaymentMethodType::fromStored)
                ?.toSet()
                .orEmpty()
                .ifEmpty { PaymentMethodType.entries.toSet() }
            val storedDefault = PaymentMethodType.fromStored(prefs[DEFAULT_METHOD_KEY])
                ?.takeIf { it in storedEnabled }
                ?: PaymentMethodType.entries.first { it in storedEnabled }
            PaymentMethodPreferences(
                enabledMethods = storedEnabled,
                defaultMethod = storedDefault,
            )
        }

    override suspend fun setPaymentMethodPreferences(preferences: PaymentMethodPreferences) {
        dataStore.edit { prefs ->
            prefs[ENABLED_METHODS_KEY] = preferences.enabledMethods.map { it.name }.toSet()
            prefs[DEFAULT_METHOD_KEY] = preferences.defaultMethod.name
        }
    }

    private companion object {
        val ENABLED_METHODS_KEY = stringSetPreferencesKey("payment_methods_enabled")
        val DEFAULT_METHOD_KEY = stringPreferencesKey("payment_method_default")
    }
}

@Singleton
class AppLockPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : AppLockPreferenceRepository {
    private val dataStore = context.settingsDataStore

    override val appLockPreferences: Flow<AppLockPreferences> = dataStore.data.map { prefs ->
        AppLockPreferences(
            isEnabled = prefs[ENABLED_KEY] ?: false,
            pinHash = prefs[PIN_HASH_KEY]?.takeIf { it.isNotBlank() },
            useBiometric = prefs[USE_BIOMETRIC_KEY] ?: true,
            autoLockTimeoutSeconds = prefs[TIMEOUT_SECONDS_KEY] ?: 0,
        )
    }

    override suspend fun setAppLockPreferences(preferences: AppLockPreferences) {
        dataStore.edit { prefs ->
            prefs[ENABLED_KEY] = preferences.isEnabled
            val hash = preferences.pinHash?.takeIf { it.isNotBlank() }
            if (hash == null) {
                prefs.remove(PIN_HASH_KEY)
            } else {
                prefs[PIN_HASH_KEY] = hash
            }
            prefs[USE_BIOMETRIC_KEY] = preferences.useBiometric
            prefs[TIMEOUT_SECONDS_KEY] = preferences.autoLockTimeoutSeconds.coerceAtLeast(0)
        }
    }

    private companion object {
        val ENABLED_KEY = booleanPreferencesKey("app_lock_enabled")
        val PIN_HASH_KEY = stringPreferencesKey("app_lock_pin_hash")
        val USE_BIOMETRIC_KEY = booleanPreferencesKey("app_lock_use_biometric")
        val TIMEOUT_SECONDS_KEY = intPreferencesKey("app_lock_timeout_seconds")
    }
}
