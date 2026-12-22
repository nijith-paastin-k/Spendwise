package com.example.spendwise.ui.notifications

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.spendwise.R
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.core.mvi.MviViewModel
import com.example.spendwise.core.notifications.EmiReminderWorker
import com.example.spendwise.core.notifications.SpendwiseSystemNotifier
import com.example.spendwise.domain.emi.EmiRepository
import com.example.spendwise.domain.notifications.EmiReminderGenerator
import com.example.spendwise.domain.notifications.NotificationMessageRepository
import com.example.spendwise.domain.preferences.CurrencyPreferenceRepository
import com.example.spendwise.domain.preferences.NotificationCategory
import com.example.spendwise.domain.preferences.NotificationPreferenceRepository
import com.example.spendwise.ui.theme.AppToast
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val messageRepository: NotificationMessageRepository,
    private val emiRepository: EmiRepository,
    private val currencyPreferenceRepository: CurrencyPreferenceRepository,
    private val notificationPreferenceRepository: NotificationPreferenceRepository,
) : MviViewModel<NotificationsIntent, NotificationsUiState, Nothing>(NotificationsUiState()) {

    private var isObserving = false

    fun observeMessages() {
        if (isObserving) return
        isObserving = true
        viewModelScope.launch {
            messageRepository.messages.collect { messages ->
                updateState { it.copy(messages = messages) }
            }
        }
        refreshReminders(showToast = false)
    }

    override fun onIntent(intent: NotificationsIntent) {
        when (intent) {
            is NotificationsIntent.CategorySelected ->
                updateState { it.copy(selectedCategory = intent.category) }

            is NotificationsIntent.MessageOpened -> launchSafe("markAsRead") {
                messageRepository.markAsRead(intent.id)
            }

            NotificationsIntent.MarkAllRead -> launchSafe("markAllAsRead") {
                messageRepository.markAllAsRead(uiState.value.selectedCategory)
            }

            is NotificationsIntent.MoveToTrash -> launchSafe("moveToTrash") {
                messageRepository.moveToCategory(intent.id, NotificationCategory.TRASH)
            }

            is NotificationsIntent.RestoreToInbox -> launchSafe("restoreToInbox") {
                messageRepository.moveToCategory(intent.id, NotificationCategory.INBOX)
            }

            is NotificationsIntent.DeletePermanently -> launchSafe("deleteMessage") {
                messageRepository.deleteMessage(intent.id)
            }

            NotificationsIntent.ClearSelectedCategory -> launchSafe("clearCategory") {
                messageRepository.clearCategory(uiState.value.selectedCategory)
            }

            NotificationsIntent.RefreshReminders -> refreshReminders(showToast = true)
        }
    }

    fun onPermissionGranted() {
        AppToast.showSuccess(messageRes = R.string.notifications_permission_enabled)
        EmiReminderWorker.runNow(appContext)
        refreshReminders(showToast = false)
    }

    private fun refreshReminders(showToast: Boolean) {
        viewModelScope.launch {
            updateState { it.copy(isRefreshingReminders = true) }
            try {
                val plans = emiRepository.plans.first()
                val currencyPrefs = currencyPreferenceRepository.currencyPreferences.first()
                val notificationPrefs = notificationPreferenceRepository.notificationPreferences.first()
                val generated = EmiReminderGenerator.generate(
                    plans = plans,
                    asOfDate = EmiReminderGenerator.currentUtcDateString(),
                    currencyPreferences = currencyPrefs,
                    nowMillis = System.currentTimeMillis(),
                )
                val inserted = messageRepository.addMessagesIfAbsent(generated)
                inserted
                    .filter { it.category in notificationPrefs.enabledCategories }
                    .forEach { message ->
                        SpendwiseSystemNotifier.postNotification(appContext, message)
                    }
                if (showToast) {
                    AppToast.showInfo(messageRes = R.string.notifications_reminders_checked)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                AppLog.e(TAG, "refreshReminders :: Failed", exception)
                AppToast.showError(message = exception.message)
            } finally {
                updateState { it.copy(isRefreshingReminders = false) }
            }
        }
    }

    private fun launchSafe(action: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                AppLog.e(TAG, "$action :: Failed", exception)
                AppToast.showError(message = exception.message)
            }
        }
    }

    companion object {
        private const val TAG = "NOTIFICATIONS VM"
    }
}
