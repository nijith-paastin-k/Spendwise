package com.example.spendwise.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.example.spendwise.R
import com.example.spendwise.data.auth.PasswordHasher
import com.example.spendwise.domain.preferences.AppLockPreferences
import com.example.spendwise.domain.preferences.AppLockTimeout
import com.example.spendwise.ui.lock.canUseStrongBiometric
import com.example.spendwise.ui.theme.SpendwiseSpacing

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
    var errorRes by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = SpendwiseSpacing.screen, vertical = SpendwiseSpacing.md),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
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

            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
                Text(
                    text = stringResource(R.string.app_lock_timeout_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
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

        errorRes?.let { resId ->
            Text(
                text = stringResource(resId),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Button(
            onClick = {
                val pin = newPinState.text.toString().trim()
                val confirm = confirmPinState.text.toString().trim()
                when {
                    !AppLockPreferences.isValidPin(pin) -> {
                        errorRes = R.string.app_lock_error_pin_length
                    }
                    pin != confirm -> {
                        errorRes = R.string.app_lock_error_pin_mismatch
                    }
                    else -> {
                        errorRes = null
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
                    errorRes = null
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
