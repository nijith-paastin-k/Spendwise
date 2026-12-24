package com.example.finvault.presentation.screens

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.fragment.app.FragmentActivity
import com.example.finvault.R
import com.example.finvault.domain.model.FinVaultDateFormatter
import com.example.finvault.presentation.utils.CountryDialCode
import com.example.finvault.presentation.utils.CountryDialCodes
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

private val GENDER_OPTIONS = listOf(
    R.string.auth_gender_male,
    R.string.auth_gender_female,
    R.string.auth_gender_other,
    R.string.auth_gender_prefer_not
)

@Composable
internal fun CompactOptionPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        label = "option-pill-bg"
    )
    val borderColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outline,
        label = "option-pill-border"
    )
    val textColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "option-pill-fg"
    )
    Surface(
        modifier = modifier
            .height(FinVaultDimensions.chipHeight)
            .clip(FinVaultShapes.compact)
            .clickable(onClick = onClick),
        shape = FinVaultShapes.compact,
        color = bgColor,
        border = BorderStroke(FinVaultDimensions.hairline, borderColor)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun PrimaryAuthButton(
    text: String,
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = !isBusy,
        shape = FinVaultShapes.input,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = modifier.height(FinVaultDimensions.authPrimaryButtonHeight)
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
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
internal fun CardSectionHeader(
    icon: ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
    ) {
        Box(
            modifier = Modifier
                .size(FinVaultDimensions.sectionIconBadge)
                .clip(FinVaultShapes.badge)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(FinVaultDimensions.iconSm),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
internal fun OrDivider(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = FinVaultSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        )
    }
}

@Composable
internal fun StatusCallout(
    message: String,
    isError: Boolean
) {
    val accent = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = FinVaultShapes.compact,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(FinVaultDimensions.hairline, accent.copy(alpha = 0.35f))
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = accent,
            modifier = Modifier.padding(
                horizontal = FinVaultSpacing.md,
                vertical = FinVaultSpacing.sm
            )
        )
    }
}

@Composable
internal fun DateOfBirthCalendarField(
    value: String,
    onDateSelected: (String) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) {
                showPicker = true
            }
        }
    }

    OutlinedTextField(
        value = FinVaultDateFormatter.formatDob(value),
        onValueChange = {},
        readOnly = true,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dob-picker-field"),
        shape = FinVaultShapes.input,
        label = { Text(stringResource(R.string.auth_date_of_birth)) },
        placeholder = { Text(stringResource(R.string.auth_select_dob_hint)) },
        singleLine = true,
        colors = authTextFieldColors(),
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.DateRange,
                contentDescription = null,
                modifier = Modifier.size(FinVaultDimensions.iconMd),
                tint = MaterialTheme.colorScheme.primary
            )
        },
        trailingIcon = {
            TextButton(onClick = { showPicker = true }) {
                Text(
                    text = if (value.isBlank()) "Pick" else "Edit",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    )

    if (showPicker) {
        val initialMillis = remember(value) { parseDobMillis(value) }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onDateSelected(formatDobMillis(millis))
                        }
                        showPicker = false
                    },
                    enabled = datePickerState.selectedDateMillis != null
                ) {
                    Text(stringResource(R.string.auth_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = stringResource(R.string.auth_dob_picker_title),
                        modifier = Modifier.padding(
                            start = FinVaultSpacing.lg,
                            top = FinVaultSpacing.md
                        )
                    )
                }
            )
        }
    }
}

