package com.example.spendwise

import com.example.spendwise.domain.auth.AuthError
import com.example.spendwise.domain.auth.AuthException
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.auth.LocalLoginCredentialType
import com.example.spendwise.domain.auth.LocalLoginIdentityType
import com.example.spendwise.domain.auth.RegistrationRequest
import com.example.spendwise.domain.auth.UserAccount
import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.emi.EmiRepository
import com.example.spendwise.domain.notifications.NotificationMessage
import com.example.spendwise.domain.notifications.NotificationMessageRepository
import com.example.spendwise.domain.preferences.CategoryPreferenceRepository
import com.example.spendwise.domain.preferences.CategoryPreferences
import com.example.spendwise.domain.preferences.CurrencyPreferenceRepository
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.preferences.NotificationCategory
import com.example.spendwise.domain.workbook.DriveSpreadsheet
import com.example.spendwise.domain.workbook.GoogleDriveRepository
import com.example.spendwise.domain.workbook.ImportedSession
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionStore
import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.domain.workbook.MergeImportResult
import com.example.spendwise.domain.workbook.WorkbookImportRepository
import com.example.spendwise.domain.workbook.dedupKey
import com.example.spendwise.ui.account.AccountAccessIntent
import com.example.spendwise.ui.account.AccountAccessViewModel
import com.example.spendwise.ui.account.AuthField
import com.example.spendwise.ui.account.LoginMethod
import com.example.spendwise.ui.entries.EntriesIntent
import com.example.spendwise.ui.entries.EntriesViewModel
import com.example.spendwise.ui.entries.EntryFilter
import com.example.spendwise.ui.home.HomeIntent
import com.example.spendwise.ui.home.HomeViewModel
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
            com.example.spendwise.data.auth.GoogleUserInfoClient(),
            com.example.spendwise.data.auth.FacebookUserInfoClient(),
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
            com.example.spendwise.data.auth.GoogleUserInfoClient(),
            com.example.spendwise.data.auth.FacebookUserInfoClient(),
            FakeNotificationMessageRepository()
        )

        viewModel.onIntent(AccountAccessIntent.LoginMethodSelected(LoginMethod.FINGERPRINT))

        assertTrue(viewModel.uiState.value.showNotConfiguredMessage)
    }

    @Test
    fun facebookAuthErrorUpdatesErrorState() {
        val viewModel = AccountAccessViewModel(
            FakeAuthRepository(),
            com.example.spendwise.data.auth.GoogleUserInfoClient(),
            com.example.spendwise.data.auth.FacebookUserInfoClient(),
            FakeNotificationMessageRepository()
        )

        viewModel.onIntent(AccountAccessIntent.FacebookAuthError(AuthError.FacebookNotConfigured))

        assertEquals(AuthError.FacebookNotConfigured, viewModel.uiState.value.error)
        assertEquals(false, viewModel.uiState.value.isBusy)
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
