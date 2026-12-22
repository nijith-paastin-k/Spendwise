package com.example.spendwise.ui.entries

import androidx.annotation.StringRes
import com.example.spendwise.R
import com.example.spendwise.domain.workbook.DriveSpreadsheet
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.domain.workbook.WorkbookImportFailure
import java.math.BigDecimal

data class EntriesUiState(
    val query: String = "",
    val selectedFilter: EntryFilter = EntryFilter.ALL,
    val hasImportedWorkbook: Boolean = false,
    val isImportingWorkbook: Boolean = false,
    val isLoadingDriveFiles: Boolean = false,
    val showDrivePickerDialog: Boolean = false,
    val driveFiles: List<DriveSpreadsheet> = emptyList(),
    val showSheetLinkDialog: Boolean = false,
    val sheetLinkInput: String = "",
    val importedSourceName: String? = null,
    val importedGroups: List<ImportedTransactionGroup> = emptyList(),
    val monthlyTotals: List<MonthTotalSummary> = emptyList(),
    val filteredExpense: BigDecimal = BigDecimal.ZERO,
    val filteredIncome: BigDecimal = BigDecimal.ZERO,
    val importedTransactionCount: Int = 0,
    val importFailure: WorkbookImportFailure? = null,
    val pendingImport: PendingImport? = null,
    val editorState: EntryEditorState? = null,
    val pendingDeleteTransaction: ImportedTransaction? = null,
    val selectedTransactionIds: Set<String> = emptySet(),
    val showBulkDeleteConfirm: Boolean = false,
    val showBulkCategoryDialog: Boolean = false,
    val categoryFilter: String? = null
) {
    val isSelectionMode: Boolean
        get() = selectedTransactionIds.isNotEmpty()
}

data class PendingImport(
    val transactions: List<ImportedTransaction>,
    val sourceName: String?,
    val duplicateCount: Int
)

enum class EntryEditorMode {
    ADD,
    EDIT
}

data class EntryEditorState(
    val mode: EntryEditorMode,
    val transactionId: String? = null,
    val date: String = "",
    val description: String = "",
    val amount: String = "",
    val type: ImportedTransactionType = ImportedTransactionType.DEBIT,
    val notes: String = "",
    val tagsInput: String = "",
    val paymentMethod: String? = null,
    val categoryOverride: String? = null,
    val applyCategoryRuleToMerchant: Boolean = false,
    val walletId: String? = null,
    @StringRes val validationErrorRes: Int? = null
)

data class ItemTotalSummary(
    val name: String,
    val quantity: Int,
    val amount: BigDecimal
)

data class DayCategoryTotal(
    val category: String,
    val amount: BigDecimal,
    val count: Int
)

data class MonthTotalSummary(
    val monthKey: String,
    val monthLabel: String,
    val expense: BigDecimal,
    val income: BigDecimal,
    val itemTotals: List<ItemTotalSummary> = emptyList()
)

data class ImportedTransactionGroup(
    val dateLabel: String,
    val transactions: List<ImportedTransaction>,
    val totalExpense: BigDecimal = BigDecimal.ZERO,
    val totalIncome: BigDecimal = BigDecimal.ZERO,
    val categoryTotals: List<DayCategoryTotal> = emptyList(),
    val itemTotals: List<ItemTotalSummary> = emptyList()
)

enum class EntryFilter(@StringRes val labelRes: Int) {
    ALL(R.string.filter_all),
    CREDIT(R.string.filter_credit),
    DEBIT(R.string.filter_debit)
}

sealed interface EntriesIntent {
    data class SearchChanged(val query: String) : EntriesIntent
    data class FilterSelected(val filter: EntryFilter) : EntriesIntent
    data class CategoryFilterChanged(val category: String?) : EntriesIntent
    data class WorkbookSelected(val uri: String) : EntriesIntent
    data class DriveAuthorized(val accessToken: String) : EntriesIntent
    data object DriveAuthCancelled : EntriesIntent
    data class DriveAuthError(val failure: WorkbookImportFailure) : EntriesIntent
    data class DriveFileSelected(val file: DriveSpreadsheet) : EntriesIntent
    data object DrivePickerDismissed : EntriesIntent
    data object SheetLinkDialogOpened : EntriesIntent
    data object SheetLinkDialogDismissed : EntriesIntent
    data class SheetLinkChanged(val value: String) : EntriesIntent
    data object SheetLinkSubmitted : EntriesIntent
    data object ClearImportedData : EntriesIntent
    data object ImportMessageDismissed : EntriesIntent
    data object AddEntryClicked : EntriesIntent
    data class EditEntryClicked(val transaction: ImportedTransaction) : EntriesIntent
    data class EditorDateChanged(val value: String) : EntriesIntent
    data class EditorDescriptionChanged(val value: String) : EntriesIntent
    data class EditorAmountChanged(val value: String) : EntriesIntent
    data class EditorTypeSelected(val type: ImportedTransactionType) : EntriesIntent
    data class EditorNotesChanged(val value: String) : EntriesIntent
    data class EditorTagsChanged(val value: String) : EntriesIntent
    data class EditorPaymentMethodChanged(val method: String?) : EntriesIntent
    data class EditorCategoryOverrideChanged(val category: String?) : EntriesIntent
    data class EditorApplyRuleChanged(val enabled: Boolean) : EntriesIntent
    data class EditorWalletChanged(val walletId: String?) : EntriesIntent
    data object EditorSaveClicked : EntriesIntent
    data object EditorDismissed : EntriesIntent
    data class DeleteEntryRequested(val transaction: ImportedTransaction) : EntriesIntent
    data object DeleteEntryConfirmed : EntriesIntent
    data object DeleteEntryDismissed : EntriesIntent
    data object MergeImportConfirmed : EntriesIntent
    data object ReplaceImportConfirmed : EntriesIntent
    data object PendingImportDismissed : EntriesIntent
    data class ToggleTransactionSelection(val id: String) : EntriesIntent
    data object SelectAllVisible : EntriesIntent
    data object ClearSelection : EntriesIntent
    data object BulkDeleteRequested : EntriesIntent
    data object BulkDeleteConfirmed : EntriesIntent
    data object BulkDeleteDismissed : EntriesIntent
    data object BulkCategoryDialogOpened : EntriesIntent
    data object BulkCategoryDialogDismissed : EntriesIntent
    data class BulkCategoryApplied(val category: String?) : EntriesIntent
}

sealed interface EntriesEffect
