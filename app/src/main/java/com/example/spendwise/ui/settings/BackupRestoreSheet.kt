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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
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
import com.example.spendwise.R
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.data.backup.BackupErrorReason
import com.example.spendwise.data.backup.SpendwiseBackupException
import com.example.spendwise.data.backup.SpendwiseBackupManager
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.theme.AppToast
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var errorMessageRes by rememberSaveable { mutableStateOf<Int?>(null) }
    var isWorking by rememberSaveable { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<Pair<String, String>?>(null) }

    val executeRestore: (String, String, Boolean) -> Unit = { envelope, password, replaceExisting ->
        isWorking = true
        errorMessageRes = null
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
            } catch (exception: SpendwiseBackupException) {
                val mappedRes = mapBackupError(exception.reason)
                AppLog.e(BACKUP_TAG, "restoreBackup :: Restore failed (${exception.reason})", exception)
                AppToast.showError(messageRes = mappedRes)
                errorMessageRes = mappedRes
            } catch (exception: Exception) {
                AppLog.e(BACKUP_TAG, "restoreBackup :: Failed", exception)
                AppToast.showError(message = exception.message, messageRes = R.string.backup_error_invalid_format)
                errorMessageRes = R.string.backup_error_invalid_format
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
        errorMessageRes = null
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
            } catch (exception: SpendwiseBackupException) {
                val mappedRes = mapBackupError(exception.reason)
                AppLog.e(BACKUP_TAG, "createBackup :: Backup failed (${exception.reason})", exception)
                AppToast.showError(messageRes = mappedRes)
                errorMessageRes = mappedRes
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
        errorMessageRes = null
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
                errorMessageRes = R.string.backup_error_invalid_format
                isWorking = false
                return@launch
            }
            if (envelope == null) {
                AppLog.e(BACKUP_TAG, "restoreBackup :: Input stream unavailable")
                AppToast.showError(messageRes = R.string.backup_error_invalid_format)
                errorMessageRes = R.string.backup_error_invalid_format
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
                        imageVector = SettingEntry.BACKUP.icon ?: Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(SpendwiseDimensions.iconLg),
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
                        .padding(vertical = SpendwiseSpacing.xs),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(SpendwiseDimensions.iconLg))
                }
            }

            errorMessageRes?.let { res ->
                Text(
                    text = stringResource(res),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            SpendwiseCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SpendwiseSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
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
                            errorMessageRes = null
                            when {
                                password.isBlank() ->
                                    errorMessageRes = R.string.backup_error_empty_password
                                password.length < SpendwiseBackupManager.MIN_PASSWORD_LENGTH ->
                                    errorMessageRes = R.string.backup_error_short_password
                                password != confirm ->
                                    errorMessageRes = R.string.backup_error_password_mismatch
                                else ->
                                    createLauncher.launch("spendwise-backup-$dateStamp.swbackup")
                            }
                        },
                        enabled = !isWorking,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.backup_create_action))
                    }
                }
            }

            SpendwiseCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SpendwiseSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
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
                            errorMessageRes = null
                            if (restorePasswordState.text.toString().isBlank()) {
                                errorMessageRes = R.string.backup_error_empty_password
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

private fun mapBackupError(reason: BackupErrorReason): Int = when (reason) {
    BackupErrorReason.EMPTY_PASSWORD -> R.string.backup_error_empty_password
    BackupErrorReason.PASSWORD_TOO_SHORT -> R.string.backup_error_short_password
    BackupErrorReason.WRONG_PASSWORD -> R.string.backup_error_wrong_password
    BackupErrorReason.INVALID_FORMAT -> R.string.backup_error_invalid_format
    BackupErrorReason.UNSUPPORTED_VERSION -> R.string.backup_error_unsupported_version
}
