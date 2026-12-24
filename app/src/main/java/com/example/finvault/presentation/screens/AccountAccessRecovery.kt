package com.example.finvault.presentation.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import com.example.finvault.BuildConfig
import com.example.finvault.R
import com.example.finvault.domain.model.LocalLoginIdentityType
import com.example.finvault.domain.model.PasswordResetChannel
import com.example.finvault.presentation.utils.AppToast
import com.example.finvault.presentation.utils.CountryDialCode
import com.example.finvault.presentation.utils.CountryDialCodes
import com.example.finvault.presentation.utils.FinVaultCard
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing
import com.example.finvault.presentation.utils.canUseStrongBiometric
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

@Composable
internal fun BiometricLoginScreen(
    isBusy: Boolean,
    onBack: () -> Unit,
    onAuthenticated: () -> Unit
) {
    val context = LocalContext.current

    BackHandler(onBack = onBack)

    val triggerPrompt: () -> Unit = {
        if (!isBusy) {
            context.findFragmentActivity()?.let { activity ->
                showBiometricPrompt(
                    activity = activity,
                    title = activity.getString(R.string.auth_biometric_prompt_title),
                    subtitle = activity.getString(R.string.auth_biometric_prompt_subtitle),
                    negativeText = activity.getString(R.string.cancel_action),
                    onSuccess = onAuthenticated,
                    onError = { message ->
                        AppToast.showError(
                            message = message ?: activity.getString(R.string.auth_biometric_failed)
                        )
                    }
                )
            }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "biometric-pulse")
    val outerScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "biometric-outer-scale"
    )
    val outerAlpha by pulseTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "biometric-outer-alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = FinVaultSpacing.screen, vertical = FinVaultSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(
                    FinVaultDimensions.hairline,
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
                ),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.auth_biometric_back_cd),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(FinVaultDimensions.iconMd)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            Text(
                text = stringResource(R.string.auth_biometric_screen_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.auth_biometric_screen_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = FinVaultSpacing.lg)
            )
        }

        Spacer(modifier = Modifier.height(FinVaultSpacing.xl))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(176.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(168.dp)
                    .graphicsLayer {
                        scaleX = outerScale
                        scaleY = outerScale
                        alpha = outerAlpha
                    }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Surface(
                onClick = triggerPrompt,
                enabled = !isBusy,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(
                    FinVaultDimensions.hairline,
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                ),
                modifier = Modifier.size(128.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_fingerprint),
                        contentDescription = stringResource(R.string.auth_biometric_login_cd),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1.2f))

        Button(
            onClick = triggerPrompt,
            enabled = !isBusy,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(FinVaultDimensions.authPrimaryButtonHeight)
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(end = FinVaultSpacing.xs)
                        .size(FinVaultDimensions.iconMd),
                    strokeWidth = FinVaultDimensions.strokeWidth,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            Text(
                text = stringResource(
                    if (isBusy) R.string.auth_working
                    else R.string.auth_scan_fingerprint
                ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(FinVaultSpacing.md))
    }
}

private fun showBiometricPrompt(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    negativeText: String,
    onSuccess: () -> Unit,
    onError: (String?) -> Unit = {}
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

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_USER_CANCELED
                ) {
                    onError(errString.toString().takeIf { it.isNotBlank() })
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onError(null)
            }
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setNegativeButtonText(negativeText)
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .build()
    prompt.authenticate(info)
}

