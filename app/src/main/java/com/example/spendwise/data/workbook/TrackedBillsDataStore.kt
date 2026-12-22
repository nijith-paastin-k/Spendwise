package com.example.spendwise.data.workbook

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.data.preferences.settingsDataStore
import com.example.spendwise.domain.auth.AccountScopeKey
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.workbook.TrackedBillState
import com.example.spendwise.domain.workbook.TrackedBillStatus
import com.example.spendwise.domain.workbook.TrackedBillsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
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
class TrackedBillsDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : TrackedBillsRepository {
    private val dataStore = context.settingsDataStore

    override val states: Flow<Map<String, TrackedBillState>> =
        authRepository.currentAccount.flatMapLatest { account ->
            if (account == null) {
                flowOf(emptyMap())
            } else {
                val key = scopedKeyFor(account.id)
                dataStore.data.map { prefs -> decodeStates(prefs[key]) }
            }
        }

    override suspend fun setStatus(merchantKey: String, status: TrackedBillStatus, date: String) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        val normalizedKey = merchantKey.trim().lowercase()
        if (normalizedKey.isEmpty()) return
        val key = scopedKeyFor(accountId)
        dataStore.edit { prefs ->
            val updated = decodeStates(prefs[key]).toMutableMap()
            if (status == TrackedBillStatus.ACTIVE) {
                updated.remove(normalizedKey)
            } else {
                updated[normalizedKey] = TrackedBillState(
                    merchantKey = normalizedKey,
                    status = status,
                    lastUpdatedDate = date,
                )
            }
            prefs[key] = encodeStates(updated)
        }
    }

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    companion object {
        private const val TAG = "TRACKED BILLS"
        private const val BASE_KEY_NAME = "tracked_bills_json"

        fun encodeStates(states: Map<String, TrackedBillState>): String {
            val root = JSONObject()
            states.forEach { [merchantKey, billState] ->
                root.put(
                    merchantKey,
                    JSONObject().apply {
                        put("status", billState.status.name)
                        put("lastUpdatedDate", billState.lastUpdatedDate)
                    },
                )
            }
            return root.toString()
        }

        fun decodeStates(raw: String?): Map<String, TrackedBillState> {
            if (raw.isNullOrBlank()) return emptyMap()
            return try {
                val root = JSONObject(raw)
                buildMap {
                    val keys = root.keys()
                    while (keys.hasNext()) {
                        val merchantKey = keys.next()
                        val obj = root.optJSONObject(merchantKey) ?: continue
                        put(
                            merchantKey,
                            TrackedBillState(
                                merchantKey = merchantKey,
                                status = TrackedBillStatus.fromStored(obj.optString("status")),
                                lastUpdatedDate = obj.optString("lastUpdatedDate"),
                            ),
                        )
                    }
                }
            } catch (exception: JSONException) {
                AppLog.e(TAG, "decodeStates :: Failed parsing tracked bills", exception)
                emptyMap()
            }
        }
    }
}
