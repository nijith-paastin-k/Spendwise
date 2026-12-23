package com.example.finvault.di

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.example.finvault.presentation.utils.AppLockPreferenceDataStore
import com.example.finvault.presentation.utils.BudgetPreferenceDataStore
import com.example.finvault.presentation.utils.CategoryPreferenceDataStore
import com.example.finvault.presentation.utils.CurrencyPreferenceDataStore
import com.example.finvault.presentation.utils.EmiDao
import com.example.finvault.presentation.utils.EncryptedVaultDocumentStore
import com.example.finvault.presentation.utils.FinVaultDatabase
import com.example.finvault.presentation.utils.LocalAuthDataStore
import com.example.finvault.presentation.utils.LocalEmiDataStore
import com.example.finvault.presentation.utils.LocalNotificationMessageDataStore
import com.example.finvault.presentation.utils.NotificationDao
import com.example.finvault.presentation.utils.NotificationPreferenceDataStore
import com.example.finvault.presentation.utils.PaymentMethodPreferenceDataStore
import com.example.finvault.presentation.utils.SavingsGoalDao
import com.example.finvault.presentation.utils.SavingsGoalDataStore
import com.example.finvault.presentation.utils.ThemePreferenceDataStore
import com.example.finvault.presentation.utils.TrackedBillDao
import com.example.finvault.presentation.utils.TrackedBillsDataStore
import com.example.finvault.presentation.utils.TransactionDao
import com.example.finvault.presentation.utils.WalletDao
import com.example.finvault.presentation.utils.WalletDataStore
import com.example.finvault.data.remote.GoogleDriveWorkbookRepository
import com.example.finvault.data.remote.OpenExchangeRateRepository
import com.example.finvault.data.repository.LocalEmiScheduleDocumentRepository
import com.example.finvault.data.repository.LocalImportedTransactionStore
import com.example.finvault.data.repository.XlsxWorkbookImportRepository
import com.example.finvault.domain.model.AppLockPreferenceRepository
import com.example.finvault.domain.model.AuthRepository
import com.example.finvault.domain.model.BudgetPreferenceRepository
import com.example.finvault.domain.model.CategoryPreferenceRepository
import com.example.finvault.domain.model.EmiRepository
import com.example.finvault.domain.model.EmiScheduleDocumentRepository
import com.example.finvault.domain.model.GoogleDriveRepository
import com.example.finvault.domain.model.NotificationMessageRepository
import com.example.finvault.domain.model.NotificationPreferenceRepository
import com.example.finvault.domain.model.PaymentMethodPreferenceRepository
import com.example.finvault.domain.model.SavingsGoalRepository
import com.example.finvault.domain.model.TrackedBillsRepository
import com.example.finvault.domain.model.VaultDocumentRepository
import com.example.finvault.domain.model.WalletRepository
import com.example.finvault.domain.model.WorkbookImportRepository
import com.example.finvault.domain.repository.ImportedTransactionStore
import com.example.finvault.domain.repository.ThemePreferenceRepository
import com.example.finvault.presentation.utils.CurrencyPreferenceRepository
import com.example.finvault.presentation.utils.ExchangeRateRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers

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

    @Binds
    @Singleton
    abstract fun bindVaultDocumentRepository(
        implementation: EncryptedVaultDocumentStore,
    ): VaultDocumentRepository
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideFinVaultDatabase(
        @ApplicationContext context: Context,
    ): FinVaultDatabase =
        Room.databaseBuilder<FinVaultDatabase>(
            context = context,
            name = FinVaultDatabase.DATABASE_NAME,
        )
            .setDriver(AndroidSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

    @Provides
    fun provideTransactionDao(database: FinVaultDatabase): TransactionDao =
        database.transactionDao()

    @Provides
    fun provideEmiDao(database: FinVaultDatabase): EmiDao =
        database.emiDao()

    @Provides
    fun provideWalletDao(database: FinVaultDatabase): WalletDao =
        database.walletDao()

    @Provides
    fun provideSavingsGoalDao(database: FinVaultDatabase): SavingsGoalDao =
        database.savingsGoalDao()

    @Provides
    fun provideTrackedBillDao(database: FinVaultDatabase): TrackedBillDao =
        database.trackedBillDao()

    @Provides
    fun provideNotificationDao(database: FinVaultDatabase): NotificationDao =
        database.notificationDao()
}
