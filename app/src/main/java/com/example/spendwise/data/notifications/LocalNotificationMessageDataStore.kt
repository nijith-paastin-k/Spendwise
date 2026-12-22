package com.example.spendwise.data.notifications

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.ui.theme.AppToast
import com.example.spendwise.domain.auth.AccountScopeKey
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.notifications.NotificationMessage
import com.example.spendwise.domain.notifications.NotificationMessageRepository
import com.example.spendwise.domain.preferences.NotificationCategory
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

private val Context.notificationMessagesDataStore by preferencesDataStore(name = "notification_messages")

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class LocalNotificationMessageDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : NotificationMessageRepository {

    private val dataStore = context.notificationMessagesDataStore

    override val messages: Flow<List<NotificationMessage>> = authRepository.currentAccount.flatMapLatest { account ->
        if (account == null) {
            flowOf(emptyList())
        } else {
            val key = scopedKeyFor(account.id)
            dataStore.data.map { preferences ->
                val raw = readScopedOrLegacyRaw(preferences, key, account.id)
                decodeMessages(raw)
                    .sortedByDescending(NotificationMessage::timestampMillis)
            }
        }
    }

    override suspend fun addMessage(message: NotificationMessage) {
        val accountId = activeAccountIdOrNull() ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { preferences ->
            val current = decodeMessages(readScopedOrLegacyRaw(preferences, key, accountId))
            val updated = (listOf(message) + current.filterNot { it.id == message.id })
                .sortedByDescending(NotificationMessage::timestampMillis)
                .take(MAX_STORED_MESSAGES)
            preferences[key] = encodeMessages(updated)
            claimLegacyOwner(preferences, accountId)
        }
    }

    override suspend fun addMessagesIfAbsent(
        messages: List<NotificationMessage>,
    ): List<NotificationMessage> {
        if (messages.isEmpty()) return emptyList()
        val accountId = activeAccountIdOrNull() ?: return emptyList()
        val key = scopedKeyFor(accountId)
        var inserted: List<NotificationMessage> = emptyList()
        dataStore.edit { preferences ->
            val current = decodeMessages(readScopedOrLegacyRaw(preferences, key, accountId))
            val existingIds = current.mapTo(mutableSetOf()) { it.id }
            val newItems = messages.filter { it.id !in existingIds }
            if (newItems.isEmpty()) {
                inserted = emptyList()
                return@edit
            }
            inserted = newItems
            val updated = (newItems + current)
                .sortedByDescending(NotificationMessage::timestampMillis)
                .take(MAX_STORED_MESSAGES)
            preferences[key] = encodeMessages(updated)
            claimLegacyOwner(preferences, accountId)
        }
        return inserted
    }

    override suspend fun markAsRead(id: String) {
        updateMessages { current ->
            current.map { if (it.id == id) it.copy(isRead = true) else it }
        }
    }

    override suspend fun markAllAsRead(category: NotificationCategory?) {
        updateMessages { current ->
            current.map { message ->
                if (category == null || message.category == category) {
                    message.copy(isRead = true)
                } else {
                    message
                }
            }
        }
    }

    override suspend fun moveToCategory(id: String, category: NotificationCategory) {
        updateMessages { current ->
            current.map { message ->
                if (message.id == id) {
                    message.copy(category = category, isRead = true)
                } else {
                    message
                }
            }
        }
    }

    override suspend fun deleteMessage(id: String) {
        updateMessages { current -> current.filterNot { it.id == id } }
    }

    override suspend fun clearCategory(category: NotificationCategory) {
        updateMessages { current -> current.filterNot { it.category == category } }
    }

    private suspend fun updateMessages(
        transform: (List<NotificationMessage>) -> List<NotificationMessage>,
    ) {
        val accountId = activeAccountIdOrNull() ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { preferences ->
            val current = decodeMessages(readScopedOrLegacyRaw(preferences, key, accountId))
            preferences[key] = encodeMessages(transform(current))
            claimLegacyOwner(preferences, accountId)
        }
    }

    private suspend fun activeAccountIdOrNull(): String? =
        AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id)

    private fun readScopedOrLegacyRaw(
        preferences: Preferences,
        scopedKey: Preferences.Key<String>,
        accountId: String,
    ): String? {
        val scopedRaw = preferences[scopedKey]
        if (scopedRaw != null) return scopedRaw
        val allowLegacy = AccountScopeKey.shouldReadLegacyValue(
            legacyOwner = preferences[LEGACY_OWNER_KEY],
            accountId = accountId,
        )
        return if (allowLegacy) preferences[LEGACY_MESSAGES_KEY] else null
    }

    private fun claimLegacyOwner(
        preferences: androidx.datastore.preferences.core.MutablePreferences,
        accountId: String,
    ) {
        if (preferences[LEGACY_OWNER_KEY] == null) {
            preferences[LEGACY_OWNER_KEY] = accountId
        }
        if (AccountScopeKey.shouldReadLegacyValue(preferences[LEGACY_OWNER_KEY], accountId)) {
            preferences.remove(LEGACY_MESSAGES_KEY)
        }
    }

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    private fun decodeMessages(raw: String?): List<NotificationMessage> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val category = NotificationCategory.fromStored(obj.optString("category"))
                        ?: NotificationCategory.INBOX
                    add(
                        NotificationMessage(
                            id = id,
                            title = obj.optString("title"),
                            body = obj.optString("body"),
                            category = category,
                            timestampMillis = obj.optLong("timestampMillis"),
                            isRead = obj.optBoolean("isRead", false),
                        )
                    )
                }
            }
        } catch (exception: JSONException) {
            AppLog.e(TAG, "decodeMessages :: Corrupt notification payload", exception)
            AppToast.showError(message = exception.message)
            emptyList()
        }
    }

    private fun encodeMessages(messages: List<NotificationMessage>): String {
        val array = JSONArray()
        messages.forEach { message ->
            array.put(
                JSONObject().apply {
                    put("id", message.id)
                    put("title", message.title)
                    put("body", message.body)
                    put("category", message.category.name)
                    put("timestampMillis", message.timestampMillis)
                    put("isRead", message.isRead)
                }
            )
        }
        return array.toString()
    }

    companion object {
        private const val TAG = "NOTIFICATION STORE"
        private const val MAX_STORED_MESSAGES = 200
        private const val BASE_KEY_NAME = "messages_json"
        private val LEGACY_MESSAGES_KEY = stringPreferencesKey(BASE_KEY_NAME)
        private val LEGACY_OWNER_KEY = stringPreferencesKey("messages_legacy_owner")
    }
}
