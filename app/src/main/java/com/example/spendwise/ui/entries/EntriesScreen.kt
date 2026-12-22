package com.example.spendwise.ui.entries

import android.content.Context
import android.content.Intent
import com.example.spendwise.core.logging.AppLog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import com.example.spendwise.R
import com.example.spendwise.data.workbook.GoogleDriveWorkbookRepository
import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.workbook.DisplayTransaction
import com.example.spendwise.domain.workbook.DriveSpreadsheet
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionAnalytics
import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.domain.workbook.TransactionCategorizer
import com.example.spendwise.domain.workbook.TransactionDescriptionCleaner
import com.example.spendwise.domain.workbook.WorkbookImportFailure
import com.example.spendwise.ui.designsystem.EmptyState
import com.example.spendwise.ui.designsystem.SectionLabel
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.designsystem.SpendwiseGlassPill
import com.example.spendwise.ui.designsystem.SpendwiseGlyphs
import com.example.spendwise.ui.designsystem.isSpendwiseDarkSurface
import com.example.spendwise.ui.designsystem.spendwiseGlassBorder
import com.example.spendwise.ui.designsystem.spendwiseGlassSheen
import com.example.spendwise.ui.designsystem.spendwiseGlassSurfaceBrush
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import com.example.spendwise.ui.designsystem.SpendwiseTopBar
import com.example.spendwise.ui.designsystem.TransactionRow
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import java.math.BigDecimal

private const val TAG = "ENTRIES SCREEN"
private const val DRIVE_READONLY_SCOPE = "https://www.googleapis.com/auth/drive.readonly"

