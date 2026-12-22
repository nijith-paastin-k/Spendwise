package com.example.spendwise.ui.lock

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.spendwise.R
import com.example.spendwise.domain.preferences.AppLockPreferences
import com.example.spendwise.ui.designsystem.isSpendwiseDarkSurface
import com.example.spendwise.ui.designsystem.spendwiseGlassBorder
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

@Composable
fun AppLockOverlay(
    useBiometric: Boolean,
    onVerifyPin: (String) -> Boolean,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
    canResetWithPassword: Boolean = false,
    onResetWithPassword: (suspend (String) -> Boolean)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pinState = remember { TextFieldState() }
    var showError by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lockedUntilMillis by remember { mutableLongStateOf(0L) }
    var remainingLockoutSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(lockedUntilMillis) {
        if (lockedUntilMillis <= 0L) {
            remainingLockoutSeconds = 0
            return@LaunchedEffect
        }
        while (true) {
            val remaining = AppLockPreferences.remainingLockoutSeconds(
                lockedUntilMillis = lockedUntilMillis,
                nowMillis = System.currentTimeMillis(),
            )
            remainingLockoutSeconds = remaining
            if (remaining <= 0) {
                lockedUntilMillis = 0L
                failedAttempts = 0
                showError = false
                break
            }
            delay(1.seconds)
        }
    }

    val isLockedOut = remainingLockoutSeconds > 0

    val biometricAvailable = remember(context) {
        canUseStrongBiometric(context)
    }
    val canPromptBiometric = useBiometric && biometricAvailable

    val launchBiometric: () -> Unit = remember(context, onUnlocked) {
        {
            val activity = context as? FragmentActivity
            if (activity != null) {
                showBiometricPrompt(
                    activity = activity,
                    onSuccess = onUnlocked,
                )
            }
        }
    }

    LaunchedEffect(canPromptBiometric) {
        if (canPromptBiometric) {
            launchBiometric()
        }
    }

    val isDark = isSpendwiseDarkSurface()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(SpendwiseSpacing.screen)
            .testTag("app-lock-overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(SpendwiseDimensions.splashLogo)
                    .clip(SpendwiseShapes.splashLogo)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .border(
                        SpendwiseDimensions.hairline,
                        spendwiseGlassBorder(isDark = isDark),
                        SpendwiseShapes.splashLogo,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                )
            }

            Text(
                text = stringResource(R.string.app_lock_unlock_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.app_lock_unlock_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )

            OutlinedSecureTextField(
                state = pinState,
                label = { Text(stringResource(R.string.app_lock_pin_label)) },
                isError = showError || isLockedOut,
                enabled = !isLockedOut,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app-lock-pin-input"),
            )

            if (isLockedOut) {
                Text(
                    text = stringResource(R.string.app_lock_error_lockout, remainingLockoutSeconds),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("app-lock-lockout-text"),
                )
            } else if (showError) {
                Text(
                    text = stringResource(R.string.app_lock_error_wrong_pin),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("app-lock-error-text"),
                )
            }

            Button(
                onClick = {
                    val candidate = pinState.text.toString().trim()
                    if (onVerifyPin(candidate)) {
                        showError = false
                        failedAttempts = 0
                        lockedUntilMillis = 0L
                        pinState.clearText()
                        onUnlocked()
                    } else {
                        val nextAttempts = failedAttempts + 1
                        failedAttempts = nextAttempts
                        showError = true
                        if (nextAttempts >= AppLockPreferences.LOCKOUT_MAX_ATTEMPTS) {
                            lockedUntilMillis = System.currentTimeMillis() +
                                AppLockPreferences.LOCKOUT_DURATION_SECONDS * 1_000L
                            remainingLockoutSeconds = AppLockPreferences.LOCKOUT_DURATION_SECONDS
                            pinState.clearText()
                        }
                    }
                },
                enabled = !isLockedOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app-lock-unlock-button"),
            ) {
                Text(stringResource(R.string.app_lock_unlock_action))
            }

            if (canPromptBiometric) {
                Spacer(modifier = Modifier.height(SpendwiseSpacing.xxs))
                OutlinedButton(
                    onClick = launchBiometric,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.app_lock_use_biometric_action))
                }
            }

            if (canResetWithPassword && onResetWithPassword != null) {
                TextButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.testTag("app-lock-forgot-pin-button"),
                ) {
                    Text(stringResource(R.string.app_lock_forgot_pin_action))
                }
            }
        }
    }

    if (showResetDialog && onResetWithPassword != null) {
        val passwordState = remember { TextFieldState() }
        var resetError by remember { mutableStateOf(false) }
        var isResetting by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!isResetting) showResetDialog = false },
            title = { Text(stringResource(R.string.app_lock_reset_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                    Text(
                        text = stringResource(R.string.app_lock_reset_message),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedSecureTextField(
                        state = passwordState,
                        label = { Text(stringResource(R.string.app_lock_reset_password_label)) },
                        isError = resetError,
                        enabled = !isResetting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app-lock-reset-password-input"),
                    )
                    if (resetError) {
                        Text(
                            text = stringResource(R.string.app_lock_reset_error_wrong_password),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val candidate = passwordState.text.toString()
                        isResetting = true
                        resetError = false
                        scope.launch {
                            val resetSucceeded = onResetWithPassword(candidate)
                            isResetting = false
                            if (resetSucceeded) {
                                passwordState.clearText()
                                showResetDialog = false
                                onUnlocked()
                            } else {
                                resetError = true
                            }
                        }
                    },
                    enabled = !isResetting,
                    modifier = Modifier.testTag("app-lock-reset-confirm-button"),
                ) {
                    Text(stringResource(R.string.app_lock_reset_confirm_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    enabled = !isResetting,
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

fun canUseStrongBiometric(context: android.content.Context): Boolean {
    val manager = BiometricManager.from(context)
    val result = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
    return result == BiometricManager.BIOMETRIC_SUCCESS
}

private fun showBiometricPrompt(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }
        },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(activity.getString(R.string.app_lock_biometric_prompt_title))
        .setSubtitle(activity.getString(R.string.app_lock_biometric_prompt_subtitle))
        .setNegativeButtonText(activity.getString(R.string.app_lock_biometric_prompt_negative))
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .build()
    prompt.authenticate(info)
}