@Composable
internal fun ForgotPasswordDialog(
    state: AccountAccessUiState,
    onCountrySelected: (CountryDialCode) -> Unit,
    onDismiss: () -> Unit,
    onSubmitWithPin: (
        identityType: LocalLoginIdentityType,
        identity: String,
        pin: String,
        newPassword: String,
        confirmPassword: String
    ) -> Unit,
    onSubmitWithBiometric: (
        identityType: LocalLoginIdentityType,
        identity: String,
        newPassword: String,
        confirmPassword: String
    ) -> Unit
) {
    val context = LocalContext.current
    val biometricAvailable = remember(context) { canUseStrongBiometric(context) }
    val initialTab = remember {
        splitLoginMethod(state.selectedLoginMethod ?: LoginMethod.EMAIL_PASSWORD).first
    }
    var selectedTab by remember { mutableStateOf(initialTab) }
    var identity by remember {
        mutableStateOf(
            when (initialTab) {
                IdentityTab.EMAIL -> state.fields[AuthField.EMAIL_ADDRESS].orEmpty()
                IdentityTab.MOBILE -> state.fields[AuthField.MOBILE_NUMBER].orEmpty()
                IdentityTab.USERNAME -> state.fields[AuthField.USERNAME].orEmpty()
            }
        )
    }
    var showCountryPicker by remember { mutableStateOf(false) }
    val pinState = rememberTextFieldState()
    val newPasswordState = rememberTextFieldState()
    val confirmPasswordState = rememberTextFieldState()

    val identityType = when (selectedTab) {
        IdentityTab.EMAIL -> LocalLoginIdentityType.EMAIL
        IdentityTab.MOBILE -> LocalLoginIdentityType.MOBILE
        IdentityTab.USERNAME -> LocalLoginIdentityType.USERNAME
    }

    AlertDialog(
        onDismissRequest = { if (!state.isBusy) onDismiss() },
        title = { Text(stringResource(R.string.auth_forgot_password_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
            ) {
                Text(
                    text = stringResource(R.string.auth_forgot_password_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                ) {
                    IdentityTab.entries.forEach { tab ->
                        CompactOptionPill(
                            text = stringResource(tab.labelRes),
                            selected = tab == selectedTab,
                            onClick = {
                                if (selectedTab != tab) {
                                    selectedTab = tab
                                    identity = when (tab) {
                                        IdentityTab.EMAIL -> state.fields[AuthField.EMAIL_ADDRESS].orEmpty()
                                        IdentityTab.MOBILE -> state.fields[AuthField.MOBILE_NUMBER].orEmpty()
                                        IdentityTab.USERNAME -> state.fields[AuthField.USERNAME].orEmpty()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (selectedTab == IdentityTab.MOBILE) {
                    LaunchedEffect(state.selectedCountry, selectedTab) {
                        val sanitized = CountryDialCodes.sanitizeLocalDigits(
                            state.selectedCountry,
                            identity
                        )
                        if (sanitized != identity) {
                            identity = sanitized
                        }
                    }
                    OutlinedTextField(
                        value = identity,
                        onValueChange = { raw ->
                            if (raw.trim().startsWith("+")) {
                                val [country, local] = CountryDialCodes.splitStoredNumber(raw)
                                onCountrySelected(country)
                                identity = CountryDialCodes.sanitizeLocalDigits(country, local)
                            } else {
                                identity = CountryDialCodes.sanitizeLocalDigits(
                                    state.selectedCountry,
                                    raw
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = FinVaultShapes.input,
                        label = { Text(stringResource(R.string.auth_mobile_number)) },
                        leadingIcon = {
                            CountryDialCodeTrigger(
                                country = state.selectedCountry,
                                onClick = { showCountryPicker = true }
                            )
                        },
                        supportingText = {
                            MobileDigitCounterText(
                                country = state.selectedCountry,
                                currentLength = identity.length
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = authTextFieldColors()
                    )
                } else {
                    OutlinedTextField(
                        value = identity,
                        onValueChange = { identity = it },
                        modifier = Modifier.fillMaxWidth(),
                        shape = FinVaultShapes.input,
                        label = {
                            Text(
                                stringResource(
                                    if (selectedTab == IdentityTab.EMAIL) R.string.auth_email_address
                                    else R.string.auth_username
                                )
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (selectedTab == IdentityTab.EMAIL) {
                                KeyboardType.Email
                            } else {
                                KeyboardType.Text
                            }
                        ),
                        colors = authTextFieldColors()
                    )
                }
                OutlinedSecureTextField(
                    state = pinState,
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_pin)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = authTextFieldColors()
                )
                OutlinedSecureTextField(
                    state = newPasswordState,
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_new_password)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = authTextFieldColors()
                )
                OutlinedSecureTextField(
                    state = confirmPasswordState,
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_confirm_new_password)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = authTextFieldColors()
                )
                if (biometricAvailable) {
                    OutlinedButton(
                        onClick = {
                            context.findFragmentActivity()?.let { activity ->
                                showBiometricPrompt(
                                    activity = activity,
                                    title = activity.getString(R.string.auth_forgot_password_title),
                                    subtitle = activity.getString(R.string.auth_forgot_password_biometric_prompt),
                                    negativeText = activity.getString(R.string.cancel_action),
                                    onSuccess = {
                                        onSubmitWithBiometric(
                                            identityType,
                                            identity,
                                            newPasswordState.text.toString(),
                                            confirmPasswordState.text.toString()
                                        )
                                    }
                                )
                            }
                        },
                        enabled = !state.isBusy,
                        shape = FinVaultShapes.input,
                        border = BorderStroke(
                            FinVaultDimensions.hairline,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fingerprint),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(FinVaultDimensions.iconMd)
                        )
                        Spacer(modifier = Modifier.width(FinVaultSpacing.xs))
                        Text(stringResource(R.string.auth_forgot_password_verify_biometric))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSubmitWithPin(
                        identityType,
                        identity,
                        pinState.text.toString(),
                        newPasswordState.text.toString(),
                        confirmPasswordState.text.toString()
                    )
                },
                enabled = !state.isBusy
            ) {
                Text(stringResource(R.string.auth_forgot_password_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isBusy) {
                Text(stringResource(R.string.cancel_action))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface
    )

    if (showCountryPicker) {
        CountryDialCodePickerSheet(
            selectedCountry = state.selectedCountry,
            onSelect = { country ->
                onCountrySelected(country)
                showCountryPicker = false
            },
            onDismiss = { showCountryPicker = false }
        )
    }
}

@Composable
internal fun ChangePasswordDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (currentPassword: String, newPassword: String, confirmPassword: String) -> Unit
) {
    val currentPasswordState = rememberTextFieldState()
    val newPasswordState = rememberTextFieldState()
    val confirmPasswordState = rememberTextFieldState()

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(stringResource(R.string.auth_change_password_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
            ) {
                OutlinedSecureTextField(
                    state = currentPasswordState,
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_current_password)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = authTextFieldColors()
                )
                OutlinedSecureTextField(
                    state = newPasswordState,
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_new_password)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = authTextFieldColors()
                )
                OutlinedSecureTextField(
                    state = confirmPasswordState,
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_confirm_new_password)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = authTextFieldColors()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSubmit(
                        currentPasswordState.text.toString(),
                        newPasswordState.text.toString(),
                        confirmPasswordState.text.toString()
                    )
                },
                enabled = !isBusy
            ) {
                Text(stringResource(R.string.auth_change_password_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(stringResource(R.string.cancel_action))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
internal fun PasswordResetFlowScreen(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    val reset = state.passwordReset
    BackHandler {
        onIntent(AccountAccessIntent.PasswordResetBackClicked)
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = FinVaultSpacing.screen,
            end = FinVaultSpacing.screen,
            top = FinVaultSpacing.md,
            bottom = FinVaultSpacing.xl
        ),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onIntent(AccountAccessIntent.PasswordResetBackClicked) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.auth_reset_back)
                    )
                }
                Text(
                    text = stringResource(
                        when (reset.step) {
                            PasswordResetStep.VERIFY_OTP -> R.string.auth_verify_otp_title
                            PasswordResetStep.LINK_SENT -> R.string.auth_link_sent_title
                            PasswordResetStep.SET_NEW_PASSWORD -> R.string.auth_set_new_password_title
                            else -> R.string.auth_forgot_password_title
                        }
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        when (reset.step) {
            PasswordResetStep.REQUEST -> item {
                RequestResetCard(state = state, onIntent = onIntent)
            }
            PasswordResetStep.VERIFY_OTP -> item {
                VerifyOtpCard(state = state, onIntent = onIntent)
            }
            PasswordResetStep.LINK_SENT -> item {
                LinkSentCard(state = state, onIntent = onIntent)
            }
            PasswordResetStep.SET_NEW_PASSWORD -> item {
                SetNewPasswordCard(state = state, onIntent = onIntent)
            }
            PasswordResetStep.NONE -> Unit
        }
    }
}

@Composable
private fun RequestResetCard(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    val reset = state.passwordReset
    var showCountryPicker by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)) {
        FinVaultCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
            ) {
                Text(
                    text = stringResource(R.string.auth_reset_request_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                ) {
                    CompactOptionPill(
                        text = stringResource(R.string.auth_reset_method_otp),
                        selected = reset.mode == PasswordResetMode.OTP,
                        onClick = { onIntent(AccountAccessIntent.PasswordResetModeSelected(PasswordResetMode.OTP)) },
                        modifier = Modifier.weight(1f)
                    )
                    CompactOptionPill(
                        text = stringResource(R.string.auth_reset_method_link),
                        selected = reset.mode == PasswordResetMode.LINK,
                        onClick = { onIntent(AccountAccessIntent.PasswordResetModeSelected(PasswordResetMode.LINK)) },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (reset.mode == PasswordResetMode.OTP) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                    ) {
                        CompactOptionPill(
                            text = stringResource(R.string.auth_reset_channel_email),
                            selected = reset.channel == PasswordResetChannel.EMAIL,
                            onClick = {
                                onIntent(AccountAccessIntent.PasswordResetChannelSelected(PasswordResetChannel.EMAIL))
                            },
                            modifier = Modifier.weight(1f)
                        )
                        CompactOptionPill(
                            text = stringResource(R.string.auth_reset_channel_sms),
                            selected = reset.channel == PasswordResetChannel.SMS,
                            onClick = {
                                onIntent(AccountAccessIntent.PasswordResetChannelSelected(PasswordResetChannel.SMS))
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                if (reset.mode == PasswordResetMode.OTP && reset.channel == PasswordResetChannel.SMS) {
                    OutlinedTextField(
                        value = reset.destination,
                        onValueChange = { onIntent(AccountAccessIntent.PasswordResetDestinationChanged(it)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = FinVaultShapes.input,
                        label = { Text(stringResource(R.string.auth_mobile_number)) },
                        leadingIcon = {
                            CountryDialCodeTrigger(
                                country = state.selectedCountry,
                                onClick = { showCountryPicker = true }
                            )
                        },
                        supportingText = {
                            MobileDigitCounterText(
                                country = state.selectedCountry,
                                currentLength = reset.destination.length
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = authTextFieldColors()
                    )
                } else {
                    OutlinedTextField(
                        value = reset.destination,
                        onValueChange = { onIntent(AccountAccessIntent.PasswordResetDestinationChanged(it)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = FinVaultShapes.input,
                        label = { Text(stringResource(R.string.auth_email_address)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Email,
                                contentDescription = null,
                                modifier = Modifier.size(FinVaultDimensions.iconMd),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = authTextFieldColors()
                    )
                }

                PrimaryAuthButton(
                    text = stringResource(
                        when {
                            state.isBusy -> R.string.auth_working
                            reset.mode == PasswordResetMode.LINK -> R.string.auth_reset_send_link
                            else -> R.string.auth_reset_send_otp
                        }
                    ),
                    isBusy = state.isBusy,
                    onClick = {
                        if (reset.mode == PasswordResetMode.LINK) {
                            onIntent(AccountAccessIntent.SendPasswordResetLinkRequested)
                        } else {
                            onIntent(AccountAccessIntent.SendPasswordResetOtpRequested)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
        ) {
            Text(
                text = stringResource(R.string.auth_reset_offline_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
            TextButton(onClick = { onIntent(AccountAccessIntent.OpenOfflineResetDialogClicked) }) {
                Text(
                    text = stringResource(R.string.auth_reset_use_pin_biometric),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (showCountryPicker) {
        CountryDialCodePickerSheet(
            selectedCountry = state.selectedCountry,
            onSelect = { country ->
                onIntent(AccountAccessIntent.CountrySelected(country))
                showCountryPicker = false
            },
            onDismiss = { showCountryPicker = false }
        )
    }
}

@Composable
private fun VerifyOtpCard(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    val reset = state.passwordReset
    var cooldownSeconds by remember(reset.expiresAtMillis) { mutableIntStateOf(RESEND_COOLDOWN_SECONDS) }

    LaunchedEffect(reset.expiresAtMillis) {
        while (cooldownSeconds > 0) {
            delay(1.seconds)
            cooldownSeconds--
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)) {
        if (BuildConfig.DEBUG && !reset.devPreviewCode.isNullOrBlank()) {
            DevPreviewBanner(
                text = stringResource(R.string.auth_dev_otp_preview, reset.devPreviewCode),
                actionLabel = stringResource(R.string.auth_dev_otp_autofill),
                onAction = {
                    onIntent(AccountAccessIntent.PasswordResetOtpChanged(reset.devPreviewCode))
                }
            )
        }

        FinVaultCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
            ) {
                Text(
                    text = stringResource(
                        R.string.auth_verify_otp_subtitle,
                        maskDestination(reset.channel, reset.destination)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )

                OutlinedTextField(
                    value = reset.otpCode,
                    onValueChange = { onIntent(AccountAccessIntent.PasswordResetOtpChanged(it)) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_verify_otp_label)) },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        letterSpacing = FinVaultSpacing.xs.value.sp
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = authTextFieldColors()
                )

                PrimaryAuthButton(
                    text = stringResource(
                        if (state.isBusy) R.string.auth_working
                        else R.string.auth_verify_otp_submit
                    ),
                    isBusy = state.isBusy,
                    onClick = { onIntent(AccountAccessIntent.VerifyPasswordResetOtpRequested) },
                    modifier = Modifier.fillMaxWidth()
                )

                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (cooldownSeconds > 0) {
                        Text(
                            text = stringResource(R.string.auth_verify_otp_resend_countdown, cooldownSeconds),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else {
                        TextButton(
                            onClick = { onIntent(AccountAccessIntent.SendPasswordResetOtpRequested) },
                            enabled = !state.isBusy
                        ) {
                            Text(stringResource(R.string.auth_verify_otp_resend))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkSentCard(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    val context = LocalContext.current
    val reset = state.passwordReset

    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)) {
        FinVaultCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .size(FinVaultDimensions.avatarLg)
                        .clip(FinVaultShapes.card)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Email,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(FinVaultDimensions.icon)
                    )
                }
                Text(
                    text = stringResource(R.string.auth_link_sent_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.auth_link_sent_subtitle, reset.destination),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center
                )

                if (BuildConfig.DEBUG && !reset.devResetLink.isNullOrBlank()) {
                    DevPreviewBanner(
                        text = stringResource(R.string.auth_dev_link_preview, reset.devResetLink),
                        actionLabel = stringResource(R.string.auth_link_sent_open_dev),
                        onAction = {
                            val deepLinkIntent = Intent(Intent.ACTION_VIEW, reset.devResetLink.toUri()).apply {
                                setPackage(context.packageName)
                            }
                            runCatching {
                                context.startActivity(deepLinkIntent)
                            }.onFailure {
                                val token = reset.devResetLink.toUri().getQueryParameter("token").orEmpty()
                                onIntent(AccountAccessIntent.PasswordResetLinkOpened(token))
                            }
                        }
                    )
                }

                OutlinedButton(
                    onClick = { onIntent(AccountAccessIntent.SendPasswordResetLinkRequested) },
                    enabled = !state.isBusy,
                    shape = FinVaultShapes.input,
                    border = BorderStroke(FinVaultDimensions.hairline, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FinVaultDimensions.authSecondaryButtonHeight)
                ) {
                    Text(stringResource(R.string.auth_link_sent_resend))
                }

                TextButton(onClick = { onIntent(AccountAccessIntent.PasswordResetBackClicked) }) {
                    Text(stringResource(R.string.auth_link_sent_back_login))
                }
            }
        }
    }
}

@Composable
private fun SetNewPasswordCard(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    val newPasswordState = rememberTextFieldState()
    val confirmPasswordState = rememberTextFieldState()

    FinVaultCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
        ) {
            Text(
                text = stringResource(R.string.auth_set_new_password_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            OutlinedSecureTextField(
                state = newPasswordState,
                modifier = Modifier.fillMaxWidth(),
                shape = FinVaultShapes.input,
                label = { Text(stringResource(R.string.auth_new_password)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(FinVaultDimensions.iconMd),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = authTextFieldColors()
            )

            OutlinedSecureTextField(
                state = confirmPasswordState,
                modifier = Modifier.fillMaxWidth(),
                shape = FinVaultShapes.input,
                label = { Text(stringResource(R.string.auth_confirm_new_password)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(FinVaultDimensions.iconMd),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = authTextFieldColors()
            )

            PrimaryAuthButton(
                text = stringResource(
                    if (state.isBusy) R.string.auth_working
                    else R.string.auth_set_new_password_submit
                ),
                isBusy = state.isBusy,
                onClick = {
                    onIntent(
                        AccountAccessIntent.SaveNewPasswordRequested(
                            newPassword = newPasswordState.text.toString(),
                            confirmPassword = confirmPasswordState.text.toString()
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DevPreviewBanner(
    text: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        shape = FinVaultShapes.input,
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(
            FinVaultDimensions.hairline,
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            Text(
                text = stringResource(R.string.auth_dev_preview_badge),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(FinVaultSpacing.xxs))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(
                        horizontal = FinVaultSpacing.sm,
                        vertical = FinVaultSpacing.xxs
                    )
                ) {
                    Text(
                        text = actionLabel,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(FinVaultSpacing.xxs))
                }
            }
        }
    }
}

private fun maskDestination(channel: PasswordResetChannel, destination: String): String {
    val trimmed = destination.trim()
    return when (channel) {
        PasswordResetChannel.EMAIL -> {
            val local = trimmed.substringBefore("@")
            val domain = trimmed.substringAfter("@", missingDelimiterValue = "")
            if (domain.isEmpty() || local.length <= 2) trimmed
            else "${local.take(2)}***@$domain"
        }
        PasswordResetChannel.SMS -> {
            val digits = trimmed.filter(Char::isDigit)
            if (digits.length <= 4) trimmed
            else "${trimmed.takeWhile { !it.isDigit() }}••••••${digits.takeLast(4)}"
        }
    }
}

private const val RESEND_COOLDOWN_SECONDS = 30
