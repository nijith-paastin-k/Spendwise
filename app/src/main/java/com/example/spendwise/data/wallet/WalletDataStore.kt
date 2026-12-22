package com.example.spendwise.data.wallet

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.data.preferences.settingsDataStore
import com.example.spendwise.domain.auth.AccountScopeKey
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.wallet.Wallet
import com.example.spendwise.domain.wallet.WalletRepository
import com.example.spendwise.domain.wallet.WalletType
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
class WalletDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : WalletRepository {
    private val dataStore = context.settingsDataStore

    override val wallets: Flow<List<Wallet>> =
        authRepository.currentAccount.flatMapLatest { account ->
            if (account == null) {
                flowOf(emptyList())
            } else {
                val key = scopedKeyFor(account.id)
                dataStore.data.map { prefs -> decodeWallets(prefs[key]) }
            }
        }

    override suspend fun saveWallet(wallet: Wallet) {
        updateWallets { current ->
            val index = current.indexOfFirst { it.id == wallet.id }
            if (index >= 0) {
                current.toMutableList().apply { set(index, wallet) }
            } else {
                current + wallet
            }
        }
    }

    override suspend fun deleteWallet(walletId: String) {
        updateWallets { current -> current.filterNot { it.id == walletId } }
    }

    private suspend fun updateWallets(transform: (List<Wallet>) -> List<Wallet>) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { prefs ->
            val updated = transform(decodeWallets(prefs[key]))
            prefs[key] = encodeWallets(updated)
        }
    }

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    companion object {
        private const val TAG = "WALLETS"
        private const val BASE_KEY_NAME = "wallets_json"

        fun encodeWallets(wallets: List<Wallet>): String {
            val array = JSONArray()
            wallets.forEach { wallet ->
                array.put(
                    JSONObject().apply {
                        put("id", wallet.id)
                        put("name", wallet.name)
                        put("type", wallet.type.name)
                        put("openingBalance", wallet.openingBalance.toPlainString())
                        wallet.creditLimit?.let { put("creditLimit", it.toPlainString()) }
                        wallet.billingDay?.let { put("billingDay", it) }
                    },
                )
            }
            return array.toString()
        }

        fun decodeWallets(raw: String?): List<Wallet> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val array = JSONArray(raw)
                buildList {
                    for (index in 0 until array.length()) {
                        val obj = array.optJSONObject(index) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                        val type = WalletType.fromStored(obj.optString("type"))
                        val opening = obj.optString("openingBalance").toBigDecimalOrNull() ?: BigDecimal.ZERO
                        val creditLimit = obj.optString("creditLimit").toBigDecimalOrNull()
                        val billingDay = if (obj.has("billingDay")) obj.optInt("billingDay") else null
                        add(
                            Wallet(
                                id = id,
                                name = name,
                                type = type,
                                openingBalance = opening,
                                creditLimit = creditLimit,
                                billingDay = billingDay,
                            ),
                        )
                    }
                }
            } catch (exception: JSONException) {
                AppLog.e(TAG, "decodeWallets :: Failed parsing wallets", exception)
                emptyList()
            }
        }
    }
}
