package com.example.finvault.presentation.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import com.example.finvault.R
import com.example.finvault.domain.model.AppLockPreferences
import com.example.finvault.domain.model.AppLockTimeout
import com.example.finvault.presentation.utils.AppLog
import com.example.finvault.presentation.utils.AppToast
import com.example.finvault.presentation.utils.BackupErrorReason
import com.example.finvault.presentation.utils.FinVaultBackupException
import com.example.finvault.presentation.utils.FinVaultBackupManager
import com.example.finvault.presentation.utils.FinVaultCard
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing
import com.example.finvault.presentation.utils.PasswordHasher
import com.example.finvault.presentation.utils.canUseStrongBiometric
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppLockSettingsSheet(
    preferences: AppLockPreferences,
    onPreferencesChange: (AppLockPreferences) -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val biometricAvailable = remember(context) { canUseStrongBiometric(context) }
    val newPinState = remember { TextFieldState() }
    val confirmPinState = remember { TextFieldState() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FinVaultSpacing.screen, vertical = FinVaultSpacing.md),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
    ) {
        Text(
            text = stringResource(R.string.app_lock_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = stringResource(R.string.app_lock_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
        )

        if (preferences.isActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.app_lock_enable_label),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = preferences.isEnabled,
                    onCheckedChange = { enabled ->
                        onPreferencesChange(preferences.copy(isEnabled = enabled))
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_lock_biometric_label),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (!biometricAvailable) {
                        Text(
                            text = stringResource(R.string.app_lock_biometric_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                Switch(
                    checked = preferences.useBiometric && biometricAvailable,
                    enabled = biometricAvailable,
                    onCheckedChange = { enabled ->
                        onPreferencesChange(preferences.copy(useBiometric = enabled))
                    },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                Text(
                    text = stringResource(R.string.app_lock_timeout_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    AppLockTimeout.entries.forEach { timeout ->
                        val labelRes = when (timeout) {
                            AppLockTimeout.IMMEDIATE -> R.string.app_lock_timeout_immediate
                            AppLockTimeout.ONE_MINUTE -> R.string.app_lock_timeout_1m
                            AppLockTimeout.FIVE_MINUTES -> R.string.app_lock_timeout_5m
                        }
                        FilterChip(
                            selected = preferences.autoLockTimeoutSeconds == timeout.seconds,
                            onClick = {
                                onPreferencesChange(
                                    preferences.copy(autoLockTimeoutSeconds = timeout.seconds),
                                )
                            },
                            label = { Text(stringResource(labelRes)) },
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }

        OutlinedSecureTextField(
            state = newPinState,
            label = { Text(stringResource(R.string.app_lock_pin_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedSecureTextField(
            state = confirmPinState,
            label = { Text(stringResource(R.string.app_lock_confirm_pin_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
        )

        Button(
            onClick = {
                val pin = newPinState.text.toString().trim()
                val confirm = confirmPinState.text.toString().trim()
                when {
                    !AppLockPreferences.isValidPin(pin) -> {
                        AppToast.showError(messageRes = R.string.app_lock_error_pin_length)
                    }
                    pin != confirm -> {
                        AppToast.showError(messageRes = R.string.app_lock_error_pin_mismatch)
                    }
                    else -> {
                        val hashed = PasswordHasher.hash(pin)
                        newPinState.clearText()
                        confirmPinState.clearText()
                        onPreferencesChange(
                            preferences.copy(
                                isEnabled = true,
                                pinHash = hashed,
                                useBiometric = biometricAvailable && preferences.useBiometric,
                            ),
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.app_lock_set_pin_action))
        }

        if (preferences.isActive) {
            OutlinedButton(
                onClick = {
                    newPinState.clearText()
                    confirmPinState.clearText()
                    onPreferencesChange(AppLockPreferences.DEFAULT)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.app_lock_remove_pin_action),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.done_action))
        }
    }
}

private const val BACKUP_TAG = "BACKUP SHEET"

@Composable
fun BackupRestoreSheet(
    hasExistingData: Boolean = false,
    onCreateBackup: suspend (String) -> String,
    onRestoreBackup: suspend (String, String, Boolean) -> Pair<Int, Int>,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val createPasswordState = rememberTextFieldState()
    val confirmPasswordState = rememberTextFieldState()
    val restorePasswordState = rememberTextFieldState()
    var isWorking by rememberSaveable { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<Pair<String, String>?>(null) }

    val executeRestore: (String, String, Boolean) -> Unit = { envelope, password, replaceExisting ->
        isWorking = true
        scope.launch {
            try {
                val [entryCount, emiCount] = onRestoreBackup(envelope, password, replaceExisting)
                restorePasswordState.clearText()
                AppToast.showSuccess(
                    message = resources.getString(
                        R.string.backup_restore_success,
                        entryCount,
                        emiCount,
                    ),
                )
            } catch (exception: FinVaultBackupException) {
                val mappedRes = mapBackupError(exception.reason)
                AppLog.e(BACKUP_TAG, "restoreBackup :: Restore failed (${exception.reason})", exception)
                AppToast.showError(messageRes = mappedRes)
            } catch (exception: Exception) {
                AppLog.e(BACKUP_TAG, "restoreBackup :: Failed", exception)
                AppToast.showError(message = exception.message, messageRes = R.string.backup_error_invalid_format)
            } finally {
                isWorking = false
            }
        }
    }

    val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

    val createLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isWorking = true
        val password = createPasswordState.text.toString()
        scope.launch {
            try {
                val encrypted = onCreateBackup(password)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(encrypted.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                }
                createPasswordState.clearText()
                confirmPasswordState.clearText()
                AppToast.showSuccess(messageRes = R.string.backup_create_success)
            } catch (exception: FinVaultBackupException) {
                val mappedRes = mapBackupError(exception.reason)
                AppLog.e(BACKUP_TAG, "createBackup :: Backup failed (${exception.reason})", exception)
                AppToast.showError(messageRes = mappedRes)
            } catch (exception: Exception) {
                AppLog.e(BACKUP_TAG, "createBackup :: Failed", exception)
                AppToast.showError(message = exception.message, messageRes = R.string.backup_create_failed)
            } finally {
                isWorking = false
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isWorking = true
        val password = restorePasswordState.text.toString()
        scope.launch {
            val envelope = try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().toString(Charsets.UTF_8)
                    }
                }
            } catch (exception: Exception) {
                AppLog.e(BACKUP_TAG, "restoreBackup :: Failed reading file", exception)
                AppToast.showError(message = exception.message, messageRes = R.string.backup_error_invalid_format)
                isWorking = false
                return@launch
            }
            if (envelope == null) {
                AppLog.e(BACKUP_TAG, "restoreBackup :: Input stream unavailable")
                AppToast.showError(messageRes = R.string.backup_error_invalid_format)
                isWorking = false
                return@launch
            }
            isWorking = false
            if (hasExistingData) {
                pendingRestore = envelope to password
            } else {
                executeRestore(envelope, password, true)
            }
        }
    }

    pendingRestore?.let { [envelope, password] ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(stringResource(R.string.backup_restore_mode_title)) },
            text = { Text(stringResource(R.string.backup_restore_mode_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestore = null
                        executeRestore(envelope, password, true)
                    },
                ) {
                    Text(stringResource(R.string.backup_restore_mode_replace))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingRestore = null
                        executeRestore(envelope, password, false)
                    },
                ) {
                    Text(stringResource(R.string.backup_restore_mode_merge))
                }
            },
        )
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
                .padding(horizontal = FinVaultSpacing.lg)
                .padding(bottom = FinVaultSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(FinVaultDimensions.rowIconCompact)
                        .clip(FinVaultShapes.input)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SettingEntry.BACKUP.icon ?: Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(FinVaultDimensions.iconLg),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.backup_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.backup_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isWorking) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = FinVaultSpacing.xs),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(FinVaultDimensions.iconLg))
                }
            }

            FinVaultCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FinVaultSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
                ) {
                    Text(
                        text = stringResource(R.string.backup_create_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedSecureTextField(
                        state = createPasswordState,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        label = { Text(stringResource(R.string.backup_password_label)) },
                    )
                    OutlinedSecureTextField(
                        state = confirmPasswordState,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        label = { Text(stringResource(R.string.backup_confirm_password_label)) },
                    )
                    FilledTonalButton(
                        onClick = {
                            val password = createPasswordState.text.toString()
                            val confirm = confirmPasswordState.text.toString()
                            when {
                                password.isBlank() -> {
                                    AppToast.showError(messageRes = R.string.backup_error_empty_password)
                                }
                                password.length < FinVaultBackupManager.MIN_PASSWORD_LENGTH -> {
                                    AppToast.showError(messageRes = R.string.backup_error_short_password)
                                }
                                password != confirm -> {
                                    AppToast.showError(messageRes = R.string.backup_error_password_mismatch)
                                }
                                else ->
                                    createLauncher.launch("FinVault-backup-$dateStamp.backup")
                            }
                        },
                        enabled = !isWorking,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.backup_create_action))
                    }
                }
            }

            FinVaultCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FinVaultSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
                ) {
                    Text(
                        text = stringResource(R.string.backup_restore_section),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedSecureTextField(
                        state = restorePasswordState,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        label = { Text(stringResource(R.string.backup_restore_password_label)) },
                    )
                    FilledTonalButton(
                        onClick = {
                            if (restorePasswordState.text.toString().isBlank()) {
                                AppToast.showError(messageRes = R.string.backup_error_empty_password)
                            } else {
                                restoreLauncher.launch(arrayOf("*/*"))
                            }
                        },
                        enabled = !isWorking,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.backup_restore_action))
                    }
                }
            }

            Text(
                text = stringResource(R.string.backup_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.lg, vertical = FinVaultSpacing.sm),
        ) {
            Button(
                onClick = onDone,
                shape = FinVaultShapes.input,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinVaultDimensions.buttonHeight),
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

private fun mapBackupError(reason: BackupErrorReason): Int = when (reason) {
    BackupErrorReason.EMPTY_PASSWORD -> R.string.backup_error_empty_password
    BackupErrorReason.PASSWORD_TOO_SHORT -> R.string.backup_error_short_password
    BackupErrorReason.WRONG_PASSWORD -> R.string.backup_error_wrong_password
    BackupErrorReason.INVALID_FORMAT -> R.string.backup_error_invalid_format
    BackupErrorReason.UNSUPPORTED_VERSION -> R.string.backup_error_unsupported_version
}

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
                .padding(horizontal = FinVaultSpacing.lg)
                .padding(bottom = FinVaultSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(FinVaultDimensions.rowIconCompact)
                        .clip(FinVaultShapes.input)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SettingEntry.EXPORT.icon ?: Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(FinVaultDimensions.iconLg),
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
                        .padding(vertical = FinVaultSpacing.xs),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(FinVaultDimensions.iconLg))
                }
            }

            ExportActionCard(
                title = stringResource(R.string.export_entries_csv_title),
                description = stringResource(R.string.export_entries_csv_desc),
                countText = stringResource(R.string.export_count_entries, entryCount),
                enabled = !isExporting && entryCount > 0,
                emptyMessage = if (entryCount == 0) stringResource(R.string.export_no_entries) else null,
                onExport = { entriesCsvLauncher.launch("FinVault-entries-$dateStamp.csv") },
            )

            ExportActionCard(
                title = stringResource(R.string.export_emi_csv_title),
                description = stringResource(R.string.export_emi_csv_desc),
                countText = stringResource(R.string.export_count_emis, emiCount),
                enabled = !isExporting && emiCount > 0,
                emptyMessage = if (emiCount == 0) stringResource(R.string.export_no_emis) else null,
                onExport = { emiCsvLauncher.launch("FinVault-emis-$dateStamp.csv") },
            )

            ExportActionCard(
                title = stringResource(R.string.export_pdf_title),
                description = stringResource(R.string.export_pdf_desc),
                countText = "${stringResource(R.string.export_count_entries, entryCount)} · ${stringResource(R.string.export_count_emis, emiCount)}",
                enabled = !isExporting && (entryCount > 0 || emiCount > 0),
                emptyMessage = null,
                onExport = { pdfLauncher.launch("FinVault-report-$dateStamp.pdf") },
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.lg, vertical = FinVaultSpacing.sm),
        ) {
            Button(
                onClick = onDone,
                shape = FinVaultShapes.input,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinVaultDimensions.buttonHeight),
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
    FinVaultCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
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
                    modifier = Modifier.padding(start = FinVaultSpacing.sm),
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
