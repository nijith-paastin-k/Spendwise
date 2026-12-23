package com.example.finvault

import com.example.finvault.domain.model.AuthError
import com.example.finvault.domain.model.AuthException
import com.example.finvault.domain.model.AuthRepository
import com.example.finvault.domain.model.CategoryPreferenceRepository
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.presentation.utils.CountryDialCodes
import com.example.finvault.presentation.utils.CurrencyPreferenceRepository
import com.example.finvault.presentation.utils.CurrencyPreferences
import com.example.finvault.domain.model.DriveSpreadsheet
import com.example.finvault.presentation.utils.EmiPlan
import com.example.finvault.domain.model.EmiRepository
import com.example.finvault.domain.model.GoogleDriveRepository
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.model.LocalLoginCredentialType
import com.example.finvault.domain.model.LocalLoginIdentityType
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationMessage
import com.example.finvault.domain.model.NotificationMessageRepository
import com.example.finvault.domain.model.PasswordResetChallenge
import com.example.finvault.domain.model.PasswordResetChannel
import com.example.finvault.domain.model.RegistrationRequest
import com.example.finvault.domain.model.UserAccount
import com.example.finvault.domain.model.WorkbookImportRepository
import com.example.finvault.domain.repository.ImportedSession
import com.example.finvault.domain.repository.ImportedTransactionStore
import com.example.finvault.domain.repository.MergeImportResult
import com.example.finvault.domain.repository.dedupKey
import com.example.finvault.presentation.screens.AccountAccessIntent
import com.example.finvault.presentation.viewmodel.AccountAccessViewModel
import com.example.finvault.presentation.screens.AccountAccessMode
import com.example.finvault.presentation.screens.AuthField
import com.example.finvault.presentation.screens.LoginMethod
import com.example.finvault.presentation.screens.PasswordResetMode
import com.example.finvault.presentation.screens.PasswordResetStep
import com.example.finvault.presentation.screens.EntriesIntent
import com.example.finvault.presentation.viewmodel.EntriesViewModel
import com.example.finvault.presentation.screens.EntryFilter
import com.example.finvault.presentation.screens.HomeIntent
import com.example.finvault.presentation.viewmodel.HomeViewModel
import java.math.BigDecimal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MviViewModelTest {
    @Test
    fun homeVisibilityIntentUpdatesImmutableState() {
        val viewModel = HomeViewModel(
            FakeImportedTransactionStore(),
            FakeAuthRepository(),
            FakeCurrencyPreferenceRepository(),
            FakeEmiRepository(),
            FakeNotificationMessageRepository()
        )

        assertTrue(viewModel.uiState.value.balanceVisible)
        viewModel.onIntent(HomeIntent.ToggleBalanceVisibility)
        assertFalse(viewModel.uiState.value.balanceVisible)
    }

    @Test
    fun entriesStartsEmptyWithoutImportedData() {
        val viewModel = EntriesViewModel(
            FakeWorkbookImportRepository,
            FakeGoogleDriveRepository,
            FakeImportedTransactionStore(),
            FakeNotificationMessageRepository(),
            FakeCategoryPreferenceRepository()
        )

        assertFalse(viewModel.uiState.value.hasImportedWorkbook)
        assertTrue(viewModel.uiState.value.importedGroups.isEmpty())
    }

    @Test
    fun entriesSearchAndFilterApplyOnlyToImportedTransactions() {
        val store = FakeImportedTransactionStore().apply {
            setImported(
                listOf(
                    ImportedTransaction(
                        id = "1",
                        date = "2026-11-10",
                        description = "Salary",
                        amount = BigDecimal("50000.00"),
                        type = ImportedTransactionType.CREDIT
                    ),
                    ImportedTransaction(
                        id = "2",
                        date = "2026-11-11",
                        description = "Groceries",
                        amount = BigDecimal("1200.00"),
                        type = ImportedTransactionType.DEBIT
                    )
                ),
                sourceName = "test.xlsx"
            )
        }
        val viewModel = EntriesViewModel(
            FakeWorkbookImportRepository,
            FakeGoogleDriveRepository,
            store,
            FakeNotificationMessageRepository(),
            FakeCategoryPreferenceRepository()
        )

        viewModel.onIntent(EntriesIntent.FilterSelected(EntryFilter.CREDIT))
        val creditEntries = viewModel.uiState.value.importedGroups.flatMap { it.transactions }
        assertEquals(1, creditEntries.size)
        assertEquals("Salary", creditEntries.first().description)

        viewModel.onIntent(EntriesIntent.FilterSelected(EntryFilter.DEBIT))
        val debitEntries = viewModel.uiState.value.importedGroups.flatMap { it.transactions }
        assertEquals(1, debitEntries.size)
        assertEquals("Groceries", debitEntries.first().description)

        viewModel.onIntent(EntriesIntent.SearchChanged("nonexistent"))
        assertTrue(viewModel.uiState.value.importedGroups.isEmpty())

        viewModel.onIntent(EntriesIntent.ClearImportedData)
        assertFalse(store.session.value.hasData)
        assertFalse(viewModel.uiState.value.hasImportedWorkbook)
        assertTrue(viewModel.uiState.value.importedGroups.isEmpty())
    }

    @Test
    fun registrationFullNameIsDerivedFromNameIntents() {
        val viewModel = AccountAccessViewModel(
            FakeAuthRepository(),
            com.example.finvault.data.remote.GoogleUserInfoClient(),
            com.example.finvault.data.remote.FacebookUserInfoClient(),
            FakeNotificationMessageRepository()
        )

        viewModel.onIntent(AccountAccessIntent.FieldChanged(AuthField.FIRST_NAME, "Asha"))
        viewModel.onIntent(AccountAccessIntent.FieldChanged(AuthField.LAST_NAME, "Rao"))

        assertEquals("Asha Rao", viewModel.uiState.value.fullName)
    }

    @Test
    fun unavailableExternalMethodShowsNotConfiguredDialog() {
        val viewModel = AccountAccessViewModel(
            FakeAuthRepository(),
            com.example.finvault.data.remote.GoogleUserInfoClient(),
            com.example.finvault.data.remote.FacebookUserInfoClient(),
            FakeNotificationMessageRepository()
        )

        viewModel.onIntent(AccountAccessIntent.LoginMethodSelected(LoginMethod.MICROSOFT))

        assertTrue(viewModel.uiState.value.showNotConfiguredMessage)
    }

    @Test
    fun facebookAuthErrorUpdatesErrorState() {
        val viewModel = AccountAccessViewModel(
            FakeAuthRepository(),
            com.example.finvault.data.remote.GoogleUserInfoClient(),
            com.example.finvault.data.remote.FacebookUserInfoClient(),
            FakeNotificationMessageRepository()
        )

        viewModel.onIntent(AccountAccessIntent.FacebookAuthError(AuthError.FacebookNotConfigured))

        assertEquals(AuthError.FacebookNotConfigured, viewModel.uiState.value.error)
        assertEquals(false, viewModel.uiState.value.isBusy)
    }

    @Test
    fun forgotPasswordFlowSwitchesModesChannelsAndSanitizesOtp() {
        val viewModel = AccountAccessViewModel(
            FakeAuthRepository(),
            com.example.finvault.data.remote.GoogleUserInfoClient(),
            com.example.finvault.data.remote.FacebookUserInfoClient(),
            FakeNotificationMessageRepository()
        )

        viewModel.onIntent(AccountAccessIntent.FieldChanged(AuthField.EMAIL_ADDRESS, "asha@example.com"))
        viewModel.onIntent(AccountAccessIntent.ForgotPasswordClicked)
        assertEquals(PasswordResetStep.REQUEST, viewModel.uiState.value.passwordReset.step)
        assertEquals(PasswordResetMode.OTP, viewModel.uiState.value.passwordReset.mode)
        assertEquals(PasswordResetChannel.EMAIL, viewModel.uiState.value.passwordReset.channel)
        assertEquals("asha@example.com", viewModel.uiState.value.passwordReset.destination)

        viewModel.onIntent(AccountAccessIntent.PasswordResetChannelSelected(PasswordResetChannel.SMS))
        assertEquals(PasswordResetChannel.SMS, viewModel.uiState.value.passwordReset.channel)

        viewModel.onIntent(AccountAccessIntent.PasswordResetModeSelected(PasswordResetMode.LINK))
        assertEquals(PasswordResetMode.LINK, viewModel.uiState.value.passwordReset.mode)
        assertEquals(PasswordResetChannel.EMAIL, viewModel.uiState.value.passwordReset.channel)

        viewModel.onIntent(AccountAccessIntent.PasswordResetOtpChanged("12ab345678"))
        assertEquals("123456", viewModel.uiState.value.passwordReset.otpCode)

        viewModel.onIntent(AccountAccessIntent.PasswordResetBackClicked)
        assertEquals(PasswordResetStep.NONE, viewModel.uiState.value.passwordReset.step)
    }

    @Test
    fun mobileNumberInputClampsTrimsOnCountrySwitchAndValidatesOnSubmit() {
        val viewModel = AccountAccessViewModel(
            FakeAuthRepository(),
            com.example.finvault.data.remote.GoogleUserInfoClient(),
            com.example.finvault.data.remote.FacebookUserInfoClient(),
            FakeNotificationMessageRepository()
        )
        val singapore = CountryDialCodes.ALL.first { it.isoCode == "SG" }

        viewModel.onIntent(AccountAccessIntent.FieldChanged(AuthField.MOBILE_NUMBER, "98ab765-4321099"))
        assertEquals("9876543210", viewModel.uiState.value.fields[AuthField.MOBILE_NUMBER])

        viewModel.onIntent(AccountAccessIntent.ForgotPasswordClicked)
        viewModel.onIntent(AccountAccessIntent.PasswordResetChannelSelected(PasswordResetChannel.SMS))
        assertEquals("9876543210", viewModel.uiState.value.passwordReset.destination)

        viewModel.onIntent(AccountAccessIntent.CountrySelected(singapore))
        assertEquals("98765432", viewModel.uiState.value.fields[AuthField.MOBILE_NUMBER])
        assertEquals("98765432", viewModel.uiState.value.passwordReset.destination)

        viewModel.onIntent(AccountAccessIntent.PasswordResetDestinationChanged("12345"))
        viewModel.onIntent(AccountAccessIntent.SendPasswordResetOtpRequested)
        assertEquals(AuthError.InvalidMobileNumber, viewModel.uiState.value.passwordReset.error)

        viewModel.onIntent(AccountAccessIntent.PasswordResetBackClicked)
        viewModel.onIntent(AccountAccessIntent.LoginMethodSelected(LoginMethod.MOBILE_PASSWORD))
        viewModel.onIntent(AccountAccessIntent.FieldChanged(AuthField.MOBILE_NUMBER, "12345"))
        viewModel.onIntent(AccountAccessIntent.SubmitRequested)
        assertEquals(AuthError.InvalidMobileNumber, viewModel.uiState.value.error)

        viewModel.onIntent(AccountAccessIntent.ModeSelected(AccountAccessMode.REGISTER))
        viewModel.onIntent(AccountAccessIntent.FieldChanged(AuthField.MOBILE_NUMBER, "12345"))
        viewModel.onIntent(AccountAccessIntent.SubmitRequested)
        assertEquals(AuthError.InvalidMobileNumber, viewModel.uiState.value.error)

        viewModel.onIntent(
            AccountAccessIntent.ResetPasswordWithPinRequested(
                identityType = LocalLoginIdentityType.MOBILE,
                identity = "12345",
                pin = "1234",
                newPassword = "Password1!",
                confirmPassword = "Password1!"
            )
        )
        assertEquals(AuthError.InvalidMobileNumber, viewModel.uiState.value.forgotPasswordError)

        viewModel.onIntent(
            AccountAccessIntent.ResetPasswordWithBiometricRequested(
                identityType = LocalLoginIdentityType.MOBILE,
                identity = "12345",
                newPassword = "Password1!",
                confirmPassword = "Password1!"
            )
        )
        assertEquals(AuthError.InvalidMobileNumber, viewModel.uiState.value.forgotPasswordError)
    }

    @Test
    fun entriesManualAddEditDeleteUpdateStoreAndState() {
        val store = FakeImportedTransactionStore()
        val viewModel = EntriesViewModel(
            FakeWorkbookImportRepository,
            FakeGoogleDriveRepository,
            store,
            FakeNotificationMessageRepository(),
            FakeCategoryPreferenceRepository()
        )

        viewModel.onIntent(EntriesIntent.AddEntryClicked)
        viewModel.onIntent(EntriesIntent.EditorDateChanged("2026-12-01"))
        viewModel.onIntent(EntriesIntent.EditorDescriptionChanged("Coffee"))
        viewModel.onIntent(EntriesIntent.EditorAmountChanged("150.50"))
        viewModel.onIntent(EntriesIntent.EditorTypeSelected(ImportedTransactionType.DEBIT))
        viewModel.onIntent(EntriesIntent.EditorSaveClicked)

        assertEquals(1, store.session.value.transactions.size)
        assertEquals(1, viewModel.uiState.value.importedTransactionCount)
        assertEquals(null, viewModel.uiState.value.editorState)

        val added = store.session.value.transactions.first()
        viewModel.onIntent(EntriesIntent.EditEntryClicked(added))
        viewModel.onIntent(EntriesIntent.EditorDescriptionChanged("Filter Coffee"))
        viewModel.onIntent(EntriesIntent.EditorAmountChanged("200"))
        viewModel.onIntent(EntriesIntent.EditorSaveClicked)

        val updated = store.session.value.transactions.first()
        assertEquals("Filter Coffee", updated.description)
        assertEquals(0, updated.amount.compareTo(BigDecimal("200")))

        viewModel.onIntent(EntriesIntent.DeleteEntryRequested(updated))
        viewModel.onIntent(EntriesIntent.DeleteEntryConfirmed)
        assertTrue(store.session.value.transactions.isEmpty())
        assertFalse(viewModel.uiState.value.hasImportedWorkbook)
    }

    @Test
    fun entriesEditorValidationRejectsInvalidInputs() {
        val store = FakeImportedTransactionStore()
        val viewModel = EntriesViewModel(
            FakeWorkbookImportRepository,
            FakeGoogleDriveRepository,
            store,
            FakeNotificationMessageRepository(),
            FakeCategoryPreferenceRepository()
        )

        viewModel.onIntent(EntriesIntent.AddEntryClicked)
        viewModel.onIntent(EntriesIntent.EditorDateChanged("not-a-date"))
        viewModel.onIntent(EntriesIntent.EditorDescriptionChanged("Lunch"))
        viewModel.onIntent(EntriesIntent.EditorAmountChanged("100"))
        viewModel.onIntent(EntriesIntent.EditorSaveClicked)
        assertEquals(R.string.entry_error_invalid_date, viewModel.uiState.value.editorState?.validationErrorRes)

        viewModel.onIntent(EntriesIntent.EditorDateChanged("2026-12-01"))
        viewModel.onIntent(EntriesIntent.EditorDescriptionChanged("   "))
        viewModel.onIntent(EntriesIntent.EditorSaveClicked)
        assertEquals(R.string.entry_error_empty_description, viewModel.uiState.value.editorState?.validationErrorRes)

        viewModel.onIntent(EntriesIntent.EditorDescriptionChanged("Lunch"))
        viewModel.onIntent(EntriesIntent.EditorAmountChanged("0"))
        viewModel.onIntent(EntriesIntent.EditorSaveClicked)
        assertEquals(R.string.entry_error_invalid_amount, viewModel.uiState.value.editorState?.validationErrorRes)
        assertTrue(store.session.value.transactions.isEmpty())
    }

    @Test
    fun entriesGroupTotalsTrackDayWeekAndMonthExpense() {
        val store = FakeImportedTransactionStore()
        val viewModel = EntriesViewModel(
            FakeWorkbookImportRepository,
            FakeGoogleDriveRepository,
            store,
            FakeNotificationMessageRepository(),
            FakeCategoryPreferenceRepository()
        )
        fun addEntry(date: String, description: String, amount: String, type: ImportedTransactionType) {
            viewModel.onIntent(EntriesIntent.AddEntryClicked)
            viewModel.onIntent(EntriesIntent.EditorDateChanged(date))
            viewModel.onIntent(EntriesIntent.EditorDescriptionChanged(description))
            viewModel.onIntent(EntriesIntent.EditorAmountChanged(amount))
            viewModel.onIntent(EntriesIntent.EditorTypeSelected(type))
            viewModel.onIntent(EntriesIntent.EditorSaveClicked)
        }

        addEntry("2026-12-23", "Pharmacy", "258.00", ImportedTransactionType.DEBIT)
        addEntry("2026-12-23", "Refund", "1000.00", ImportedTransactionType.CREDIT)
        addEntry("2026-12-21", "Groceries", "100.00", ImportedTransactionType.DEBIT)
        addEntry("2026-12-10", "Utilities", "400.00", ImportedTransactionType.DEBIT)
        addEntry("2026-12-31", "Dinner", "50.00", ImportedTransactionType.DEBIT)
        addEntry("2027-01-01", "Coffee", "75.00", ImportedTransactionType.DEBIT)

        val dec23 = viewModel.uiState.value.importedGroups.first {
            it.dateLabel == "23-December-2026 Wednesday"
        }
        assertEquals(0, dec23.totalExpense.compareTo(BigDecimal("258.00")))
        assertEquals(0, dec23.weekExpense.compareTo(BigDecimal("358.00")))
        assertEquals(0, dec23.monthExpense.compareTo(BigDecimal("808.00")))

        val jan01 = viewModel.uiState.value.importedGroups.first {
            it.dateLabel == "01-January-2027 Friday"
        }
        assertEquals(0, jan01.totalExpense.compareTo(BigDecimal("75.00")))
        assertEquals(0, jan01.weekExpense.compareTo(BigDecimal("125.00")))
        assertEquals(0, jan01.monthExpense.compareTo(BigDecimal("75.00")))
    }

    @Test
    fun mergeImportedSkipsDuplicatesAndNormalizesAmounts() {
        val store = FakeImportedTransactionStore().apply {
            setImported(
                listOf(
                    ImportedTransaction(
                        id = "1",
                        date = "2026-11-10",
                        description = "Salary",
                        amount = BigDecimal("50000.00"),
                        type = ImportedTransactionType.CREDIT
                    )
                ),
                sourceName = "nov.xlsx"
            )
        }

        val result = store.mergeImported(
            transactions = listOf(
                ImportedTransaction(
                    id = "dup-1",
                    date = "2026-11-10",
                    description = "  salary ",
                    amount = BigDecimal("50000"),
                    type = ImportedTransactionType.CREDIT
                ),
                ImportedTransaction(
                    id = "new-1",
                    date = "2026-11-11",
                    description = "Groceries",
                    amount = BigDecimal("1200.00"),
                    type = ImportedTransactionType.DEBIT
                ),
                ImportedTransaction(
                    id = "dup-2",
                    date = "2026-11-11",
                    description = "groceries",
                    amount = BigDecimal("1200"),
                    type = ImportedTransactionType.DEBIT
                )
            ),
            sourceName = "dec.xlsx"
        )

        assertEquals(1, result.addedCount)
        assertEquals(2, result.skippedDuplicateCount)
        assertEquals(2, store.session.value.transactions.size)
        assertEquals("nov.xlsx", store.session.value.sourceName)
    }

    private class FakeImportedTransactionStore : ImportedTransactionStore {
        private val state = MutableStateFlow(ImportedSession())
        override val session: StateFlow<ImportedSession> = state.asStateFlow()

        override fun setActiveAccount(accountId: String?) {
            if (accountId == null) {
                state.value = ImportedSession()
            }
        }

        override suspend fun readTransactionsForAccount(accountId: String?): List<ImportedTransaction> =
            if (accountId == null) emptyList() else state.value.transactions

        override fun setImported(transactions: List<ImportedTransaction>, sourceName: String?) {
            state.value = ImportedSession(transactions, sourceName)
        }

        override fun mergeImported(
            transactions: List<ImportedTransaction>,
            sourceName: String?
        ): MergeImportResult {
            val current = state.value
            val seen = current.transactions.mapTo(mutableSetOf()) { it.dedupKey() }
            val toAdd = mutableListOf<ImportedTransaction>()
            var skipped = 0
            for (tx in transactions) {
                if (seen.add(tx.dedupKey())) {
                    toAdd.add(tx)
                } else {
                    skipped++
                }
            }
            if (toAdd.isNotEmpty()) {
                state.value = ImportedSession(
                    transactions = (current.transactions + toAdd).sortedByDescending { it.date },
                    sourceName = current.sourceName ?: sourceName
                )
            }
            return MergeImportResult(toAdd.size, skipped)
        }

        override fun addTransaction(transaction: ImportedTransaction) {
            val current = state.value
            state.value = current.copy(
                transactions = (listOf(transaction) + current.transactions).sortedByDescending { it.date }
            )
        }

        override fun updateTransaction(transaction: ImportedTransaction) {
            val current = state.value
            state.value = current.copy(
                transactions = current.transactions
                    .map { if (it.id == transaction.id) transaction else it }
                    .sortedByDescending { it.date }
            )
        }

        override fun deleteTransaction(id: String) {
            deleteTransactions(setOf(id))
        }

        override fun deleteTransactions(ids: Set<String>) {
            val current = state.value
            val remaining = current.transactions.filterNot { it.id in ids }
            state.value = ImportedSession(
                transactions = remaining,
                sourceName = if (remaining.isEmpty()) null else current.sourceName
            )
        }

        override fun recategorizeTransactions(ids: Set<String>, category: String?) {
            val normalized = category?.trim()?.takeIf { it.isNotEmpty() }
            val current = state.value
            state.value = current.copy(
                transactions = current.transactions.map { tx ->
                    if (tx.id in ids) tx.copy(categoryOverride = normalized) else tx
                }
            )
        }

        override fun clear() {
            state.value = ImportedSession()
        }
    }

    private object FakeWorkbookImportRepository : WorkbookImportRepository {
        override suspend fun importWorkbook(uri: String): List<ImportedTransaction> = emptyList()
    }

    private object FakeGoogleDriveRepository : GoogleDriveRepository {
        override suspend fun listSpreadsheets(accessToken: String): List<DriveSpreadsheet> =
            emptyList()

        override suspend fun importFromDrive(
            accessToken: String,
            file: DriveSpreadsheet
        ): List<ImportedTransaction> = emptyList()

        override suspend fun importFromSheetUrl(url: String): List<ImportedTransaction> =
            emptyList()
    }

    private class FakeAuthRepository : AuthRepository {
        private val accountFlow = MutableStateFlow<UserAccount?>(null)

        override val currentAccount = accountFlow

        override suspend fun register(request: RegistrationRequest): UserAccount =
            throw AuthException(AuthError.MissingRequiredFields)

        override suspend fun loginWithLocal(
            identityType: LocalLoginIdentityType,
            credentialType: LocalLoginCredentialType,
            identity: String,
            secret: String
        ): UserAccount = throw AuthException(AuthError.AccountNotFound)

        override suspend fun loginWithGoogle(
            email: String,
            displayName: String?
        ): UserAccount = throw AuthException(AuthError.GoogleSignInFailed)

        override suspend fun loginWithFacebook(
            facebookUserId: String,
            email: String?,
            displayName: String?
        ): UserAccount = throw AuthException(AuthError.FacebookSignInFailed)

        override suspend fun verifyCurrentAccountPassword(password: String): Boolean = false

        override suspend fun hasLocalAccount(): Boolean = false

        override suspend fun loginWithBiometric(): UserAccount =
            throw AuthException(AuthError.AccountNotFound)

        override suspend fun resetPasswordWithPin(
            identityType: LocalLoginIdentityType,
            identity: String,
            pin: String,
            newPassword: String,
            confirmPassword: String
        ) = throw AuthException(AuthError.AccountNotFound)

        override suspend fun resetPasswordWithBiometric(
            identityType: LocalLoginIdentityType,
            identity: String,
            newPassword: String,
            confirmPassword: String
        ) = throw AuthException(AuthError.AccountNotFound)

        override suspend fun requestPasswordResetOtp(
            channel: PasswordResetChannel,
            destination: String
        ): PasswordResetChallenge = throw AuthException(AuthError.AccountNotFound)

        override suspend fun verifyPasswordResetOtp(
            channel: PasswordResetChannel,
            destination: String,
            otp: String
        ): String = throw AuthException(AuthError.InvalidOtp)

        override suspend fun requestPasswordResetLink(email: String): PasswordResetChallenge =
            throw AuthException(AuthError.AccountNotFound)

        override suspend fun validatePasswordResetToken(token: String): Boolean = false

        override suspend fun resetPasswordWithToken(
            token: String,
            newPassword: String,
            confirmPassword: String
        ) = throw AuthException(AuthError.InvalidResetLink)

        override suspend fun changePassword(
            currentPassword: String,
            newPassword: String,
            confirmPassword: String
        ) = throw AuthException(AuthError.CurrentPasswordIncorrect)

        override suspend fun logout() {
            accountFlow.value = null
        }
    }

    private class FakeCurrencyPreferenceRepository : CurrencyPreferenceRepository {
        private val preferencesFlow = MutableStateFlow(CurrencyPreferences.DEFAULT)

        override val currencyPreferences = preferencesFlow.asStateFlow()

        override suspend fun setCurrencyPreferences(preferences: CurrencyPreferences) {
            preferencesFlow.value = preferences
        }
    }

    private class FakeEmiRepository : EmiRepository {
        private val plansFlow = MutableStateFlow<List<EmiPlan>>(emptyList())

        override val plans = plansFlow.asStateFlow()

        override suspend fun savePlan(plan: EmiPlan) {
            plansFlow.value = plansFlow.value.filterNot { it.id == plan.id } + plan
        }

        override suspend fun replaceAllPlans(plans: List<EmiPlan>) {
            plansFlow.value = plans
        }

        override suspend fun deletePlan(id: String) {
            plansFlow.value = plansFlow.value.filterNot { it.id == id }
        }

        override suspend fun markInstallmentPaid(id: String) = Unit
    }

    private class FakeNotificationMessageRepository : NotificationMessageRepository {
        private val state = MutableStateFlow<List<NotificationMessage>>(emptyList())

        override val messages = state.asStateFlow()

        override suspend fun addMessage(message: NotificationMessage) {
            state.value = listOf(message) + state.value.filterNot { it.id == message.id }
        }

        override suspend fun addMessagesIfAbsent(
            messages: List<NotificationMessage>
        ): List<NotificationMessage> {
            val existingIds = state.value.mapTo(mutableSetOf()) { it.id }
            val added = messages.filter { it.id !in existingIds }
            state.value = added + state.value
            return added
        }

        override suspend fun markAsRead(id: String) {
            state.value = state.value.map { if (it.id == id) it.copy(isRead = true) else it }
        }

        override suspend fun markAllAsRead(category: NotificationCategory?) {
            state.value = state.value.map {
                if (category == null || it.category == category) it.copy(isRead = true) else it
            }
        }

        override suspend fun moveToCategory(id: String, category: NotificationCategory) {
            state.value = state.value.map {
                if (it.id == id) it.copy(category = category, isRead = true) else it
            }
        }

        override suspend fun deleteMessage(id: String) {
            state.value = state.value.filterNot { it.id == id }
        }

        override suspend fun clearCategory(category: NotificationCategory) {
            state.value = state.value.filterNot { it.category == category }
        }
    }

    private class FakeCategoryPreferenceRepository : CategoryPreferenceRepository {
        private val state = MutableStateFlow(CategoryPreferences.DEFAULT)

        override val categoryPreferences = state.asStateFlow()

        override suspend fun setCategoryPreferences(preferences: CategoryPreferences) {
            state.value = preferences
        }
    }
}
