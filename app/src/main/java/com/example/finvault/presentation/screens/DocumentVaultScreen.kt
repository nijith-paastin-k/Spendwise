package com.example.finvault.presentation.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import com.example.finvault.presentation.utils.FinVaultGlyphs
import com.example.finvault.presentation.utils.VisibilityGlyph
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.finvault.R
import com.example.finvault.domain.model.VaultDocument
import com.example.finvault.domain.model.VaultDocumentFormatter
import com.example.finvault.domain.model.VaultDocumentType
import com.example.finvault.presentation.utils.EmptyState
import com.example.finvault.presentation.utils.FinVaultGlassIconButton
import com.example.finvault.presentation.utils.FinVaultGlassPill
import com.example.finvault.presentation.utils.canUseStrongBiometric
import com.example.finvault.presentation.utils.AppToast
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing
import java.util.Locale
import java.util.UUID

@Composable
fun DocumentVaultScreen(
    documents: List<VaultDocument>,
    onSaveDocument: (VaultDocument) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current

    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        val hadSecureFlag = window != null &&
            (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (!hadSecureFlag) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    var selectedTypeFilter by remember { mutableStateOf<VaultDocumentType?>(null) }
    var revealedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var editingDocument by remember { mutableStateOf<VaultDocument?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<VaultDocument?>(null) }

    val filteredDocuments = remember(documents, selectedTypeFilter) {
        if (selectedTypeFilter == null) documents
        else documents.filter { it.type == selectedTypeFilter }
    }

    fun withSensitiveAccess(onAuthorized: () -> Unit) {
        val activity = context as? FragmentActivity
        if (activity != null && canUseStrongBiometric(context)) {
            promptForVaultAccess(activity, onAuthorized)
        } else {
            onAuthorized()
        }
    }

    fun copyToClipboard(document: VaultDocument) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        @Suppress("UsePropertyAccessSyntax")
        clipboard?.setPrimaryClip(
            ClipData.newPlainText(
                document.title.ifBlank { document.type.defaultTitle },
                document.documentNumber,
            ),
        )
        AppToast.showInfo(messageRes = R.string.vault_copied_toast)
    }

    if (showEditorSheet) {
        VaultDocumentEditorSheet(
            initial = editingDocument,
            onSave = { doc ->
                onSaveDocument(doc)
                showEditorSheet = false
                editingDocument = null
            },
            onDismiss = {
                showEditorSheet = false
                editingDocument = null
            },
        )
    }

    pendingDelete?.let { doc ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.vault_delete_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.vault_delete_message,
                        doc.title.ifBlank { doc.type.defaultTitle },
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDocument(doc.id)
                        revealedIds = revealedIds - doc.id
                        pendingDelete = null
                    },
                ) {
                    Text(stringResource(R.string.entry_delete_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = FinVaultSpacing.screen,
            vertical = FinVaultSpacing.lg,
        ),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
                ) {
                    FinVaultGlassIconButton(
                        onClick = onBack,
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.close),
                    )
                    Text(
                        text = stringResource(R.string.vault_screen_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    FinVaultGlassPill(
                        label = stringResource(R.string.vault_add_short),
                        icon = Icons.Filled.Add,
                        modifier = Modifier.clickable {
                            editingDocument = null
                            showEditorSheet = true
                        },
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
                    modifier = Modifier.padding(start = FinVaultSpacing.xxs),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.vault_screen_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
            ) {
                FilterChip(
                    selected = selectedTypeFilter == null,
                    onClick = { selectedTypeFilter = null },
                    label = { Text(stringResource(R.string.vault_type_all)) },
                )
                VaultDocumentType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedTypeFilter == type,
                        onClick = { selectedTypeFilter = type },
                        label = { Text(stringResource(type.labelRes())) },
                    )
                }
            }
        }

        if (filteredDocuments.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = FinVaultSpacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
                ) {
                    EmptyState(
                        title = stringResource(
                            if (documents.isEmpty()) R.string.vault_empty_title
                            else R.string.vault_filter_empty_title,
                        ),
                        message = stringResource(
                            if (documents.isEmpty()) R.string.vault_empty_message
                            else R.string.vault_filter_empty_message,
                        ),
                        icon = FinVaultGlyphs.shieldLock,
                    )
                    FilledTonalButton(
                        onClick = {
                            editingDocument = null
                            showEditorSheet = true
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(FinVaultDimensions.iconMd),
                        )
                        Text(
                            text = stringResource(R.string.vault_add_action),
                            modifier = Modifier.padding(start = FinVaultSpacing.xs),
                        )
                    }
                }
            }
        } else {
            items(filteredDocuments, key = { it.id }) { doc ->
                val isRevealed = doc.id in revealedIds
                VaultDocumentCardItem(
                    document = doc,
                    revealed = isRevealed,
                    onToggleReveal = {
                        if (isRevealed) {
                            revealedIds = revealedIds - doc.id
                        } else {
                            withSensitiveAccess {
                                revealedIds = revealedIds + doc.id
                            }
                        }
                    },
                    onCopyNumber = {
                        withSensitiveAccess {
                            copyToClipboard(doc)
                        }
                    },
                    onEdit = {
                        withSensitiveAccess {
                            editingDocument = doc
                            showEditorSheet = true
                        }
                    },
                    onDelete = { pendingDelete = doc },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultDocumentEditorSheet(
    initial: VaultDocument?,
    onSave: (VaultDocument) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    var selectedType by remember(initial) { mutableStateOf(initial?.type ?: VaultDocumentType.AADHAAR) }
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var documentNumber by remember(initial) { mutableStateOf(initial?.documentNumber.orEmpty()) }
    var holderName by remember(initial) { mutableStateOf(initial?.holderName.orEmpty()) }
    var secondaryLabel by remember(initial) { mutableStateOf(initial?.secondaryLabel.orEmpty()) }
    var issueOrDob by remember(initial) { mutableStateOf(initial?.issueOrDob.orEmpty()) }
    var expiryDate by remember(initial) { mutableStateOf(initial?.expiryDate.orEmpty()) }
    var networkOrVariant by remember(initial) { mutableStateOf(initial?.networkOrVariant.orEmpty()) }
    var ifscCode by remember(initial) { mutableStateOf(initial?.ifscCode.orEmpty()) }
    var branchName by remember(initial) { mutableStateOf(initial?.branchName.orEmpty()) }
    var upiId by remember(initial) { mutableStateOf(initial?.upiId.orEmpty()) }
    var customerId by remember(initial) { mutableStateOf(initial?.customerId.orEmpty()) }
    var notes by remember(initial) { mutableStateOf(initial?.notes.orEmpty()) }

    val previewDocument = VaultDocument(
        id = initial?.id ?: "preview",
        type = selectedType,
        title = title.ifBlank { selectedType.defaultTitle },
        holderName = holderName,
        documentNumber = documentNumber,
        secondaryLabel = secondaryLabel,
        issueOrDob = issueOrDob,
        expiryDate = expiryDate,
        networkOrVariant = networkOrVariant,
        notes = notes,
        ifscCode = ifscCode,
        branchName = branchName,
        upiId = upiId,
        customerId = customerId,
    )

    val labels = fieldLabelsFor(selectedType)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FinVaultSpacing.screen)
                .padding(bottom = FinVaultSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
        ) {
            Text(
                text = stringResource(
                    if (initial == null) R.string.vault_sheet_add_title
                    else R.string.vault_sheet_edit_title,
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            VaultDocumentFace(
                document = previewDocument,
                revealed = true,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
            ) {
                VaultDocumentType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(stringResource(type.labelRes())) },
                    )
                }
            }

            if (selectedType.isBankCard || selectedType.isBankAccount) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(
                            if (selectedType.isBankAccount) R.string.vault_bank_security_note
                            else R.string.vault_card_security_note,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.vault_field_title)) },
                placeholder = { Text(selectedType.defaultTitle) },
                singleLine = true,
                shape = FinVaultShapes.compact,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = documentNumber,
                onValueChange = { documentNumber = it },
                label = { Text(labels.number) },
                singleLine = true,
                shape = FinVaultShapes.compact,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = holderName,
                onValueChange = { holderName = it },
                label = { Text(labels.holder) },
                singleLine = true,
                shape = FinVaultShapes.compact,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = secondaryLabel,
                onValueChange = { secondaryLabel = it },
                label = { Text(labels.secondary) },
                singleLine = true,
                shape = FinVaultShapes.compact,
                modifier = Modifier.fillMaxWidth(),
            )
            labels.variant?.let { variantLabel ->
                OutlinedTextField(
                    value = networkOrVariant,
                    onValueChange = { networkOrVariant = it },
                    label = { Text(variantLabel) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (selectedType.isBankAccount) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    BANK_ACCOUNT_TYPES.forEach { accountType ->
                        FilterChip(
                            selected = networkOrVariant.equals(accountType, ignoreCase = true),
                            onClick = { networkOrVariant = accountType },
                            label = { Text(accountType) },
                        )
                    }
                }
                OutlinedTextField(
                    value = ifscCode,
                    onValueChange = { ifscCode = it.uppercase() },
                    label = { Text("IFSC code") },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = branchName,
                    onValueChange = { branchName = it },
                    label = { Text("Branch name (optional)") },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it },
                        label = { Text("UPI ID (optional)") },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = customerId,
                        onValueChange = { customerId = it },
                        label = { Text("Customer ID (opt.)") },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (labels.issueOrDob != null || labels.expiry != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    labels.issueOrDob?.let { issueLabel ->
                        OutlinedTextField(
                            value = issueOrDob,
                            onValueChange = { issueOrDob = it },
                            label = { Text(issueLabel) },
                            singleLine = true,
                            shape = FinVaultShapes.compact,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    labels.expiry?.let { expiryLabel ->
                        OutlinedTextField(
                            value = expiryDate,
                            onValueChange = { expiryDate = it },
                            label = { Text(expiryLabel) },
                            singleLine = true,
                            shape = FinVaultShapes.compact,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.vault_field_notes)) },
                maxLines = 3,
                shape = FinVaultShapes.compact,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(FinVaultSpacing.xs))
            Button(
                onClick = {
                    val trimmedNumber = documentNumber.trim()
                    val trimmedHolder = holderName.trim()
                    when {
                        trimmedNumber.isEmpty() -> {
                            AppToast.showError(messageRes = R.string.vault_error_number_required)
                        }
                        trimmedHolder.isEmpty() -> {
                            AppToast.showError(messageRes = R.string.vault_error_holder_required)
                        }
                        else -> {
                            onSave(
                                VaultDocument(
                                    id = initial?.id ?: "vault_${UUID.randomUUID()}",
                                    type = selectedType,
                                    title = title.trim().ifBlank { selectedType.defaultTitle },
                                    holderName = trimmedHolder,
                                    documentNumber = trimmedNumber,
                                    secondaryLabel = secondaryLabel.trim(),
                                    issueOrDob = issueOrDob.trim(),
                                    expiryDate = expiryDate.trim(),
                                    networkOrVariant = networkOrVariant.trim(),
                                    notes = notes.trim(),
                                    ifscCode = ifscCode.trim().uppercase(),
                                    branchName = branchName.trim(),
                                    upiId = upiId.trim(),
                                    customerId = customerId.trim(),
                                ),
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.vault_save_action))
            }
        }
    }
}

private data class VaultFieldLabels(
    val number: String,
    val holder: String,
    val secondary: String,
    val variant: String?,
    val issueOrDob: String?,
    val expiry: String?,
)

private fun fieldLabelsFor(type: VaultDocumentType): VaultFieldLabels = when (type) {
    VaultDocumentType.AADHAAR -> VaultFieldLabels(
        number = "Aadhaar number (12 digits)",
        holder = "Full name",
        secondary = "Gender / Care of (optional)",
        variant = "VID (optional)",
        issueOrDob = "DOB / Year",
        expiry = null,
    )
    VaultDocumentType.PAN -> VaultFieldLabels(
        number = "PAN number (10 characters)",
        holder = "Full name",
        secondary = "Father's name (optional)",
        variant = null,
        issueOrDob = "DOB",
        expiry = null,
    )
    VaultDocumentType.CREDIT_CARD,
    VaultDocumentType.DEBIT_CARD -> VaultFieldLabels(
        number = "Card number (no CVV)",
        holder = "Name on card",
        secondary = "Bank / Issuer",
        variant = "Network (VISA / Mastercard / RuPay)",
        issueOrDob = null,
        expiry = "Valid Thru (MM/YY)",
    )
    VaultDocumentType.BANK_ACCOUNT -> VaultFieldLabels(
        number = "Account number",
        holder = "Account holder name",
        secondary = "Bank name (e.g. HDFC Bank, SBI)",
        variant = "Account type (Savings / Current / Salary)",
        issueOrDob = null,
        expiry = null,
    )
    VaultDocumentType.VEHICLE_RC -> VaultFieldLabels(
        number = "Registration number (e.g. TN 01 AB 1234)",
        holder = "Owner name",
        secondary = "Model / Vehicle class",
        variant = "Fuel (Petrol / Diesel / EV)",
        issueOrDob = "Reg date",
        expiry = "Valid up to",
    )
    VaultDocumentType.DRIVING_LICENCE -> VaultFieldLabels(
        number = "Licence number",
        holder = "Holder name",
        secondary = "Issuing authority / State (optional)",
        variant = "Vehicle class (e.g. MCWG, LMV)",
        issueOrDob = "DOB",
        expiry = "Valid till",
    )
    VaultDocumentType.OTHER -> VaultFieldLabels(
        number = "Document number",
        holder = "Holder name",
        secondary = "Issuer (optional)",
        variant = null,
        issueOrDob = "Issued on",
        expiry = "Valid till",
    )
}

private val BANK_ACCOUNT_TYPES = listOf("Savings", "Current", "Salary", "NRI", "Joint")

private fun VaultDocumentType.labelRes(): Int = when (this) {
    VaultDocumentType.AADHAAR -> R.string.vault_type_aadhaar
    VaultDocumentType.PAN -> R.string.vault_type_pan
    VaultDocumentType.CREDIT_CARD -> R.string.vault_type_credit_card
    VaultDocumentType.DEBIT_CARD -> R.string.vault_type_debit_card
    VaultDocumentType.BANK_ACCOUNT -> R.string.vault_type_bank_account
    VaultDocumentType.VEHICLE_RC -> R.string.vault_type_vehicle_rc
    VaultDocumentType.DRIVING_LICENCE -> R.string.vault_type_driving_licence
    VaultDocumentType.OTHER -> R.string.vault_type_other
}

private fun promptForVaultAccess(
    activity: FragmentActivity,
    onAuthorized: () -> Unit,
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onAuthorized()
            }
        },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(activity.getString(R.string.vault_biometric_title))
        .setSubtitle(activity.getString(R.string.vault_biometric_subtitle))
        .setNegativeButtonText(activity.getString(android.R.string.cancel))
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .build()
    prompt.authenticate(info)
}

