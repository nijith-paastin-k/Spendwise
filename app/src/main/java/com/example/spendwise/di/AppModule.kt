package com.example.spendwise.di

import com.example.spendwise.data.auth.LocalAuthDataStore
import com.example.spendwise.data.emi.LocalEmiDataStore
import com.example.spendwise.data.emi.LocalEmiScheduleDocumentRepository
import com.example.spendwise.data.notifications.LocalNotificationMessageDataStore
import com.example.spendwise.data.preferences.AppLockPreferenceDataStore
import com.example.spendwise.data.preferences.BudgetPreferenceDataStore
import com.example.spendwise.data.preferences.CategoryPreferenceDataStore
import com.example.spendwise.data.preferences.CurrencyPreferenceDataStore
import com.example.spendwise.data.preferences.NotificationPreferenceDataStore
import com.example.spendwise.data.preferences.OpenExchangeRateRepository
import com.example.spendwise.data.preferences.PaymentMethodPreferenceDataStore
import com.example.spendwise.data.preferences.ThemePreferenceDataStore
import com.example.spendwise.data.savings.SavingsGoalDataStore
import com.example.spendwise.data.wallet.WalletDataStore
import com.example.spendwise.data.workbook.GoogleDriveWorkbookRepository
import com.example.spendwise.data.workbook.LocalImportedTransactionStore
import com.example.spendwise.data.workbook.TrackedBillsDataStore
import com.example.spendwise.data.workbook.XlsxWorkbookImportRepository
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.emi.EmiRepository
import com.example.spendwise.domain.emi.EmiScheduleDocumentRepository
import com.example.spendwise.domain.notifications.NotificationMessageRepository
import com.example.spendwise.domain.preferences.AppLockPreferenceRepository
import com.example.spendwise.domain.preferences.BudgetPreferenceRepository
import com.example.spendwise.domain.preferences.CategoryPreferenceRepository
import com.example.spendwise.domain.preferences.CurrencyPreferenceRepository
import com.example.spendwise.domain.preferences.ExchangeRateRepository
import com.example.spendwise.domain.preferences.NotificationPreferenceRepository
import com.example.spendwise.domain.preferences.PaymentMethodPreferenceRepository
import com.example.spendwise.domain.preferences.ThemePreferenceRepository
import com.example.spendwise.domain.savings.SavingsGoalRepository
import com.example.spendwise.domain.wallet.WalletRepository
import com.example.spendwise.domain.workbook.GoogleDriveRepository
import com.example.spendwise.domain.workbook.ImportedTransactionStore
import com.example.spendwise.domain.workbook.TrackedBillsRepository
import com.example.spendwise.domain.workbook.WorkbookImportRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
@Suppress("unused")
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        implementation: LocalAuthDataStore,
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindEmiRepository(
        implementation: LocalEmiDataStore,
    ): EmiRepository

    @Binds
    @Singleton
    abstract fun bindEmiScheduleDocumentRepository(
        implementation: LocalEmiScheduleDocumentRepository,
    ): EmiScheduleDocumentRepository

    @Binds
    @Singleton
    abstract fun bindThemePreferenceRepository(
        implementation: ThemePreferenceDataStore,
    ): ThemePreferenceRepository

    @Binds
    @Singleton
    abstract fun bindCurrencyPreferenceRepository(
        implementation: CurrencyPreferenceDataStore,
    ): CurrencyPreferenceRepository

    @Binds
    @Singleton
    abstract fun bindExchangeRateRepository(
        implementation: OpenExchangeRateRepository,
    ): ExchangeRateRepository

    @Binds
    @Singleton
    abstract fun bindAppLockPreferenceRepository(
        implementation: AppLockPreferenceDataStore,
    ): AppLockPreferenceRepository

    @Binds
    @Singleton
    abstract fun bindBudgetPreferenceRepository(
        implementation: BudgetPreferenceDataStore,
    ): BudgetPreferenceRepository

    @Binds
    @Singleton
    abstract fun bindCategoryPreferenceRepository(
        implementation: CategoryPreferenceDataStore,
    ): CategoryPreferenceRepository

    @Binds
    @Singleton
    abstract fun bindPaymentMethodPreferenceRepository(
        implementation: PaymentMethodPreferenceDataStore,
    ): PaymentMethodPreferenceRepository

    @Binds
    @Singleton
    abstract fun bindNotificationPreferenceRepository(
        implementation: NotificationPreferenceDataStore,
    ): NotificationPreferenceRepository

    @Binds
    @Singleton
    abstract fun bindWorkbookImportRepository(
        implementation: XlsxWorkbookImportRepository,
    ): WorkbookImportRepository

    @Binds
    @Singleton
    abstract fun bindGoogleDriveRepository(
        implementation: GoogleDriveWorkbookRepository,
    ): GoogleDriveRepository

    @Binds
    @Singleton
    abstract fun bindImportedTransactionStore(
        implementation: LocalImportedTransactionStore,
    ): ImportedTransactionStore

    @Binds
    @Singleton
    abstract fun bindNotificationMessageRepository(
        implementation: LocalNotificationMessageDataStore,
    ): NotificationMessageRepository

    @Binds
    @Singleton
    abstract fun bindSavingsGoalRepository(
        implementation: SavingsGoalDataStore,
    ): SavingsGoalRepository

    @Binds
    @Singleton
    abstract fun bindTrackedBillsRepository(
        implementation: TrackedBillsDataStore,
    ): TrackedBillsRepository

    @Binds
    @Singleton
    abstract fun bindWalletRepository(
        implementation: WalletDataStore,
    ): WalletRepository
}
