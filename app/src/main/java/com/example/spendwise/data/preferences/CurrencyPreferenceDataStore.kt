package com.example.spendwise.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.domain.preferences.CurrencyPreferenceRepository
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.ui.widget.SpendwiseWidgetUpdater
import com.example.spendwise.domain.preferences.NumberGroupingStyle
import com.example.spendwise.domain.preferences.SupportedCurrency
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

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
        SpendwiseWidgetUpdater.requestUpdate(appContext)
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