@Composable
fun VaultDocumentCardItem(
    document: VaultDocument,
    revealed: Boolean,
    onToggleReveal: () -> Unit,
    onCopyNumber: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
    ) {
        VaultDocumentFace(
            document = document,
            revealed = revealed,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.xxs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = document.title.ifBlank { document.type.defaultTitle },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleReveal, modifier = Modifier.size(36.dp)) {
                    VisibilityGlyph(
                        visible = revealed,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onCopyNumber, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = FinVaultGlyphs.copy,
                        contentDescription = stringResource(R.string.vault_action_copy),
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.vault_sheet_edit_title),
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.entry_delete_action),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        if (document.notes.isNotBlank()) {
            Text(
                text = document.notes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = FinVaultSpacing.xxs),
            )
        }
    }
}

@Composable
fun VaultDocumentFace(
    document: VaultDocument,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val formattedNumber = VaultDocumentFormatter.formatNumber(
        type = document.type,
        rawNumber = document.documentNumber,
        revealed = revealed,
    )
    when (document.type) {
        VaultDocumentType.AADHAAR -> AadhaarCardFace(document, formattedNumber, modifier)
        VaultDocumentType.PAN -> PanCardFace(document, formattedNumber, modifier)
        VaultDocumentType.CREDIT_CARD -> BankCardFace(document, formattedNumber, isCredit = true, modifier)
        VaultDocumentType.DEBIT_CARD -> BankCardFace(document, formattedNumber, isCredit = false, modifier)
        VaultDocumentType.BANK_ACCOUNT -> BankAccountCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.VEHICLE_RC -> VehicleRcCardFace(document, formattedNumber, modifier)
        VaultDocumentType.DRIVING_LICENCE -> DrivingLicenceCardFace(document, formattedNumber, modifier)
        VaultDocumentType.OTHER -> OtherDocumentCardFace(document, formattedNumber, modifier)
    }
}

