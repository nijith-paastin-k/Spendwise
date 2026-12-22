package com.example.spendwise.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.spendwise.R
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.theme.AppToast
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val EXPORT_TAG = "EXPORT SHEET"

@Composable
fun ExportDataSheet(
    entryCount: Int,
    emiCount: Int,
    onBuildTransactionsCsv: suspend () -> String,
    onBuildEmiCsv: suspend () -> String,
    onWritePdfReport: suspend (OutputStream) -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExporting by rememberSaveable { mutableStateOf(false) }

    val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

    val entriesCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isExporting = true
        scope.launch {
            try {
                val csv = onBuildTransactionsCsv()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                }
                AppToast.showSuccess(messageRes = R.string.export_success)
            } catch (exception: Exception) {
                AppLog.e(EXPORT_TAG, "entriesCsv :: Export failed", exception)
                AppToast.showError(message = exception.message, messageRes = R.string.export_failed)
            } finally {
                isExporting = false
            }
        }
    }

    val emiCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isExporting = true
        scope.launch {
            try {
                val csv = onBuildEmiCsv()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                }
                AppToast.showSuccess(messageRes = R.string.export_success)
            } catch (exception: Exception) {
                AppLog.e(EXPORT_TAG, "emiCsv :: Export failed", exception)
                AppToast.showError(message = exception.message, messageRes = R.string.export_failed)
            } finally {
                isExporting = false
            }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isExporting = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        onWritePdfReport(stream)
                    } ?: error("Output stream unavailable")
                }
                AppToast.showSuccess(messageRes = R.string.export_success)
            } catch (exception: Exception) {
                AppLog.e(EXPORT_TAG, "pdfReport :: Export failed", exception)
                AppToast.showError(message = exception.message, messageRes = R.string.export_failed)
            } finally {
                isExporting = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SpendwiseSpacing.lg)
                .padding(bottom = SpendwiseSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(SpendwiseDimensions.rowIconCompact)
                        .clip(SpendwiseShapes.input)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SettingEntry.EXPORT.icon ?: Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(SpendwiseDimensions.iconLg),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.export_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.export_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isExporting) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = SpendwiseSpacing.xs),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(SpendwiseDimensions.iconLg))
                }
            }

            ExportActionCard(
                title = stringResource(R.string.export_entries_csv_title),
                description = stringResource(R.string.export_entries_csv_desc),
                countText = stringResource(R.string.export_count_entries, entryCount),
                enabled = !isExporting && entryCount > 0,
                emptyMessage = if (entryCount == 0) stringResource(R.string.export_no_entries) else null,
                onExport = { entriesCsvLauncher.launch("spendwise-entries-$dateStamp.csv") },
            )

            ExportActionCard(
                title = stringResource(R.string.export_emi_csv_title),
                description = stringResource(R.string.export_emi_csv_desc),
                countText = stringResource(R.string.export_count_emis, emiCount),
                enabled = !isExporting && emiCount > 0,
                emptyMessage = if (emiCount == 0) stringResource(R.string.export_no_emis) else null,
                onExport = { emiCsvLauncher.launch("spendwise-emis-$dateStamp.csv") },
            )

            ExportActionCard(
                title = stringResource(R.string.export_pdf_title),
                description = stringResource(R.string.export_pdf_desc),
                countText = "${stringResource(R.string.export_count_entries, entryCount)} · ${stringResource(R.string.export_count_emis, emiCount)}",
                enabled = !isExporting && (entryCount > 0 || emiCount > 0),
                emptyMessage = null,
                onExport = { pdfLauncher.launch("spendwise-report-$dateStamp.pdf") },
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SpendwiseSpacing.lg, vertical = SpendwiseSpacing.sm),
        ) {
            Button(
                onClick = onDone,
                shape = SpendwiseShapes.input,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SpendwiseDimensions.buttonHeight),
            ) {
                Text(
                    text = stringResource(R.string.done_action),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun ExportActionCard(
    title: String,
    description: String,
    countText: String,
    enabled: Boolean,
    emptyMessage: String?,
    onExport: () -> Unit,
) {
    SpendwiseCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                FilledTonalButton(
                    onClick = onExport,
                    enabled = enabled,
                    modifier = Modifier.padding(start = SpendwiseSpacing.sm),
                ) {
                    Text(stringResource(R.string.export_action))
                }
            }
            Text(
                text = emptyMessage ?: countText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}
