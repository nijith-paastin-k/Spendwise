package com.example.finvault.presentation.viewmodel

import com.example.finvault.presentation.screens.NotificationsIntent
import com.example.finvault.presentation.screens.NotificationsUiState

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.finvault.R
import com.example.finvault.presentation.utils.AppLog
import com.example.finvault.presentation.utils.CurrencyPreferenceRepository
import com.example.finvault.domain.model.EmiReminderGenerator
import com.example.finvault.domain.model.EmiRepository
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationMessageRepository
import com.example.finvault.domain.model.NotificationPreferenceRepository
import com.example.finvault.presentation.utils.EmiReminderWorker
import com.example.finvault.presentation.utils.FinVaultSystemNotifier
import com.example.finvault.presentation.utils.AppToast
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
                        FinVaultSystemNotifier.postNotification(appContext, message)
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