private val CardCornerShape = RoundedCornerShape(18.dp)

@Composable
private fun AadhaarCardFace(
    document: VaultDocument,
    formattedNumber: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f),
        shape = CardCornerShape,
        color = Color(0xFFFAF9F6),
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, Color(0xFFE2DDD3)),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
            ) {
                Box(Modifier.weight(1f).fillMaxSize().background(Color(0xFFFF9933)))
                Box(Modifier.weight(1f).fillMaxSize().background(Color.White))
                Box(Modifier.weight(1f).fillMaxSize().background(Color(0xFF138808)))
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0B3D91).copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = FinVaultGlyphs.shieldLock,
                                contentDescription = null,
                                tint = Color(0xFF0B3D91),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "GOVERNMENT OF INDIA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    letterSpacing = 0.8.sp,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F2937),
                            )
                            Text(
                                text = "Unique Identification Authority",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = Color(0xFF6B7280),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFDC2626).copy(alpha = 0.12f),
                    ) {
                        Text(
                            text = "AADHAAR",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE5E7EB))
                            .border(1.dp, Color(0xFFD1D5DB), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = Color(0xFF6B7280),
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = document.holderName.ifBlank { "Full Name" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF111827),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (document.issueOrDob.isNotBlank()) {
                            Text(
                                text = "DOB: ${document.issueOrDob}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF374151),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (document.secondaryLabel.isNotBlank()) {
                            Text(
                                text = document.secondaryLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF6B7280),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = formattedNumber.ifBlank { "XXXX XXXX 0000" },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.6.sp,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF111827),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (document.networkOrVariant.isNotBlank()) {
                        Text(
                            text = "VID: ${document.networkOrVariant}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = Color(0xFF6B7280),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color(0xFFDC2626)),
            )
        }
    }
}

