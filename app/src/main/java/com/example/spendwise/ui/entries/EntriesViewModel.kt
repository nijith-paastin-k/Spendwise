package com.example.spendwise.ui.entries

import androidx.lifecycle.viewModelScope
import com.example.spendwise.R
import com.example.spendwise.core.format.SpendwiseDateFormatter
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.core.mvi.MviViewModel
import com.example.spendwise.domain.notifications.NotificationMessage
import com.example.spendwise.domain.notifications.NotificationMessageRepository
import com.example.spendwise.domain.preferences.NotificationCategory
import com.example.spendwise.domain.workbook.DriveSpreadsheet
import com.example.spendwise.domain.workbook.GoogleDriveRepository
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionStore
import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.domain.workbook.TransactionCategorizer
import com.example.spendwise.domain.workbook.TransactionDescriptionCleaner
import com.example.spendwise.domain.workbook.WorkbookImportException
import com.example.spendwise.domain.workbook.WorkbookImportFailure
import com.example.spendwise.domain.workbook.WorkbookImportRepository
import com.example.spendwise.domain.workbook.dedupKey
import com.example.spendwise.ui.theme.AppToast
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
import kotlinx.coroutines.launch

@HiltViewModel
class EntriesViewModel @Inject constructor(
    private val workbookImportRepository: WorkbookImportRepository,
    private val googleDriveRepository: GoogleDriveRepository,
    private val importedTransactionStore: ImportedTransactionStore,
    private val notificationMessageRepository: NotificationMessageRepository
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
                        filter = state.selectedFilter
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
                        filter = state.selectedFilter
                    )
                }

            is EntriesIntent.FilterSelected ->
                updateState { state ->
                    val transactions = importedTransactionStore.session.value.transactions
                    applyTransactionsToState(
                        state = state.copy(selectedFilter = intent.filter),
                        transactions = transactions,
                        query = state.query,
                        filter = intent.filter
                    )
                }

            is EntriesIntent.WorkbookSelected -> importLocalWorkbook(intent.uri)

            is EntriesIntent.DriveAuthorized -> loadDriveSpreadsheets(intent.accessToken)

            EntriesIntent.DriveAuthCancelled ->
                updateState { state -> state.copy(isLoadingDriveFiles = false) }

            is EntriesIntent.DriveAuthError -> {
                activeDriveAccessToken = null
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
                            type = tx.type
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
                    filter = state.selectedFilter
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
            updateState { state ->
                state.copy(editorState = editor.copy(validationErrorRes = R.string.entry_error_invalid_date))
            }
            return
        }
        val description = editor.description.trim()
        if (description.isEmpty()) {
            updateState { state ->
                state.copy(editorState = editor.copy(validationErrorRes = R.string.entry_error_empty_description))
            }
            return
        }
        val normalizedAmount = editor.amount.trim().replace(",", "").replace(" ", "")
        val amount = normalizedAmount.toBigDecimalOrNull()
        if (amount == null || amount <= BigDecimal.ZERO) {
            updateState { state ->
                state.copy(editorState = editor.copy(validationErrorRes = R.string.entry_error_invalid_amount))
            }
            return
        }
        if (editor.mode == EntryEditorMode.ADD) {
            val newTransaction = ImportedTransaction(
                id = "manual_${UUID.randomUUID()}",
                date = date,
                description = description,
                amount = amount,
                type = editor.type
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
                type = editor.type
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
        refreshFromStore { state -> state.copy(editorState = null) }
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
                filter = updated.selectedFilter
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
        filter: EntryFilter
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
        val filtered = filterTransactions(cleaned, query, filter)
        val filteredExpense = filtered
            .filter { it.type == ImportedTransactionType.DEBIT }
            .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
        val filteredIncome = filtered
            .filter { it.type == ImportedTransactionType.CREDIT }
            .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
        val groups = filtered
            .groupBy { it.date }
            .toSortedMap(reverseOrder())
            .map { [date, entries] ->
                val debits = entries.filter { it.type == ImportedTransactionType.DEBIT }
                val dayExpense = debits.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
                val dayIncome = entries
                    .filter { it.type == ImportedTransactionType.CREDIT }
                    .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
                val categoryTotals = debits
                    .groupBy { TransactionCategorizer.categorize(it.description, it.type) }
                    .map { [category, catEntries] ->
                        DayCategoryTotal(
                            category = category,
                            amount = catEntries.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount },
                            count = catEntries.size
                        )
                    }
                    .sortedByDescending { it.amount }
                ImportedTransactionGroup(
                    dateLabel = SpendwiseDateFormatter.formatIsoDate(date),
                    transactions = entries,
                    totalExpense = dayExpense,
                    totalIncome = dayIncome,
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
        filter: EntryFilter
    ): List<ImportedTransaction> {
        val normalizedQuery = query.trim()
        return transactions.filter { transaction ->
            val matchesType = when (filter) {
                EntryFilter.ALL -> true
                EntryFilter.CREDIT -> transaction.type == ImportedTransactionType.CREDIT
                EntryFilter.DEBIT -> transaction.type == ImportedTransactionType.DEBIT
            }
            val category = TransactionCategorizer.categorize(transaction.description, transaction.type)
            val matchesQuery = normalizedQuery.isEmpty() ||
                transaction.description.contains(normalizedQuery, ignoreCase = true) ||
                category.contains(normalizedQuery, ignoreCase = true) ||
                transaction.amount.toPlainString().contains(normalizedQuery, ignoreCase = true) ||
                transaction.date.contains(normalizedQuery, ignoreCase = true) ||
                transaction.type.name.contains(normalizedQuery, ignoreCase = true)
            matchesType && matchesQuery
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
