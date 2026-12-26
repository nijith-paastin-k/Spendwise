package com.example.finvault.presentation.screens

import android.content.Context
import android.content.Intent
import com.example.finvault.presentation.utils.AppLog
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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.finvault.R
import com.example.finvault.BuildConfig
import com.example.finvault.data.remote.GoogleDriveWorkbookRepository
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.domain.model.CurrencyFormatter
import com.example.finvault.domain.model.CurrencyPreferences
import com.example.finvault.domain.model.DriveSpreadsheet
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.model.PaymentMethodPreferences
import com.example.finvault.domain.model.Wallet
import com.example.finvault.domain.model.WorkbookImportFailure
import com.example.finvault.domain.usecase.DisplayTransaction
import com.example.finvault.domain.usecase.ImportedTransactionAnalytics
import com.example.finvault.domain.usecase.TransactionCategorizer
import com.example.finvault.domain.usecase.TransactionDescriptionCleaner
import com.example.finvault.presentation.utils.EmptyState
import com.example.finvault.presentation.utils.SectionLabel
import com.example.finvault.presentation.utils.FinVaultCard
import com.example.finvault.presentation.utils.FinVaultGlassPill
import com.example.finvault.presentation.utils.FinVaultGlyphs
import com.example.finvault.presentation.utils.isFinVaultDarkSurface
import com.example.finvault.presentation.utils.finvaultGlassBorder
import com.example.finvault.presentation.utils.finvaultGlassSheen
import com.example.finvault.presentation.utils.finvaultGlassSurfaceBrush
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing
import com.example.finvault.presentation.utils.FinVaultTopBar
import com.example.finvault.presentation.utils.TransactionRow
import com.example.finvault.presentation.utils.AdaptiveLayout
import com.example.finvault.presentation.utils.tabular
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
    currencyPreferences: CurrencyPreferences = CurrencyPreferences.DEFAULT,
    categoryPreferences: CategoryPreferences = CategoryPreferences.DEFAULT,
    paymentMethodPreferences: PaymentMethodPreferences = PaymentMethodPreferences.DEFAULT,
    wallets: List<Wallet> = emptyList(),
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
        AppLog.e(TAG, "EntriesScreen :: Auth launcher resultCode=${result.resultCode}, hasData=${data != null}")
        if (data == null) {
            onIntent(EntriesIntent.DriveAuthCancelled)
            return@rememberLauncherForActivityResult
        }
        try {
            val authResult = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = authResult.accessToken
            AppLog.e(TAG, "EntriesScreen :: Auth result received, hasToken=${!token.isNullOrBlank()}, hasResolution=${authResult.hasResolution()}")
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
        if (!BuildConfig.GOOGLE_OAUTH_CONFIGURED) {
            onIntent(EntriesIntent.SheetLinkDialogOpened)
            return
        }
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DRIVE_READONLY_SCOPE)))
            .build()
        Identity.getAuthorizationClient(context)
            .authorize(request)
            .addOnSuccessListener { result ->
                AppLog.e(TAG, "startGoogleDriveAuth :: authorize() succeeded, hasResolution=${result.hasResolution()}, hasToken=${!result.accessToken.isNullOrBlank()}")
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

    if (state.showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { onIntent(EntriesIntent.BulkDeleteDismissed) },
            title = { Text(stringResource(R.string.entries_bulk_delete_title)) },
            text = {
                Text(
                    stringResource(R.string.entries_bulk_delete_message, state.selectedTransactionIds.size),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { onIntent(EntriesIntent.BulkDeleteConfirmed) }) {
                    Text(
                        text = stringResource(R.string.entry_delete_action),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { onIntent(EntriesIntent.BulkDeleteDismissed) }) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        )
    }

    if (state.showBulkCategoryDialog) {
        BulkCategoryPickerDialog(
            selectedCount = state.selectedTransactionIds.size,
            categories = (categoryPreferences.allDebitCategories() + categoryPreferences.allCreditCategories()).distinct(),
            onSelect = { category -> onIntent(EntriesIntent.BulkCategoryApplied(category)) },
            onDismiss = { onIntent(EntriesIntent.BulkCategoryDialogDismissed) }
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
                categories = categoryPreferences.allCategoriesFor(editor.type),
                paymentMethods = paymentMethodPreferences.enabledMethods.map { it.name.replace('_', ' ') },
                wallets = wallets,
                onDateChange = { onIntent(EntriesIntent.EditorDateChanged(it)) },
                onDescriptionChange = { onIntent(EntriesIntent.EditorDescriptionChanged(it)) },
                onAmountChange = { onIntent(EntriesIntent.EditorAmountChanged(it)) },
                onTypeSelect = { onIntent(EntriesIntent.EditorTypeSelected(it)) },
                onNotesChange = { onIntent(EntriesIntent.EditorNotesChanged(it)) },
                onTagsChange = { onIntent(EntriesIntent.EditorTagsChanged(it)) },
                onPaymentMethodChange = { onIntent(EntriesIntent.EditorPaymentMethodChanged(it)) },
                onCategoryOverrideChange = { onIntent(EntriesIntent.EditorCategoryOverrideChanged(it)) },
                onApplyRuleChange = { onIntent(EntriesIntent.EditorApplyRuleChanged(it)) },
                onWalletChange = { onIntent(EntriesIntent.EditorWalletChanged(it)) },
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
                                    type = editor.type,
                                    notes = editor.notes,
                                    paymentMethod = editor.paymentMethod,
                                    categoryOverride = editor.categoryOverride,
                                    walletId = editor.walletId
                                )
                            )
                        )
                    }
                },
                onDismiss = { onIntent(EntriesIntent.EditorDismissed) }
            )
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (state.isSelectionMode) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = FinVaultSpacing.screen,
                        vertical = FinVaultSpacing.xs
                    )
            ) {
                BulkSelectionActionBar(
                    selectedCount = state.selectedTransactionIds.size,
                    onSelectAll = { onIntent(EntriesIntent.SelectAllVisible) },
                    onRecategorize = { onIntent(EntriesIntent.BulkCategoryDialogOpened) },
                    onDelete = { onIntent(EntriesIntent.BulkDeleteRequested) },
                    onClear = { onIntent(EntriesIntent.ClearSelection) }
                )
            }
        }
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
        val showTwoPane = AdaptiveLayout.isTwoPaneWidth(maxWidth.value.toInt()) &&
            state.hasImportedWorkbook &&
            state.importedGroups.isNotEmpty()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
        ) {
            LazyColumn(
                modifier = Modifier.weight(1.35f),
                contentPadding = PaddingValues(
                    horizontal = FinVaultSpacing.screen,
                    vertical = FinVaultSpacing.lg
                ),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
            ) {
        item {
            FinVaultTopBar(
                title = stringResource(R.string.nav_entries),
                trailing = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.hasImportedWorkbook) {
                            FinVaultGlassPill(
                                label = pluralStringResource(
                                    R.plurals.home_entry_count,
                                    state.importedTransactionCount,
                                    state.importedTransactionCount
                                ),
                                dotColor = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        FinVaultGlassPill(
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
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                ) {
                    ImportGlassTile(
                        label = stringResource(
                            if (state.isImportingWorkbook) R.string.import_loading_short
                            else R.string.import_tile_file
                        ),
                        icon = FinVaultGlyphs.fileDoc,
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
                        icon = FinVaultGlyphs.cloud,
                        isLoading = state.isLoadingDriveFiles,
                        enabled = !isBusy,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = { startGoogleDriveAuth() },
                        modifier = Modifier.weight(1f)
                    )
                    ImportGlassTile(
                        label = stringResource(R.string.import_tile_link),
                        icon = FinVaultGlyphs.link,
                        isLoading = false,
                        enabled = !isBusy,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onIntent(EntriesIntent.SheetLinkDialogOpened) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (state.hasImportedWorkbook && !state.importedSourceName.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FinVaultGlassPill(
                            label = state.importedSourceName,
                            icon = FinVaultGlyphs.fileDoc,
                            modifier = Modifier.weight(1f, fill = false)
                        )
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
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                ) {
                    EmptyState(
                        title = stringResource(R.string.entries_no_data_title),
                        message = stringResource(R.string.entries_no_data_message),
                        icon = FinVaultGlyphs.fileDoc
                    )
                    FilledTonalButton(onClick = { onIntent(EntriesIntent.AddEntryClicked) }) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(FinVaultDimensions.iconMd)
                        )
                        Text(
                            text = stringResource(R.string.entries_add_action),
                            modifier = Modifier.padding(start = FinVaultSpacing.xs)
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
                    shape = FinVaultShapes.compact,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    label = { Text(stringResource(R.string.search_workbook)) }
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                                EntryFilter.entries.forEach { filter ->
                                    FilterChip(
                                        selected = state.selectedFilter == filter,
                                        onClick = { onIntent(EntriesIntent.FilterSelected(filter)) },
                                        label = { Text(stringResource(filter.labelRes)) }
                                    )
                                }
                            }
                            if (state.importedSourceName.isNullOrBlank()) {
                                TextButton(onClick = { onIntent(EntriesIntent.ClearImportedData) }) {
                                    Text(stringResource(R.string.entries_clear_short))
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.entries_tap_to_edit_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    state.categoryFilter?.let { activeCategory ->
                        FilterChip(
                            selected = true,
                            onClick = { onIntent(EntriesIntent.CategoryFilterChanged(null)) },
                            label = {
                                Text(stringResource(R.string.entries_category_filter_chip, activeCategory))
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.entries_clear_filter),
                                    modifier = Modifier.size(FinVaultDimensions.iconSm)
                                )
                            }
                        )
                    }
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
                if (!showTwoPane) {
                    item(key = "entries-totals-summary") {
                        EntriesTotalsSummaryCard(
                            totalExpense = state.filteredExpense,
                            totalIncome = state.filteredIncome,
                            monthlyTotals = state.monthlyTotals,
                            currencyPreferences = currencyPreferences
                        )
                    }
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
                            selectedIds = state.selectedTransactionIds,
                            isSelectionMode = state.isSelectionMode,
                            onEdit = { transaction ->
                                onIntent(EntriesIntent.EditEntryClicked(transaction))
                            },
                            onToggleSelect = { transaction ->
                                onIntent(EntriesIntent.ToggleTransactionSelection(transaction.id))
                            }
                        )
                    }
                }
            }
        }
            }
            if (showTwoPane) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(
                            top = FinVaultSpacing.lg,
                            end = FinVaultSpacing.screen,
                            bottom = FinVaultSpacing.lg,
                        )
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
                ) {
                    EntriesTotalsSummaryCard(
                        totalExpense = state.filteredExpense,
                        totalIncome = state.filteredIncome,
                        monthlyTotals = state.monthlyTotals,
                        currencyPreferences = currencyPreferences,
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
                        .heightIn(max = FinVaultDimensions.dialogListMaxHeight)
                ) {
                    items(files, key = { it.id }) { file ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(file) }
                                .padding(vertical = FinVaultSpacing.sm)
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
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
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
        category = TransactionCategorizer.categorize(transaction)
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
    FinVaultCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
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
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                ) {
                    monthlyTotals.forEach { month ->
                        val isSelected = selectedMonthKey == month.monthKey
                        Box(
                            modifier = Modifier
                                .clip(FinVaultShapes.badge)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable {
                                    selectedMonthKey = if (isSelected) null else month.monthKey
                                }
                                .padding(
                                    horizontal = FinVaultSpacing.sm,
                                    vertical = FinVaultSpacing.xxs
                                )
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.entries_month_total_chip,
                                    month.monthLabel,
                                    CurrencyFormatter.format(month.expense, currencyPreferences, allowCompact = true)
                                ),
                                style = MaterialTheme.typography.labelMedium.tabular(),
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
    FinVaultCard {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md)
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
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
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
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.tabular(),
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
    val showPeriodSpend = group.totalExpense > BigDecimal.ZERO ||
        group.weekExpense > BigDecimal.ZERO ||
        group.monthExpense > BigDecimal.ZERO
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel(
                text = group.dateLabel,
                modifier = Modifier.weight(1f)
            )
            if (group.totalIncome > BigDecimal.ZERO) {
                Text(
                    text = stringResource(
                        R.string.entries_day_received,
                        CurrencyFormatter.format(group.totalIncome, currencyPreferences)
                    ),
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
        if (showPeriodSpend) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
            ) {
                PeriodSpendChip(
                    label = stringResource(R.string.entries_period_day),
                    amount = CurrencyFormatter.format(group.totalExpense, currencyPreferences, allowCompact = true),
                    valueColor = MaterialTheme.colorScheme.error,
                    backgroundColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                    modifier = Modifier.weight(1f)
                )
                PeriodSpendChip(
                    label = stringResource(R.string.entries_period_week),
                    amount = CurrencyFormatter.format(group.weekExpense, currencyPreferences, allowCompact = true),
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                PeriodSpendChip(
                    label = stringResource(R.string.entries_period_month),
                    amount = CurrencyFormatter.format(group.monthExpense, currencyPreferences, allowCompact = true),
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (group.categoryTotals.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
            ) {
                group.categoryTotals.forEach { cat ->
                    Box(
                        modifier = Modifier
                            .clip(FinVaultShapes.badge)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(
                                horizontal = FinVaultSpacing.xs,
                                vertical = FinVaultSpacing.xxs
                            )
                    ) {
                        Text(
                            text = stringResource(
                                R.string.entries_day_category_chip,
                                cat.category,
                                CurrencyFormatter.format(cat.amount, currencyPreferences)
                            ),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodSpendChip(
    label: String,
    amount: String,
    valueColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(FinVaultShapes.compact)
            .background(backgroundColor)
            .padding(
                horizontal = FinVaultSpacing.xs,
                vertical = FinVaultSpacing.xxs
            ),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = amount,
            style = MaterialTheme.typography.labelMedium.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
    val isDark = isFinVaultDarkSurface()
    val alphaFactor = if (enabled) 1f else 0.52f
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = FinVaultShapes.card,
        color = Color.Transparent,
        border = BorderStroke(
            FinVaultDimensions.hairline,
            finvaultGlassBorder(isDark = isDark, accentColor = accent)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(finvaultGlassSurfaceBrush(isDark = isDark))
                .background(finvaultGlassSheen(isDark = isDark))
                .padding(vertical = FinVaultSpacing.md, horizontal = FinVaultSpacing.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            Box(
                modifier = Modifier
                    .size(FinVaultDimensions.rowIconCompact)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = (if (isDark) 0.22f else 0.14f) * alphaFactor))
                    .border(
                        FinVaultDimensions.hairline,
                        accent.copy(alpha = 0.30f * alphaFactor),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(FinVaultDimensions.iconMd),
                        strokeWidth = FinVaultDimensions.strokeWidth,
                        color = accent
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent.copy(alpha = alphaFactor),
                        modifier = Modifier.size(FinVaultDimensions.iconLg)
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
    categories: List<String>,
    paymentMethods: List<String>,
    wallets: List<Wallet>,
    onDateChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onTypeSelect: (ImportedTransactionType) -> Unit,
    onNotesChange: (String) -> Unit,
    onTagsChange: (String) -> Unit,
    onPaymentMethodChange: (String?) -> Unit,
    onCategoryOverrideChange: (String?) -> Unit,
    onApplyRuleChange: (Boolean) -> Unit,
    onWalletChange: (String?) -> Unit,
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
            Column(
                modifier = Modifier
                    .heightIn(max = FinVaultDimensions.dialogListMaxHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
            ) {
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
                        imeAction = ImeAction.Next
                    )
                )
                Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
                    Text(
                        text = stringResource(R.string.entry_field_type),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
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
                Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
                    Text(
                        text = stringResource(R.string.entry_field_category_override),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                    ) {
                        FilterChip(
                            selected = editor.categoryOverride == null,
                            onClick = { onCategoryOverrideChange(null) },
                            label = { Text(stringResource(R.string.entry_category_auto)) }
                        )
                        categories.forEach { category ->
                            FilterChip(
                                selected = editor.categoryOverride == category,
                                onClick = { onCategoryOverrideChange(category) },
                                label = { Text(category) }
                            )
                        }
                    }
                    if (editor.categoryOverride != null && editor.description.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onApplyRuleChange(!editor.applyCategoryRuleToMerchant) }
                        ) {
                            Checkbox(
                                checked = editor.applyCategoryRuleToMerchant,
                                onCheckedChange = onApplyRuleChange
                            )
                            Text(
                                text = stringResource(R.string.entry_apply_rule_label),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                if (paymentMethods.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
                        Text(
                            text = stringResource(R.string.entry_field_payment_method),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                        ) {
                            FilterChip(
                                selected = editor.paymentMethod == null,
                                onClick = { onPaymentMethodChange(null) },
                                label = { Text(stringResource(R.string.entry_payment_none)) }
                            )
                            paymentMethods.forEach { method ->
                                FilterChip(
                                    selected = editor.paymentMethod == method,
                                    onClick = { onPaymentMethodChange(method) },
                                    label = { Text(method) }
                                )
                            }
                        }
                    }
                }
                if (wallets.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
                        Text(
                            text = stringResource(R.string.entry_field_wallet),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                        ) {
                            FilterChip(
                                selected = editor.walletId == null,
                                onClick = { onWalletChange(null) },
                                label = { Text(stringResource(R.string.entry_wallet_none)) }
                            )
                            wallets.forEach { wallet ->
                                FilterChip(
                                    selected = editor.walletId == wallet.id,
                                    onClick = { onWalletChange(wallet.id) },
                                    label = { Text(wallet.name) }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = editor.tagsInput,
                    onValueChange = onTagsChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_field_tags)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = editor.notes,
                    onValueChange = onNotesChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_field_notes)) },
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onSave) {
                Text(stringResource(R.string.entry_save_action))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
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
private fun BulkSelectionActionBar(
    selectedCount: Int,
    onSelectAll: () -> Unit,
    onRecategorize: () -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit
) {
    FinVaultCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.xs, vertical = FinVaultSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClear) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel_action))
            }
            Text(
                text = stringResource(R.string.entries_selected_count, selectedCount),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onSelectAll,
                contentPadding = PaddingValues(horizontal = FinVaultSpacing.xs)
            ) {
                Text(
                    text = stringResource(R.string.entries_select_all),
                    maxLines = 1,
                    softWrap = false
                )
            }
            TextButton(
                onClick = onRecategorize,
                contentPadding = PaddingValues(horizontal = FinVaultSpacing.xs)
            ) {
                Text(
                    text = stringResource(R.string.entries_bulk_category),
                    maxLines = 1,
                    softWrap = false
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.entry_delete_action),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun BulkCategoryPickerDialog(
    selectedCount: Int,
    categories: List<String>,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.entries_bulk_category_title, selectedCount)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = FinVaultDimensions.dialogListMaxHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
            ) {
                TextButton(
                    onClick = { onSelect(null) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.entry_category_auto))
                }
                categories.forEach { category ->
                    TextButton(
                        onClick = { onSelect(category) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(category)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_action))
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
            Row(horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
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
    selectedIds: Set<String> = emptySet(),
    isSelectionMode: Boolean = false,
    onEdit: (ImportedTransaction) -> Unit,
    onToggleSelect: (ImportedTransaction) -> Unit = {}
) {
    FinVaultCard {
        Column(Modifier.fillMaxWidth()) {
            transactions.forEachIndexed { index, transaction ->
                TransactionRow(
                    transaction = toDisplayTransaction(transaction, currencyPreferences),
                    selected = transaction.id in selectedIds,
                    horizontalPadding = FinVaultSpacing.md,
                    onClick = {
                        if (isSelectionMode) onToggleSelect(transaction) else onEdit(transaction)
                    },
                    onLongClick = { onToggleSelect(transaction) }
                )
                if (index != transactions.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = FinVaultSpacing.md),
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}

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
    @androidx.annotation.StringRes val validationErrorRes: Int? = null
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
    val weekExpense: BigDecimal = BigDecimal.ZERO,
    val monthExpense: BigDecimal = BigDecimal.ZERO,
    val categoryTotals: List<DayCategoryTotal> = emptyList(),
    val itemTotals: List<ItemTotalSummary> = emptyList()
)

enum class EntryFilter(@androidx.annotation.StringRes val labelRes: Int) {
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
