package com.example.finvault.presentation.viewmodel

import com.example.finvault.presentation.screens.HomeIntent
import com.example.finvault.presentation.screens.HomeUiState

import androidx.lifecycle.viewModelScope
import com.example.finvault.domain.model.AuthRepository
import com.example.finvault.domain.model.CurrencyPreferenceRepository
import com.example.finvault.domain.model.EmiPlan
import com.example.finvault.domain.model.EmiRepository
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationMessageRepository
import com.example.finvault.domain.repository.ImportedTransactionStore
import com.example.finvault.domain.usecase.ImportedSummary
import com.example.finvault.domain.usecase.ImportedTransactionAnalytics
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val importedTransactionStore: ImportedTransactionStore,
    private val authRepository: AuthRepository,
    private val currencyPreferenceRepository: CurrencyPreferenceRepository,
    emiRepository: EmiRepository,
    private val notificationMessageRepository: NotificationMessageRepository,
) : MviViewModel<HomeIntent, HomeUiState, Nothing>(HomeUiState()) {

    private var isObserving = false

    val transactions: StateFlow<List<ImportedTransaction>> = importedTransactionStore.session
        .map { session -> session.transactions }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            initialValue = emptyList(),
        )

    val summary: StateFlow<ImportedSummary> = combine(
        importedTransactionStore.session,
        currencyPreferenceRepository.currencyPreferences,
    ) { session, currencyPreferences ->
        ImportedTransactionAnalytics.summarize(session.transactions, currencyPreferences)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        initialValue = ImportedSummary.EMPTY,
    )

    val emiPlans: StateFlow<List<EmiPlan>> = emiRepository.plans
        .map { plans ->
            plans.sortedWith(
                compareByDescending<EmiPlan> { it.totalLoanAmount }
                    .thenByDescending { it.monthlyAmount },
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            initialValue = emptyList(),
        )

    fun observeData() {
        if (isObserving) return
        isObserving = true
        viewModelScope.launch {
            combine(
                importedTransactionStore.session,
                currencyPreferenceRepository.currencyPreferences
            ) { session, currencyPreferences ->
                session to currencyPreferences
            }.collect { pair ->
                val session = pair.first
                val currencyPreferences = pair.second
                updateState { state ->
                    state.copy(
                        summary = ImportedTransactionAnalytics.summarize(
                            transactions = session.transactions,
                            currencyPreferences = currencyPreferences
                        ),
                        sourceName = session.sourceName
                    )
                }
            }
        }
        viewModelScope.launch {
            authRepository.currentAccount.collect { account ->
                updateState { state ->
                    state.copy(
                        accountName = account?.firstName
                            ?.trim()
                            ?.takeIf(String::isNotBlank)
                            ?: account?.fullName
                                ?.trim()
                                ?.split(Regex("\\s+"))
                                ?.firstOrNull()
                                ?.takeIf(String::isNotBlank),
                        accountInitial = account?.fullName
                            ?.trim()
                            ?.firstOrNull()
                            ?.uppercase()
                    )
                }
            }
        }
        viewModelScope.launch {
            notificationMessageRepository.messages.collect { messages ->
                val unread = messages.count {
                    !it.isRead && it.category != NotificationCategory.TRASH
                }
                updateState { state ->
                    state.copy(unreadNotificationCount = unread)
                }
            }
        }
    }

    override fun onIntent(intent: HomeIntent) {
        when (intent) {
            HomeIntent.ToggleBalanceVisibility ->
                updateState { state -> state.copy(balanceVisible = !state.balanceVisible) }
        }
    }
}
