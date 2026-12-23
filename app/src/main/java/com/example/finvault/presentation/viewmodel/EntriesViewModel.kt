package com.example.finvault.presentation.viewmodel

import com.example.finvault.presentation.screens.DayCategoryTotal
import com.example.finvault.presentation.screens.EntriesEffect
import com.example.finvault.presentation.screens.EntriesIntent
import com.example.finvault.presentation.screens.EntriesUiState
import com.example.finvault.presentation.screens.EntryEditorMode
import com.example.finvault.presentation.screens.EntryEditorState
import com.example.finvault.presentation.screens.EntryFilter
import com.example.finvault.presentation.screens.ImportedTransactionGroup
import com.example.finvault.presentation.screens.ItemTotalSummary
import com.example.finvault.presentation.screens.MonthTotalSummary
import com.example.finvault.presentation.screens.PendingImport

import androidx.lifecycle.viewModelScope
import com.example.finvault.R
import com.example.finvault.presentation.utils.FinVaultDateFormatter
import com.example.finvault.presentation.utils.AppLog
import com.example.finvault.domain.model.CategoryPreferenceRepository
import com.example.finvault.domain.model.DriveSpreadsheet
import com.example.finvault.domain.model.GoogleDriveRepository
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationMessage
import com.example.finvault.domain.model.NotificationMessageRepository
import com.example.finvault.domain.model.TransactionMetadata
import com.example.finvault.domain.model.WorkbookImportException
import com.example.finvault.domain.model.WorkbookImportFailure
import com.example.finvault.domain.model.WorkbookImportRepository
import com.example.finvault.domain.repository.ImportedTransactionStore
import com.example.finvault.domain.repository.dedupKey
import com.example.finvault.domain.usecase.TransactionCategorizer
import com.example.finvault.domain.usecase.TransactionDescriptionCleaner
import com.example.finvault.presentation.utils.AppToast
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.math.BigDecimal
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class EntriesViewModel @Inject constructor(
    private val workbookImportRepository: WorkbookImportRepository,
    private val googleDriveRepository: GoogleDriveRepository,
    private val importedTransactionStore: ImportedTransactionStore,
    private val notificationMessageRepository: NotificationMessageRepository,
    private val categoryPreferenceRepository: CategoryPreferenceRepository
) : MviViewModel<EntriesIntent, EntriesUiState, EntriesEffect>(EntriesUiState()) {

    private var activeDriveAccessToken: String? = null
    private var isObservingSession = false

    fun observeSession() {
        if (isObservingSession) return
        isObservingSession = true
        viewModelScope.launch {
            importedTransactionStore.session.collect { session ->
                updateState { state ->
                    applyTransactionsToState(
                        state = state.copy(
                            hasImportedWorkbook = session.hasData,
                            importedSourceName = session.sourceName,
                            importedTransactionCount = session.transactions.size
                        ),
                        transactions = session.transactions,
                        query = state.query,
                        filter = state.selectedFilter,
                        categoryFilter = state.categoryFilter
                    )
                }
            }
        }
    }

    override fun onIntent(intent: EntriesIntent) {
        when (intent) {
            is EntriesIntent.SearchChanged ->
                updateState { state ->
                    val query = intent.query
                    val transactions = importedTransactionStore.session.value.transactions
                    applyTransactionsToState(
                        state = state.copy(query = query),
                        transactions = transactions,
                        query = query,
                        filter = state.selectedFilter,
                        categoryFilter = state.categoryFilter
                    )
                }

            is EntriesIntent.FilterSelected ->
                updateState { state ->
                    val transactions = importedTransactionStore.session.value.transactions
                    applyTransactionsToState(
                        state = state.copy(selectedFilter = intent.filter),
                        transactions = transactions,
                        query = state.query,
                        filter = intent.filter,
                        categoryFilter = state.categoryFilter
                    )
                }

            is EntriesIntent.CategoryFilterChanged ->
                updateState { state ->
                    val transactions = importedTransactionStore.session.value.transactions
                    val normalized = intent.category?.trim()?.takeIf { it.isNotEmpty() }
                    applyTransactionsToState(
                        state = state.copy(categoryFilter = normalized),
                        transactions = transactions,
                        query = state.query,
                        filter = state.selectedFilter,
                        categoryFilter = normalized
                    )
                }

            is EntriesIntent.WorkbookSelected -> importLocalWorkbook(intent.uri)

            is EntriesIntent.DriveAuthorized -> loadDriveSpreadsheets(intent.accessToken)

            EntriesIntent.DriveAuthCancelled ->
                updateState { state -> state.copy(isLoadingDriveFiles = false) }

            is EntriesIntent.DriveAuthError -> {
                activeDriveAccessToken = null
                AppToast.showError(messageRes = failureFallbackRes(intent.failure))
                updateState { state ->
                    state.copy(
                        isLoadingDriveFiles = false,
                        isImportingWorkbook = false,
                        showDrivePickerDialog = false,
                        importFailure = intent.failure
                    )
                }
            }

            is EntriesIntent.DriveFileSelected -> importDriveFile(intent.file)

            EntriesIntent.DrivePickerDismissed -> {
                activeDriveAccessToken = null
                updateState { state ->
                    state.copy(
                        showDrivePickerDialog = false,
                        driveFiles = emptyList()
                    )
                }
            }

            EntriesIntent.SheetLinkDialogOpened ->
                updateState { state ->
                    state.copy(
                        showSheetLinkDialog = true,
                        importFailure = null
                    )
                }

            EntriesIntent.SheetLinkDialogDismissed ->
                updateState { state -> state.copy(showSheetLinkDialog = false) }

            is EntriesIntent.SheetLinkChanged ->
                updateState { state -> state.copy(sheetLinkInput = intent.value) }

            EntriesIntent.SheetLinkSubmitted -> submitSheetLink()

            EntriesIntent.ClearImportedData -> {
                importedTransactionStore.clear()
                AppToast.showSuccess(messageRes = R.string.entries_cleared_success)
                viewModelScope.launch(Dispatchers.IO) {
                    recordActivity(
                        title = "Imported data cleared",
                        body = "All imported statement entries were cleared."
                    )
                }
                updateState { state ->
                    state.copy(
                        query = "",
                        selectedFilter = EntryFilter.ALL,
                        hasImportedWorkbook = false,
                        importedSourceName = null,
                        importedTransactionCount = 0,
                        importedGroups = emptyList(),
                        monthlyTotals = emptyList(),
                        filteredExpense = BigDecimal.ZERO,
                        filteredIncome = BigDecimal.ZERO,
                        importFailure = null
                    )
                }
            }

            EntriesIntent.ImportMessageDismissed ->
                updateState { state -> state.copy(importFailure = null) }

            EntriesIntent.AddEntryClicked ->
                updateState { state ->
                    state.copy(
                        editorState = EntryEditorState(
                            mode = EntryEditorMode.ADD,
                            date = todayIsoDate()
                        )
                    )
                }

            is EntriesIntent.EditEntryClicked ->
                updateState { state ->
                    val tx = intent.transaction
                    val rawAmount = if (tx.amount.compareTo(BigDecimal.ZERO) == 0) {
                        "0"
                    } else {
                        tx.amount.stripTrailingZeros().toPlainString()
                    }
                    state.copy(
                        editorState = EntryEditorState(
                            mode = EntryEditorMode.EDIT,
                            transactionId = tx.id,
                            date = tx.date,
                            description = tx.description,
                            amount = rawAmount,
                            type = tx.type,
                            notes = tx.notes,
                            tagsInput = TransactionMetadata.formatTags(tx.tags),
                            paymentMethod = tx.paymentMethod,
                            categoryOverride = tx.categoryOverride,
                            walletId = tx.walletId
                        )
                    )
                }

            is EntriesIntent.EditorDateChanged ->
                updateState { state ->
                    state.copy(
                        editorState = state.editorState?.copy(
                            date = intent.value,
                            validationErrorRes = null
                        )
                    )
                }

            is EntriesIntent.EditorDescriptionChanged ->
                updateState { state ->
                    state.copy(
                        editorState = state.editorState?.copy(
                            description = intent.value,
                            validationErrorRes = null
                        )
                    )
                }

            is EntriesIntent.EditorAmountChanged ->
                updateState { state ->
                    state.copy(
                        editorState = state.editorState?.copy(
                            amount = intent.value,
                            validationErrorRes = null
                        )
                    )
                }

            is EntriesIntent.EditorTypeSelected ->
                updateState { state ->
                    state.copy(
                        editorState = state.editorState?.copy(
                            type = intent.type,
                            validationErrorRes = null
                        )
                    )
                }

            is EntriesIntent.EditorNotesChanged ->
                updateState { state ->
                    state.copy(editorState = state.editorState?.copy(notes = intent.value))
                }

            is EntriesIntent.EditorTagsChanged ->
                updateState { state ->
                    state.copy(editorState = state.editorState?.copy(tagsInput = intent.value))
                }

            is EntriesIntent.EditorPaymentMethodChanged ->
                updateState { state ->
                    state.copy(editorState = state.editorState?.copy(paymentMethod = intent.method))
                }

            is EntriesIntent.EditorCategoryOverrideChanged ->
                updateState { state ->
                    state.copy(
                        editorState = state.editorState?.copy(
                            categoryOverride = intent.category?.trim()?.takeIf { it.isNotEmpty() }
                        )
                    )
                }

            is EntriesIntent.EditorApplyRuleChanged ->
                updateState { state ->
                    state.copy(editorState = state.editorState?.copy(applyCategoryRuleToMerchant = intent.enabled))
                }

            is EntriesIntent.EditorWalletChanged ->
                updateState { state ->
                    state.copy(editorState = state.editorState?.copy(walletId = intent.walletId))
                }

            EntriesIntent.EditorSaveClicked -> saveEditedEntry()

            EntriesIntent.EditorDismissed ->
                updateState { state -> state.copy(editorState = null) }

            is EntriesIntent.DeleteEntryRequested ->
                updateState { state -> state.copy(pendingDeleteTransaction = intent.transaction) }

            EntriesIntent.DeleteEntryConfirmed -> confirmDeleteEntry()

            EntriesIntent.DeleteEntryDismissed ->
                updateState { state -> state.copy(pendingDeleteTransaction = null) }

            EntriesIntent.MergeImportConfirmed -> confirmMergeImport()

            EntriesIntent.ReplaceImportConfirmed -> confirmReplaceImport()

            EntriesIntent.PendingImportDismissed ->
                updateState { state -> state.copy(pendingImport = null) }

            is EntriesIntent.ToggleTransactionSelection ->
                updateState { state ->
                    val next = if (intent.id in state.selectedTransactionIds) {
                        state.selectedTransactionIds - intent.id
                    } else {
                        state.selectedTransactionIds + intent.id
                    }
                    state.copy(selectedTransactionIds = next)
                }

            EntriesIntent.SelectAllVisible ->
                updateState { state ->
                    val visibleIds = state.importedGroups.flatMap { group -> group.transactions.map { it.id } }.toSet()
                    state.copy(selectedTransactionIds = visibleIds)
                }

            EntriesIntent.ClearSelection ->
                updateState { state ->
                    state.copy(
                        selectedTransactionIds = emptySet(),
                        showBulkDeleteConfirm = false,
                        showBulkCategoryDialog = false
                    )
                }

            EntriesIntent.BulkDeleteRequested ->
                updateState { state ->
                    if (state.selectedTransactionIds.isEmpty()) state
                    else state.copy(showBulkDeleteConfirm = true)
                }

            EntriesIntent.BulkDeleteConfirmed -> confirmBulkDelete()

            EntriesIntent.BulkDeleteDismissed ->
                updateState { state -> state.copy(showBulkDeleteConfirm = false) }

            EntriesIntent.BulkCategoryDialogOpened ->
                updateState { state ->
                    if (state.selectedTransactionIds.isEmpty()) state
                    else state.copy(showBulkCategoryDialog = true)
                }

            EntriesIntent.BulkCategoryDialogDismissed ->
                updateState { state -> state.copy(showBulkCategoryDialog = false) }

            is EntriesIntent.BulkCategoryApplied -> applyBulkCategory(intent.category)
        }
    }

    private fun importLocalWorkbook(uri: String) {
        updateState { state ->
            state.copy(isImportingWorkbook = true, importFailure = null)
        }
        viewModelScope.launch {
            runImport(sourceName = null) {
                workbookImportRepository.importWorkbook(uri)
            }
        }
    }

    private fun loadDriveSpreadsheets(accessToken: String) {
        activeDriveAccessToken = accessToken
        updateState { state ->
            state.copy(
                isLoadingDriveFiles = true,
                importFailure = null
            )
        }
        viewModelScope.launch {
            try {
                val files = googleDriveRepository.listSpreadsheets(accessToken)
                updateState { state ->
                    state.copy(
                        isLoadingDriveFiles = false,
                        showDrivePickerDialog = true,
                        driveFiles = files,
                        importFailure = null
                    )
                }
            } catch (exception: Exception) {
                val failure = mapException(exception)
                AppLog.e(TAG, "loadDriveSpreadsheets :: Failed to list Google Drive spreadsheets", exception)
                activeDriveAccessToken = null
                AppToast.showError(
                    message = exception.message,
                    messageRes = failureFallbackRes(failure)
                )
                updateState { state ->
                    state.copy(
                        isLoadingDriveFiles = false,
                        showDrivePickerDialog = false,
                        driveFiles = emptyList(),
                        importFailure = failure
                    )
                }
            }
        }
    }

    private fun importDriveFile(file: DriveSpreadsheet) {
        val token = activeDriveAccessToken
        if (token.isNullOrBlank()) {
            AppToast.showError(
                messageRes = failureFallbackRes(WorkbookImportFailure.DRIVE_ACCESS_DENIED)
            )
            updateState { state ->
                state.copy(
                    showDrivePickerDialog = false,
                    importFailure = WorkbookImportFailure.DRIVE_ACCESS_DENIED
                )
            }
            return
        }
        updateState { state ->
            state.copy(
                showDrivePickerDialog = false,
                isImportingWorkbook = true,
                importFailure = null
            )
        }
        viewModelScope.launch {
            try {
                runImport(sourceName = file.name) {
                    googleDriveRepository.importFromDrive(token, file)
                }
            } finally {
                activeDriveAccessToken = null
            }
        }
    }

    private fun submitSheetLink() {
        val url = uiState.value.sheetLinkInput.trim()
        updateState { state ->
            state.copy(
                showSheetLinkDialog = false,
                isImportingWorkbook = true,
                importFailure = null
            )
        }
        viewModelScope.launch {
            runImport(sourceName = "Google Sheet link") {
                googleDriveRepository.importFromSheetUrl(url)
            }
        }
    }

    private suspend fun runImport(
        sourceName: String?,
        block: suspend () -> List<ImportedTransaction>
    ) {
        try {
            val transactions = block()
            if (transactions.isEmpty()) {
                AppToast.showWarning(messageRes = R.string.workbook_import_empty)
                updateState { state ->
                    state.copy(
                        isImportingWorkbook = false,
                        importFailure = null
                    )
                }
                return
            }
            val currentSession = importedTransactionStore.session.value
            if (currentSession.hasData) {
                val existingKeys = currentSession.transactions.mapTo(mutableSetOf()) { it.dedupKey() }
                val seenIncoming = mutableSetOf<String>()
                var duplicateCount = 0
                for (tx in transactions) {
                    val key = tx.dedupKey()
                    if (key in existingKeys || !seenIncoming.add(key)) {
                        duplicateCount++
                    }
                }
                updateState { state ->
                    state.copy(
                        isImportingWorkbook = false,
                        importFailure = null,
                        pendingImport = PendingImport(
                            transactions = transactions,
                            sourceName = sourceName,
                            duplicateCount = duplicateCount
                        )
                    )
                }
                return
            }
            importedTransactionStore.setImported(transactions, sourceName)
            AppToast.showSuccess(messageRes = R.string.entries_import_success)
            recordActivity(
                title = "Entries imported",
                body = "${transactions.size} transactions imported${sourceName?.let { " from $it" }.orEmpty()}."
            )
            updateState { state ->
                applyTransactionsToState(
                    state = state.copy(
                        hasImportedWorkbook = true,
                        isImportingWorkbook = false,
                        importedSourceName = sourceName,
                        importedTransactionCount = transactions.size,
                        importFailure = null
                    ),
                    transactions = transactions,
                    query = state.query,
                    filter = state.selectedFilter,
                    categoryFilter = state.categoryFilter
                )
            }
        } catch (exception: Exception) {
            val failure = mapException(exception)
            AppLog.e(TAG, "runImport :: Workbook import failed ($failure)", exception)
            AppToast.showError(
                message = exception.message,
                messageRes = failureFallbackRes(failure)
            )
            updateState { state ->
                state.copy(
                    isImportingWorkbook = false,
                    importFailure = failure
                )
            }
        }
    }

    private fun confirmMergeImport() {
        val pending = uiState.value.pendingImport ?: return
        val result = importedTransactionStore.mergeImported(pending.transactions, pending.sourceName)
        val toastMessage = when {
            result.addedCount == 0 ->
                "All ${result.skippedDuplicateCount} entries already exist."
            result.skippedDuplicateCount > 0 ->
                "Added ${result.addedCount} entries (${result.skippedDuplicateCount} duplicates skipped)."
            else ->
                "Added ${result.addedCount} new entries."
        }
        if (result.addedCount == 0) {
            AppToast.showInfo(message = toastMessage)
        } else {
            AppToast.showSuccess(message = toastMessage)
            viewModelScope.launch(Dispatchers.IO) {
                recordActivity(
                    title = "Entries merged",
                    body = toastMessage
                )
            }
        }
        refreshFromStore { state -> state.copy(pendingImport = null, importFailure = null) }
    }

    private fun confirmReplaceImport() {
        val pending = uiState.value.pendingImport ?: return
        importedTransactionStore.setImported(pending.transactions, pending.sourceName)
        AppToast.showSuccess(messageRes = R.string.entries_import_success)
        viewModelScope.launch(Dispatchers.IO) {
            recordActivity(
                title = "Entries replaced",
                body = "${pending.transactions.size} transactions imported${pending.sourceName?.let { " from $it" }.orEmpty()}."
            )
        }
        refreshFromStore { state -> state.copy(pendingImport = null, importFailure = null) }
    }

    private fun saveEditedEntry() {
        val editor = uiState.value.editorState ?: return
        val date = editor.date.trim()
        if (!isValidIsoDate(date)) {
            AppToast.showError(messageRes = R.string.entry_error_invalid_date)
            updateState { state ->
                state.copy(editorState = editor.copy(validationErrorRes = R.string.entry_error_invalid_date))
            }
            return
        }
        val description = editor.description.trim()
        if (description.isEmpty()) {
            AppToast.showError(messageRes = R.string.entry_error_empty_description)
            updateState { state ->
                state.copy(editorState = editor.copy(validationErrorRes = R.string.entry_error_empty_description))
            }
            return
        }
        val normalizedAmount = editor.amount.trim().replace(",", "").replace(" ", "")
        val amount = normalizedAmount.toBigDecimalOrNull()
        if (amount == null || amount <= BigDecimal.ZERO) {
            AppToast.showError(messageRes = R.string.entry_error_invalid_amount)
            updateState { state ->
                state.copy(editorState = editor.copy(validationErrorRes = R.string.entry_error_invalid_amount))
            }
            return
        }
        val notes = editor.notes.trim()
        val tags = TransactionMetadata.parseTags(editor.tagsInput)
        val paymentMethod = editor.paymentMethod?.trim()?.takeIf { it.isNotEmpty() }
        val categoryOverride = editor.categoryOverride?.trim()?.takeIf { it.isNotEmpty() }
        val walletId = editor.walletId?.trim()?.takeIf { it.isNotEmpty() }
        if (editor.mode == EntryEditorMode.ADD) {
            val newTransaction = ImportedTransaction(
                id = "manual_${UUID.randomUUID()}",
                date = date,
                description = description,
                amount = amount,
                type = editor.type,
                notes = notes,
                tags = tags,
                paymentMethod = paymentMethod,
                categoryOverride = categoryOverride,
                walletId = walletId
            )
            importedTransactionStore.addTransaction(newTransaction)
            AppToast.showSuccess(messageRes = R.string.entry_added_success)
            viewModelScope.launch(Dispatchers.IO) {
                recordActivity(
                    title = "Entry added",
                    body = "$description ($date)"
                )
            }
        } else {
            val targetId = editor.transactionId ?: return
            val updated = ImportedTransaction(
                id = targetId,
                date = date,
                description = description,
                amount = amount,
                type = editor.type,
                notes = notes,
                tags = tags,
                paymentMethod = paymentMethod,
                categoryOverride = categoryOverride,
                walletId = walletId
            )
            importedTransactionStore.updateTransaction(updated)
            AppToast.showSuccess(messageRes = R.string.entry_updated_success)
            viewModelScope.launch(Dispatchers.IO) {
                recordActivity(
                    title = "Entry updated",
                    body = "$description ($date)"
                )
            }
        }
        if (editor.applyCategoryRuleToMerchant && categoryOverride != null) {
            val keyword = TransactionDescriptionCleaner.clean(description)
            if (keyword.isNotBlank()) {
                viewModelScope.launch(Dispatchers.IO) {
                    try {
                        val current = categoryPreferenceRepository.categoryPreferences.first()
                        val updatedRules = current.addOrUpdateRule(
                            keyword = keyword,
                            category = categoryOverride,
                            type = editor.type
                        )
                        TransactionCategorizer.updatePreferences(updatedRules)
                        categoryPreferenceRepository.setCategoryPreferences(updatedRules)
                    } catch (error: IOException) {
                        AppLog.e(TAG, "saveEditedEntry :: Failed to save merchant category rule", error)
                    }
                }
            }
        }
        refreshFromStore { state -> state.copy(editorState = null) }
    }

    private fun confirmBulkDelete() {
        val ids = uiState.value.selectedTransactionIds
        if (ids.isEmpty()) return
        importedTransactionStore.deleteTransactions(ids)
        AppToast.showSuccess(
            message = "Deleted ${ids.size} entries."
        )
        viewModelScope.launch(Dispatchers.IO) {
            recordActivity(
                title = "Entries deleted",
                body = "Removed ${ids.size} selected entries."
            )
        }
        refreshFromStore { state ->
            state.copy(
                selectedTransactionIds = emptySet(),
                showBulkDeleteConfirm = false
            )
        }
    }

    private fun applyBulkCategory(category: String?) {
        val ids = uiState.value.selectedTransactionIds
        if (ids.isEmpty()) return
        importedTransactionStore.recategorizeTransactions(ids, category)
        AppToast.showSuccess(
            message = "Updated category for ${ids.size} entries."
        )
        refreshFromStore { state ->
            state.copy(
                selectedTransactionIds = emptySet(),
                showBulkCategoryDialog = false
            )
        }
    }

    private fun confirmDeleteEntry() {
        val target = uiState.value.pendingDeleteTransaction ?: return
        importedTransactionStore.deleteTransaction(target.id)
        AppToast.showSuccess(messageRes = R.string.entry_deleted_success)
        viewModelScope.launch(Dispatchers.IO) {
            recordActivity(
                title = "Entry deleted",
                body = "${target.description} (${target.date})"
            )
        }
        refreshFromStore { state ->
            state.copy(
                pendingDeleteTransaction = null,
                editorState = null
            )
        }
    }

    private fun refreshFromStore(transform: (EntriesUiState) -> EntriesUiState) {
        val session = importedTransactionStore.session.value
        updateState { state ->
            val updated = transform(state).copy(
                hasImportedWorkbook = session.hasData,
                importedSourceName = session.sourceName,
                importedTransactionCount = session.transactions.size
            )
            applyTransactionsToState(
                state = updated,
                transactions = session.transactions,
                query = updated.query,
                filter = updated.selectedFilter,
                categoryFilter = updated.categoryFilter
            )
        }
    }

    private fun isValidIsoDate(value: String): Boolean {
        if (value.length != 10) return false
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            isLenient = false
        }
        val position = ParsePosition(0)
        return parser.parse(value, position) != null && position.index == value.length
    }

    private fun todayIsoDate(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
        return formatter.format(Calendar.getInstance().time)
    }

    private fun applyTransactionsToState(
        state: EntriesUiState,
        transactions: List<ImportedTransaction>,
        query: String,
        filter: EntryFilter,
        categoryFilter: String?
    ): EntriesUiState {
        if (transactions.isEmpty()) {
            return state.copy(
                importedGroups = emptyList(),
                monthlyTotals = emptyList(),
                filteredExpense = BigDecimal.ZERO,
                filteredIncome = BigDecimal.ZERO
            )
        }
        val cleaned = transactions.map { tx ->
            val description = TransactionDescriptionCleaner.clean(tx.description)
            if (description == tx.description) tx else tx.copy(description = description)
        }
        val filtered = filterTransactions(cleaned, query, filter, categoryFilter)
        val filteredDebits = filtered.filter { it.type == ImportedTransactionType.DEBIT }
        val filteredExpense = filteredDebits.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
        val filteredIncome = filtered
            .filter { it.type == ImportedTransactionType.CREDIT }
            .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
        val weeklyExpenseByKey = filteredDebits
            .groupBy { isoWeekKey(it.date) }
            .mapValues { (_, weekEntries) ->
                weekEntries.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
            }
        val monthlyExpenseByKey = filteredDebits
            .groupBy { it.date.take(7) }
            .mapValues { (_, monthEntries) ->
                monthEntries.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
            }
        val groups = filtered
            .groupBy { it.date }
            .toSortedMap(reverseOrder())
            .map { (date, entries) ->
                val debits = entries.filter { it.type == ImportedTransactionType.DEBIT }
                val dayExpense = debits.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
                val dayIncome = entries
                    .filter { it.type == ImportedTransactionType.CREDIT }
                    .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
                val categoryTotals = debits
                    .groupBy { TransactionCategorizer.categorize(it) }
                    .map { (category, catEntries) ->
                        DayCategoryTotal(
                            category = category,
                            amount = catEntries.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount },
                            count = catEntries.size
                        )
                    }
                    .sortedByDescending { it.amount }
                ImportedTransactionGroup(
                    dateLabel = FinVaultDateFormatter.formatIsoDate(date),
                    transactions = entries,
                    totalExpense = dayExpense,
                    totalIncome = dayIncome,
                    weekExpense = weeklyExpenseByKey[isoWeekKey(date)] ?: BigDecimal.ZERO,
                    monthExpense = monthlyExpenseByKey[date.take(7)] ?: BigDecimal.ZERO,
                    categoryTotals = categoryTotals,
                    itemTotals = buildItemTotals(debits)
                )
            }
        val monthlyTotals = filtered
            .groupBy { it.date.take(7) }
            .toSortedMap(reverseOrder())
            .map { [monthKey, monthEntries] ->
                val monthDebits = monthEntries.filter { it.type == ImportedTransactionType.DEBIT }
                MonthTotalSummary(
                    monthKey = monthKey,
                    monthLabel = displayMonth(monthKey),
                    expense = monthDebits.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount },
                    income = monthEntries
                        .filter { it.type == ImportedTransactionType.CREDIT }
                        .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount },
                    itemTotals = buildItemTotals(monthDebits)
                )
            }
        return state.copy(
            importedGroups = groups,
            monthlyTotals = monthlyTotals,
            filteredExpense = filteredExpense,
            filteredIncome = filteredIncome
        )
    }

    private fun buildItemTotals(debits: List<ImportedTransaction>): List<ItemTotalSummary> {
        if (debits.isEmpty()) return emptyList()
        return debits
            .map { tx -> tx to TransactionDescriptionCleaner.extractQuantityAndName(tx.description) }
            .groupBy { pair -> pair.second.name.trim().lowercase(Locale.ROOT) }
            .map { entry ->
                val entries = entry.value
                val totalAmount = entries.fold(BigDecimal.ZERO) { acc, pair -> acc + pair.first.amount }
                val totalQty = entries.sumOf { pair -> pair.second.quantity }
                val displayName = entries
                    .map { pair -> pair.second.name.trim() }
                    .firstOrNull { name -> name.any(Char::isUpperCase) }
                    ?: entries.first().second.name.trim()
                ItemTotalSummary(
                    name = displayName,
                    quantity = totalQty,
                    amount = totalAmount
                )
            }
            .sortedByDescending { it.amount }
    }

    private fun filterTransactions(
        transactions: List<ImportedTransaction>,
        query: String,
        filter: EntryFilter,
        categoryFilter: String?
    ): List<ImportedTransaction> {
        val normalizedQuery = query.trim()
        val normalizedCategoryFilter = categoryFilter?.trim()?.takeIf { it.isNotEmpty() }
        return transactions.filter { transaction ->
            val matchesType = when (filter) {
                EntryFilter.ALL -> true
                EntryFilter.CREDIT -> transaction.type == ImportedTransactionType.CREDIT
                EntryFilter.DEBIT -> transaction.type == ImportedTransactionType.DEBIT
            }
            val category = TransactionCategorizer.categorize(transaction)
            val matchesCategory = normalizedCategoryFilter == null ||
                category.equals(normalizedCategoryFilter, ignoreCase = true)
            val matchesQuery = normalizedQuery.isEmpty() ||
                transaction.description.contains(normalizedQuery, ignoreCase = true) ||
                transaction.notes.contains(normalizedQuery, ignoreCase = true) ||
                transaction.tags.any { tag -> tag.contains(normalizedQuery, ignoreCase = true) } ||
                category.contains(normalizedQuery, ignoreCase = true) ||
                transaction.paymentMethod?.contains(normalizedQuery, ignoreCase = true) == true ||
                transaction.amount.toPlainString().contains(normalizedQuery, ignoreCase = true) ||
                transaction.date.contains(normalizedQuery, ignoreCase = true) ||
                transaction.type.name.contains(normalizedQuery, ignoreCase = true)
            matchesType && matchesCategory && matchesQuery
        }
    }

    private fun mapException(exception: Exception): WorkbookImportFailure = when (exception) {
        is WorkbookImportException -> exception.reason
        is SecurityException -> WorkbookImportFailure.FILE_UNAVAILABLE
        is IOException -> WorkbookImportFailure.INVALID_FORMAT
        else -> WorkbookImportFailure.FILE_UNAVAILABLE
    }

    private fun failureFallbackRes(failure: WorkbookImportFailure): Int = when (failure) {
        WorkbookImportFailure.FILE_UNAVAILABLE -> R.string.workbook_import_unavailable
        WorkbookImportFailure.VIRTUAL_FILE_UNSUPPORTED -> R.string.workbook_import_virtual
        WorkbookImportFailure.INVALID_FORMAT -> R.string.workbook_import_invalid
        WorkbookImportFailure.NO_TRANSACTIONS -> R.string.workbook_import_empty
        WorkbookImportFailure.PDF_ENCRYPTED -> R.string.workbook_import_pdf_encrypted
        WorkbookImportFailure.PDF_NO_TEXT -> R.string.workbook_import_pdf_no_text
        WorkbookImportFailure.GOOGLE_SHEET_LINK_INVALID -> R.string.workbook_import_link_invalid
        WorkbookImportFailure.DRIVE_ACCESS_DENIED -> R.string.workbook_import_drive_denied
        WorkbookImportFailure.DRIVE_AUTH_NOT_CONFIGURED -> R.string.workbook_import_drive_not_configured
        WorkbookImportFailure.NETWORK_ERROR -> R.string.workbook_import_network_error
    }

    private fun isoWeekKey(isoDate: String): String {
        val trimmed = isoDate.trim()
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val position = ParsePosition(0)
        val date = parser.parse(trimmed, position)
            ?.takeIf { position.index == trimmed.length }
            ?: return trimmed
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            time = date
        }
        val week = calendar.get(Calendar.WEEK_OF_YEAR)
        val month = calendar.get(Calendar.MONTH)
        val year = calendar.get(Calendar.YEAR)
        val weekYear = when {
            month == Calendar.JANUARY && week >= 52 -> year - 1
            month == Calendar.DECEMBER && week == 1 -> year + 1
            else -> year
        }
        return String.format(Locale.ROOT, "%04d-W%02d", weekYear, week)
    }

    private fun displayMonth(monthKey: String): String {
        val parser = SimpleDateFormat("yyyy-MM", Locale.ROOT).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val position = ParsePosition(0)
        val date: Date = parser.parse(monthKey, position)
            ?.takeIf { position.index == monthKey.length }
            ?: return monthKey
        return SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(date)
    }

    private suspend fun recordActivity(title: String, body: String) {
        notificationMessageRepository.addMessage(
            NotificationMessage(
                id = "entries_event_${UUID.randomUUID()}",
                title = title,
                body = body,
                category = NotificationCategory.SENT,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }

    companion object {
        private const val TAG = "ENTRIES VIEWMODEL"
    }
}
