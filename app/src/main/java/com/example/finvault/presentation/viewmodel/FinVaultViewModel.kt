package com.example.finvault.presentation.viewmodel

import com.example.finvault.presentation.utils.AuthSessionState
import com.example.finvault.presentation.utils.FinVaultEffect
import com.example.finvault.presentation.utils.FinVaultIntent
import com.example.finvault.presentation.utils.FinVaultUiState

import androidx.lifecycle.viewModelScope
import com.example.finvault.R
import com.example.finvault.presentation.utils.AppLog
import com.example.finvault.presentation.utils.AppToast
import com.example.finvault.presentation.utils.PasswordHasher
import com.example.finvault.presentation.utils.FinVaultBackupManager
import com.example.finvault.presentation.utils.FinVaultBackupPayload
import com.example.finvault.presentation.utils.FinVaultPdfReportWriter
import com.example.finvault.domain.model.AppLockPreferenceRepository
import com.example.finvault.domain.model.AppLockPreferences
import com.example.finvault.domain.model.AuthRepository
import com.example.finvault.domain.model.BudgetPreferenceRepository
import com.example.finvault.domain.model.BudgetPreferences
import com.example.finvault.domain.model.CategoryPreferenceRepository
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.presentation.utils.CurrencyPreferenceRepository
import com.example.finvault.presentation.utils.CurrencyPreferences
import com.example.finvault.domain.model.EmiRepository
import com.example.finvault.presentation.utils.ExchangeRateRepository
import com.example.finvault.domain.model.NotificationPreferenceRepository
import com.example.finvault.domain.model.NotificationPreferences
import com.example.finvault.domain.model.PaymentMethodPreferenceRepository
import com.example.finvault.domain.model.PaymentMethodPreferences
import com.example.finvault.domain.model.SavingsGoalRepository
import com.example.finvault.presentation.utils.SupportedCurrency
import com.example.finvault.domain.model.TrackedBillsRepository
import com.example.finvault.domain.model.WalletRepository
import com.example.finvault.domain.repository.ImportedTransactionStore
import com.example.finvault.domain.usecase.ObserveThemeMode
import com.example.finvault.domain.usecase.SetThemeMode
import com.example.finvault.presentation.utils.FinVaultDataExporter
import com.example.finvault.domain.usecase.TransactionCategorizer
import com.example.finvault.presentation.utils.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class FinVaultViewModel @Inject constructor(
    observeThemeMode: ObserveThemeMode,
    private val setThemeMode: SetThemeMode,
    private val currencyPreferenceRepository: CurrencyPreferenceRepository,
    private val exchangeRateRepository: ExchangeRateRepository,
    private val appLockPreferenceRepository: AppLockPreferenceRepository,
    private val budgetPreferenceRepository: BudgetPreferenceRepository,
    private val categoryPreferenceRepository: CategoryPreferenceRepository,
    private val paymentMethodPreferenceRepository: PaymentMethodPreferenceRepository,
    private val notificationPreferenceRepository: NotificationPreferenceRepository,
    private val emiRepository: EmiRepository,
    private val walletRepository: WalletRepository,
    private val savingsGoalRepository: SavingsGoalRepository,
    private val trackedBillsRepository: TrackedBillsRepository,
    private val backupManager: FinVaultBackupManager,
    private val pdfReportWriter: FinVaultPdfReportWriter,
    private val authRepository: AuthRepository,
    private val importedTransactionStore: ImportedTransactionStore
) : MviViewModel<FinVaultIntent, FinVaultUiState, FinVaultEffect>(FinVaultUiState()) {

    private var attemptedAutoRefreshForBase: SupportedCurrency? = null
    private var backgroundedAtMillis: Long? = null
    private var initialAppLockLoaded = false

    init {
        viewModelScope.launch {
            observeThemeMode()
                .catch { error ->
                    if (error is CancellationException) throw error
                    AppLog.e(TAG, "init :: Failed to read appearance preference", error)
                    AppToast.showError(
                        message = error.message,
                        messageRes = R.string.appearance_load_error
                    )
                }
                .collect { mode ->
                    updateState { state -> state.copy(themeMode = mode) }
                }
        }
        viewModelScope.launch {
            currencyPreferenceRepository.currencyPreferences
                .catch { error ->
                    if (error is CancellationException) throw error
                    AppLog.e(TAG, "init :: Failed to read currency preference", error)
                    AppToast.showError(
                        message = error.message,
                        messageRes = R.string.currency_save_error
                    )
                }
                .collect { preferences ->
                    updateState { state -> state.copy(currencyPreferences = preferences) }
                    maybeAutoRefreshRates(preferences)
                }
        }
        viewModelScope.launch {
            appLockPreferenceRepository.appLockPreferences
                .catch { error ->
                    if (error is CancellationException) throw error
                    AppLog.e(TAG, "init :: Failed to read app lock preferences", error)
                }
                .collect { preferences ->
                    val shouldLockInitially = !initialAppLockLoaded && preferences.isActive
                    initialAppLockLoaded = true
                    updateState { state ->
                        state.copy(
                            appLockPreferences = preferences,
                            isAppLocked = when {
                                !preferences.isActive -> false
                                shouldLockInitially -> true
                                else -> state.isAppLocked
                            },
                        )
                    }
                }
        }
        viewModelScope.launch {
            budgetPreferenceRepository.budgetPreferences
                .catch { error ->
                    if (error is CancellationException) throw error
                    AppLog.e(TAG, "init :: Failed to read budget preferences", error)
                    AppToast.showError(
                        message = error.message,
                        messageRes = R.string.analysis_budgets_save_error
                    )
                }
                .collect { preferences ->
                    updateState { state -> state.copy(budgetPreferences = preferences) }
                }
        }
        viewModelScope.launch {
            categoryPreferenceRepository.categoryPreferences
                .catch { error ->
                    if (error is CancellationException) throw error
                    AppLog.e(TAG, "init :: Failed to read category preferences", error)
                    AppToast.showError(
                        message = error.message,
                        messageRes = R.string.categories_save_error
                    )
                }
                .collect { preferences ->
                    TransactionCategorizer.updatePreferences(preferences)
                    updateState { state -> state.copy(categoryPreferences = preferences) }
                }
        }
        viewModelScope.launch {
            paymentMethodPreferenceRepository.paymentMethodPreferences
                .catch { error ->
                    if (error is CancellationException) throw error
                    AppLog.e(TAG, "init :: Failed to read payment method preferences", error)
                    AppToast.showError(
                        message = error.message,
                        messageRes = R.string.payment_methods_save_error
                    )
                }
                .collect { preferences ->
                    updateState { state -> state.copy(paymentMethodPreferences = preferences) }
                }
        }
        viewModelScope.launch {
            notificationPreferenceRepository.notificationPreferences
                .catch { error ->
                    if (error is CancellationException) throw error
                    AppLog.e(TAG, "init :: Failed to read notification preferences", error)
                    AppToast.showError(
                        message = error.message,
                        messageRes = R.string.notifications_save_error
                    )
                }
                .collect { preferences ->
                    updateState { state -> state.copy(notificationPreferences = preferences) }
                }
        }
        viewModelScope.launch {
            authRepository.currentAccount
                .catch { error ->
                    AppLog.e(TAG, "init :: Failed to read auth session", error)
                    AppToast.showError(
                        message = error.message,
                        messageRes = R.string.auth_error_google_failed
                    )
                    emit(null)
                }
                .collect { account ->
                    if (account == null) {
                        importedTransactionStore.setActiveAccount(null)
                        updateState { state ->
                            state.copy(
                                authSessionState = AuthSessionState.SignedOut,
                                isAppLocked = false,
                            )
                        }
                    } else {
                        importedTransactionStore.setActiveAccount(account.id)
                        updateState { state ->
                            state.copy(authSessionState = AuthSessionState.SignedIn(account))
                        }
                    }
                }
        }
    }

    override fun onIntent(intent: FinVaultIntent) {
        when (intent) {
            is FinVaultIntent.ThemeSelected -> selectTheme(intent.mode)
            is FinVaultIntent.CurrencyPreferencesUpdated -> updateCurrencyPreferences(intent.preferences)
            FinVaultIntent.RefreshExchangeRates -> refreshExchangeRates(
                baseCurrency = uiState.value.currencyPreferences.baseCurrency,
                showUserFeedback = true
            )
            is FinVaultIntent.AppLockPreferencesUpdated ->
                updateAppLockPreferences(intent.preferences)
            FinVaultIntent.AppLockUnlocked -> {
                backgroundedAtMillis = null
                updateState { state -> state.copy(isAppLocked = false) }
            }
            FinVaultIntent.AppLockBackgrounded -> {
                if (uiState.value.appLockPreferences.isActive) {
                    backgroundedAtMillis = System.currentTimeMillis()
                }
            }
            FinVaultIntent.AppLockResumed -> {
                val shouldLock = uiState.value.appLockPreferences.shouldLockAfterBackground(
                    backgroundedAtMillis = backgroundedAtMillis,
                    nowMillis = System.currentTimeMillis(),
                )
                backgroundedAtMillis = null
                if (shouldLock && uiState.value.authSessionState is AuthSessionState.SignedIn) {
                    updateState { state -> state.copy(isAppLocked = true) }
                }
            }
            is FinVaultIntent.BudgetPreferencesUpdated ->
                updateBudgetPreferences(intent.preferences)
            is FinVaultIntent.CategoryPreferencesUpdated ->
                updateCategoryPreferences(intent.preferences)
            is FinVaultIntent.PaymentMethodPreferencesUpdated ->
                updatePaymentMethodPreferences(intent.preferences)
            is FinVaultIntent.NotificationPreferencesUpdated ->
                updateNotificationPreferences(intent.preferences)
            is FinVaultIntent.QuickActionRequested -> AppToast.showInfo(
                messageRes = R.string.quick_action_unavailable,
                argumentRes = intent.titleRes
            )
        }
    }

    private fun selectTheme(mode: ThemeMode) {
        updateState { state -> state.copy(themeMode = mode) }
        viewModelScope.launch {
            try {
                setThemeMode(mode)
            } catch (error: IOException) {
                AppLog.e(TAG, "selectTheme :: Failed to save appearance preference", error)
                AppToast.showError(
                    message = error.message,
                    messageRes = R.string.appearance_save_error
                )
            }
        }
    }

    private fun updateCurrencyPreferences(preferences: CurrencyPreferences) {
        val previous = uiState.value.currencyPreferences
        val baseChanged = previous.baseCurrency != preferences.baseCurrency
        val target = if (baseChanged) {
            preferences.copy(
                exchangeRates = emptyMap(),
                ratesUpdatedAtMillis = null
            )
        } else {
            preferences
        }
        updateState { state -> state.copy(currencyPreferences = target) }
        viewModelScope.launch {
            try {
                currencyPreferenceRepository.setCurrencyPreferences(target)
            } catch (error: IOException) {
                AppLog.e(TAG, "updateCurrencyPreferences :: Failed to save currency preference", error)
                AppToast.showError(
                    message = error.message,
                    messageRes = R.string.currency_save_error
                )
            }
        }
        if (baseChanged || (target.convertAmounts && target.exchangeRates.isEmpty() && target.currency != target.baseCurrency)) {
            attemptedAutoRefreshForBase = target.baseCurrency
            refreshExchangeRates(
                baseCurrency = target.baseCurrency,
                showUserFeedback = baseChanged
            )
        }
    }

    private fun maybeAutoRefreshRates(preferences: CurrencyPreferences) {
        if (!preferences.convertAmounts || uiState.value.isRefreshingRates) return
        val ageMillis = preferences.ratesUpdatedAtMillis?.let { System.currentTimeMillis() - it }
        val isStale = preferences.exchangeRates.isEmpty() ||
            ageMillis == null ||
            ageMillis >= AUTO_REFRESH_INTERVAL_MS
        if (!isStale) return
        if (attemptedAutoRefreshForBase == preferences.baseCurrency) return
        attemptedAutoRefreshForBase = preferences.baseCurrency
        refreshExchangeRates(
            baseCurrency = preferences.baseCurrency,
            showUserFeedback = false
        )
    }

    private fun refreshExchangeRates(
        baseCurrency: SupportedCurrency,
        showUserFeedback: Boolean
    ) {
        if (uiState.value.isRefreshingRates) return
        updateState { state -> state.copy(isRefreshingRates = true) }
        viewModelScope.launch {
            val result = exchangeRateRepository.fetchLatestRates(baseCurrency)
            result.onSuccess { snapshot ->
                val latest = uiState.value.currencyPreferences
                if (latest.baseCurrency != snapshot.baseCurrency) {
                    updateState { state -> state.copy(isRefreshingRates = false) }
                    return@onSuccess
                }
                val updated = latest.copy(
                    exchangeRates = snapshot.rates,
                    ratesUpdatedAtMillis = snapshot.updatedAtMillis
                )
                updateState { state ->
                    state.copy(
                        currencyPreferences = updated,
                        isRefreshingRates = false
                    )
                }
                try {
                    currencyPreferenceRepository.setCurrencyPreferences(updated)
                } catch (error: IOException) {
                    AppLog.e(TAG, "refreshExchangeRates :: Failed to save exchange rates", error)
                    AppToast.showError(
                        message = error.message,
                        messageRes = R.string.currency_save_error
                    )
                }
                if (showUserFeedback) {
                    AppToast.showSuccess(messageRes = R.string.currency_rates_updated_toast)
                }
            }.onFailure { error ->
                AppLog.e(TAG, "refreshExchangeRates :: Unable to refresh exchange rates", error)
                updateState { state -> state.copy(isRefreshingRates = false) }
                if (showUserFeedback) {
                    AppToast.showError(
                        message = error.message,
                        messageRes = R.string.currency_rates_refresh_error
                    )
                }
            }
        }
    }

    fun verifyAppLockPin(pin: String): Boolean =
        PasswordHasher.verify(pin, uiState.value.appLockPreferences.pinHash)

    suspend fun resetAppLockWithPassword(password: String): Boolean =
        withContext(Dispatchers.IO) {
            val verified = try {
                authRepository.verifyCurrentAccountPassword(password)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                AppLog.e(TAG, "resetAppLockWithPassword :: Failed verifying account password", error)
                false
            }
            if (!verified) return@withContext false
            val cleared = uiState.value.appLockPreferences.copy(
                isEnabled = false,
                pinHash = null,
            )
            try {
                appLockPreferenceRepository.setAppLockPreferences(cleared)
                updateState { state ->
                    state.copy(
                        appLockPreferences = cleared,
                        isAppLocked = false,
                    )
                }
                AppToast.showSuccess(messageRes = R.string.app_lock_reset_success_toast)
                true
            } catch (error: IOException) {
                AppLog.e(TAG, "resetAppLockWithPassword :: Failed clearing app lock preferences", error)
                AppToast.showError(
                    message = error.message,
                    messageRes = R.string.app_lock_save_error,
                )
                false
            }
        }

    private fun updateAppLockPreferences(preferences: AppLockPreferences) {
        updateState { state ->
            state.copy(
                appLockPreferences = preferences,
                isAppLocked = preferences.isActive && state.isAppLocked,
            )
        }
        viewModelScope.launch {
            try {
                appLockPreferenceRepository.setAppLockPreferences(preferences)
                AppToast.showSuccess(messageRes = R.string.app_lock_saved_toast)
            } catch (error: IOException) {
                AppLog.e(TAG, "updateAppLockPreferences :: Failed to save app lock preferences", error)
                AppToast.showError(
                    message = error.message,
                    messageRes = R.string.app_lock_save_error
                )
            }
        }
    }

    private fun updateBudgetPreferences(preferences: BudgetPreferences) {
        updateState { state -> state.copy(budgetPreferences = preferences) }
        viewModelScope.launch {
            try {
                budgetPreferenceRepository.setBudgetPreferences(preferences)
            } catch (error: IOException) {
                AppLog.e(TAG, "updateBudgetPreferences :: Failed to save budget preferences", error)
                AppToast.showError(
                    message = error.message,
                    messageRes = R.string.analysis_budgets_save_error
                )
            }
        }
    }

    private fun updateCategoryPreferences(preferences: CategoryPreferences) {
        TransactionCategorizer.updatePreferences(preferences)
        updateState { state -> state.copy(categoryPreferences = preferences) }
        viewModelScope.launch {
            try {
                categoryPreferenceRepository.setCategoryPreferences(preferences)
            } catch (error: IOException) {
                AppLog.e(TAG, "updateCategoryPreferences :: Failed to save category preferences", error)
                AppToast.showError(
                    message = error.message,
                    messageRes = R.string.categories_save_error
                )
            }
        }
    }

    private fun updatePaymentMethodPreferences(preferences: PaymentMethodPreferences) {
        updateState { state -> state.copy(paymentMethodPreferences = preferences) }
        viewModelScope.launch {
            try {
                paymentMethodPreferenceRepository.setPaymentMethodPreferences(preferences)
            } catch (error: IOException) {
                AppLog.e(TAG, "updatePaymentMethodPreferences :: Failed to save payment method preferences", error)
                AppToast.showError(
                    message = error.message,
                    messageRes = R.string.payment_methods_save_error
                )
            }
        }
    }

    private fun updateNotificationPreferences(preferences: NotificationPreferences) {
        updateState { state -> state.copy(notificationPreferences = preferences) }
        viewModelScope.launch {
            try {
                notificationPreferenceRepository.setNotificationPreferences(preferences)
            } catch (error: IOException) {
                AppLog.e(TAG, "updateNotificationPreferences :: Failed to save notification preferences", error)
                AppToast.showError(
                    message = error.message,
                    messageRes = R.string.notifications_save_error
                )
            }
        }
    }

    suspend fun buildTransactionsCsv(): String = withContext(Dispatchers.Default) {
        val transactions = importedTransactionStore.session.value.transactions
        FinVaultDataExporter.buildTransactionsCsv(transactions, uiState.value.currencyPreferences)
    }

    suspend fun buildEmiCsv(): String = withContext(Dispatchers.Default) {
        val plans = emiRepository.plans.first()
        FinVaultDataExporter.buildEmiCsv(plans, uiState.value.currencyPreferences)
    }

    suspend fun writePdfReport(outputStream: OutputStream) = withContext(Dispatchers.IO) {
        val transactions = importedTransactionStore.session.value.transactions
        val plans = emiRepository.plans.first()
        pdfReportWriter.writeReport(
            outputStream = outputStream,
            transactions = transactions,
            plans = plans,
            currencyPreferences = uiState.value.currencyPreferences,
        )
    }

    suspend fun createEncryptedBackup(password: String): String = withContext(Dispatchers.Default) {
        val session = importedTransactionStore.session.value
        val plans = emiRepository.plans.first()
        val wallets = walletRepository.wallets.first()
        val savingsGoals = savingsGoalRepository.goals.first()
        val trackedBillStates = trackedBillsRepository.states.first()
        val payload = FinVaultBackupPayload(
            transactions = session.transactions,
            sourceName = session.sourceName,
            emiPlans = plans,
            categoryPreferences = uiState.value.categoryPreferences,
            paymentMethodPreferences = uiState.value.paymentMethodPreferences,
            notificationPreferences = uiState.value.notificationPreferences,
            budgetPreferences = uiState.value.budgetPreferences,
            wallets = wallets,
            savingsGoals = savingsGoals,
            trackedBillStates = trackedBillStates,
            currencyPreferences = uiState.value.currencyPreferences,
            themeMode = uiState.value.themeMode,
        )
        backupManager.createEncryptedBackup(payload, password)
    }

    suspend fun restoreEncryptedBackup(
        envelopeJson: String,
        password: String,
        replaceExisting: Boolean = true,
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val payload = backupManager.restoreEncryptedBackup(envelopeJson, password)
        if (replaceExisting) {
            importedTransactionStore.setImported(payload.transactions, payload.sourceName)
            emiRepository.replaceAllPlans(payload.emiPlans)
            val existingWalletIds = walletRepository.wallets.first().map { it.id }.toSet()
            val restoredWalletIds = payload.wallets.map { it.id }.toSet()
            (existingWalletIds - restoredWalletIds).forEach { walletRepository.deleteWallet(it) }
            payload.wallets.forEach { walletRepository.saveWallet(it) }

            val existingGoalIds = savingsGoalRepository.goals.first().map { it.id }.toSet()
            val restoredGoalIds = payload.savingsGoals.map { it.id }.toSet()
            (existingGoalIds - restoredGoalIds).forEach { savingsGoalRepository.deleteGoal(it) }
            payload.savingsGoals.forEach { savingsGoalRepository.saveGoal(it) }

            val existingBillKeys = trackedBillsRepository.states.first().keys
            (existingBillKeys - payload.trackedBillStates.keys).forEach { key ->
                trackedBillsRepository.setStatus(
                    merchantKey = key,
                    status = com.example.finvault.domain.model.TrackedBillStatus.ACTIVE,
                    date = "",
                )
            }
            payload.trackedBillStates.forEach { [key, state] ->
                trackedBillsRepository.setStatus(key, state.status, state.lastUpdatedDate)
            }
        } else {
            importedTransactionStore.mergeImported(payload.transactions, payload.sourceName)
            payload.emiPlans.forEach { plan ->
                emiRepository.savePlan(plan)
            }
            payload.wallets.forEach { walletRepository.saveWallet(it) }
            payload.savingsGoals.forEach { savingsGoalRepository.saveGoal(it) }
            payload.trackedBillStates.forEach { [key, state] ->
                trackedBillsRepository.setStatus(key, state.status, state.lastUpdatedDate)
            }
        }
        TransactionCategorizer.updatePreferences(payload.categoryPreferences)
        categoryPreferenceRepository.setCategoryPreferences(payload.categoryPreferences)
        budgetPreferenceRepository.setBudgetPreferences(payload.budgetPreferences)
        paymentMethodPreferenceRepository.setPaymentMethodPreferences(payload.paymentMethodPreferences)
        notificationPreferenceRepository.setNotificationPreferences(payload.notificationPreferences)
        payload.currencyPreferences?.let { restoredCurrency ->
            val currentCurrency = uiState.value.currencyPreferences
            val mergedCurrency = if (currentCurrency.baseCurrency == restoredCurrency.baseCurrency) {
                restoredCurrency.copy(
                    exchangeRates = currentCurrency.exchangeRates,
                    ratesUpdatedAtMillis = currentCurrency.ratesUpdatedAtMillis,
                )
            } else {
                restoredCurrency
            }
            currencyPreferenceRepository.setCurrencyPreferences(mergedCurrency)
        }
        payload.themeMode?.let { mode ->
            setThemeMode(mode)
        }
        payload.transactions.size to payload.emiPlans.size
    }

    private companion object {
        const val TAG = "FINVAULT VIEWMODEL"
        const val AUTO_REFRESH_INTERVAL_MS = 12L * 60L * 60L * 1000L
    }
}