@Composable
internal fun GenderRadioGroup(
    selectedGender: String,
    onGenderSelected: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
    ) {
        Text(
            text = stringResource(R.string.auth_gender),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary
        )
        GENDER_OPTIONS.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
            ) {
                pair.forEach { optionRes ->
                    val optionLabel = stringResource(optionRes)
                    val isSelected = selectedGender.equals(optionLabel, ignoreCase = true)
                    val bgColor by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        label = "gender-bg"
                    )
                    val borderColor by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                        label = "gender-border"
                    )
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = FinVaultDimensions.radioCardMinHeight)
                            .clip(FinVaultShapes.input)
                            .selectable(
                                selected = isSelected,
                                onClick = { onGenderSelected(optionLabel) },
                                role = Role.RadioButton
                            ),
                        shape = FinVaultShapes.input,
                        color = bgColor,
                        border = BorderStroke(FinVaultDimensions.hairline, borderColor)
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = FinVaultSpacing.sm,
                                vertical = FinVaultSpacing.xs
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(FinVaultDimensions.iconMd)
                                    .clip(CircleShape)
                                    .border(
                                        width = FinVaultDimensions.strokeWidth,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.secondary,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(FinVaultDimensions.radioDot)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                            Text(
                                text = optionLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseDobMillis(value: String): Long? {
    if (value.isBlank()) return null
    val parser = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply {
        isLenient = false
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val position = ParsePosition(0)
    return parser.parse(value.trim(), position)
        ?.takeIf { position.index == value.trim().length }
        ?.time
}

private fun formatDobMillis(millis: Long): String {
    val formatter = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return formatter.format(Date(millis))
}

@Composable
internal fun AuthInput(
    field: AuthField,
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit,
    labelResOverride: Int? = null,
    showLeadingIcon: Boolean = true
) {
    val value = state.fields[field].orEmpty()
    val labelRes = labelResOverride ?: field.labelRes
    val keyboardOptions = KeyboardOptions(
        keyboardType = when {
            field == AuthField.PIN || field == AuthField.OTP -> KeyboardType.NumberPassword
            field.secret -> KeyboardType.Password
            field == AuthField.MOBILE_NUMBER -> KeyboardType.Phone
            field == AuthField.EMAIL_ADDRESS -> KeyboardType.Email
            else -> KeyboardType.Text
        }
    )

    if (field == AuthField.MOBILE_NUMBER) {
        var showCountryPicker by remember { mutableStateOf(false) }
        val selectedCountry = state.selectedCountry
        OutlinedTextField(
            value = value,
            onValueChange = { onIntent(AccountAccessIntent.FieldChanged(field, it)) },
            modifier = Modifier.fillMaxWidth(),
            shape = FinVaultShapes.input,
            label = { Text(stringResource(labelRes)) },
            leadingIcon = {
                CountryDialCodeTrigger(
                    country = selectedCountry,
                    onClick = { showCountryPicker = true }
                )
            },
            supportingText = {
                MobileDigitCounterText(
                    country = selectedCountry,
                    currentLength = value.length
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = authTextFieldColors()
        )
        if (showCountryPicker) {
            CountryDialCodePickerSheet(
                selectedCountry = selectedCountry,
                onSelect = { country ->
                    onIntent(AccountAccessIntent.CountrySelected(country))
                    showCountryPicker = false
                },
                onDismiss = { showCountryPicker = false }
            )
        }
        return
    }

    val leadingIconVector = if (showLeadingIcon) fieldIcon(field) else null
    val leadingIconContent: (@Composable () -> Unit)? = leadingIconVector?.let { icon ->
        {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(FinVaultDimensions.iconMd),
                tint = MaterialTheme.colorScheme.secondary
            )
        }
    }

    if (field.secret) {
        val textFieldState = rememberTextFieldState(initialText = value)
        LaunchedEffect(textFieldState) {
            snapshotFlow { textFieldState.text.toString() }
                .drop(1)
                .distinctUntilChanged()
                .collect { onIntent(AccountAccessIntent.FieldChanged(field, it)) }
        }
        LaunchedEffect(value, textFieldState) {
            if (textFieldState.text.toString() != value) {
                textFieldState.setTextAndPlaceCursorAtEnd(value)
            }
        }
        OutlinedSecureTextField(
            state = textFieldState,
            modifier = Modifier.fillMaxWidth(),
            shape = FinVaultShapes.input,
            label = { Text(stringResource(labelRes)) },
            leadingIcon = leadingIconContent,
            keyboardOptions = keyboardOptions,
            colors = authTextFieldColors()
        )
    } else {
        OutlinedTextField(
            value = value,
            onValueChange = { onIntent(AccountAccessIntent.FieldChanged(field, it)) },
            modifier = Modifier.fillMaxWidth(),
            shape = FinVaultShapes.input,
            label = { Text(stringResource(labelRes)) },
            leadingIcon = leadingIconContent,
            singleLine = !field.multiline,
            minLines = if (field.multiline) 2 else 1,
            keyboardOptions = keyboardOptions,
            colors = authTextFieldColors()
        )
    }
}

@Composable
internal fun CountryDialCodeTrigger(
    country: CountryDialCode,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(FinVaultShapes.compact)
            .clickable(onClick = onClick)
            .padding(
                start = FinVaultSpacing.sm,
                end = FinVaultSpacing.xs,
                top = FinVaultSpacing.xs,
                bottom = FinVaultSpacing.xs
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
    ) {
        Text(
            text = country.flagEmoji,
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = country.dialCode,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Icon(
            imageVector = Icons.Filled.ArrowDropDown,
            contentDescription = stringResource(R.string.auth_country_selector_cd),
            modifier = Modifier.size(FinVaultDimensions.iconSm),
            tint = MaterialTheme.colorScheme.secondary
        )
        Spacer(
            modifier = Modifier
                .width(FinVaultDimensions.strokeWidth)
                .height(FinVaultDimensions.iconMd)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CountryDialCodePickerSheet(
    selectedCountry: CountryDialCode,
    onSelect: (CountryDialCode) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val trimmed = query.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) {
            CountryDialCodes.ALL
        } else {
            CountryDialCodes.ALL.filter { country ->
                country.name.lowercase(Locale.ROOT).contains(trimmed) ||
                    country.isoCode.lowercase(Locale.ROOT).contains(trimmed) ||
                    country.dialCode.contains(trimmed)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.md)
                .padding(bottom = FinVaultSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
        ) {
            Text(
                text = stringResource(R.string.auth_country_picker_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                shape = FinVaultShapes.input,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.auth_country_picker_search)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.entries_clear_short),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                },
                colors = authTextFieldColors()
            )
            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = FinVaultSpacing.lg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.auth_country_picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FinVaultDimensions.iconLg * 10)
                ) {
                    items(
                        items = filtered,
                        key = { "${it.isoCode}_${it.dialCode}" }
                    ) { country ->
                        val isSelected = country.isoCode == selectedCountry.isoCode &&
                            country.dialCode == selectedCountry.dialCode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(FinVaultShapes.input)
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable { onSelect(country) }
                                .padding(
                                    horizontal = FinVaultSpacing.sm,
                                    vertical = FinVaultSpacing.sm
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                        ) {
                            Text(
                                text = country.flagEmoji,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = country.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = country.dialCode,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(FinVaultDimensions.iconSm),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun authTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.16f)
)

private fun fieldIcon(field: AuthField): ImageVector? = when (field) {
    AuthField.EMAIL_ADDRESS -> Icons.Filled.Email
    AuthField.MOBILE_NUMBER -> Icons.Filled.Phone
    AuthField.USERNAME -> Icons.Filled.Person
    AuthField.PASSWORD, AuthField.CONFIRM_PASSWORD, AuthField.PIN, AuthField.OTP -> Icons.Filled.Lock
    AuthField.DATE_OF_BIRTH -> Icons.Filled.DateRange
    AuthField.RESIDENTIAL_ADDRESS, AuthField.PERMANENT_ADDRESS -> Icons.Filled.Place
    else -> null
}

@Composable
internal fun MobileDigitCounterText(
    country: CountryDialCode,
    currentLength: Int
) {
    val text = if (country.minDigits == country.maxDigits) {
        stringResource(R.string.auth_mobile_digits_exact, currentLength, country.maxDigits)
    } else {
        stringResource(
            R.string.auth_mobile_digits_range,
            currentLength,
            country.minDigits,
            country.maxDigits
        )
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary
    )
}

internal tailrec fun Context.findFragmentActivity(): FragmentActivity? =
    when (this) {
        is FragmentActivity -> this
        is ContextWrapper -> baseContext.findFragmentActivity()
        else -> null
    }
