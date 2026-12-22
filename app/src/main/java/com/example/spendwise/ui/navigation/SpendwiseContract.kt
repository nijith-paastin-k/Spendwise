package com.example.spendwise.ui.navigation

import com.example.spendwise.domain.auth.UserAccount
import com.example.spendwise.domain.preferences.AppLockPreferences
import com.example.spendwise.domain.preferences.BudgetPreferences
import com.example.spendwise.domain.preferences.CategoryPreferences
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.preferences.NotificationPreferences
import com.example.spendwise.domain.preferences.PaymentMethodPreferences
import com.example.spendwise.ui.theme.ThemeMode

sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data object SignedOut : AuthSessionState
    data class SignedIn(val account: UserAccount) : AuthSessionState
}

data class SpendwiseUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val currencyPreferences: CurrencyPreferences = CurrencyPreferences.DEFAULT,
    val isRefreshingRates: Boolean = false,
    val appLockPreferences: AppLockPreferences = AppLockPreferences.DEFAULT,
    val isAppLocked: Boolean = false,
    val budgetPreferences: BudgetPreferences = BudgetPreferences.DEFAULT,
    val categoryPreferences: CategoryPreferences = CategoryPreferences.DEFAULT,
    val paymentMethodPreferences: PaymentMethodPreferences = PaymentMethodPreferences.DEFAULT,
    val notificationPreferences: NotificationPreferences = NotificationPreferences.DEFAULT,
    val authSessionState: AuthSessionState = AuthSessionState.Loading
)

sealed interface SpendwiseIntent {
    data class ThemeSelected(val mode: ThemeMode) : SpendwiseIntent
    data class CurrencyPreferencesUpdated(val preferences: CurrencyPreferences) : SpendwiseIntent
    data object RefreshExchangeRates : SpendwiseIntent
    data class AppLockPreferencesUpdated(val preferences: AppLockPreferences) : SpendwiseIntent
    data object AppLockUnlocked : SpendwiseIntent
    data object AppLockBackgrounded : SpendwiseIntent
    data object AppLockResumed : SpendwiseIntent
    data class BudgetPreferencesUpdated(val preferences: BudgetPreferences) : SpendwiseIntent
    data class CategoryPreferencesUpdated(val preferences: CategoryPreferences) : SpendwiseIntent
    data class PaymentMethodPreferencesUpdated(val preferences: PaymentMethodPreferences) : SpendwiseIntent
    data class NotificationPreferencesUpdated(val preferences: NotificationPreferences) : SpendwiseIntent
    data class QuickActionRequested(val titleRes: Int) : SpendwiseIntent
}

sealed interface SpendwiseEffect