@Composable
private fun PanCardFace(
    document: VaultDocument,
    formattedNumber: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f),
        shape = CardCornerShape,
        color = Color.Transparent,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, Color(0xFF93C5FD).copy(alpha = 0.35f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF1E3A5F),
                            Color(0xFF2B6CB0),
                            Color(0xFF16324F),
                        ),
                    ),
                )
                .padding(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f)),
            )
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column {
                        Text(
                            text = "INCOME TAX DEPARTMENT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 0.9.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFDE68A),
                        )
                        Text(
                            text = "GOVT. OF INDIA",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                letterSpacing = 1.2.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                        )
                    }
                    Text(
                        text = "PAN",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Permanent Account Number",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    Text(
                        text = formattedNumber.ifBlank { "•••••0000•" },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 2.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFFEF08A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "NAME",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = Color.White.copy(alpha = 0.65f),
                        )
                        Text(
                            text = document.holderName.ifBlank { "CARD HOLDER" }.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (document.secondaryLabel.isNotBlank()) {
                            Text(
                                text = "S/O: ${document.secondaryLabel.uppercase(Locale.ROOT)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (document.issueOrDob.isNotBlank()) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "DOB",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = Color.White.copy(alpha = 0.65f),
                            )
                            Text(
                                text = document.issueOrDob,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BankCardFace(
    document: VaultDocument,
    formattedNumber: String,
    isCredit: Boolean,
    modifier: Modifier = Modifier,
) {
    val gradientColors = if (isCredit) {
        listOf(Color(0xFF0B0F14), Color(0xFF1E293B), Color(0xFF111827))
    } else {
        listOf(Color(0xFF0B3B3C), Color(0xFF0F766E), Color(0xFF0F172A))
    }
    val accentGlow = if (isCredit) Color(0x40C6FF3D) else Color(0x405EEAD4)
    val chipPrimary = if (isCredit) Color(0xFFEAB308) else Color(0xFFCBD5E1)
    val chipSecondary = if (isCredit) Color(0xFFA16207) else Color(0xFF64748B)
    val networkLabel = document.networkOrVariant.trim().uppercase(Locale.ROOT)
        .ifBlank { if (isCredit) "CREDIT" else "DEBIT" }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f),
        shape = CardCornerShape,
        color = Color.Transparent,
        shadowElevation = 5.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(gradientColors)),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentGlow, Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.18f),
                        radius = size.minDimension * 0.85f,
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.18f),
                    radius = size.minDimension * 0.85f,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = document.secondaryLabel.ifBlank { document.title }.ifBlank {
                                if (isCredit) "BANK CREDIT" else "BANK DEBIT"
                            }.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.8.sp),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isCredit) "CREDIT CARD" else "DEBIT CARD",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                letterSpacing = 1.2.sp,
                            ),
                            color = if (isCredit) Color(0xFFC6FF3D) else Color(0xFF99F6E4),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.White.copy(alpha = 0.12f),
                    ) {
                        Text(
                            text = networkLabel,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EmvChipGraphic(primary = chipPrimary, secondary = chipSecondary)
                    ContactlessIconGraphic()
                }

                Text(
                    text = formattedNumber.ifBlank { "•••• •••• •••• 0000" },
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        letterSpacing = 1.8.sp,
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CARD HOLDER",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = Color.White.copy(alpha = 0.6f),
                        )
                        Text(
                            text = document.holderName.ifBlank { "CARD HOLDER" }.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (document.expiryDate.isNotBlank()) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "VALID THRU",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = Color.White.copy(alpha = 0.6f),
                            )
                            Text(
                                text = document.expiryDate,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmvChipGraphic(primary: Color, secondary: Color) {
    Canvas(modifier = Modifier.size(width = 38.dp, height = 28.dp)) {
        drawRoundRect(
            brush = Brush.linearGradient(listOf(primary, secondary)),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        )
        val lineColor = Color.Black.copy(alpha = 0.35f)
        val stroke = 1.dp.toPx()
        drawLine(lineColor, Offset(size.width * 0.35f, 0f), Offset(size.width * 0.35f, size.height), stroke)
        drawLine(lineColor, Offset(size.width * 0.65f, 0f), Offset(size.width * 0.65f, size.height), stroke)
        drawLine(lineColor, Offset(0f, size.height * 0.5f), Offset(size.width * 0.35f, size.height * 0.5f), stroke)
        drawLine(lineColor, Offset(size.width * 0.65f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), stroke)
    }
}

@Composable
private fun ContactlessIconGraphic() {
    Canvas(modifier = Modifier.size(20.dp)) {
        val color = Color.White.copy(alpha = 0.72f)
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        listOf(0.45f, 0.72f, 1.0f).forEach { factor ->
            val diameter = size.minDimension * factor
            drawArc(
                color = color,
                startAngle = -40f,
                sweepAngle = 80f,
                useCenter = false,
                topLeft = Offset(-diameter * 0.25f, (size.height - diameter) / 2f),
                size = Size(diameter, diameter),
                style = stroke,
            )
        }
    }
}

@Composable
private fun BankAccountCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val accountTypeBadge = document.networkOrVariant.trim().uppercase(Locale.ROOT)
        .ifBlank { "SAVINGS" }
    val displayCustomerId = VaultDocumentFormatter.formatCustomerId(
        rawCustomerId = document.customerId,
        revealed = revealed,
    )
    val hasBottomStrip = document.upiId.isNotBlank() || displayCustomerId.isNotBlank()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 212.dp),
        shape = CardCornerShape,
        color = Color.Transparent,
        shadowElevation = 5.dp,
        border = BorderStroke(1.dp, Color(0xFF5EEAD4).copy(alpha = 0.28f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF0B192C),
                            Color(0xFF133452),
                            Color(0xFF0F273B),
                        ),
                    ),
                ),
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val lineColor = Color.White.copy(alpha = 0.045f)
                val step = 28.dp.toPx()
                var y = step
                while (y < size.height) {
                    drawLine(
                        color = lineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                    y += step
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x332DD4BF), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.14f),
                        radius = size.minDimension * 0.9f,
                    ),
                    center = Offset(size.width * 0.92f, size.height * 0.14f),
                    radius = size.minDimension * 0.9f,
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFC6FF3D), Color(0xFF2DD4BF), Color(0xFF38BDF8)),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF2DD4BF).copy(alpha = 0.16f))
                                    .border(1.dp, Color(0xFF5EEAD4).copy(alpha = 0.3f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = FinVaultGlyphs.bank,
                                    contentDescription = null,
                                    tint = Color(0xFF99F6E4),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = document.secondaryLabel.ifBlank { document.title }
                                        .ifBlank { "BANK ACCOUNT" }
                                        .uppercase(Locale.ROOT),
                                    style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.7.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "BANK PASSBOOK · ACCOUNT",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        letterSpacing = 1.sp,
                                    ),
                                    color = Color(0xFF99F6E4),
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFC6FF3D).copy(alpha = 0.16f),
                            border = BorderStroke(0.8.dp, Color(0xFFC6FF3D).copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = accountTypeBadge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    letterSpacing = 0.8.sp,
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFC6FF3D),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "ACCOUNT NUMBER",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.sp,
                                letterSpacing = 0.9.sp,
                            ),
                            color = Color.White.copy(alpha = 0.6f),
                        )
                        Text(
                            text = formattedNumber.ifBlank { "••••••••0000" },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 18.sp,
                                letterSpacing = 1.6.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ACCOUNT HOLDER",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = Color.White.copy(alpha = 0.6f),
                            )
                            Text(
                                text = document.holderName.ifBlank { "Account Holder" }
                                    .uppercase(Locale.ROOT),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (document.ifscCode.isNotBlank()) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.padding(start = 12.dp),
                            ) {
                                Text(
                                    text = "IFSC CODE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                    color = Color.White.copy(alpha = 0.6f),
                                )
                                Text(
                                    text = document.ifscCode.trim().uppercase(Locale.ROOT),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 0.8.sp,
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFEF08A),
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    if (document.branchName.isNotBlank() || hasBottomStrip) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color.White.copy(alpha = 0.12f)),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (document.branchName.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "BRANCH",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                        color = Color.White.copy(alpha = 0.58f),
                                    )
                                    Text(
                                        text = document.branchName.trim(),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.92f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 12.dp),
                                    )
                                }
                            }
                            if (hasBottomStrip) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    if (document.upiId.isNotBlank()) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "UPI ID",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                                color = Color.White.copy(alpha = 0.58f),
                                            )
                                            Text(
                                                text = document.upiId.trim(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF99F6E4),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    } else {
                                        Spacer(Modifier.width(1.dp))
                                    }
                                    if (displayCustomerId.isNotBlank()) {
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            modifier = Modifier.padding(start = 12.dp),
                                        ) {
                                            Text(
                                                text = "CUSTOMER ID",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                                color = Color.White.copy(alpha = 0.58f),
                                            )
                                            Text(
                                                text = displayCustomerId,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = FontFamily.Monospace,
                                                ),
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White.copy(alpha = 0.92f),
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleRcCardFace(
    document: VaultDocument,
    formattedNumber: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f),
        shape = CardCornerShape,
        color = Color(0xFFF3F6F0),
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, Color(0xFFBAC6B2)),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF2D4739))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = FinVaultGlyphs.car,
                        contentDescription = null,
                        tint = Color(0xFFC6FF3D),
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "REGISTRATION CERTIFICATE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = "FORM 23A · VEHICLE RC",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = Color.White.copy(alpha = 0.72f),
                        )
                    }
                }
                if (document.networkOrVariant.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.White.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = document.networkOrVariant.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White,
                    border = BorderStroke(1.5.dp, Color(0xFF1F2937)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "IND",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D4ED8),
                        )
                        Text(
                            text = formattedNumber.ifBlank { "XX 00 XX 0000" },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.4.sp,
                            ),
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF111827),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "OWNER NAME",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        color = Color(0xFF4B5563),
                    )
                    Text(
                        text = document.holderName.ifBlank { "Owner Name" }.uppercase(Locale.ROOT),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF111827),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (document.secondaryLabel.isNotBlank()) {
                        Text(
                            text = document.secondaryLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF374151),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (document.issueOrDob.isNotBlank()) {
                        Column {
                            Text(
                                text = "REG DATE",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = Color(0xFF6B7280),
                            )
                            Text(
                                text = document.issueOrDob,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF111827),
                            )
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    if (document.expiryDate.isNotBlank()) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "VALID UP TO",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = Color(0xFF6B7280),
                            )
                            Text(
                                text = document.expiryDate,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F2937),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrivingLicenceCardFace(
    document: VaultDocument,
    formattedNumber: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f),
        shape = CardCornerShape,
        color = Color(0xFFF0F9FF),
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, Color(0xFFBAE6FD)),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF0C4A6E), Color(0xFF0284C7)),
                        ),
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "INDIAN UNION DRIVING LICENCE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.7.sp,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    if (document.secondaryLabel.isNotBlank()) {
                        Text(
                            text = document.secondaryLabel.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = "DL",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFBAE6FD),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE0F2FE))
                            .border(1.dp, Color(0xFF7DD3FC), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = Color(0xFF0369A1),
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = formattedNumber.ifBlank { "DL-00 •••• 0000" },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0C4A6E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = document.holderName.ifBlank { "Holder Name" }.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (document.issueOrDob.isNotBlank()) {
                            Text(
                                text = "DOB: ${document.issueOrDob}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF334155),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    if (document.networkOrVariant.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF0284C7).copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = "COV: ${document.networkOrVariant.uppercase(Locale.ROOT)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0369A1),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    if (document.expiryDate.isNotBlank()) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "VALID TILL",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = Color(0xFF64748B),
                            )
                            Text(
                                text = document.expiryDate,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0C4A6E),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OtherDocumentCardFace(
    document: VaultDocument,
    formattedNumber: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f),
        shape = CardCornerShape,
        color = Color.Transparent,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, Color(0xFFC6FF3D).copy(alpha = 0.28f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF111827), Color(0xFF1F2937), Color(0xFF0B0F14)),
                    ),
                )
                .padding(18.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = FinVaultGlyphs.fileDoc,
                            contentDescription = null,
                            tint = Color(0xFFC6FF3D),
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = document.title.ifBlank { "DOCUMENT" }.uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (document.secondaryLabel.isNotBlank()) {
                        Text(
                            text = document.secondaryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFC6FF3D),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Text(
                    text = formattedNumber.ifBlank { "•••• 0000" },
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.6.sp,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HOLDER",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = Color.White.copy(alpha = 0.6f),
                        )
                        Text(
                            text = document.holderName.ifBlank { "—" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (document.expiryDate.isNotBlank()) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "VALID TILL",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = Color.White.copy(alpha = 0.6f),
                            )
                            Text(
                                text = document.expiryDate,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}
