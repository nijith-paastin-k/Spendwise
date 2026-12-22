package com.example.spendwise.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.spendwise.domain.preferences.PaymentMethodPreferenceRepository
import com.example.spendwise.domain.preferences.PaymentMethodPreferences
import com.example.spendwise.domain.preferences.PaymentMethodType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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