@Composable
fun EntriesScreen(
    state: EntriesUiState,
    onIntent: (EntriesIntent) -> Unit,
    currencyPreferences: CurrencyPreferences = CurrencyPreferences.DEFAULT
) {
    val context = LocalContext.current

    val workbookPicker = rememberLauncherForActivityResult(
        contract = object : ActivityResultContracts.OpenDocument() {
            override fun createIntent(context: Context, input: Array<String>): Intent =
                super.createIntent(context, input)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    ) { uri ->
        uri?.let { onIntent(EntriesIntent.WorkbookSelected(it.toString())) }
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val data = result.data
        AppLog.d(TAG, "EntriesScreen :: Auth launcher resultCode=${result.resultCode}, hasData=${data != null}")
        if (data == null) {
            onIntent(EntriesIntent.DriveAuthCancelled)
            return@rememberLauncherForActivityResult
        }
        try {
            val authResult = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = authResult.accessToken
            AppLog.d(TAG, "EntriesScreen :: Auth result received, hasToken=${!token.isNullOrBlank()}, hasResolution=${authResult.hasResolution()}")
            if (!token.isNullOrBlank()) {
                onIntent(EntriesIntent.DriveAuthorized(token))
            } else {
                onIntent(EntriesIntent.DriveAuthError(WorkbookImportFailure.DRIVE_ACCESS_DENIED))
            }
        } catch (exception: Exception) {
            AppLog.e(TAG, "EntriesScreen :: getAuthorizationResultFromIntent failed", exception)
            onIntent(mapDriveAuthException(exception))
        }
    }

    fun startGoogleDriveAuth() {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DRIVE_READONLY_SCOPE)))
            .build()
        Identity.getAuthorizationClient(context)
            .authorize(request)
            .addOnSuccessListener { result ->
                AppLog.d(TAG, "startGoogleDriveAuth :: authorize() succeeded, hasResolution=${result.hasResolution()}, hasToken=${!result.accessToken.isNullOrBlank()}")
                if (result.hasResolution()) {
                    val pendingIntent = result.pendingIntent
                    if (pendingIntent != null) {
                        driveAuthLauncher.launch(
                            IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                        )
                    } else {
                        onIntent(EntriesIntent.DriveAuthError(WorkbookImportFailure.DRIVE_ACCESS_DENIED))
                    }
                } else {
                    val token = result.accessToken
                    if (!token.isNullOrBlank()) {
                        onIntent(EntriesIntent.DriveAuthorized(token))
                    } else {
                        onIntent(EntriesIntent.DriveAuthError(WorkbookImportFailure.DRIVE_ACCESS_DENIED))
                    }
                }
            }
            .addOnFailureListener { exception ->
                AppLog.e(TAG, "startGoogleDriveAuth :: authorize() failed", exception)
                onIntent(mapDriveAuthException(exception))
            }
    }

    val isBusy = state.isImportingWorkbook || state.isLoadingDriveFiles

    if (state.showDrivePickerDialog) {
        DriveSpreadsheetPickerDialog(
            files = state.driveFiles,
            onSelect = { file -> onIntent(EntriesIntent.DriveFileSelected(file)) },
            onDismiss = { onIntent(EntriesIntent.DrivePickerDismissed) }
        )
    }

    if (state.showSheetLinkDialog) {
        SheetLinkImportDialog(
            value = state.sheetLinkInput,
            onValueChange = { onIntent(EntriesIntent.SheetLinkChanged(it)) },
            onConfirm = { onIntent(EntriesIntent.SheetLinkSubmitted) },
            onDismiss = { onIntent(EntriesIntent.SheetLinkDialogDismissed) }
        )
    }

    state.pendingImport?.let { pending ->
        MergeOrReplaceImportDialog(
            pending = pending,
            onMerge = { onIntent(EntriesIntent.MergeImportConfirmed) },
            onReplace = { onIntent(EntriesIntent.ReplaceImportConfirmed) },
            onDismiss = { onIntent(EntriesIntent.PendingImportDismissed) }
        )
    }

    val pendingDelete = state.pendingDeleteTransaction
    if (pendingDelete != null) {
        DeleteEntryConfirmDialog(
            transaction = pendingDelete,
            onConfirm = { onIntent(EntriesIntent.DeleteEntryConfirmed) },
            onDismiss = { onIntent(EntriesIntent.DeleteEntryDismissed) }
        )
    } else {
        state.editorState?.let { editor ->
            EntryEditorDialog(
                editor = editor,
                onDateChange = { onIntent(EntriesIntent.EditorDateChanged(it)) },
                onDescriptionChange = { onIntent(EntriesIntent.EditorDescriptionChanged(it)) },
                onAmountChange = { onIntent(EntriesIntent.EditorAmountChanged(it)) },
                onTypeSelect = { onIntent(EntriesIntent.EditorTypeSelected(it)) },
                onSave = { onIntent(EntriesIntent.EditorSaveClicked) },
                onDelete = editor.transactionId?.let { targetId ->
                    {
                        onIntent(
                            EntriesIntent.DeleteEntryRequested(
                                ImportedTransaction(
                                    id = targetId,
                                    date = editor.date,
                                    description = editor.description,
                                    amount = editor.amount.replace(",", "").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                                    type = editor.type
                                )
                            )
                        )
                    }
                },
                onDismiss = { onIntent(EntriesIntent.EditorDismissed) }
            )
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(
            horizontal = SpendwiseSpacing.screen,
            vertical = SpendwiseSpacing.lg
        ),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)
    ) {
        item {
            SpendwiseTopBar(
                title = stringResource(R.string.nav_entries),
                trailing = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.hasImportedWorkbook) {
                            SpendwiseGlassPill(
                                label = pluralStringResource(
                                    R.plurals.home_entry_count,
                                    state.importedTransactionCount,
                                    state.importedTransactionCount
                                ),
                                dotColor = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        SpendwiseGlassPill(
                            label = stringResource(R.string.entries_add_short),
                            icon = Icons.Filled.Add,
                            modifier = Modifier.clickable {
                                onIntent(EntriesIntent.AddEntryClicked)
                            }
                        )
                    }
                }
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
                ) {
                    ImportGlassTile(
                        label = stringResource(
                            if (state.isImportingWorkbook) R.string.import_loading_short
                            else R.string.import_tile_file
                        ),
                        icon = SpendwiseGlyphs.fileDoc,
                        isLoading = state.isImportingWorkbook,
                        enabled = !isBusy,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = {
                            workbookPicker.launch(
                                arrayOf(
                                    "application/vnd.google-apps.spreadsheet",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/vnd.ms-excel",
                                    "application/pdf",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "text/tab-separated-values",
                                    "application/csv",
                                    "text/plain"
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ImportGlassTile(
                        label = stringResource(
                            if (state.isLoadingDriveFiles) R.string.import_loading_short
                            else R.string.import_tile_drive
                        ),
                        icon = SpendwiseGlyphs.cloud,
                        isLoading = state.isLoadingDriveFiles,
                        enabled = !isBusy,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = { startGoogleDriveAuth() },
                        modifier = Modifier.weight(1f)
                    )
                    ImportGlassTile(
                        label = stringResource(R.string.import_tile_link),
                        icon = SpendwiseGlyphs.link,
                        isLoading = false,
                        enabled = !isBusy,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onIntent(EntriesIntent.SheetLinkDialogOpened) },
                        modifier = Modifier.weight(1f)
                    )
                }
                state.importFailure?.let { failure ->
                    Text(
                        stringResource(failureMessageRes(failure)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (state.hasImportedWorkbook) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.importedSourceName?.let { sourceName ->
                            SpendwiseGlassPill(
                                label = sourceName,
                                icon = SpendwiseGlyphs.fileDoc,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        TextButton(onClick = { onIntent(EntriesIntent.ClearImportedData) }) {
                            Text(stringResource(R.string.entries_clear_short))
                        }
                    }
                }
            }
        }
        if (!state.hasImportedWorkbook) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
                ) {
                    EmptyState(
                        title = stringResource(R.string.entries_no_data_title),
                        message = stringResource(R.string.entries_no_data_message),
                        icon = SpendwiseGlyphs.fileDoc
                    )
                    FilledTonalButton(onClick = { onIntent(EntriesIntent.AddEntryClicked) }) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(SpendwiseDimensions.iconMd)
                        )
                        Text(
                            text = stringResource(R.string.entries_add_action),
                            modifier = Modifier.padding(start = SpendwiseSpacing.xs)
                        )
                    }
                }
            }
        } else {
            item {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = { onIntent(EntriesIntent.SearchChanged(it)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = SpendwiseShapes.compact,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    label = { Text(stringResource(R.string.search_workbook)) }
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
                        EntryFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = state.selectedFilter == filter,
                                onClick = { onIntent(EntriesIntent.FilterSelected(filter)) },
                                label = { Text(stringResource(filter.labelRes)) }
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.entries_tap_to_edit_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (state.importedGroups.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.entries_empty_title),
                        message = stringResource(R.string.entries_empty_message),
                        icon = Icons.Filled.Search
                    )
                }
            } else {
                item(key = "entries-totals-summary") {
                    EntriesTotalsSummaryCard(
                        totalExpense = state.filteredExpense,
                        totalIncome = state.filteredIncome,
                        monthlyTotals = state.monthlyTotals,
                        currencyPreferences = currencyPreferences
                    )
                }
                state.importedGroups.forEach { group ->
                    item(key = "import-label-${group.dateLabel}") {
                        EntriesDayHeader(
                            group = group,
                            currencyPreferences = currencyPreferences
                        )
                    }
                    if (group.itemTotals.isNotEmpty()) {
                        item(key = "import-items-${group.dateLabel}") {
                            ItemSummaryCard(
                                title = stringResource(R.string.entries_day_items_title),
                                items = group.itemTotals,
                                currencyPreferences = currencyPreferences
                            )
                        }
                    }
                    item(key = "import-group-${group.dateLabel}") {
                        TransactionGroup(
                            transactions = group.transactions,
                            currencyPreferences = currencyPreferences,
                            onEdit = { transaction ->
                                onIntent(EntriesIntent.EditEntryClicked(transaction))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DriveSpreadsheetPickerDialog(
    files: List<DriveSpreadsheet>,
    onSelect: (DriveSpreadsheet) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.drive_picker_title)) },
        text = {
            if (files.isEmpty()) {
                Text(
                    stringResource(R.string.drive_picker_empty),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = SpendwiseDimensions.dialogListMaxHeight)
                ) {
                    items(files, key = { it.id }) { file ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(file) }
                                .padding(vertical = SpendwiseSpacing.sm)
                        ) {
                            Text(
                                text = file.name,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = stringResource(driveMimeTypeLabelRes(file.mimeType)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        }
    )
}

@Composable
private fun SheetLinkImportDialog(
    value: String,
    onValueChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sheet_link_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                Text(
                    stringResource(R.string.sheet_link_dialog_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.sheet_link_label)) },
                    placeholder = { Text(stringResource(R.string.sheet_link_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    )
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = value.isNotBlank()
            ) {
                Text(stringResource(R.string.import_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_action))
            }
        }
    )
}

private fun mapDriveAuthException(exception: Exception): EntriesIntent {
    if (exception is ApiException) {
        val message = exception.message.orEmpty()
        AppLog.e(TAG, "mapDriveAuthException :: ApiException statusCode=${exception.statusCode}", exception)
        if (message.contains("UNREGISTERED_ON_API_CONSOLE", ignoreCase = true) ||
            exception.statusCode == CommonStatusCodes.DEVELOPER_ERROR
        ) {
            return EntriesIntent.DriveAuthError(WorkbookImportFailure.DRIVE_AUTH_NOT_CONFIGURED)
        }
        return when (exception.statusCode) {
            CommonStatusCodes.CANCELED -> EntriesIntent.DriveAuthCancelled
            CommonStatusCodes.NETWORK_ERROR ->
                EntriesIntent.DriveAuthError(WorkbookImportFailure.NETWORK_ERROR)
            else -> EntriesIntent.DriveAuthError(WorkbookImportFailure.DRIVE_ACCESS_DENIED)
        }
    }
    return EntriesIntent.DriveAuthError(WorkbookImportFailure.DRIVE_ACCESS_DENIED)
}

private fun driveMimeTypeLabelRes(mimeType: String): Int = when (mimeType) {
    GoogleDriveWorkbookRepository.GOOGLE_SHEET_MIME -> R.string.drive_file_type_sheet
    GoogleDriveWorkbookRepository.CSV_MIME -> R.string.drive_file_type_csv
    else -> R.string.drive_file_type_xlsx
}

private fun failureMessageRes(failure: WorkbookImportFailure): Int = when (failure) {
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

private fun toDisplayTransaction(
    transaction: ImportedTransaction,
    currencyPreferences: CurrencyPreferences
): DisplayTransaction {
    val cleanDescription = TransactionDescriptionCleaner.clean(transaction.description)
    return DisplayTransaction(
        id = transaction.id,
        description = cleanDescription,
        amount = CurrencyFormatter.format(transaction.amount, currencyPreferences),
        date = ImportedTransactionAnalytics.formatShortDate(transaction.date),
        isCredit = transaction.type == ImportedTransactionType.CREDIT,
        category = TransactionCategorizer.categorize(cleanDescription, transaction.type)
    )
}

@Composable
private fun EntriesTotalsSummaryCard(
    totalExpense: BigDecimal,
    totalIncome: BigDecimal,
    monthlyTotals: List<MonthTotalSummary>,
    currencyPreferences: CurrencyPreferences
) {
    val net = totalIncome - totalExpense
    SpendwiseCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryStatColumn(
                    label = stringResource(R.string.entries_summary_spent),
                    value = CurrencyFormatter.format(totalExpense, currencyPreferences, allowCompact = true),
                    valueColor = MaterialTheme.colorScheme.error,
                    alignment = Alignment.Start
                )
                SummaryStatColumn(
                    label = stringResource(R.string.entries_summary_received),
                    value = CurrencyFormatter.format(totalIncome, currencyPreferences, allowCompact = true),
                    valueColor = MaterialTheme.colorScheme.tertiary,
                    alignment = Alignment.CenterHorizontally
                )
                SummaryStatColumn(
                    label = stringResource(R.string.entries_summary_net),
                    value = CurrencyFormatter.formatSigned(net, currencyPreferences, allowCompact = true),
                    valueColor = if (net >= BigDecimal.ZERO) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                    alignment = Alignment.End
                )
            }
            if (monthlyTotals.isNotEmpty()) {
                var selectedMonthKey by rememberSaveable { mutableStateOf<String?>(null) }
                val selectedMonth = monthlyTotals.firstOrNull { it.monthKey == selectedMonthKey }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text(
                    text = stringResource(R.string.entries_monthly_totals_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
                ) {
                    monthlyTotals.forEach { month ->
                        val isSelected = selectedMonthKey == month.monthKey
                        Box(
                            modifier = Modifier
                                .clip(SpendwiseShapes.badge)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable {
                                    selectedMonthKey = if (isSelected) null else month.monthKey
                                }
                                .padding(
                                    horizontal = SpendwiseSpacing.sm,
                                    vertical = SpendwiseSpacing.xxs
                                )
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.entries_month_total_chip,
                                    month.monthLabel,
                                    CurrencyFormatter.format(month.expense, currencyPreferences, allowCompact = true)
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (selectedMonth != null && selectedMonth.itemTotals.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    ItemSummaryLines(
                        title = stringResource(R.string.entries_month_items_title, selectedMonth.monthLabel),
                        items = selectedMonth.itemTotals,
                        currencyPreferences = currencyPreferences
                    )
                } else {
                    Text(
                        text = stringResource(R.string.entries_month_items_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ItemSummaryCard(
    title: String,
    items: List<ItemTotalSummary>,
    currencyPreferences: CurrencyPreferences
) {
    SpendwiseCard {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md)
        ) {
            ItemSummaryLines(
                title = title,
                items = items,
                currencyPreferences = currencyPreferences
            )
        }
    }
}

@Composable
private fun ItemSummaryLines(
    title: String,
    items: List<ItemTotalSummary>,
    currencyPreferences: CurrencyPreferences
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        items.forEachIndexed { index, item ->
            val formattedAmount = CurrencyFormatter.format(item.amount, currencyPreferences)
            val lineText = if (item.quantity > 1) {
                stringResource(R.string.item_summary_multi_row, item.name, item.quantity, formattedAmount)
            } else {
                stringResource(R.string.item_summary_single_row, item.name, formattedAmount)
            }
            Text(
                text = lineText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (index != items.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
private fun SummaryStatColumn(
    label: String,
    value: String,
    valueColor: Color,
    alignment: Alignment.Horizontal
) {
    Column(
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@Composable
private fun EntriesDayHeader(
    group: ImportedTransactionGroup,
    currencyPreferences: CurrencyPreferences
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel(group.dateLabel)
            Row(
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (group.totalIncome > BigDecimal.ZERO) {
                    Text(
                        text = stringResource(
                            R.string.entries_day_received,
                            CurrencyFormatter.format(group.totalIncome, currencyPreferences)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                if (group.totalExpense > BigDecimal.ZERO) {
                    Text(
                        text = stringResource(
                            R.string.entries_day_spent,
                            CurrencyFormatter.format(group.totalExpense, currencyPreferences)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        if (group.categoryTotals.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
            ) {
                group.categoryTotals.forEach { cat ->
                    Box(
                        modifier = Modifier
                            .clip(SpendwiseShapes.badge)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(
                                horizontal = SpendwiseSpacing.xs,
                                vertical = SpendwiseSpacing.xxs
                            )
                    ) {
                        Text(
                            text = stringResource(
                                R.string.entries_day_category_chip,
                                cat.category,
                                CurrencyFormatter.format(cat.amount, currencyPreferences)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportGlassTile(
    label: String,
    icon: ImageVector,
    isLoading: Boolean,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSpendwiseDarkSurface()
    val alphaFactor = if (enabled) 1f else 0.52f
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = SpendwiseShapes.card,
        color = Color.Transparent,
        border = BorderStroke(
            SpendwiseDimensions.hairline,
            spendwiseGlassBorder(isDark = isDark, accentColor = accent)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(spendwiseGlassSurfaceBrush(isDark = isDark))
                .background(spendwiseGlassSheen(isDark = isDark))
                .padding(vertical = SpendwiseSpacing.md, horizontal = SpendwiseSpacing.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
        ) {
            Box(
                modifier = Modifier
                    .size(SpendwiseDimensions.rowIconCompact)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = (if (isDark) 0.22f else 0.14f) * alphaFactor))
                    .border(
                        SpendwiseDimensions.hairline,
                        accent.copy(alpha = 0.30f * alphaFactor),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(SpendwiseDimensions.iconMd),
                        strokeWidth = SpendwiseDimensions.strokeWidth,
                        color = accent
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent.copy(alpha = alphaFactor),
                        modifier = Modifier.size(SpendwiseDimensions.iconLg)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alphaFactor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EntryEditorDialog(
    editor: EntryEditorState,
    onDateChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onTypeSelect: (ImportedTransactionType) -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (editor.mode == EntryEditorMode.ADD) R.string.entry_dialog_add_title
                    else R.string.entry_dialog_edit_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                OutlinedTextField(
                    value = editor.date,
                    onValueChange = onDateChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_field_date)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    )
                )
                OutlinedTextField(
                    value = editor.description,
                    onValueChange = onDescriptionChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_field_description)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = editor.amount,
                    onValueChange = onAmountChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_field_amount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    )
                )
                Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)) {
                    Text(
                        text = stringResource(R.string.entry_field_type),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
                        FilterChip(
                            selected = editor.type == ImportedTransactionType.DEBIT,
                            onClick = { onTypeSelect(ImportedTransactionType.DEBIT) },
                            label = { Text(stringResource(R.string.filter_debit)) }
                        )
                        FilterChip(
                            selected = editor.type == ImportedTransactionType.CREDIT,
                            onClick = { onTypeSelect(ImportedTransactionType.CREDIT) },
                            label = { Text(stringResource(R.string.filter_credit)) }
                        )
                    }
                }
                editor.validationErrorRes?.let { errorRes ->
                    Text(
                        text = stringResource(errorRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave) {
                Text(stringResource(R.string.entry_save_action))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
                if (editor.mode == EntryEditorMode.EDIT && onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(
                            text = stringResource(R.string.entry_delete_action),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        }
    )
}

@Composable
private fun DeleteEntryConfirmDialog(
    transaction: ImportedTransaction,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.entry_delete_confirm_title)) },
        text = {
            Text(
                stringResource(R.string.entry_delete_confirm_message, transaction.description),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.entry_delete_action),
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_action))
            }
        }
    )
}

@Composable
private fun MergeOrReplaceImportDialog(
    pending: PendingImport,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.merge_import_title)) },
        text = {
            Text(
                text = if (pending.duplicateCount > 0) {
                    stringResource(
                        R.string.merge_import_message_with_dups,
                        pending.transactions.size,
                        pending.duplicateCount
                    )
                } else {
                    stringResource(
                        R.string.merge_import_message,
                        pending.transactions.size
                    )
                },
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(onClick = onMerge) {
                Text(stringResource(R.string.merge_import_confirm))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
                TextButton(onClick = onReplace) {
                    Text(
                        text = stringResource(R.string.merge_import_replace),
                        color = MaterialTheme.colorScheme.error
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        }
    )
}

@Composable
private fun TransactionGroup(
    transactions: List<ImportedTransaction>,
    currencyPreferences: CurrencyPreferences,
    onEdit: (ImportedTransaction) -> Unit
) {
    SpendwiseCard {
        Column(Modifier.fillMaxWidth().padding(horizontal = SpendwiseSpacing.md)) {
            transactions.forEachIndexed { index, transaction ->
                TransactionRow(
                    transaction = toDisplayTransaction(transaction, currencyPreferences),
                    onClick = { onEdit(transaction) }
                )
                if (index != transactions.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}
