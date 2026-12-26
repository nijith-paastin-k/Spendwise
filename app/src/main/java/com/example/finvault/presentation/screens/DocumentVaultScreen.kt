package com.example.finvault.presentation.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import com.example.finvault.presentation.utils.FinVaultGlyphs
import com.example.finvault.presentation.utils.VisibilityGlyph
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.finvault.R
import com.example.finvault.domain.model.HscSubjectRow
import com.example.finvault.domain.model.SemCourseRow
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
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.Locale
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    var selectedGroup by remember { mutableStateOf<VaultFilterGroup?>(null) }
    var selectedTypeFilter by remember { mutableStateOf<VaultDocumentType?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var revealedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var editingDocument by remember { mutableStateOf<VaultDocument?>(null) }
    var pendingNewType by remember { mutableStateOf<VaultDocumentType?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<VaultDocument?>(null) }
    var scanPreviewDocument by remember { mutableStateOf<VaultDocument?>(null) }

    val allTiles = remember { defaultVaultCategoryTiles() }
    val isDetailMode = selectedTypeFilter != null

    val filteredDocuments = remember(documents, selectedTypeFilter) {
        if (selectedTypeFilter == null) documents
        else documents.filter { it.type == selectedTypeFilter }
    }

    val normalizedQuery = searchQuery.trim().lowercase(Locale.ROOT)
    val visibleTiles = remember(allTiles, selectedGroup, normalizedQuery) {
        allTiles.filter { tile ->
            val matchesGroup = selectedGroup == null || tile.group == selectedGroup
            val matchesQuery = normalizedQuery.isEmpty() ||
                tile.searchKeywords.contains(normalizedQuery) ||
                tile.type.defaultTitle.lowercase(Locale.ROOT).contains(normalizedQuery)
            matchesGroup && matchesQuery
        }
    }

    val primaryTiles = remember(visibleTiles) {
        visibleTiles.filter { it.section == VaultTileSection.PRIMARY }
    }
    val recordTiles = remember(visibleTiles) {
        visibleTiles.filter { it.section == VaultTileSection.RECORDS_EDUCATION }
    }

    val activeFilterLabel = selectedTypeFilter?.let { stringResource(it.labelRes()) }
        ?: stringResource(R.string.vault_screen_title)

    fun openAddSheet(defaultType: VaultDocumentType? = selectedTypeFilter ?: selectedGroup?.defaultType) {
        editingDocument = null
        pendingNewType = defaultType
        showEditorSheet = true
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
            defaultType = pendingNewType ?: VaultDocumentType.AADHAAR,
            onSave = { doc ->
                onSaveDocument(doc)
                showEditorSheet = false
                editingDocument = null
                pendingNewType = null
            },
            onDismiss = {
                showEditorSheet = false
                editingDocument = null
                pendingNewType = null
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
            vertical = FinVaultSpacing.md,
        ),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        // Header: title + Encrypted green badge + compact back/add controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
            ) {
                if (isDetailMode) {
                    FinVaultGlassIconButton(
                        onClick = { selectedTypeFilter = null },
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.vault_back_to_categories),
                    )
                }
                Text(
                    text = if (isDetailMode) activeFilterLabel else stringResource(R.string.vault_screen_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = FinVaultGlyphs.shieldLock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(R.string.vault_encrypted_badge),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
                FinVaultGlassIconButton(
                    onClick = { openAddSheet() },
                    icon = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.vault_add_short),
                )
            }
        }

        if (!isDetailMode) {
            // Search categories field
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.vault_search_categories_hint, allTiles.size),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                )
            }

            // Rounded pill filter chips: All (16), ID, Finance, Vehicle, Education
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VaultPillChip(
                        label = "${stringResource(R.string.vault_type_all)} (${allTiles.size})",
                        selected = selectedGroup == null,
                        onClick = { selectedGroup = null },
                    )
                    VaultFilterGroup.entries.forEach { group ->
                        VaultPillChip(
                            label = stringResource(group.labelRes),
                            selected = selectedGroup == group,
                            onClick = { selectedGroup = group },
                        )
                    }
                }
            }

            if (visibleTiles.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.vault_filter_empty_title),
                        message = stringResource(R.string.vault_filter_empty_message),
                        icon = FinVaultGlyphs.shieldLock,
                    )
                }
            } else {
                if (primaryTiles.isNotEmpty()) {
                    item {
                        VaultSectionHeading(
                            text = stringResource(
                                R.string.vault_section_primary,
                                primaryTiles.size,
                            ),
                        )
                    }
                    val rows = primaryTiles.chunked(2)
                    items(rows.size, key = { "primary_row_$it" }) { rowIndex ->
                        val pair = rows[rowIndex]
                        VaultCategoryRow(
                            pair = pair,
                            documents = documents,
                            revealedIds = revealedIds,
                            onTileClick = { tile -> selectedTypeFilter = tile.type },
                        )
                    }
                }

                if (recordTiles.isNotEmpty()) {
                    item {
                        VaultSectionHeading(
                            text = stringResource(
                                R.string.vault_section_records,
                                recordTiles.size,
                            ),
                            modifier = Modifier.padding(top = if (primaryTiles.isNotEmpty()) 6.dp else 0.dp),
                        )
                    }
                    val rows = recordTiles.chunked(2)
                    items(rows.size, key = { "records_row_$it" }) { rowIndex ->
                        val pair = rows[rowIndex]
                        VaultCategoryRow(
                            pair = pair,
                            documents = documents,
                            revealedIds = revealedIds,
                            onTileClick = { tile -> selectedTypeFilter = tile.type },
                        )
                    }
                }
            }
        } else {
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
                        FilledTonalButton(onClick = { openAddSheet() }) {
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
                                pendingNewType = null
                                showEditorSheet = true
                            }
                        },
                        onViewOriginalScan = {
                            withSensitiveAccess {
                                scanPreviewDocument = doc
                            }
                        },
                        onDelete = { pendingDelete = doc },
                    )
                }
            }
        }
    }

    scanPreviewDocument?.let { document ->
        OriginalEducationDocumentScanDialog(
            document = document,
            onDismiss = { scanPreviewDocument = null },
        )
    }
}

@Composable
private fun VaultPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (selected) {
            null
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun VaultSectionHeading(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.5.sp,
            letterSpacing = 0.8.sp,
        ),
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 4.dp, bottom = 2.dp, start = 2.dp),
    )
}

@Composable
private fun VaultCategoryRow(
    pair: List<VaultCategoryTile>,
    documents: List<VaultDocument>,
    revealedIds: Set<String>,
    onTileClick: (VaultCategoryTile) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        pair.forEach { tile ->
            val matching = documents.filter { it.type == tile.type }
            val anyUnlocked = matching.any { it.id in revealedIds }
            VaultCategoryGridCard(
                tile = tile,
                count = matching.size,
                unlocked = anyUnlocked,
                onClick = { onTileClick(tile) },
                modifier = Modifier.weight(1f),
            )
        }
        if (pair.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

private enum class VaultTileSection {
    PRIMARY,
    RECORDS_EDUCATION,
}

private enum class VaultFilterGroup(
    val labelRes: Int,
    val defaultType: VaultDocumentType,
) {
    ID(
        labelRes = R.string.vault_chip_id,
        defaultType = VaultDocumentType.AADHAAR,
    ),
    FINANCE(
        labelRes = R.string.vault_chip_finance,
        defaultType = VaultDocumentType.CREDIT_CARD,
    ),
    VEHICLE(
        labelRes = R.string.vault_chip_vehicle,
        defaultType = VaultDocumentType.VEHICLE_RC,
    ),
    EDUCATION(
        labelRes = R.string.vault_chip_education,
        defaultType = VaultDocumentType.SSLC_MARKSHEET,
    ),
}

private data class VaultCategoryTile(
    val type: VaultDocumentType,
    val titleRes: Int,
    val section: VaultTileSection,
    val group: VaultFilterGroup?,
    val searchKeywords: String,
)

private fun defaultVaultCategoryTiles(): List<VaultCategoryTile> = listOf(
    VaultCategoryTile(
        type = VaultDocumentType.AADHAAR,
        titleRes = R.string.vault_cat_aadhaar,
        section = VaultTileSection.PRIMARY,
        group = VaultFilterGroup.ID,
        searchKeywords = "aadhaar aadhar uid identity id card",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.PAN,
        titleRes = R.string.vault_cat_pan,
        section = VaultTileSection.PRIMARY,
        group = VaultFilterGroup.ID,
        searchKeywords = "pan tax permanent account identity id card",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.CREDIT_CARD,
        titleRes = R.string.vault_type_credit_card,
        section = VaultTileSection.PRIMARY,
        group = VaultFilterGroup.FINANCE,
        searchKeywords = "credit card finance bank visa mastercard rupay",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.DEBIT_CARD,
        titleRes = R.string.vault_type_debit_card,
        section = VaultTileSection.PRIMARY,
        group = VaultFilterGroup.FINANCE,
        searchKeywords = "debit atm card finance bank visa mastercard rupay",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.BANK_ACCOUNT,
        titleRes = R.string.vault_type_bank_account,
        section = VaultTileSection.PRIMARY,
        group = VaultFilterGroup.FINANCE,
        searchKeywords = "bank account passbook ifsc finance savings",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.VEHICLE_RC,
        titleRes = R.string.vault_type_vehicle_rc,
        section = VaultTileSection.PRIMARY,
        group = VaultFilterGroup.VEHICLE,
        searchKeywords = "vehicle rc registration car bike transport",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.DRIVING_LICENCE,
        titleRes = R.string.vault_cat_licence,
        section = VaultTileSection.PRIMARY,
        group = VaultFilterGroup.VEHICLE,
        searchKeywords = "driving licence license dl vehicle car bike",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.BIRTH_CERTIFICATE,
        titleRes = R.string.vault_cat_birth,
        section = VaultTileSection.RECORDS_EDUCATION,
        group = VaultFilterGroup.ID,
        searchKeywords = "birth certificate dob identity record",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.SSLC_MARKSHEET,
        titleRes = R.string.vault_cat_sslc,
        section = VaultTileSection.RECORDS_EDUCATION,
        group = VaultFilterGroup.EDUCATION,
        searchKeywords = "sslc 10th marksheet mark sheet school education",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.HSC_MARKSHEET,
        titleRes = R.string.vault_cat_hsc,
        section = VaultTileSection.RECORDS_EDUCATION,
        group = VaultFilterGroup.EDUCATION,
        searchKeywords = "hsc 12th plus two marksheet mark sheet school education",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.TRANSFER_CERTIFICATE,
        titleRes = R.string.vault_cat_tc,
        section = VaultTileSection.RECORDS_EDUCATION,
        group = VaultFilterGroup.EDUCATION,
        searchKeywords = "tc transfer certificate school college education",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.SEMESTER_MARKSHEET,
        titleRes = R.string.vault_cat_semester,
        section = VaultTileSection.RECORDS_EDUCATION,
        group = VaultFilterGroup.EDUCATION,
        searchKeywords = "semester marksheet grades gpa college education",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.CONSOLIDATED_MARKSHEET,
        titleRes = R.string.vault_cat_consolidated,
        section = VaultTileSection.RECORDS_EDUCATION,
        group = VaultFilterGroup.EDUCATION,
        searchKeywords = "consolidated marksheet grades cgpa college education",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.COURSE_COMPLETION_CERTIFICATE,
        titleRes = R.string.vault_cat_course_completion,
        section = VaultTileSection.RECORDS_EDUCATION,
        group = VaultFilterGroup.EDUCATION,
        searchKeywords = "course completion certificate college education",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.DEGREE_CERTIFICATE,
        titleRes = R.string.vault_cat_degree,
        section = VaultTileSection.RECORDS_EDUCATION,
        group = VaultFilterGroup.EDUCATION,
        searchKeywords = "degree certificate convocation university education",
    ),
    VaultCategoryTile(
        type = VaultDocumentType.OTHER,
        titleRes = R.string.vault_cat_other,
        section = VaultTileSection.RECORDS_EDUCATION,
        group = null,
        searchKeywords = "other document record misc file",
    ),
)

@Composable
private fun VaultCategoryGridCard(
    tile: VaultCategoryTile,
    count: Int,
    unlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val countText = context.resources.getQuantityString(R.plurals.vault_file_count, count, count)
    val statusColor = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.85f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Recessed thumbnail stage with centered tilted sample card & top-right lock icon
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.88f))
                    .border(
                        width = 0.8.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                VaultMiniSamplePreview(type = tile.type)
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(13.dp),
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(tile.titleRes),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = countText,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(top = 1.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusColor),
                    )
                    Text(
                        text = stringResource(
                            if (unlocked) R.string.vault_status_unlocked else R.string.vault_status_locked,
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultMiniSamplePreview(type: VaultDocumentType) {
    when (type) {
        VaultDocumentType.AADHAAR -> {
            // Tilted crisp white card with saffron & green top bands + portrait + lines
            Surface(
                modifier = Modifier
                    .size(width = 72.dp, height = 46.dp)
                    .graphicsLayer { rotationZ = -6f },
                shape = RoundedCornerShape(6.dp),
                color = Color(0xFFFDFDFD),
                shadowElevation = 3.dp,
                border = BorderStroke(0.7.dp, Color(0xFFD6DCE5)),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .background(Color(0xFFEA580C)),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.White),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(Color(0xFF15803D)),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 5.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 17.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFFE2E8F0)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = Color(0xFF64748B),
                                modifier = Modifier.size(11.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.9f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(0xFF334155)),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(0xFF94A3B8)),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.8f)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(0xFFCBD5E1)),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(Color(0xFFEA580C).copy(alpha = 0.7f)),
                    )
                }
            }
        }
        VaultDocumentType.PAN -> {
            // Tilted sky-blue / lavender iridescent PAN preview
            Surface(
                modifier = Modifier
                    .size(width = 72.dp, height = 46.dp)
                    .graphicsLayer { rotationZ = -6f },
                shape = RoundedCornerShape(6.dp),
                shadowElevation = 3.dp,
                border = BorderStroke(0.7.dp, Color(0xFFBAE6FD)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFE0E7FF), Color(0xFF93C5FD), Color(0xFFBAE6FD)),
                            ),
                        )
                        .padding(5.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFF1E3A8A).copy(alpha = 0.7f)),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 14.dp, height = 17.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.75f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = Color(0xFF475569),
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.9f)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color(0xFF1E293B).copy(alpha = 0.75f)),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.6f)
                                        .height(2.5.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color(0xFF1E40AF).copy(alpha = 0.55f)),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFF0F172A).copy(alpha = 0.65f)),
                        )
                    }
                }
            }
        }
        VaultDocumentType.CREDIT_CARD -> {
            // Double stacked tilted matte black + gold-trimmed credit cards
            Box(modifier = Modifier.size(width = 82.dp, height = 50.dp)) {
                Surface(
                    modifier = Modifier
                        .size(width = 60.dp, height = 38.dp)
                        .align(Alignment.TopStart)
                        .graphicsLayer { rotationZ = -10f },
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF18181B),
                    border = BorderStroke(0.7.dp, Color(0xFFD4AF37).copy(alpha = 0.75f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF27272A), Color(0xFF09090B)),
                                ),
                            )
                            .padding(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 10.dp, height = 7.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(Color(0xFFD4AF37)),
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .size(width = 62.dp, height = 39.dp)
                        .align(Alignment.BottomEnd)
                        .graphicsLayer { rotationZ = 6f },
                    shape = RoundedCornerShape(6.dp),
                    shadowElevation = 4.dp,
                    border = BorderStroke(0.8.dp, Color(0xFFE5C158).copy(alpha = 0.8f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF262626), Color(0xFF0A0A0A)),
                                ),
                            )
                            .padding(5.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 10.dp, height = 7.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(Color(0xFFE5C158)),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            repeat(4) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(2.2.dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(Color(0xFFE5C158).copy(alpha = 0.55f)),
                                )
                            }
                        }
                    }
                }
            }
        }
        VaultDocumentType.DEBIT_CARD -> {
            // Tilted sleek teal/cyan debit card
            Surface(
                modifier = Modifier
                    .size(width = 72.dp, height = 46.dp)
                    .graphicsLayer { rotationZ = -6f },
                shape = RoundedCornerShape(7.dp),
                shadowElevation = 3.dp,
                border = BorderStroke(0.7.dp, Color(0xFF5EEAD4).copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0F766E), Color(0xFF0D9488), Color(0xFF155E75)),
                            ),
                        )
                        .padding(6.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 12.dp, height = 8.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFFE2E8F0).copy(alpha = 0.85f)),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        repeat(4) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(Color.White.copy(alpha = 0.65f)),
                            )
                        }
                    }
                }
            }
        }
        VaultDocumentType.BANK_ACCOUNT -> {
            // Tilted navy-slate bank passbook cover with bank icon
            Surface(
                modifier = Modifier
                    .size(width = 48.dp, height = 54.dp)
                    .graphicsLayer { rotationZ = -8f },
                shape = RoundedCornerShape(6.dp),
                shadowElevation = 3.dp,
                border = BorderStroke(0.7.dp, Color(0xFF64748B).copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF334155), Color(0xFF1E293B)),
                            ),
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .fillMaxHeight()
                            .background(Color(0xFF0F172A)),
                    )
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = FinVaultGlyphs.bank,
                            contentDescription = null,
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
        VaultDocumentType.VEHICLE_RC -> {
            // Tilted soft mint RC smart card with car glyph
            Surface(
                modifier = Modifier
                    .size(width = 72.dp, height = 46.dp)
                    .graphicsLayer { rotationZ = -5f },
                shape = RoundedCornerShape(6.dp),
                color = Color(0xFFECFDF5),
                shadowElevation = 3.dp,
                border = BorderStroke(0.8.dp, Color(0xFF6EE7B7)),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .background(Color(0xFF6EE7B7).copy(alpha = 0.7f)),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = FinVaultGlyphs.car,
                            contentDescription = null,
                            tint = Color(0xFF0F766E),
                            modifier = Modifier.size(18.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.9f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(0xFF0F766E).copy(alpha = 0.7f)),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(0xFF34D399).copy(alpha = 0.65f)),
                            )
                        }
                    }
                }
            }
        }
        VaultDocumentType.DRIVING_LICENCE -> {
            // Tilted pale-blue DL card with portrait & steering ring
            Surface(
                modifier = Modifier
                    .size(width = 72.dp, height = 46.dp)
                    .graphicsLayer { rotationZ = -6f },
                shape = RoundedCornerShape(6.dp),
                color = Color(0xFFDBEAFE),
                shadowElevation = 3.dp,
                border = BorderStroke(0.8.dp, Color(0xFF93C5FD)),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .background(Color(0xFF3B82F6).copy(alpha = 0.75f)),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 18.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.85f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = Color(0xFF2563EB).copy(alpha = 0.75f),
                                modifier = Modifier.size(11.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.9f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(0xFF1E40AF).copy(alpha = 0.7f)),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.6f)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color(0xFF60A5FA).copy(alpha = 0.7f)),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .border(1.4.dp, Color(0xFF2563EB).copy(alpha = 0.7f), CircleShape),
                        )
                    }
                }
            }
        }
        VaultDocumentType.BIRTH_CERTIFICATE -> {
            // Tilted cream/mint certificate sheet with rosette seal
            VaultMiniVerticalSheetThumb(
                bg = Color(0xFFFFFBEB),
                frameColor = Color(0xFF86EFAC),
                headerColor = Color(0xFF15803D).copy(alpha = 0.7f),
                sealColor = Color(0xFF6EE7B7),
                rotation = -5f,
            )
        }
        VaultDocumentType.SSLC_MARKSHEET -> {
            VaultMiniTableSheetThumb(
                headerColor = Color(0xFFFDE68A),
                accentBar = Color(0xFF3B82F6),
                rotation = -5f,
            )
        }
        VaultDocumentType.HSC_MARKSHEET -> {
            VaultMiniTableSheetThumb(
                headerColor = Color(0xFFBAE6FD),
                accentBar = Color(0xFF1D4ED8),
                rotation = 4f,
            )
        }
        VaultDocumentType.TRANSFER_CERTIFICATE -> {
            VaultMiniVerticalSheetThumb(
                bg = Color(0xFFF8FAFC),
                frameColor = Color(0xFF94A3B8),
                headerColor = Color(0xFF334155),
                sealColor = Color(0xFFCBD5E1),
                rotation = -5f,
            )
        }
        VaultDocumentType.SEMESTER_MARKSHEET -> {
            // 3 fanned stacked semester sheets
            Box(modifier = Modifier.size(width = 76.dp, height = 52.dp)) {
                Surface(
                    modifier = Modifier
                        .size(width = 36.dp, height = 46.dp)
                        .align(Alignment.CenterStart)
                        .graphicsLayer { rotationZ = -12f },
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFFE0E7FF),
                    border = BorderStroke(0.6.dp, Color(0xFFA5B4FC)),
                ) {}
                Surface(
                    modifier = Modifier
                        .size(width = 36.dp, height = 46.dp)
                        .align(Alignment.CenterEnd)
                        .graphicsLayer { rotationZ = 10f },
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFFEDE9FE),
                    border = BorderStroke(0.6.dp, Color(0xFFC4B5FD)),
                ) {}
                Surface(
                    modifier = Modifier
                        .size(width = 38.dp, height = 48.dp)
                        .align(Alignment.Center),
                    shape = RoundedCornerShape(4.dp),
                    color = Color.White,
                    shadowElevation = 3.dp,
                    border = BorderStroke(0.7.dp, Color(0xFF94A3B8)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(Color(0xFF334155)),
                        )
                        repeat(5) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(Color(0xFFCBD5E1)),
                            )
                        }
                    }
                }
            }
        }
        VaultDocumentType.CONSOLIDATED_MARKSHEET -> {
            VaultMiniTableSheetThumb(
                headerColor = Color(0xFFFED7AA),
                accentBar = Color(0xFFB45309),
                rotation = -5f,
            )
        }
        VaultDocumentType.COURSE_COMPLETION_CERTIFICATE -> {
            // Landscape cream certificate with emerald ribbon seal
            Surface(
                modifier = Modifier
                    .size(width = 68.dp, height = 46.dp)
                    .graphicsLayer { rotationZ = -4f },
                shape = RoundedCornerShape(5.dp),
                color = Color(0xFFFFFBEB),
                shadowElevation = 3.dp,
                border = BorderStroke(0.9.dp, Color(0xFFD6CEBE)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFF0F2F5E).copy(alpha = 0.75f)),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.5.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.92f)
                                    .height(2.dp)
                                    .background(Color(0xFFCBD5E1)),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(2.dp)
                                    .background(Color(0xFFCBD5E1)),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.4f)
                                .height(2.dp)
                                .background(Color(0xFF94A3B8)),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(Color(0xFF10B981)),
                    )
                }
            }
        }
        VaultDocumentType.DEGREE_CERTIFICATE -> {
            // Landscape parchment degree certificate with maroon/gold arch & gold seal
            Surface(
                modifier = Modifier
                    .size(width = 68.dp, height = 46.dp)
                    .graphicsLayer { rotationZ = -5f },
                shape = RoundedCornerShape(5.dp),
                color = Color(0xFFFDFBF6),
                shadowElevation = 3.dp,
                border = BorderStroke(1.dp, Color(0xFFD4AF37).copy(alpha = 0.7f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFFB5893D).copy(alpha = 0.75f)),
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(Color(0xFFD6CEBE)),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .height(2.dp)
                                .background(Color(0xFFD6CEBE)),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD03838).copy(alpha = 0.85f)),
                    )
                }
            }
        }
        VaultDocumentType.OTHER -> {
            Surface(
                modifier = Modifier
                    .size(width = 44.dp, height = 50.dp)
                    .graphicsLayer { rotationZ = -5f },
                shape = RoundedCornerShape(6.dp),
                color = Color(0xFFF1F5F9),
                shadowElevation = 3.dp,
                border = BorderStroke(0.8.dp, Color(0xFFCBD5E1)),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = FinVaultGlyphs.fileDoc,
                        contentDescription = null,
                        tint = Color(0xFF475569),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultMiniVerticalSheetThumb(
    bg: Color,
    frameColor: Color,
    headerColor: Color,
    sealColor: Color,
    rotation: Float,
) {
    Surface(
        modifier = Modifier
            .size(width = 44.dp, height = 52.dp)
            .graphicsLayer { rotationZ = rotation },
        shape = RoundedCornerShape(5.dp),
        color = bg,
        shadowElevation = 3.dp,
        border = BorderStroke(1.2.dp, frameColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(headerColor),
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.5.dp),
            ) {
                repeat(4) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.8.dp)
                            .background(Color(0xFFCBD5E1)),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(sealColor),
            )
        }
    }
}

@Composable
private fun VaultMiniTableSheetThumb(
    headerColor: Color,
    accentBar: Color,
    rotation: Float,
) {
    Surface(
        modifier = Modifier
            .size(width = 46.dp, height = 52.dp)
            .graphicsLayer { rotationZ = rotation },
        shape = RoundedCornerShape(5.dp),
        color = Color.White,
        shadowElevation = 3.dp,
        border = BorderStroke(0.8.dp, Color(0xFFCBD5E1)),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(accentBar),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .background(headerColor),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(2.5.dp),
            ) {
                repeat(5) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1.4f)
                                .height(2.4.dp)
                                .background(Color(0xFFE2E8F0)),
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.6f)
                                .height(2.4.dp)
                                .background(Color(0xFFCBD5E1)),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultDocumentEditorSheet(
    initial: VaultDocument?,
    defaultType: VaultDocumentType = VaultDocumentType.AADHAAR,
    onSave: (VaultDocument) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    var selectedType by remember(initial, defaultType) {
        mutableStateOf(initial?.type ?: defaultType)
    }
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var documentNumber by remember(initial) { mutableStateOf(initial?.documentNumber.orEmpty()) }
    var holderName by remember(initial) { mutableStateOf(initial?.holderName.orEmpty()) }
    var secondaryLabel by remember(initial) { mutableStateOf(initial?.secondaryLabel.orEmpty()) }
    var issueOrDob by remember(initial) { mutableStateOf(initial?.issueOrDob.orEmpty()) }
    var address by remember(initial) { mutableStateOf(initial?.address.orEmpty()) }
    var expiryDate by remember(initial) { mutableStateOf(initial?.expiryDate.orEmpty()) }
    var networkOrVariant by remember(initial) { mutableStateOf(initial?.networkOrVariant.orEmpty()) }
    var ifscCode by remember(initial) { mutableStateOf(initial?.ifscCode.orEmpty()) }
    var branchName by remember(initial) { mutableStateOf(initial?.branchName.orEmpty()) }
    var chassisNumber by remember(initial) { mutableStateOf(initial?.chassisNumber.orEmpty()) }
    var engineNumber by remember(initial) { mutableStateOf(initial?.engineNumber.orEmpty()) }
    var vehicleSpecifications by remember(initial) {
        mutableStateOf(initial?.vehicleSpecifications.orEmpty())
    }
    var attachmentBase64 by remember(initial) { mutableStateOf(initial?.attachmentBase64.orEmpty()) }
    var isReadingAttachment by remember { mutableStateOf(false) }
    var upiId by remember(initial) { mutableStateOf(initial?.upiId.orEmpty()) }
    var customerId by remember(initial) { mutableStateOf(initial?.customerId.orEmpty()) }
    var motherName by remember(initial) { mutableStateOf(initial?.motherName.orEmpty()) }
    var fatherName by remember(initial) { mutableStateOf(initial?.fatherName.orEmpty()) }
    var motherUid by remember(initial) { mutableStateOf(initial?.motherUid.orEmpty()) }
    var fatherUid by remember(initial) { mutableStateOf(initial?.fatherUid.orEmpty()) }
    var permanentAddress by remember(initial) { mutableStateOf(initial?.permanentAddress.orEmpty()) }
    var dateOfIssue by remember(initial) { mutableStateOf(initial?.dateOfIssue.orEmpty()) }
    var birthDateWords by remember(initial) { mutableStateOf(initial?.birthDateWords.orEmpty()) }
    var birthIssuingOffice by remember(initial) {
        mutableStateOf(initial?.birthIssuingOffice.orEmpty())
    }
    var hscSerialNumber by remember(initial) { mutableStateOf(initial?.hscSerialNumber.orEmpty()) }
    var hscDateOfBirth by remember(initial) { mutableStateOf(initial?.hscDateOfBirth.orEmpty()) }
    var hscTmrCodeDate by remember(initial) { mutableStateOf(initial?.hscTmrCodeDate.orEmpty()) }
    var hscMedium by remember(initial) { mutableStateOf(initial?.hscMedium.orEmpty()) }
    var hscGroupCode by remember(initial) { mutableStateOf(initial?.hscGroupCode.orEmpty()) }
    var hscTotalMarks by remember(initial) { mutableStateOf(initial?.hscTotalMarks.orEmpty()) }
    var hscTotalMarksWords by remember(initial) {
        mutableStateOf(initial?.hscTotalMarksWords.orEmpty())
    }
    var hscResult by remember(initial) { mutableStateOf(initial?.hscResult.orEmpty()) }
    var hscSubjectsText by remember(initial) { mutableStateOf(initial?.hscSubjectsText.orEmpty()) }
    var sslcExamNo by remember(initial) { mutableStateOf(initial?.sslcExamNo.orEmpty()) }
    var dlStateCode by remember(initial) { mutableStateOf(initial?.dlStateCode.orEmpty()) }
    var dlValidityTr by remember(initial) { mutableStateOf(initial?.dlValidityTr.orEmpty()) }
    var dlFirstIssueDate by remember(initial) { mutableStateOf(initial?.dlFirstIssueDate.orEmpty()) }
    var dlBloodGroup by remember(initial) { mutableStateOf(initial?.dlBloodGroup.orEmpty()) }
    var dlOrganDonor by remember(initial) { mutableStateOf(initial?.dlOrganDonor.orEmpty()) }
    var dlAdpvehNo by remember(initial) { mutableStateOf(initial?.dlAdpvehNo.orEmpty()) }
    var dlHazardousValidity by remember(initial) {
        mutableStateOf(initial?.dlHazardousValidity.orEmpty())
    }
    var dlHillValidity by remember(initial) { mutableStateOf(initial?.dlHillValidity.orEmpty()) }
    var dlEmergencyContact by remember(initial) {
        mutableStateOf(initial?.dlEmergencyContact.orEmpty())
    }
    var dlClassesText by remember(initial) { mutableStateOf(initial?.dlClassesText.orEmpty()) }
    var rcOwnerSerial by remember(initial) { mutableStateOf(initial?.rcOwnerSerial.orEmpty()) }
    var rcOwnership by remember(initial) { mutableStateOf(initial?.rcOwnership.orEmpty()) }
    var rcEmissionNorms by remember(initial) {
        mutableStateOf(initial?.rcEmissionNorms.orEmpty())
    }
    var rcBodyType by remember(initial) { mutableStateOf(initial?.rcBodyType.orEmpty()) }
    var rcColor by remember(initial) { mutableStateOf(initial?.rcColor.orEmpty()) }
    var rcSeatingCapacity by remember(initial) {
        mutableStateOf(initial?.rcSeatingCapacity.orEmpty())
    }
    var rcUnladenWeight by remember(initial) {
        mutableStateOf(initial?.rcUnladenWeight.orEmpty())
    }
    var rcCubicCapHpWheelBase by remember(initial) {
        mutableStateOf(initial?.rcCubicCapHpWheelBase.orEmpty())
    }
    var rcMfgMonthYear by remember(initial) { mutableStateOf(initial?.rcMfgMonthYear.orEmpty()) }
    var rcCylinders by remember(initial) { mutableStateOf(initial?.rcCylinders.orEmpty()) }
    var rcFinancier by remember(initial) { mutableStateOf(initial?.rcFinancier.orEmpty()) }
    var rcAuthority by remember(initial) { mutableStateOf(initial?.rcAuthority.orEmpty()) }
    var bankNominationStatus by remember(initial) {
        mutableStateOf(initial?.bankNominationStatus.orEmpty())
    }
    var bankModeOfOperation by remember(initial) {
        mutableStateOf(initial?.bankModeOfOperation.orEmpty())
    }
    var bankAccountVariant by remember(initial) {
        mutableStateOf(initial?.bankAccountVariant.orEmpty())
    }
    var cardTier by remember(initial) { mutableStateOf(initial?.cardTier.orEmpty()) }
    var cardHelpline by remember(initial) { mutableStateOf(initial?.cardHelpline.orEmpty()) }
    var cardWebsite by remember(initial) { mutableStateOf(initial?.cardWebsite.orEmpty()) }
    var cardBillingInfo by remember(initial) {
        mutableStateOf(initial?.cardBillingInfo.orEmpty())
    }
    var panReturnNote by remember(initial) { mutableStateOf(initial?.panReturnNote.orEmpty()) }
    var panContactInfo by remember(initial) { mutableStateOf(initial?.panContactInfo.orEmpty()) }
    var aadhaarEnrolmentNo by remember(initial) {
        mutableStateOf(initial?.aadhaarEnrolmentNo.orEmpty())
    }
    var aadhaarMobile by remember(initial) { mutableStateOf(initial?.aadhaarMobile.orEmpty()) }
    var tcAdmissionNo by remember(initial) { mutableStateOf(initial?.tcAdmissionNo.orEmpty()) }
    var tcInstitutionSubtitle by remember(initial) {
        mutableStateOf(initial?.tcInstitutionSubtitle.orEmpty())
    }
    var tcInstitutionPhone by remember(initial) {
        mutableStateOf(initial?.tcInstitutionPhone.orEmpty())
    }
    var tcNationalityReligionCaste by remember(initial) {
        mutableStateOf(initial?.tcNationalityReligionCaste.orEmpty())
    }
    var tcDateOfAdmission by remember(initial) {
        mutableStateOf(initial?.tcDateOfAdmission.orEmpty())
    }
    var tcDateOfLeaving by remember(initial) { mutableStateOf(initial?.tcDateOfLeaving.orEmpty()) }
    var tcClassStudying by remember(initial) { mutableStateOf(initial?.tcClassStudying.orEmpty()) }
    var tcQualifiedForPromotion by remember(initial) {
        mutableStateOf(initial?.tcQualifiedForPromotion.orEmpty())
    }
    var tcFeesPaid by remember(initial) { mutableStateOf(initial?.tcFeesPaid.orEmpty()) }
    var tcReasonForLeaving by remember(initial) {
        mutableStateOf(initial?.tcReasonForLeaving.orEmpty())
    }
    var tcConductAndCharacter by remember(initial) {
        mutableStateOf(initial?.tcConductAndCharacter.orEmpty())
    }
    var tcStation by remember(initial) { mutableStateOf(initial?.tcStation.orEmpty()) }
    var tcIssueDate by remember(initial) { mutableStateOf(initial?.tcIssueDate.orEmpty()) }
    var semFolioNo by remember(initial) { mutableStateOf(initial?.semFolioNo.orEmpty()) }
    var semInstitutionSubtitle by remember(initial) {
        mutableStateOf(initial?.semInstitutionSubtitle.orEmpty())
    }
    var semExamHeading by remember(initial) { mutableStateOf(initial?.semExamHeading.orEmpty()) }
    var semGender by remember(initial) { mutableStateOf(initial?.semGender.orEmpty()) }
    var semPublicationDate by remember(initial) {
        mutableStateOf(initial?.semPublicationDate.orEmpty())
    }
    var semRegulations by remember(initial) { mutableStateOf(initial?.semRegulations.orEmpty()) }
    var semCurrentSemester by remember(initial) {
        mutableStateOf(initial?.semCurrentSemester.orEmpty())
    }
    var semCreditsRegistered by remember(initial) {
        mutableStateOf(initial?.semCreditsRegistered.orEmpty())
    }
    var semCreditsEarned by remember(initial) {
        mutableStateOf(initial?.semCreditsEarned.orEmpty())
    }
    var semGradePointsEarned by remember(initial) {
        mutableStateOf(initial?.semGradePointsEarned.orEmpty())
    }
    var semCumulativeCredits by remember(initial) {
        mutableStateOf(initial?.semCumulativeCredits.orEmpty())
    }
    var semCgpa by remember(initial) { mutableStateOf(initial?.semCgpa.orEmpty()) }
    var semMediumOfInstruction by remember(initial) {
        mutableStateOf(initial?.semMediumOfInstruction.orEmpty())
    }
    var semDate by remember(initial) { mutableStateOf(initial?.semDate.orEmpty()) }
    var ccAuthorityName by remember(initial) {
        mutableStateOf(initial?.ccAuthorityName.orEmpty())
    }
    var ccAuthorityTitle by remember(initial) {
        mutableStateOf(initial?.ccAuthorityTitle.orEmpty())
    }
    var ccContactEmail by remember(initial) {
        mutableStateOf(initial?.ccContactEmail.orEmpty())
    }
    var ccCustomBody by remember(initial) { mutableStateOf(initial?.ccCustomBody.orEmpty()) }
    var notes by remember(initial) { mutableStateOf(initial?.notes.orEmpty()) }

    val scanPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isReadingAttachment = true
                try {
                    val imageBytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)
                            ?.use(::readBoundedEducationImage)
                            ?: throw IOException("Unable to read selected image")
                    }
                    if (!isEducationDocumentImage(imageBytes)) {
                        AppToast.showError(messageRes = R.string.vault_scan_invalid_image)
                    } else {
                        attachmentBase64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
                    }
                } catch (_: EducationImageTooLargeException) {
                    AppToast.showError(messageRes = R.string.vault_scan_too_large)
                } catch (_: IOException) {
                    AppToast.showError(messageRes = R.string.vault_scan_read_failed)
                } finally {
                    isReadingAttachment = false
                }
            }
        }
    }

    val previewDocument = VaultDocument(
        id = initial?.id ?: "preview",
        type = selectedType,
        title = title.ifBlank { selectedType.defaultTitle },
        holderName = holderName,
        documentNumber = documentNumber,
        secondaryLabel = secondaryLabel,
        issueOrDob = issueOrDob,
        address = address,
        expiryDate = expiryDate,
        networkOrVariant = networkOrVariant,
        chassisNumber = chassisNumber,
        engineNumber = engineNumber,
        vehicleSpecifications = vehicleSpecifications,
        attachmentBase64 = attachmentBase64,
        notes = notes,
        ifscCode = ifscCode,
        branchName = branchName,
        upiId = upiId,
        customerId = customerId,
        motherName = motherName,
        fatherName = fatherName,
        motherUid = motherUid,
        fatherUid = fatherUid,
        permanentAddress = permanentAddress,
        dateOfIssue = dateOfIssue,
        birthDateWords = birthDateWords,
        birthIssuingOffice = birthIssuingOffice,
        hscSerialNumber = hscSerialNumber,
        hscDateOfBirth = hscDateOfBirth,
        hscTmrCodeDate = hscTmrCodeDate,
        hscMedium = hscMedium,
        hscGroupCode = hscGroupCode,
        hscTotalMarks = hscTotalMarks,
        hscTotalMarksWords = hscTotalMarksWords,
        hscResult = hscResult,
        hscSubjectsText = hscSubjectsText,
        sslcExamNo = sslcExamNo,
        dlStateCode = dlStateCode,
        dlValidityTr = dlValidityTr,
        dlFirstIssueDate = dlFirstIssueDate,
        dlBloodGroup = dlBloodGroup,
        dlOrganDonor = dlOrganDonor,
        dlAdpvehNo = dlAdpvehNo,
        dlHazardousValidity = dlHazardousValidity,
        dlHillValidity = dlHillValidity,
        dlEmergencyContact = dlEmergencyContact,
        dlClassesText = dlClassesText,
        rcOwnerSerial = rcOwnerSerial,
        rcOwnership = rcOwnership,
        rcEmissionNorms = rcEmissionNorms,
        rcBodyType = rcBodyType,
        rcColor = rcColor,
        rcSeatingCapacity = rcSeatingCapacity,
        rcUnladenWeight = rcUnladenWeight,
        rcCubicCapHpWheelBase = rcCubicCapHpWheelBase,
        rcMfgMonthYear = rcMfgMonthYear,
        rcCylinders = rcCylinders,
        rcFinancier = rcFinancier,
        rcAuthority = rcAuthority,
        bankNominationStatus = bankNominationStatus,
        bankModeOfOperation = bankModeOfOperation,
        bankAccountVariant = bankAccountVariant,
        cardTier = cardTier,
        cardHelpline = cardHelpline,
        cardWebsite = cardWebsite,
        cardBillingInfo = cardBillingInfo,
        panReturnNote = panReturnNote,
        panContactInfo = panContactInfo,
        aadhaarEnrolmentNo = aadhaarEnrolmentNo,
        aadhaarMobile = aadhaarMobile,
        tcAdmissionNo = tcAdmissionNo,
        tcInstitutionSubtitle = tcInstitutionSubtitle,
        tcInstitutionPhone = tcInstitutionPhone,
        tcNationalityReligionCaste = tcNationalityReligionCaste,
        tcDateOfAdmission = tcDateOfAdmission,
        tcDateOfLeaving = tcDateOfLeaving,
        tcClassStudying = tcClassStudying,
        tcQualifiedForPromotion = tcQualifiedForPromotion,
        tcFeesPaid = tcFeesPaid,
        tcReasonForLeaving = tcReasonForLeaving,
        tcConductAndCharacter = tcConductAndCharacter,
        tcStation = tcStation,
        tcIssueDate = tcIssueDate,
        semFolioNo = semFolioNo,
        semInstitutionSubtitle = semInstitutionSubtitle,
        semExamHeading = semExamHeading,
        semGender = semGender,
        semPublicationDate = semPublicationDate,
        semRegulations = semRegulations,
        semCurrentSemester = semCurrentSemester,
        semCreditsRegistered = semCreditsRegistered,
        semCreditsEarned = semCreditsEarned,
        semGradePointsEarned = semGradePointsEarned,
        semCumulativeCredits = semCumulativeCredits,
        semCgpa = semCgpa,
        semMediumOfInstruction = semMediumOfInstruction,
        semDate = semDate,
        ccAuthorityName = ccAuthorityName,
        ccAuthorityTitle = ccAuthorityTitle,
        ccContactEmail = ccContactEmail,
        ccCustomBody = ccCustomBody,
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
            if (selectedType.isBankCard) {
                OutlinedTextField(
                    value = cardTier,
                    onValueChange = { cardTier = it },
                    label = { Text(stringResource(R.string.vault_card_field_tier)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cardHelpline,
                    onValueChange = { cardHelpline = it },
                    label = { Text(stringResource(R.string.vault_card_field_helpline)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cardWebsite,
                    onValueChange = { cardWebsite = it },
                    label = { Text(stringResource(R.string.vault_card_field_website)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cardBillingInfo,
                    onValueChange = { cardBillingInfo = it },
                    label = { Text(stringResource(R.string.vault_card_field_billing)) },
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = bankNominationStatus,
                        onValueChange = { bankNominationStatus = it },
                        label = { Text(stringResource(R.string.vault_bank_field_nomination)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = bankModeOfOperation,
                        onValueChange = { bankModeOfOperation = it },
                        label = { Text(stringResource(R.string.vault_bank_field_mode)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = bankAccountVariant,
                    onValueChange = { bankAccountVariant = it },
                    label = { Text(stringResource(R.string.vault_bank_field_variant)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.vault_bank_field_address)) },
                    minLines = 2,
                    maxLines = 3,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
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
            if (selectedType == VaultDocumentType.AADHAAR) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = aadhaarEnrolmentNo,
                        onValueChange = { aadhaarEnrolmentNo = it },
                        label = { Text(stringResource(R.string.vault_aadhaar_field_enrolment_no)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = aadhaarMobile,
                        onValueChange = { aadhaarMobile = it },
                        label = { Text(stringResource(R.string.vault_aadhaar_field_mobile)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.vault_aadhaar_field_address)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (selectedType == VaultDocumentType.PAN) {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.vault_pan_address_label)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = panReturnNote,
                    onValueChange = { panReturnNote = it },
                    label = { Text(stringResource(R.string.vault_pan_field_return_note)) },
                    minLines = 2,
                    maxLines = 3,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = panContactInfo,
                    onValueChange = { panContactInfo = it },
                    label = { Text(stringResource(R.string.vault_pan_field_contact_info)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (selectedType == VaultDocumentType.VEHICLE_RC) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = chassisNumber,
                        onValueChange = { chassisNumber = it },
                        label = { Text(stringResource(R.string.vault_vehicle_chassis_label)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = engineNumber,
                        onValueChange = { engineNumber = it },
                        label = { Text(stringResource(R.string.vault_vehicle_engine_label)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = rcOwnerSerial,
                        onValueChange = { rcOwnerSerial = it },
                        label = { Text(stringResource(R.string.vault_rc_field_owner_serial)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(0.75f),
                    )
                    OutlinedTextField(
                        value = rcOwnership,
                        onValueChange = { rcOwnership = it },
                        label = { Text(stringResource(R.string.vault_rc_field_ownership)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1.25f),
                    )
                }
                OutlinedTextField(
                    value = fatherName,
                    onValueChange = { fatherName = it },
                    label = { Text(stringResource(R.string.vault_rc_field_relation)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = rcEmissionNorms,
                        onValueChange = { rcEmissionNorms = it },
                        label = { Text(stringResource(R.string.vault_rc_field_emission_norms)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = dateOfIssue,
                        onValueChange = { dateOfIssue = it },
                        label = { Text(stringResource(R.string.vault_rc_field_card_issue_date)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.vault_rc_field_address)) },
                    minLines = 2,
                    maxLines = 3,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = rcBodyType,
                        onValueChange = { rcBodyType = it },
                        label = { Text(stringResource(R.string.vault_rc_field_body_type)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = rcColor,
                        onValueChange = { rcColor = it },
                        label = { Text(stringResource(R.string.vault_rc_field_color)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = rcSeatingCapacity,
                        onValueChange = { rcSeatingCapacity = it },
                        label = { Text(stringResource(R.string.vault_rc_field_seating)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = rcUnladenWeight,
                        onValueChange = { rcUnladenWeight = it },
                        label = { Text(stringResource(R.string.vault_rc_field_unladen_weight)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = rcCubicCapHpWheelBase,
                    onValueChange = { rcCubicCapHpWheelBase = it },
                    label = { Text(stringResource(R.string.vault_rc_field_cubic_hp_wb)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = rcMfgMonthYear,
                        onValueChange = { rcMfgMonthYear = it },
                        label = { Text(stringResource(R.string.vault_rc_field_mfg_month_year)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = rcCylinders,
                        onValueChange = { rcCylinders = it },
                        label = { Text(stringResource(R.string.vault_rc_field_cylinders)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = rcFinancier,
                    onValueChange = { rcFinancier = it },
                    label = { Text(stringResource(R.string.vault_rc_field_financier)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = rcAuthority,
                    onValueChange = { rcAuthority = it },
                    label = { Text(stringResource(R.string.vault_rc_field_authority)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = vehicleSpecifications,
                    onValueChange = { vehicleSpecifications = it },
                    label = { Text(stringResource(R.string.vault_vehicle_specifications_label)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (selectedType == VaultDocumentType.BIRTH_CERTIFICATE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = motherName,
                        onValueChange = { motherName = it },
                        label = { Text(stringResource(R.string.vault_birth_field_mother_name)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = fatherName,
                        onValueChange = { fatherName = it },
                        label = { Text(stringResource(R.string.vault_birth_field_father_name)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = motherUid,
                        onValueChange = { motherUid = it },
                        label = { Text(stringResource(R.string.vault_birth_field_mother_uid)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = fatherUid,
                        onValueChange = { fatherUid = it },
                        label = { Text(stringResource(R.string.vault_birth_field_father_uid)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.vault_birth_field_address_at_birth)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = permanentAddress,
                    onValueChange = { permanentAddress = it },
                    label = { Text(stringResource(R.string.vault_birth_field_permanent_address)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dateOfIssue,
                    onValueChange = { dateOfIssue = it },
                    label = { Text(stringResource(R.string.vault_birth_field_date_of_issue)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = birthDateWords,
                    onValueChange = { birthDateWords = it },
                    label = { Text(stringResource(R.string.vault_birth_field_dob_words)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = birthIssuingOffice,
                    onValueChange = { birthIssuingOffice = it },
                    label = { Text(stringResource(R.string.vault_birth_field_issuing_office)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (selectedType == VaultDocumentType.HSC_MARKSHEET ||
                selectedType == VaultDocumentType.SSLC_MARKSHEET
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = hscSerialNumber,
                        onValueChange = { hscSerialNumber = it },
                        label = { Text(stringResource(R.string.vault_hsc_field_serial)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = hscDateOfBirth,
                        onValueChange = { hscDateOfBirth = it },
                        label = { Text(stringResource(R.string.vault_hsc_field_dob)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = hscTmrCodeDate,
                    onValueChange = { hscTmrCodeDate = it },
                    label = { Text(stringResource(R.string.vault_hsc_field_tmr)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = hscMedium,
                        onValueChange = { hscMedium = it },
                        label = { Text(stringResource(R.string.vault_hsc_field_medium)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    if (selectedType == VaultDocumentType.HSC_MARKSHEET) {
                        OutlinedTextField(
                            value = hscGroupCode,
                            onValueChange = { hscGroupCode = it },
                            label = { Text(stringResource(R.string.vault_hsc_field_group)) },
                            singleLine = true,
                            shape = FinVaultShapes.compact,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        OutlinedTextField(
                            value = sslcExamNo,
                            onValueChange = { sslcExamNo = it },
                            label = { Text(stringResource(R.string.vault_sslc_field_exam_no)) },
                            singleLine = true,
                            shape = FinVaultShapes.compact,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = hscTotalMarks,
                        onValueChange = { hscTotalMarks = it },
                        label = { Text(stringResource(R.string.vault_hsc_field_total)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    if (selectedType == VaultDocumentType.HSC_MARKSHEET) {
                        OutlinedTextField(
                            value = hscResult,
                            onValueChange = { hscResult = it },
                            label = { Text(stringResource(R.string.vault_hsc_field_result)) },
                            singleLine = true,
                            shape = FinVaultShapes.compact,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                OutlinedTextField(
                    value = hscTotalMarksWords,
                    onValueChange = { hscTotalMarksWords = it },
                    label = { Text(stringResource(R.string.vault_hsc_field_total_words)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                SubjectMarksEditor(
                    value = hscSubjectsText,
                    onValueChange = { hscSubjectsText = it },
                    isAcademic = false,
                    rawPlaceholderRes = if (selectedType == VaultDocumentType.SSLC_MARKSHEET) {
                        R.string.vault_sslc_subjects_placeholder
                    } else {
                        R.string.vault_hsc_subjects_placeholder
                    },
                    resetKey = "${initial?.id.orEmpty()}_${selectedType.name}",
                )
            }
            if (selectedType == VaultDocumentType.SEMESTER_MARKSHEET) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = hscSerialNumber,
                        onValueChange = { hscSerialNumber = it },
                        label = { Text(stringResource(R.string.vault_hsc_field_serial)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = semFolioNo,
                        onValueChange = { semFolioNo = it },
                        label = { Text(stringResource(R.string.vault_sem_field_folio)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = semInstitutionSubtitle,
                    onValueChange = { semInstitutionSubtitle = it },
                    label = { Text(stringResource(R.string.vault_sem_field_subtitle)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = semExamHeading,
                    onValueChange = { semExamHeading = it },
                    label = { Text(stringResource(R.string.vault_sem_field_exam_heading)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = hscMedium,
                    onValueChange = { hscMedium = it },
                    label = { Text(stringResource(R.string.vault_sem_field_programme)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = hscDateOfBirth,
                        onValueChange = { hscDateOfBirth = it },
                        label = { Text(stringResource(R.string.vault_hsc_field_dob)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = semGender,
                        onValueChange = { semGender = it },
                        label = { Text(stringResource(R.string.vault_sem_field_gender)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = semPublicationDate,
                        onValueChange = { semPublicationDate = it },
                        label = { Text(stringResource(R.string.vault_sem_field_pub_date)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = semRegulations,
                        onValueChange = { semRegulations = it },
                        label = { Text(stringResource(R.string.vault_sem_field_regulations)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                SemCoursesEditor(
                    value = hscSubjectsText,
                    onValueChange = { hscSubjectsText = it },
                    resetKey = "${initial?.id.orEmpty()}_${selectedType.name}",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = semCurrentSemester,
                        onValueChange = { semCurrentSemester = it },
                        label = { Text(stringResource(R.string.vault_sem_field_current_sem)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = hscTotalMarks,
                        onValueChange = { hscTotalMarks = it },
                        label = { Text(stringResource(R.string.vault_sem_field_gpa)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = semCreditsRegistered,
                        onValueChange = { semCreditsRegistered = it },
                        label = { Text(stringResource(R.string.vault_sem_field_cr_reg)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = semCreditsEarned,
                        onValueChange = { semCreditsEarned = it },
                        label = { Text(stringResource(R.string.vault_sem_field_cr_earned)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = semGradePointsEarned,
                        onValueChange = { semGradePointsEarned = it },
                        label = { Text(stringResource(R.string.vault_sem_field_gp_earned)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = semCumulativeCredits,
                        onValueChange = { semCumulativeCredits = it },
                        label = { Text(stringResource(R.string.vault_sem_field_cum_credits)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = semCgpa,
                        onValueChange = { semCgpa = it },
                        label = { Text(stringResource(R.string.vault_sem_field_cgpa)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = semMediumOfInstruction,
                        onValueChange = { semMediumOfInstruction = it },
                        label = { Text(stringResource(R.string.vault_sem_field_medium)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = semDate,
                    onValueChange = { semDate = it },
                    label = { Text(stringResource(R.string.vault_sem_field_date)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (selectedType == VaultDocumentType.CONSOLIDATED_MARKSHEET) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = semFolioNo,
                        onValueChange = { semFolioNo = it },
                        label = { Text(stringResource(R.string.vault_sem_field_folio)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = semRegulations,
                        onValueChange = { semRegulations = it },
                        label = { Text(stringResource(R.string.vault_sem_field_regulations)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = semExamHeading,
                    onValueChange = { semExamHeading = it },
                    label = { Text(stringResource(R.string.vault_sem_field_exam_heading)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = semInstitutionSubtitle,
                    onValueChange = { semInstitutionSubtitle = it },
                    label = { Text(stringResource(R.string.vault_cons_field_college)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = hscMedium,
                    onValueChange = { hscMedium = it },
                    label = { Text(stringResource(R.string.vault_sem_field_programme)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = hscDateOfBirth,
                        onValueChange = { hscDateOfBirth = it },
                        label = { Text(stringResource(R.string.vault_hsc_field_dob)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = semGender,
                        onValueChange = { semGender = it },
                        label = { Text(stringResource(R.string.vault_sem_field_gender)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = semMediumOfInstruction,
                        onValueChange = { semMediumOfInstruction = it },
                        label = { Text(stringResource(R.string.vault_sem_field_medium)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = semDate,
                        onValueChange = { semDate = it },
                        label = { Text(stringResource(R.string.vault_sem_field_date)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                SemCoursesEditor(
                    value = hscSubjectsText,
                    onValueChange = { hscSubjectsText = it },
                    resetKey = "${initial?.id.orEmpty()}_${selectedType.name}",
                    lastColLabelRes = R.string.vault_cons_field_passing,
                    rawLabelRes = R.string.vault_cons_courses_raw_label,
                    rawPlaceholderRes = R.string.vault_cons_courses_raw_placeholder,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = semCgpa,
                        onValueChange = { semCgpa = it },
                        label = { Text(stringResource(R.string.vault_sem_field_cgpa)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(0.9f),
                    )
                    OutlinedTextField(
                        value = hscResult,
                        onValueChange = { hscResult = it },
                        label = { Text(stringResource(R.string.vault_cons_field_classification)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1.2f),
                    )
                }
                OutlinedTextField(
                    value = semCumulativeCredits,
                    onValueChange = { semCumulativeCredits = it },
                    label = { Text(stringResource(R.string.vault_sem_field_cum_credits)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (selectedType == VaultDocumentType.COURSE_COMPLETION_CERTIFICATE) {
                OutlinedTextField(
                    value = semInstitutionSubtitle,
                    onValueChange = { semInstitutionSubtitle = it },
                    label = { Text(stringResource(R.string.vault_cc_field_department)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = hscMedium,
                    onValueChange = { hscMedium = it },
                    label = { Text(stringResource(R.string.vault_cc_field_course)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = semExamHeading,
                        onValueChange = { semExamHeading = it },
                        label = { Text(stringResource(R.string.vault_cc_field_exam_month)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = hscResult,
                        onValueChange = { hscResult = it },
                        label = { Text(stringResource(R.string.vault_cc_field_result_status)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = tcConductAndCharacter,
                    onValueChange = { tcConductAndCharacter = it },
                    label = { Text(stringResource(R.string.vault_cc_field_conduct)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = ccAuthorityName,
                        onValueChange = { ccAuthorityName = it },
                        label = { Text(stringResource(R.string.vault_cc_field_authority_name)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1.2f),
                    )
                    OutlinedTextField(
                        value = ccAuthorityTitle,
                        onValueChange = { ccAuthorityTitle = it },
                        label = { Text(stringResource(R.string.vault_cc_field_authority_title)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.vault_cc_field_address)) },
                    singleLine = false,
                    maxLines = 2,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = tcInstitutionPhone,
                        onValueChange = { tcInstitutionPhone = it },
                        label = { Text(stringResource(R.string.vault_cc_field_phone)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = ccContactEmail,
                        onValueChange = { ccContactEmail = it },
                        label = { Text(stringResource(R.string.vault_cc_field_email)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = ccCustomBody,
                    onValueChange = { ccCustomBody = it },
                    label = { Text(stringResource(R.string.vault_cc_field_custom_body)) },
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (selectedType == VaultDocumentType.DEGREE_CERTIFICATE) {
                OutlinedTextField(
                    value = tcClassStudying,
                    onValueChange = { tcClassStudying = it },
                    label = { Text(stringResource(R.string.vault_deg_field_title)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = hscMedium,
                    onValueChange = { hscMedium = it },
                    label = { Text(stringResource(R.string.vault_deg_field_branch)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = semInstitutionSubtitle,
                    onValueChange = { semInstitutionSubtitle = it },
                    label = { Text(stringResource(R.string.vault_deg_field_faculty)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = hscResult,
                        onValueChange = { hscResult = it },
                        label = { Text(stringResource(R.string.vault_deg_field_classification)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = semExamHeading,
                        onValueChange = { semExamHeading = it },
                        label = { Text(stringResource(R.string.vault_deg_field_exam_month)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = tcStation,
                    onValueChange = { tcStation = it },
                    label = { Text(stringResource(R.string.vault_deg_field_place)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = ccCustomBody,
                    onValueChange = { ccCustomBody = it },
                    label = { Text(stringResource(R.string.vault_deg_field_custom_body)) },
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (selectedType == VaultDocumentType.TRANSFER_CERTIFICATE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = tcAdmissionNo,
                        onValueChange = { tcAdmissionNo = it },
                        label = { Text(stringResource(R.string.vault_tc_field_admission_no)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = tcInstitutionPhone,
                        onValueChange = { tcInstitutionPhone = it },
                        label = { Text(stringResource(R.string.vault_tc_field_phone)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = tcInstitutionSubtitle,
                    onValueChange = { tcInstitutionSubtitle = it },
                    label = { Text(stringResource(R.string.vault_tc_field_subtitle)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.vault_tc_field_address)) },
                    minLines = 2,
                    maxLines = 3,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = fatherName,
                    onValueChange = { fatherName = it },
                    label = { Text(stringResource(R.string.vault_tc_field_parent)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = tcNationalityReligionCaste,
                    onValueChange = { tcNationalityReligionCaste = it },
                    label = { Text(stringResource(R.string.vault_tc_field_community)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = birthDateWords,
                    onValueChange = { birthDateWords = it },
                    label = { Text(stringResource(R.string.vault_tc_field_dob_words)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = tcDateOfAdmission,
                        onValueChange = { tcDateOfAdmission = it },
                        label = { Text(stringResource(R.string.vault_tc_field_admission_date)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = tcDateOfLeaving,
                        onValueChange = { tcDateOfLeaving = it },
                        label = { Text(stringResource(R.string.vault_tc_field_leaving_date)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = tcClassStudying,
                    onValueChange = { tcClassStudying = it },
                    label = { Text(stringResource(R.string.vault_tc_field_class)) },
                    minLines = 1,
                    maxLines = 2,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = tcQualifiedForPromotion,
                        onValueChange = { tcQualifiedForPromotion = it },
                        label = { Text(stringResource(R.string.vault_tc_field_promotion)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = tcFeesPaid,
                        onValueChange = { tcFeesPaid = it },
                        label = { Text(stringResource(R.string.vault_tc_field_fees)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(0.9f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = dateOfIssue,
                        onValueChange = { dateOfIssue = it },
                        label = { Text(stringResource(R.string.vault_tc_field_application_date)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = tcConductAndCharacter,
                        onValueChange = { tcConductAndCharacter = it },
                        label = { Text(stringResource(R.string.vault_tc_field_conduct)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = tcReasonForLeaving,
                    onValueChange = { tcReasonForLeaving = it },
                    label = { Text(stringResource(R.string.vault_tc_field_reason)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = tcStation,
                        onValueChange = { tcStation = it },
                        label = { Text(stringResource(R.string.vault_tc_field_station)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = tcIssueDate,
                        onValueChange = { tcIssueDate = it },
                        label = { Text(stringResource(R.string.vault_tc_field_issue_date)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (selectedType == VaultDocumentType.DRIVING_LICENCE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = dlStateCode,
                        onValueChange = { dlStateCode = it.uppercase(Locale.ROOT).take(3) },
                        label = { Text(stringResource(R.string.vault_dl_field_state_code)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(0.85f),
                    )
                    OutlinedTextField(
                        value = dateOfIssue,
                        onValueChange = { dateOfIssue = it },
                        label = { Text(stringResource(R.string.vault_dl_field_issue_date)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1.15f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = dlValidityTr,
                        onValueChange = { dlValidityTr = it },
                        label = { Text(stringResource(R.string.vault_dl_field_validity_tr)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = dlFirstIssueDate,
                        onValueChange = { dlFirstIssueDate = it },
                        label = { Text(stringResource(R.string.vault_dl_field_first_issue)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = dlBloodGroup,
                        onValueChange = { dlBloodGroup = it },
                        label = { Text(stringResource(R.string.vault_dl_field_blood_group)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = dlOrganDonor,
                        onValueChange = { dlOrganDonor = it },
                        label = { Text(stringResource(R.string.vault_dl_field_organ_donor)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = fatherName,
                    onValueChange = { fatherName = it },
                    label = { Text(stringResource(R.string.vault_dl_field_relation)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.vault_dl_field_address)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dlAdpvehNo,
                    onValueChange = { dlAdpvehNo = it },
                    label = { Text(stringResource(R.string.vault_dl_field_adpveh)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    OutlinedTextField(
                        value = dlHazardousValidity,
                        onValueChange = { dlHazardousValidity = it },
                        label = { Text(stringResource(R.string.vault_dl_field_hazardous)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = dlHillValidity,
                        onValueChange = { dlHillValidity = it },
                        label = { Text(stringResource(R.string.vault_dl_field_hill)) },
                        singleLine = true,
                        shape = FinVaultShapes.compact,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = dlEmergencyContact,
                    onValueChange = { dlEmergencyContact = it },
                    label = { Text(stringResource(R.string.vault_dl_field_emergency)) },
                    singleLine = true,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dlClassesText,
                    onValueChange = { dlClassesText = it },
                    label = { Text(stringResource(R.string.vault_dl_field_classes)) },
                    placeholder = { Text(stringResource(R.string.vault_dl_classes_placeholder)) },
                    minLines = 2,
                    maxLines = 6,
                    shape = FinVaultShapes.compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (selectedType.supportsOriginalScan) {
                Text(
                    text = stringResource(
                        when (selectedType) {
                            VaultDocumentType.BIRTH_CERTIFICATE ->
                                R.string.vault_birth_scan_optional_note
                            VaultDocumentType.DRIVING_LICENCE ->
                                R.string.vault_dl_scan_optional_note
                            VaultDocumentType.VEHICLE_RC ->
                                R.string.vault_rc_scan_optional_note
                            VaultDocumentType.BANK_ACCOUNT ->
                                R.string.vault_bank_scan_optional_note
                            VaultDocumentType.DEBIT_CARD ->
                                R.string.vault_debit_card_scan_optional_note
                            VaultDocumentType.PAN ->
                                R.string.vault_pan_scan_optional_note
                            VaultDocumentType.AADHAAR ->
                                R.string.vault_aadhaar_scan_optional_note
                            VaultDocumentType.TRANSFER_CERTIFICATE ->
                                R.string.vault_tc_scan_optional_note
                            VaultDocumentType.SEMESTER_MARKSHEET ->
                                R.string.vault_sem_scan_optional_note
                            VaultDocumentType.CONSOLIDATED_MARKSHEET ->
                                R.string.vault_cons_scan_optional_note
                            VaultDocumentType.COURSE_COMPLETION_CERTIFICATE ->
                                R.string.vault_cc_scan_optional_note
                            VaultDocumentType.DEGREE_CERTIFICATE ->
                                R.string.vault_deg_scan_optional_note
                            else -> R.string.vault_scan_secure_storage_note
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                OutlinedButton(
                    onClick = { scanPicker.launch(arrayOf("image/*")) },
                    enabled = !isReadingAttachment,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            if (isReadingAttachment) R.string.vault_scan_reading
                            else R.string.vault_scan_choose,
                        ),
                    )
                }
                if (attachmentBase64.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.vault_scan_attached),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    TextButton(
                        onClick = { attachmentBase64 = "" },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(stringResource(R.string.vault_scan_remove))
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
                        !selectedType.isEducationDocument && trimmedNumber.isEmpty() -> {
                            AppToast.showError(messageRes = R.string.vault_error_number_required)
                        }
                        selectedType.isEducationDocument && attachmentBase64.isEmpty() -> {
                            AppToast.showError(messageRes = R.string.vault_scan_required)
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
                                    address = address.trim(),
                                    expiryDate = expiryDate.trim(),
                                    networkOrVariant = networkOrVariant.trim(),
                                    chassisNumber = chassisNumber.trim(),
                                    engineNumber = engineNumber.trim(),
                                    vehicleSpecifications = vehicleSpecifications.trim(),
                                    attachmentBase64 = if (
                                        selectedType.supportsOriginalScan
                                    ) {
                                        attachmentBase64
                                    } else {
                                        ""
                                    },
                                    notes = notes.trim(),
                                    ifscCode = ifscCode.trim().uppercase(),
                                    branchName = branchName.trim(),
                                    upiId = upiId.trim(),
                                    customerId = customerId.trim(),
                                    motherName = motherName.trim(),
                                    fatherName = fatherName.trim(),
                                    motherUid = motherUid.trim(),
                                    fatherUid = fatherUid.trim(),
                                    permanentAddress = permanentAddress.trim(),
                                    dateOfIssue = dateOfIssue.trim(),
                                    birthDateWords = birthDateWords.trim(),
                                    birthIssuingOffice = birthIssuingOffice.trim(),
                                    hscSerialNumber = hscSerialNumber.trim(),
                                    hscDateOfBirth = hscDateOfBirth.trim(),
                                    hscTmrCodeDate = hscTmrCodeDate.trim(),
                                    hscMedium = hscMedium.trim(),
                                    hscGroupCode = hscGroupCode.trim(),
                                    hscTotalMarks = hscTotalMarks.trim(),
                                    hscTotalMarksWords = hscTotalMarksWords.trim(),
                                    hscResult = hscResult.trim(),
                                    hscSubjectsText = hscSubjectsText.trim(),
                                    sslcExamNo = sslcExamNo.trim(),
                                    dlStateCode = dlStateCode.trim().uppercase(Locale.ROOT),
                                    dlValidityTr = dlValidityTr.trim(),
                                    dlFirstIssueDate = dlFirstIssueDate.trim(),
                                    dlBloodGroup = dlBloodGroup.trim(),
                                    dlOrganDonor = dlOrganDonor.trim(),
                                    dlAdpvehNo = dlAdpvehNo.trim(),
                                    dlHazardousValidity = dlHazardousValidity.trim(),
                                    dlHillValidity = dlHillValidity.trim(),
                                    dlEmergencyContact = dlEmergencyContact.trim(),
                                    dlClassesText = dlClassesText.trim(),
                                    rcOwnerSerial = rcOwnerSerial.trim(),
                                    rcOwnership = rcOwnership.trim(),
                                    rcEmissionNorms = rcEmissionNorms.trim(),
                                    rcBodyType = rcBodyType.trim(),
                                    rcColor = rcColor.trim(),
                                    rcSeatingCapacity = rcSeatingCapacity.trim(),
                                    rcUnladenWeight = rcUnladenWeight.trim(),
                                    rcCubicCapHpWheelBase = rcCubicCapHpWheelBase.trim(),
                                    rcMfgMonthYear = rcMfgMonthYear.trim(),
                                    rcCylinders = rcCylinders.trim(),
                                    rcFinancier = rcFinancier.trim(),
                                    rcAuthority = rcAuthority.trim(),
                                    bankNominationStatus = bankNominationStatus.trim(),
                                    bankModeOfOperation = bankModeOfOperation.trim(),
                                    bankAccountVariant = bankAccountVariant.trim(),
                                    cardTier = cardTier.trim(),
                                    cardHelpline = cardHelpline.trim(),
                                    cardWebsite = cardWebsite.trim(),
                                    cardBillingInfo = cardBillingInfo.trim(),
                                    panReturnNote = panReturnNote.trim(),
                                    panContactInfo = panContactInfo.trim(),
                                    aadhaarEnrolmentNo = aadhaarEnrolmentNo.trim(),
                                    aadhaarMobile = aadhaarMobile.trim(),
                                    tcAdmissionNo = tcAdmissionNo.trim(),
                                    tcInstitutionSubtitle = tcInstitutionSubtitle.trim(),
                                    tcInstitutionPhone = tcInstitutionPhone.trim(),
                                    tcNationalityReligionCaste = tcNationalityReligionCaste.trim(),
                                    tcDateOfAdmission = tcDateOfAdmission.trim(),
                                    tcDateOfLeaving = tcDateOfLeaving.trim(),
                                    tcClassStudying = tcClassStudying.trim(),
                                    tcQualifiedForPromotion = tcQualifiedForPromotion.trim(),
                                    tcFeesPaid = tcFeesPaid.trim(),
                                    tcReasonForLeaving = tcReasonForLeaving.trim(),
                                    tcConductAndCharacter = tcConductAndCharacter.trim(),
                                    tcStation = tcStation.trim(),
                                    tcIssueDate = tcIssueDate.trim(),
                                    semFolioNo = semFolioNo.trim(),
                                    semInstitutionSubtitle = semInstitutionSubtitle.trim(),
                                    semExamHeading = semExamHeading.trim(),
                                    semGender = semGender.trim(),
                                    semPublicationDate = semPublicationDate.trim(),
                                    semRegulations = semRegulations.trim(),
                                    semCurrentSemester = semCurrentSemester.trim(),
                                    semCreditsRegistered = semCreditsRegistered.trim(),
                                    semCreditsEarned = semCreditsEarned.trim(),
                                    semGradePointsEarned = semGradePointsEarned.trim(),
                                    semCumulativeCredits = semCumulativeCredits.trim(),
                                    semCgpa = semCgpa.trim(),
                                    semMediumOfInstruction = semMediumOfInstruction.trim(),
                                    semDate = semDate.trim(),
                                    ccAuthorityName = ccAuthorityName.trim(),
                                    ccAuthorityTitle = ccAuthorityTitle.trim(),
                                    ccContactEmail = ccContactEmail.trim(),
                                    ccCustomBody = ccCustomBody.trim(),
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

private val VaultDocumentType.isEducationDocument: Boolean
    get() = when (this) {
        VaultDocumentType.SSLC_MARKSHEET,
        VaultDocumentType.HSC_MARKSHEET,
        VaultDocumentType.TRANSFER_CERTIFICATE,
        VaultDocumentType.SEMESTER_MARKSHEET,
        VaultDocumentType.CONSOLIDATED_MARKSHEET,
        VaultDocumentType.COURSE_COMPLETION_CERTIFICATE,
        VaultDocumentType.DEGREE_CERTIFICATE -> true
        else -> false
    }

private val VaultDocumentType.supportsOriginalScan: Boolean
    get() = isEducationDocument ||
        this == VaultDocumentType.BIRTH_CERTIFICATE ||
        this == VaultDocumentType.DRIVING_LICENCE ||
        this == VaultDocumentType.VEHICLE_RC ||
        this == VaultDocumentType.BANK_ACCOUNT ||
        this == VaultDocumentType.DEBIT_CARD ||
        this == VaultDocumentType.PAN ||
        this == VaultDocumentType.AADHAAR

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
        issueOrDob = "Valid From (MM/YY)",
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
        number = "Registration number (e.g. XX 00 XX 0000)",
        holder = "Owner name",
        secondary = "Issued by / State or Model (optional)",
        variant = "Fuel (Petrol / Diesel / EV)",
        issueOrDob = "Date of regn",
        expiry = "Regn. validity",
    )
    VaultDocumentType.DRIVING_LICENCE -> VaultFieldLabels(
        number = "Licence number",
        holder = "Holder name",
        secondary = "Issued by / State & RTO (optional)",
        variant = "Vehicle classes summary (e.g. MCWOG, LMV)",
        issueOrDob = "Date of birth",
        expiry = "Validity (NT)",
    )
    VaultDocumentType.BIRTH_CERTIFICATE -> VaultFieldLabels(
        number = "Registration number (e.g. B-2026:00-00000-000001)",
        holder = "Child name / பெயர்",
        secondary = "Place of birth / பிறந்த இடம்",
        variant = "Sex / பாலினம் (e.g. Male / ஆண்)",
        issueOrDob = "Date of birth / பிறந்த தேதி",
        expiry = "Date of registration / பதிவு தேதி",
    )
    VaultDocumentType.SSLC_MARKSHEET -> VaultFieldLabels(
        number = "Permanent register no. / நிரந்தரப் பதிவெண் (optional)",
        holder = "Candidate name / தேர்வர்",
        secondary = "School name / பள்ளியின் பெயர்",
        variant = null,
        issueOrDob = "Session (e.g. MAR 20XX)",
        expiry = null,
    )
    VaultDocumentType.HSC_MARKSHEET -> VaultFieldLabels(
        number = "Register number / பதிவெண் (optional)",
        holder = "Candidate name / தேர்வர்",
        secondary = "School name / பள்ளியின் பெயர்",
        variant = null,
        issueOrDob = "Exam session (e.g. MAR 20XX)",
        expiry = null,
    )
    VaultDocumentType.TRANSFER_CERTIFICATE -> VaultFieldLabels(
        number = "T.C. No. (optional)",
        holder = "Name of the Student",
        secondary = "Institution / School / College name",
        variant = "Sex (e.g. Male / Female)",
        issueOrDob = "Date of Birth",
        expiry = null,
    )
    VaultDocumentType.SEMESTER_MARKSHEET -> VaultFieldLabels(
        number = "Register No. (optional)",
        holder = "Name of the Candidate",
        secondary = "College / Institution name",
        variant = null,
        issueOrDob = "Month & Year of Exam (e.g. FEB 2022)",
        expiry = null,
    )
    VaultDocumentType.CONSOLIDATED_MARKSHEET -> VaultFieldLabels(
        number = "Register No. (optional)",
        holder = "Name of the Candidate",
        secondary = "University / Board name",
        variant = null,
        issueOrDob = "Month & Year of Last Appearance",
        expiry = null,
    )
    VaultDocumentType.COURSE_COMPLETION_CERTIFICATE -> VaultFieldLabels(
        number = "Register No. / Certificate No. (optional)",
        holder = "Student name",
        secondary = "University / Institution name",
        variant = null,
        issueOrDob = "Academic year / period (e.g. 2020 - 2022)",
        expiry = null,
    )
    VaultDocumentType.DEGREE_CERTIFICATE -> VaultFieldLabels(
        number = "Register No. (optional)",
        holder = "Graduate name",
        secondary = "University name",
        variant = null,
        issueOrDob = "Issue / award date (e.g. November 2014)",
        expiry = null,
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

@Composable
private fun OriginalEducationDocumentScanDialog(
    document: VaultDocument,
    onDismiss: () -> Unit,
) {
    var bitmap by remember(document.id) { mutableStateOf<Bitmap?>(null) }
    var failedToLoad by remember(document.id) { mutableStateOf(false) }

    LaunchedEffect(document.id, document.attachmentBase64) {
        val decoded = withContext(Dispatchers.IO) {
            decodeEducationDocumentImage(document.attachmentBase64)
        }
        bitmap = decoded
        failedToLoad = decoded == null
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
            ) {
                Text(
                    text = document.title.ifBlank { document.type.defaultTitle },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                when {
                    bitmap != null -> Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = stringResource(R.string.vault_scan_view_description),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 600.dp),
                    )
                    failedToLoad -> Text(stringResource(R.string.vault_scan_display_failed))
                    else -> Text(stringResource(R.string.vault_scan_loading))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        }
    }
}

internal const val MAX_EDUCATION_IMAGE_BYTES = 4 * 1024 * 1024

internal class EducationImageTooLargeException : IOException()

internal fun readBoundedEducationImage(input: InputStream): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var totalBytes = 0
    while (true) {
        val bytesRead = input.read(buffer)
        if (bytesRead < 0) break
        totalBytes += bytesRead
        if (totalBytes > MAX_EDUCATION_IMAGE_BYTES) {
            throw EducationImageTooLargeException()
        }
        output.write(buffer, 0, bytesRead)
    }
    return output.toByteArray()
}

private fun isEducationDocumentImage(bytes: ByteArray): Boolean {
    if (bytes.isEmpty()) return false
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    return options.outWidth > 0 &&
        options.outHeight > 0 &&
        options.outMimeType in setOf("image/jpeg", "image/png", "image/webp")
}

private fun decodeEducationDocumentImage(encoded: String): Bitmap? {
    val bytes = try {
        Base64.decode(encoded, Base64.DEFAULT)
    } catch (_: IllegalArgumentException) {
        return null
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0 ||
        bounds.outMimeType !in setOf("image/jpeg", "image/png", "image/webp")
    ) {
        return null
    }

    var sampleSize = 1
    while (bounds.outWidth / sampleSize > 2200 || bounds.outHeight / sampleSize > 2200) {
        sampleSize *= 2
    }
    return BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sampleSize },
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
    VaultDocumentType.BIRTH_CERTIFICATE -> R.string.vault_type_birth_certificate
    VaultDocumentType.SSLC_MARKSHEET -> R.string.vault_type_sslc_marksheet
    VaultDocumentType.HSC_MARKSHEET -> R.string.vault_type_hsc_marksheet
    VaultDocumentType.TRANSFER_CERTIFICATE -> R.string.vault_type_transfer_certificate
    VaultDocumentType.SEMESTER_MARKSHEET -> R.string.vault_type_semester_marksheet
    VaultDocumentType.CONSOLIDATED_MARKSHEET -> R.string.vault_type_consolidated_marksheet
    VaultDocumentType.COURSE_COMPLETION_CERTIFICATE ->
        R.string.vault_type_course_completion_certificate
    VaultDocumentType.DEGREE_CERTIFICATE -> R.string.vault_type_degree_certificate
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
    onViewOriginalScan: () -> Unit = {},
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
        if (document.type.supportsOriginalScan &&
            document.attachmentBase64.isNotEmpty()
        ) {
            OutlinedButton(
                onClick = onViewOriginalScan,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.vault_scan_view_original))
            }
        }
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
        VaultDocumentType.AADHAAR -> AadhaarCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.PAN -> PanCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.CREDIT_CARD -> BankCardFace(
            document = document,
            formattedNumber = formattedNumber,
            isCredit = true,
            revealed = revealed,
            modifier = modifier,
        )
        VaultDocumentType.DEBIT_CARD -> BankCardFace(
            document = document,
            formattedNumber = formattedNumber,
            isCredit = false,
            revealed = revealed,
            modifier = modifier,
        )
        VaultDocumentType.BANK_ACCOUNT -> BankAccountCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.VEHICLE_RC ->
            VehicleRcCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.DRIVING_LICENCE ->
            DrivingLicenceCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.BIRTH_CERTIFICATE ->
            BirthCertificateCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.SSLC_MARKSHEET ->
            SslcMarksheetCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.HSC_MARKSHEET ->
            HscMarksheetCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.TRANSFER_CERTIFICATE ->
            TransferCertificateCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.SEMESTER_MARKSHEET ->
            SemesterMarksheetCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.CONSOLIDATED_MARKSHEET ->
            ConsolidatedMarksheetCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.COURSE_COMPLETION_CERTIFICATE ->
            CourseCompletionCertificateCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.DEGREE_CERTIFICATE ->
            DegreeCertificateCardFace(document, formattedNumber, revealed, modifier)
        VaultDocumentType.OTHER -> OtherDocumentCardFace(document, formattedNumber, modifier)
    }
}

private val CardCornerShape = RoundedCornerShape(18.dp)

@Composable
private fun EducationDocumentSummaryFace(
    document: VaultDocument,
    formattedNumber: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFFFFEFC),
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, Color(0xFFD8D5CD)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
                ) {
                    Text(
                        text = stringResource(document.type.labelRes()),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF475569),
                    )
                    Text(
                        text = document.title.ifBlank { document.type.defaultTitle },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider(color = Color(0xFFE2DED5))
            Text(
                text = document.holderName.ifBlank {
                    stringResource(R.string.vault_holder_name_fallback)
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val institutionAndPeriod = listOfNotNull(
                document.secondaryLabel.takeIf(String::isNotBlank),
                document.issueOrDob.takeIf(String::isNotBlank),
            ).joinToString(" · ")
            if (institutionAndPeriod.isNotBlank()) {
                Text(
                    text = institutionAndPeriod,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF475569),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (formattedNumber.isNotBlank()) {
                Text(
                    text = "${fieldLabelsFor(document.type).number}: $formattedNumber",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF475569),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = stringResource(R.string.vault_scan_private_record_badge),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF64748B),
            )
        }
    }
}

@Composable
private fun AadhaarCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val formattedVid = VaultDocumentFormatter.formatNumber(
        type = VaultDocumentType.AADHAAR,
        rawNumber = document.networkOrVariant,
        revealed = revealed,
    )
    val holderName = document.holderName.takeIf(String::isNotBlank)
        ?: stringResource(R.string.vault_holder_name_fallback)
    val ink = Color(0xFF0F172A)
    val mutedInk = Color(0xFF475569)
    val borderColor = Color(0xFF334155)
    val saffron = Color(0xFFEA580C)
    val green = Color(0xFF15803D)
    val crimson = Color(0xFFB91C1C)
    val hiddenText = stringResource(R.string.vault_private_value_hidden)
    val maskedOrBlankNumber = formattedNumber.ifBlank { "XXXX XXXX XXXX" }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        border = BorderStroke(1.2.dp, borderColor),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Subtle top strip keeping the folded sheet clearly marked non-official
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8FAFC))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.vault_aadhaar_header_bilingual)
                        .replace("\n", " · "),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.2.sp),
                    fontWeight = FontWeight.Bold,
                    color = mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                )
                NonOfficialDocumentBadge()
            }
            HorizontalDivider(thickness = 0.7.dp, color = borderColor.copy(alpha = 0.35f))

            // Single unified folded e-Aadhaar letter preview (Left: front letter + card, Right: info + back card)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                // LEFT HALF: Enrolment letter + cut-out front card
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Letter top emblems
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SampleEmblemBadge(color = ink, sizeDp = 16)
                            Text(
                                text = "AADHAAR",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 6.2.sp,
                                    letterSpacing = 0.4.sp,
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = crimson,
                            )
                        }

                        // Saffron & Green bands
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(saffron)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.vault_aadhaar_band_top),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 4.9.sp,
                                    lineHeight = 6.sp,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.height(1.5.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(green)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.vault_aadhaar_band_bottom),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 4.9.sp,
                                    lineHeight = 6.sp,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Enrolment details + QR
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "${stringResource(R.string.vault_aadhaar_enrolment_lbl)}: ${
                                    document.aadhaarEnrolmentNo.ifBlank { "—" }
                                }",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 5.sp,
                                    lineHeight = 6.2.sp,
                                    fontFamily = FontFamily.Monospace,
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.vault_aadhaar_to_lbl),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 5.sp),
                                color = mutedInk,
                            )
                            Text(
                                text = holderName,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 6.5.sp,
                                    lineHeight = 7.6.sp,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (document.address.isNotBlank()) {
                                Text(
                                    text = if (revealed) document.address else hiddenText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 5.2.sp,
                                        lineHeight = 6.6.sp,
                                    ),
                                    color = if (revealed) ink else mutedInk,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (document.aadhaarMobile.isNotBlank()) {
                                Text(
                                    text = "${stringResource(R.string.vault_aadhaar_lbl_mobile)}: ${
                                        if (revealed) document.aadhaarMobile else hiddenText
                                    }",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 5.sp),
                                    color = mutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                AadhaarCompactQrBox(
                                    borderColor = borderColor,
                                    inkColor = mutedInk,
                                    sizeDp = 40,
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = stringResource(R.string.vault_aadhaar_number_label),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 4.4.sp),
                                    color = mutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = maskedOrBlankNumber,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 8.4.sp,
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 0.5.sp,
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (document.networkOrVariant.isNotBlank()) {
                                    Text(
                                        text = stringResource(R.string.vault_aadhaar_vid_value, formattedVid),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 4.7.sp),
                                        color = mutedInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    // Bottom cut-out FRONT CARD inside left half
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(crimson),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                        ) {
                            AadhaarDashedCutLine(color = borderColor.copy(alpha = 0.55f))
                        }
                        AadhaarTricolourBand(compact = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            AadhaarCompactPhotoBox(borderColor = borderColor, inkColor = mutedInk)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.5.dp),
                            ) {
                                Text(
                                    text = holderName,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 6.2.sp,
                                        lineHeight = 7.4.sp,
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = ink,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "DOB: ${document.issueOrDob.ifBlank { "—" }}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 5.2.sp),
                                    color = ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (document.secondaryLabel.isNotBlank()) {
                                    Text(
                                        text = document.secondaryLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 5.sp),
                                        color = mutedInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = maskedOrBlankNumber,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 8.4.sp,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 0.5.sp,
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(crimson),
                        )
                    }
                }

                // CENTER VERTICAL FOLD LINE
                AadhaarVerticalFoldLine(color = borderColor.copy(alpha = 0.55f))

                // RIGHT HALF: Information panel + cut-out back card
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Top bar with emblem + subtle tricolour stripe
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SampleEmblemBadge(color = ink, sizeDp = 16)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(2.5.dp)
                                        .background(saffron),
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(2.5.dp)
                                        .background(Color(0xFFE2E8F0)),
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(2.5.dp)
                                        .background(green),
                                )
                            }
                            Text(
                                text = "ID",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.sp),
                                fontWeight = FontWeight.ExtraBold,
                                color = crimson,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(crimson),
                        )
                        Text(
                            text = stringResource(R.string.vault_aadhaar_info_heading),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 5.6.sp,
                                letterSpacing = 0.2.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = crimson,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 3.dp, start = 4.dp, end = 4.dp),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                .border(0.6.dp, borderColor.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
                                .padding(horizontal = 5.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.vault_aadhaar_info_bullets),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 5.2.sp,
                                    lineHeight = 7.4.sp,
                                ),
                                color = ink,
                            )
                        }
                    }

                    // Bottom cut-out BACK CARD inside right half
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.5.dp)
                                .background(crimson),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                        ) {
                            AadhaarDashedCutLine(color = borderColor.copy(alpha = 0.55f))
                        }
                        AadhaarTricolourBand(compact = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.vault_aadhaar_lbl_address),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 4.9.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = mutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = when {
                                        !revealed -> hiddenText
                                        document.address.isBlank() ->
                                            stringResource(R.string.vault_aadhaar_address_empty)
                                        else -> document.address
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 5.1.sp,
                                        lineHeight = 6.5.sp,
                                    ),
                                    color = if (revealed && document.address.isNotBlank()) ink else mutedInk,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            AadhaarCompactQrBox(
                                borderColor = borderColor,
                                inkColor = mutedInk,
                                sizeDp = 36,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = maskedOrBlankNumber,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 8.4.sp,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 0.5.sp,
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(crimson),
                        )
                    }
                }
            }

            // Single bottom non-official disclaimer
            Text(
                text = stringResource(R.string.vault_not_official_disclaimer),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.4.sp),
                color = Color(0xFF9A3412),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8FAFC))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun AadhaarVerticalFoldLine(color: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxHeight()
            .width(5.dp),
    ) {
        val x = size.width / 2f
        val dashH = 5.dp.toPx()
        val gapH = 3.dp.toPx()
        var y = 0f
        while (y < size.height) {
            drawLine(
                color = color,
                start = Offset(x, y),
                end = Offset(x, (y + dashH).coerceAtMost(size.height)),
                strokeWidth = 0.9.dp.toPx(),
            )
            y += dashH + gapH
        }
    }
}

@Composable
private fun AadhaarCompactPhotoBox(
    borderColor: Color,
    inkColor: Color,
) {
    Column(
        modifier = Modifier
            .width(30.dp)
            .border(0.7.dp, borderColor.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
            .background(Color(0xFFF1F5F9), RoundedCornerShape(3.dp))
            .padding(vertical = 3.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Person,
            contentDescription = null,
            tint = inkColor.copy(alpha = 0.5f),
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "PHOTO",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 4.2.sp,
                lineHeight = 5.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = inkColor.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AadhaarCompactQrBox(
    borderColor: Color,
    inkColor: Color,
    sizeDp: Int,
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .border(0.7.dp, borderColor.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
            .background(Color(0xFFF8FAFC), RoundedCornerShape(3.dp))
            .padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cell = size.width / 7f
            val pattern = listOf(
                "1110111",
                "1010101",
                "1110111",
                "0001010",
                "1110101",
                "1011010",
                "1110011",
            )
            pattern.forEachIndexed { r, row ->
                row.forEachIndexed { c, ch ->
                    if (ch == '1') {
                        drawRect(
                            color = inkColor.copy(alpha = 0.8f),
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell * 0.9f, cell * 0.9f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AadhaarTricolourBand(compact: Boolean = false) {
    val stripHeight = if (compact) 2.5.dp else 5.dp
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(stripHeight)
                .background(Color(0xFFEA580C)),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 1.5.dp else 2.5.dp)
                .background(Color.White),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(stripHeight)
                .background(Color(0xFF15803D)),
        )
    }
}

@Composable
private fun AadhaarDashedCutLine(color: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp),
    ) {
        val dashW = 6.dp.toPx()
        val gapW = 3.5.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(
                color = color,
                start = Offset(x, size.height / 2f),
                end = Offset((x + dashW).coerceAtMost(size.width), size.height / 2f),
                strokeWidth = 0.9.dp.toPx(),
            )
            x += dashW + gapW
        }
    }
}

@Composable
private fun PanCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        PanDetailsFace(document, formattedNumber)
        PanAddressFace(document, revealed)
    }
}

@Composable
private fun PanDetailsFace(document: VaultDocument, formattedNumber: String) {
    val ink = Color(0xFF0F172A)
    val mutedInk = Color(0xFF334155)
    val borderColor = Color(0xFF475569)
    val holderName = document.holderName.takeIf(String::isNotBlank)
        ?: stringResource(R.string.vault_holder_name_fallback)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFD5ECFA),
        shadowElevation = 3.dp,
        border = BorderStroke(1.2.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 216.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFFD6DCE5),
                            Color(0xFFCAE7F7),
                            Color(0xFF7EC8EE),
                        ),
                    ),
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Top Header: Bilingual Title | Sample Emblem | Non-Official Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.vault_pan_title_bilingual),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 11.5.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = ink,
                        modifier = Modifier.weight(1f),
                    )
                    Box(modifier = Modifier.padding(horizontal = 6.dp)) {
                        SampleEmblemBadge(color = ink, sizeDp = 28)
                    }
                    NonOfficialDocumentBadge()
                }

                HorizontalDivider(thickness = 0.7.dp, color = borderColor.copy(alpha = 0.4f))
            }

            // Main Body: Left Photo | Center Details | Right Sample QR
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                HscSamplePhotoBox(borderColor = borderColor, inkColor = mutedInk)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = stringResource(R.string.vault_pan_number_label),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.2.sp),
                            color = mutedInk,
                        )
                        Text(
                            text = formattedNumber.ifBlank { "••••••••••" },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.1.sp,
                                fontSize = 12.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    DlMiniField(
                        label = stringResource(R.string.vault_pan_lbl_name),
                        value = holderName,
                        ink = ink,
                        mutedInk = mutedInk,
                    )

                    if (document.secondaryLabel.isNotBlank()) {
                        DlMiniField(
                            label = stringResource(R.string.vault_pan_lbl_father),
                            value = document.secondaryLabel,
                            ink = ink,
                            mutedInk = mutedInk,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        DlMiniField(
                            label = stringResource(R.string.vault_pan_lbl_dob),
                            value = document.issueOrDob.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(1f),
                        )
                        DlMiniSignature(
                            label = stringResource(R.string.vault_pan_sample_sig),
                            ink = ink,
                            mutedInk = mutedInk,
                            alt = false,
                        )
                    }
                }

                SampleQrBox(borderColor = borderColor, inkColor = mutedInk)
            }

            Text(
                text = stringResource(R.string.vault_not_official_disclaimer),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                color = Color(0xFF9A3412),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PanAddressFace(document: VaultDocument, revealed: Boolean) {
    val ink = Color(0xFF0F172A)
    val mutedInk = Color(0xFF334155)
    val borderColor = Color(0xFF475569)
    val hiddenText = stringResource(R.string.vault_private_value_hidden)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFD5ECFA),
        shadowElevation = 3.dp,
        border = BorderStroke(1.2.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 216.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFFE7DCE2),
                            Color(0xFFCEE8F8),
                            Color(0xFF7BC6EE),
                        ),
                    ),
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = stringResource(R.string.vault_private_details_label),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = mutedInk,
                        )
                        Text(
                            text = stringResource(R.string.vault_pan_address_title),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.5.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = ink,
                        )
                    }
                    NonOfficialDocumentBadge()
                }

                HorizontalDivider(thickness = 0.7.dp, color = borderColor.copy(alpha = 0.4f))
            }

            // Main Back Body: Left (Lost/found bilingual return note + Address) | Right (Sample Hologram)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    // Saved user address (hidden until revealed)
                    Text(
                        text = when {
                            !revealed -> hiddenText
                            document.address.isBlank() ->
                                stringResource(R.string.vault_pan_address_empty)
                            else -> document.address
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 8.5.sp,
                            lineHeight = 11.sp,
                        ),
                        fontWeight = if (revealed && document.address.isNotBlank()) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Normal
                        },
                        color = if (revealed && document.address.isNotBlank()) ink else mutedInk,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )

                    // Bilingual lost/found return block (user-entered only, never hardcoded NSDL details)
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = stringResource(R.string.vault_pan_back_return_hi),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.2.sp),
                            fontWeight = FontWeight.Bold,
                            color = ink,
                        )
                        Text(
                            text = stringResource(R.string.vault_pan_back_return_en),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.sp,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = mutedInk,
                        )
                        Text(
                            text = document.panReturnNote.ifBlank {
                                stringResource(R.string.vault_pan_back_return_placeholder)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.2.sp,
                                lineHeight = 9.5.sp,
                            ),
                            color = if (document.panReturnNote.isNotBlank()) ink else mutedInk,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (document.panContactInfo.isNotBlank()) {
                        Text(
                            text = "${stringResource(R.string.vault_pan_back_contact_label)}: ${document.panContactInfo}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.4.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Subtle silver/glass SAMPLE HOLOGRAM rectangle placeholder
                Box(
                    modifier = Modifier
                        .size(width = 58.dp, height = 66.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFFFFFFFF).copy(alpha = 0.36f),
                                    Color(0xFF94A3B8).copy(alpha = 0.30f),
                                    Color(0xFFE2E8F0).copy(alpha = 0.42f),
                                ),
                            ),
                        )
                        .border(0.9.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.vault_pan_sample_hologram),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 7.sp,
                            lineHeight = 9.sp,
                            letterSpacing = 0.8.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = mutedInk.copy(alpha = 0.55f),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (document.notes.isNotBlank()) {
                    Text(
                        text = if (revealed) document.notes else hiddenText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.2.sp),
                        color = mutedInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = stringResource(R.string.vault_not_official_disclaimer),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                    color = Color(0xFF9A3412),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NonOfficialDocumentBadge(labelRes: Int = R.string.vault_not_official_id) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFFFE7D6),
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            fontWeight = FontWeight.Bold,
            color = Color(0xFF9A3412),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun BankCardFace(
    document: VaultDocument,
    formattedNumber: String,
    isCredit: Boolean,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        BankCardFrontFace(document = document, formattedNumber = formattedNumber, isCredit = isCredit)
        BankCardBackFace(document = document, isCredit = isCredit, revealed = revealed)
    }
}

@Composable
private fun BankCardFrontFace(
    document: VaultDocument,
    formattedNumber: String,
    isCredit: Boolean,
    modifier: Modifier = Modifier,
) {
    val goldBright = Color(0xFFF3D98B)
    val goldMid = Color(0xFFCFA74C)
    val goldDeep = Color(0xFF8C6A24)
    val surfaceColors = listOf(Color(0xFF141414), Color(0xFF232323), Color(0xFF0E0E0E))
    val sheenColor = if (isCredit) Color(0x2EE5C16D) else Color(0x24F3D98B)
    val networkLabel = document.networkOrVariant.trim().uppercase(Locale.ROOT)
        .ifBlank { if (isCredit) "CREDIT" else "DEBIT" }
    val issuerLabel = document.secondaryLabel.ifBlank { document.title }.ifBlank {
        if (isCredit) "BANK CREDIT" else "BANK DEBIT"
    }
    val tierLabel = document.cardTier.trim()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f),
        shape = CardCornerShape,
        color = Color(0xFF141414),
        shadowElevation = 6.dp,
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(
                listOf(goldBright.copy(alpha = 0.42f), Color.White.copy(alpha = 0.12f), goldDeep.copy(alpha = 0.35f)),
            ),
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(surfaceColors)),
        ) {
            // Matte charcoal sheen + abstract champagne-gold line-art curves
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(sheenColor, Color.Transparent),
                        center = Offset(size.width * 0.46f, size.height * 0.48f),
                        radius = size.minDimension * 0.95f,
                    ),
                    center = Offset(size.width * 0.46f, size.height * 0.48f),
                    radius = size.minDimension * 0.95f,
                )

                val goldBrush = Brush.linearGradient(
                    colors = listOf(goldBright.copy(alpha = 0.85f), goldMid.copy(alpha = 0.55f), goldDeep.copy(alpha = 0.25f)),
                    start = Offset(0f, 0f),
                    end = Offset(size.width * 0.55f, size.height),
                )

                val ribbon1 = Path().apply {
                    moveTo(size.width * 0.08f, size.height)
                    cubicTo(
                        size.width * 0.12f, size.height * 0.62f,
                        size.width * 0.36f, size.height * 0.52f,
                        size.width * 0.48f, -size.height * 0.06f,
                    )
                }
                val ribbon2 = Path().apply {
                    moveTo(0f, size.height * 0.72f)
                    cubicTo(
                        size.width * 0.24f, size.height * 0.60f,
                        size.width * 0.38f, size.height * 0.28f,
                        size.width * 0.30f, -size.height * 0.05f,
                    )
                }
                val ribbon3 = Path().apply {
                    moveTo(size.width * 0.20f, size.height * 1.04f)
                    cubicTo(
                        size.width * 0.24f, size.height * 0.74f,
                        size.width * 0.42f, size.height * 0.64f,
                        size.width * 0.40f, size.height * 0.30f,
                    )
                    cubicTo(
                        size.width * 0.38f, size.height * 0.14f,
                        size.width * 0.50f, size.height * 0.05f,
                        size.width * 0.58f, -size.height * 0.04f,
                    )
                }
                val ribbon4 = Path().apply {
                    moveTo(size.width * 0.14f, size.height * 0.34f)
                    cubicTo(
                        size.width * 0.26f, size.height * 0.18f,
                        size.width * 0.20f, size.height * 0.06f,
                        size.width * 0.16f, -size.height * 0.04f,
                    )
                }

                drawPath(ribbon1, goldBrush, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
                drawPath(ribbon2, goldBrush, style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round))
                drawPath(ribbon3, goldBrush, style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round))
                drawPath(ribbon4, goldBrush, style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round))
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top Row: Card Type label | Bank / Issuer + Card Tier
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = if (isCredit) "Credit Card" else "Debit Card",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 11.5.sp,
                            letterSpacing = 0.4.sp,
                        ),
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp),
                    ) {
                        Text(
                            text = issuerLabel,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                letterSpacing = 0.4.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (tierLabel.isNotBlank()) {
                            Text(
                                text = tierLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 10.5.sp,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    letterSpacing = 0.3.sp,
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = goldBright.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // EMV Chip + Contactless
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EmvChipGraphic(primary = goldBright, secondary = goldMid)
                    ContactlessIconGraphic()
                }

                // Spaced Monospace Card Number
                Text(
                    text = formattedNumber.ifBlank { "•••• •••• •••• 0000" },
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 17.5.sp,
                        letterSpacing = 1.8.sp,
                    ),
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                // Bottom Row: VALID FROM / VALID THRU / Holder | Network + Tier
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (document.issueOrDob.isNotBlank() || document.expiryDate.isNotBlank()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (document.issueOrDob.isNotBlank()) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "VALID\nFROM",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 5.5.sp,
                                                lineHeight = 6.5.sp,
                                            ),
                                            color = Color.White.copy(alpha = 0.65f),
                                        )
                                        Text(
                                            text = document.issueOrDob,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.sp,
                                            ),
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                        )
                                    }
                                }
                                if (document.expiryDate.isNotBlank()) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "VALID\nTHRU",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 5.5.sp,
                                                lineHeight = 6.5.sp,
                                            ),
                                            color = Color.White.copy(alpha = 0.65f),
                                        )
                                        Text(
                                            text = document.expiryDate,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.sp,
                                            ),
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text(
                                text = document.holderName.ifBlank { "CARD HOLDER" }
                                    .uppercase(Locale.ROOT),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 12.5.sp,
                                    letterSpacing = 0.9.sp,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        Text(
                            text = stringResource(R.string.vault_card_electronic_use),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 5.8.sp,
                                letterSpacing = 0.8.sp,
                            ),
                            color = Color.White.copy(alpha = 0.45f),
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(start = 10.dp),
                    ) {
                        Text(
                            text = networkLabel,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                letterSpacing = 1.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                        )
                        if (tierLabel.isNotBlank()) {
                            Text(
                                text = tierLabel.substringBefore(' '),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    letterSpacing = 0.5.sp,
                                ),
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BankCardBackFace(
    document: VaultDocument,
    isCredit: Boolean,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val goldBright = Color(0xFFF3D98B)
    val goldMid = Color(0xFFCFA74C)
    val goldDeep = Color(0xFF8C6A24)
    val surfaceColors = listOf(Color(0xFF141414), Color(0xFF212121), Color(0xFF0E0E0E))
    val issuerLabel = document.secondaryLabel.ifBlank { document.title }.ifBlank {
        if (isCredit) "BANK CREDIT" else "BANK DEBIT"
    }
    val networkLabel = document.networkOrVariant.trim().uppercase(Locale.ROOT)
        .ifBlank { if (isCredit) "CREDIT" else "DEBIT" }
    val tierSummary = listOf(networkLabel, document.cardTier.trim())
        .filter(String::isNotBlank)
        .joinToString(" · ")
    val hiddenText = stringResource(R.string.vault_private_value_hidden)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f),
        shape = CardCornerShape,
        color = Color(0xFF141414),
        shadowElevation = 6.dp,
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(
                listOf(goldBright.copy(alpha = 0.36f), Color.White.copy(alpha = 0.10f), goldDeep.copy(alpha = 0.30f)),
            ),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(surfaceColors)),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Subtle top issuer header strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${if (isCredit) "Credit Card" else "Debit Card"} · $issuerLabel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.sp,
                            letterSpacing = 0.4.sp,
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = tierSummary,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 7.5.sp,
                            letterSpacing = 0.4.sp,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = goldBright.copy(alpha = 0.85f),
                        maxLines = 1,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }

                // Magnetic stripe band
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(Color(0xFF050505))
                        .border(
                            width = 0.5.dp,
                            color = Color.White.copy(alpha = 0.08f),
                        ),
                )
            }

            // Signature strip + safe CVV "NOT STORED" box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFFEFF3F8)),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = 10.dp.toPx()
                        var x = -size.height
                        while (x < size.width) {
                            drawLine(
                                color = Color(0xFF94A3B8).copy(alpha = 0.25f),
                                start = Offset(x, size.height),
                                end = Offset(x + size.height, 0f),
                                strokeWidth = 1.dp.toPx(),
                            )
                            x += step
                        }
                    }
                    Text(
                        text = stringResource(R.string.vault_card_authorized_sig),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 5.5.sp,
                            letterSpacing = 0.6.sp,
                        ),
                        color = Color(0xFF475569),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(64.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.8.dp, goldMid.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.vault_card_cvv_label),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 5.8.sp,
                            letterSpacing = 0.6.sp,
                        ),
                        color = Color.White.copy(alpha = 0.62f),
                    )
                    Text(
                        text = stringResource(R.string.vault_card_cvv_not_stored),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 6.2.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.2.sp,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = goldBright,
                        maxLines = 1,
                    )
                }
            }

            // Safe Back Details + decorative hologram circle placeholder
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CardBackField(
                            label = stringResource(R.string.vault_card_back_helpline),
                            value = document.cardHelpline.ifBlank { "—" },
                            modifier = Modifier.weight(1f),
                        )
                        CardBackField(
                            label = stringResource(R.string.vault_card_back_billing),
                            value = document.cardBillingInfo.ifBlank { "—" },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (document.cardWebsite.isNotBlank()) {
                        CardBackField(
                            label = stringResource(R.string.vault_card_back_website),
                            value = document.cardWebsite,
                        )
                    }
                    if (document.notes.isNotBlank()) {
                        Text(
                            text = if (revealed) document.notes else hiddenText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Generic decorative hologram circle (no trademarked logos)
                Canvas(modifier = Modifier.size(30.dp)) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            listOf(
                                goldBright.copy(alpha = 0.5f),
                                Color(0xFF94A3B8).copy(alpha = 0.45f),
                                Color(0xFF60A5FA).copy(alpha = 0.35f),
                                goldBright.copy(alpha = 0.5f),
                            ),
                        ),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.25f),
                        radius = size.minDimension * 0.34f,
                        style = Stroke(width = 0.8.dp.toPx()),
                    )
                    drawCircle(
                        color = goldDeep.copy(alpha = 0.45f),
                        style = Stroke(width = 0.9.dp.toPx()),
                    )
                }
            }

            // Bottom safety disclaimer
            Text(
                text = stringResource(R.string.vault_card_back_disclaimer),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 6.sp,
                    letterSpacing = 0.6.sp,
                ),
                color = Color.White.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun CardBackField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(0.5.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 5.8.sp,
                letterSpacing = 0.4.sp,
            ),
            color = Color.White.copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.8.sp),
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmvChipGraphic(primary: Color, secondary: Color) {
    Canvas(modifier = Modifier.size(width = 40.dp, height = 30.dp)) {
        drawRoundRect(
            brush = Brush.linearGradient(listOf(primary, secondary, primary.copy(alpha = 0.9f))),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        )
        drawRoundRect(
            color = Color(0xFF5A4212).copy(alpha = 0.45f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            style = Stroke(width = 1.dp.toPx()),
        )
        val lineColor = Color(0xFF4A3510).copy(alpha = 0.48f)
        val stroke = 0.95.dp.toPx()
        drawLine(lineColor, Offset(size.width * 0.34f, 0f), Offset(size.width * 0.34f, size.height), stroke)
        drawLine(lineColor, Offset(size.width * 0.66f, 0f), Offset(size.width * 0.66f, size.height), stroke)
        drawLine(lineColor, Offset(0f, size.height * 0.35f), Offset(size.width * 0.34f, size.height * 0.35f), stroke)
        drawLine(lineColor, Offset(0f, size.height * 0.65f), Offset(size.width * 0.34f, size.height * 0.65f), stroke)
        drawLine(lineColor, Offset(size.width * 0.66f, size.height * 0.35f), Offset(size.width, size.height * 0.35f), stroke)
        drawLine(lineColor, Offset(size.width * 0.66f, size.height * 0.65f), Offset(size.width, size.height * 0.65f), stroke)
        drawRoundRect(
            color = lineColor,
            topLeft = Offset(size.width * 0.34f, size.height * 0.25f),
            size = Size(size.width * 0.32f, size.height * 0.50f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = Stroke(width = stroke),
        )
    }
}

@Composable
private fun ContactlessIconGraphic() {
    Canvas(modifier = Modifier.size(20.dp)) {
        val color = Color.White.copy(alpha = 0.68f)
        val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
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
    val bankTitle = document.secondaryLabel.ifBlank { document.title }
        .ifBlank { "BANK ACCOUNT" }
        .uppercase(Locale.ROOT)
    val displayCustomerId = VaultDocumentFormatter.formatCustomerId(
        rawCustomerId = document.customerId,
        revealed = revealed,
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        BankPassbookCoverFlap(
            bankTitle = bankTitle,
            branchName = document.branchName,
            accountTypeBadge = accountTypeBadge,
        )
        BankPassbookDetailsSheet(
            document = document,
            bankTitle = bankTitle,
            accountTypeBadge = accountTypeBadge,
            formattedNumber = formattedNumber,
            displayCustomerId = displayCustomerId,
            revealed = revealed,
        )
    }
}

@Composable
private fun BankPassbookCoverFlap(
    bankTitle: String,
    branchName: String,
    accountTypeBadge: String,
) {
    val ink = Color(0xFF0F172A)
    val mutedInk = Color(0xFF475569)
    val borderColor = Color(0xFF64748B)
    val accentBars = listOf(
        Color(0xFFF59E0B),
        Color(0xFF0EA5E9),
        Color(0xFFF43F5E),
        Color(0xFF10B981),
        Color(0xFF581C87),
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
        color = Color(0xFFEFF4F9),
        shadowElevation = 2.dp,
        border = BorderStroke(1.1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 152.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFE2E8F0), Color(0xFFF8FAFC), Color(0xFFEBF2F9)),
                    ),
                ),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Decorative generic passbook color strips (no promo text / branding)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF1D4ED8).copy(alpha = 0.10f))
                                    .border(0.9.dp, Color(0xFF1D4ED8).copy(alpha = 0.25f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = FinVaultGlyphs.bank,
                                    contentDescription = null,
                                    tint = Color(0xFF1D4ED8),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bankTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 11.5.sp,
                                        letterSpacing = 0.6.sp,
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(R.string.vault_bank_cover_tag),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                                    color = mutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        accentBars.forEachIndexed { idx, barColor ->
                            val widthFraction = 0.92f - (idx * 0.04f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(widthFraction)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(barColor.copy(alpha = 0.72f)),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = Color(0xFF1D4ED8).copy(alpha = 0.09f),
                                border = BorderStroke(0.7.dp, Color(0xFF1D4ED8).copy(alpha = 0.25f)),
                            ) {
                                Text(
                                    text = accountTypeBadge,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 7.2.sp,
                                        letterSpacing = 0.5.sp,
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF1D4ED8),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            if (branchName.isNotBlank()) {
                                Text(
                                    text = branchName.trim(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                                    color = mutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    SampleQrBox(borderColor = borderColor, inkColor = mutedInk)
                }
            }

            // Passbook fold crease line
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
            ) {
                val dashW = 8.dp.toPx()
                val gapW = 5.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(
                        color = borderColor.copy(alpha = 0.5f),
                        start = Offset(x, size.height / 2f),
                        end = Offset((x + dashW).coerceAtMost(size.width), size.height / 2f),
                        strokeWidth = 1.dp.toPx(),
                    )
                    x += dashW + gapW
                }
            }
        }
    }
}

@Composable
private fun BankPassbookDetailsSheet(
    document: VaultDocument,
    bankTitle: String,
    accountTypeBadge: String,
    formattedNumber: String,
    displayCustomerId: String,
    revealed: Boolean,
) {
    val ink = Color(0xFF0F172A)
    val mutedInk = Color(0xFF475569)
    val accent = Color(0xFF1D4ED8)
    val borderColor = Color(0xFF64748B)
    val hiddenText = stringResource(R.string.vault_private_value_hidden)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 14.dp, bottomEnd = 14.dp),
        color = Color.White,
        shadowElevation = 3.dp,
        border = BorderStroke(1.1.dp, borderColor),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle ledger lines matching a printed passbook sheet
            Canvas(modifier = Modifier.matchParentSize()) {
                val lineColor = Color(0xFF1E3A5F).copy(alpha = 0.03f)
                val step = 24.dp.toPx()
                var y = step
                while (y < size.height) {
                    drawLine(
                        color = lineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 0.8.dp.toPx(),
                    )
                    y += step
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 232.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Header: Bank name | Bilingual ACCOUNT DETAILS | Not official badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(0.75f),
                        ) {
                            Icon(
                                imageVector = FinVaultGlyphs.bank,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = bankTitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.2.sp),
                                fontWeight = FontWeight.Bold,
                                color = ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = stringResource(R.string.vault_bank_account_details_heading),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                letterSpacing = 0.3.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        NonOfficialDocumentBadge(R.string.vault_not_official_passbook)
                    }

                    HorizontalDivider(thickness = 0.7.dp, color = borderColor.copy(alpha = 0.45f))
                }

                // 3-column Account Details layout: Left (Primary IDs) | Center (Sample Photo) | Right (Account Metadata)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1.22f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        DlMiniField(
                            label = stringResource(R.string.vault_bank_lbl_ifsc),
                            value = document.ifscCode.trim().uppercase(Locale.ROOT).ifBlank { "—" },
                            ink = accent,
                            mutedInk = mutedInk,
                        )
                        if (document.branchName.isNotBlank()) {
                            DlMiniField(
                                label = stringResource(R.string.vault_bank_lbl_branch),
                                value = document.branchName.trim(),
                                ink = ink,
                                mutedInk = mutedInk,
                            )
                        }
                        DlMiniField(
                            label = stringResource(R.string.vault_bank_lbl_cif),
                            value = displayCustomerId.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(0.5.dp)) {
                            Text(
                                text = stringResource(R.string.vault_bank_lbl_account_no),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp, lineHeight = 8.sp),
                                color = mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = formattedNumber.ifBlank { "••••••••0000" },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.6.sp,
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        DlMiniField(
                            label = stringResource(R.string.vault_bank_lbl_holder),
                            value = document.holderName.ifBlank { "Account Holder" }
                                .uppercase(Locale.ROOT),
                            ink = ink,
                            mutedInk = mutedInk,
                        )
                        if (document.address.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(0.5.dp)) {
                                Text(
                                    text = stringResource(R.string.vault_bank_lbl_address),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp, lineHeight = 8.sp),
                                    color = mutedInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (revealed) document.address else hiddenText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.4.sp, lineHeight = 9.sp),
                                    fontWeight = FontWeight.Medium,
                                    color = if (revealed) ink else mutedInk,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (document.upiId.isNotBlank()) {
                            DlMiniField(
                                label = stringResource(R.string.vault_bank_lbl_upi),
                                value = document.upiId.trim(),
                                ink = accent,
                                mutedInk = mutedInk,
                            )
                        }
                    }

                    // Center: Sample Photo placeholder
                    Box(
                        modifier = Modifier.padding(top = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        HscSamplePhotoBox(borderColor = borderColor, inkColor = mutedInk)
                    }

                    // Right: Account classification & nomination
                    Column(
                        modifier = Modifier.weight(0.9f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        DlMiniField(
                            label = stringResource(R.string.vault_bank_lbl_nomination),
                            value = document.bankNominationStatus.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                        )
                        DlMiniField(
                            label = stringResource(R.string.vault_bank_lbl_mode),
                            value = document.bankModeOfOperation.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                        )
                        DlMiniField(
                            label = stringResource(R.string.vault_bank_lbl_account_type),
                            value = accountTypeBadge,
                            ink = accent,
                            mutedInk = mutedInk,
                        )
                        DlMiniField(
                            label = stringResource(R.string.vault_bank_lbl_variant),
                            value = document.bankAccountVariant.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (document.notes.isNotBlank()) {
                        Text(
                            text = if (revealed) document.notes else hiddenText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.4.sp),
                            color = mutedInk,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    HorizontalDivider(thickness = 0.6.dp, color = borderColor.copy(alpha = 0.35f))

                    Text(
                        text = stringResource(R.string.vault_bank_summary_disclaimer),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                        color = mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun VehicleRcCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        VehicleRcSummaryFace(document, formattedNumber, revealed)
        VehicleRcSpecificationsFace(document, formattedNumber, revealed)
    }
}

@Composable
private fun VehicleRcCornerDots() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .background(Color(0xFF38BDF8), CircleShape)
                .border(0.9.dp, Color(0xFF0369A1), CircleShape),
        )
        Box(
            modifier = Modifier
                .size(16.dp)
                .background(Color(0xFFFB923C), CircleShape)
                .border(0.9.dp, Color(0xFF9A3412), CircleShape),
        )
    }
}

@Composable
private fun VehicleRcSummaryFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
) {
    val ink = Color(0xFF0F172A)
    val mutedInk = Color(0xFF475569)
    val borderColor = Color(0xFF475569)
    val skyLeft = Color(0xFFFFFFFF)
    val skyMid = Color(0xFFEAF5FC)
    val skyRight = Color(0xFFC5E3F7)
    val holderName = document.holderName.takeIf(String::isNotBlank)
        ?: stringResource(R.string.vault_holder_name_fallback)
    val hiddenText = stringResource(R.string.vault_private_value_hidden)
    val chassisValue = VaultDocumentFormatter.formatNumber(
        type = VaultDocumentType.OTHER,
        rawNumber = document.chassisNumber,
        revealed = revealed,
    )
    val engineValue = VaultDocumentFormatter.formatNumber(
        type = VaultDocumentType.OTHER,
        rawNumber = document.engineNumber,
        revealed = revealed,
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = skyMid,
        shadowElevation = 3.dp,
        border = BorderStroke(1.2.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 216.dp)
                .background(
                    Brush.horizontalGradient(colors = listOf(skyLeft, skyMid, skyRight)),
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Header: Sample Emblem | Title + Issued by | Decorative blue & orange circles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SampleEmblemBadge(color = ink, sizeDp = 28)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.vault_rc_title_summary),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.8.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (document.secondaryLabel.isNotBlank()) {
                            Text(
                                text = stringResource(
                                    R.string.vault_rc_issued_by,
                                    document.secondaryLabel,
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.2.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = mutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    VehicleRcCornerDots()
                }

                HorizontalDivider(thickness = 0.8.dp, color = borderColor.copy(alpha = 0.45f))
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {

            // Regn No | Date of Regn | Regn. Validity | Owner Serial
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1.35f)) {
                    Text(
                        text = stringResource(R.string.vault_rc_regn_no),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp),
                        color = mutedInk,
                    )
                    Text(
                        text = formattedNumber.ifBlank { "XX 00 XX 0000" },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.6.sp,
                            fontSize = 11.5.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DlMiniField(
                    label = stringResource(R.string.vault_rc_date_of_regn),
                    value = document.issueOrDob.ifBlank { "—" },
                    ink = ink,
                    mutedInk = mutedInk,
                    modifier = Modifier.weight(0.95f),
                )
                DlMiniField(
                    label = stringResource(R.string.vault_rc_validity),
                    value = document.expiryDate.ifBlank { "—" },
                    ink = ink,
                    mutedInk = mutedInk,
                    modifier = Modifier.weight(0.95f),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.vault_rc_owner_serial),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.sp),
                        color = mutedInk,
                        maxLines = 1,
                    )
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .border(0.9.dp, borderColor, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = document.rcOwnerSerial.ifBlank { "—" },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = ink,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Chassis No & Engine/Motor No (masked unless revealed)
            if (chassisValue.isNotBlank() || engineValue.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (chassisValue.isNotBlank()) {
                        VehicleSensitiveField(
                            label = stringResource(R.string.vault_rc_chassis_short),
                            value = chassisValue,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (engineValue.isNotBlank()) {
                        VehicleSensitiveField(
                            label = stringResource(R.string.vault_rc_engine_short),
                            value = engineValue,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Owner Name + Non-Official Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DlMiniField(
                    label = stringResource(R.string.vault_rc_owner_name),
                    value = holderName,
                    ink = ink,
                    mutedInk = mutedInk,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                NonOfficialDocumentBadge(R.string.vault_not_official_rc)
            }

            // Relation & Ownership
            if (document.fatherName.isNotBlank() || document.rcOwnership.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (document.fatherName.isNotBlank()) {
                        DlMiniField(
                            label = stringResource(R.string.vault_rc_relation),
                            value = document.fatherName,
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(1.3f),
                        )
                    }
                    if (document.rcOwnership.isNotBlank()) {
                        DlMiniField(
                            label = stringResource(R.string.vault_rc_ownership),
                            value = document.rcOwnership,
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(0.7f),
                        )
                    }
                }
            }

            // Fuel | Emission Norms | Card Issue Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DlMiniField(
                    label = stringResource(R.string.vault_rc_fuel),
                    value = document.networkOrVariant.ifBlank { "—" },
                    ink = ink,
                    mutedInk = mutedInk,
                    modifier = Modifier.weight(0.9f),
                )
                DlMiniField(
                    label = stringResource(R.string.vault_rc_emission_norms),
                    value = document.rcEmissionNorms.ifBlank { "—" },
                    ink = ink,
                    mutedInk = mutedInk,
                    modifier = Modifier.weight(1.1f),
                )
                DlMiniField(
                    label = stringResource(R.string.vault_rc_card_issue_date),
                    value = document.dateOfIssue.ifBlank { "—" },
                    ink = ink,
                    mutedInk = mutedInk,
                    modifier = Modifier.weight(1f),
                )
            }

            // Address (hidden until revealed)
            if (document.address.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = stringResource(R.string.vault_rc_address),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp),
                        color = mutedInk,
                    )
                    Text(
                        text = if (revealed) document.address else hiddenText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.8.sp),
                        fontWeight = FontWeight.Medium,
                        color = if (revealed) ink else mutedInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HorizontalDivider(thickness = 0.6.dp, color = borderColor.copy(alpha = 0.35f))

                Text(
                    text = stringResource(R.string.vault_vehicle_summary_disclaimer),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                    color = mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun VehicleRcSpecificationsFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
) {
    val ink = Color(0xFF0F172A)
    val mutedInk = Color(0xFF475569)
    val borderColor = Color(0xFF475569)
    val skyLeft = Color(0xFFFFFFFF)
    val skyMid = Color(0xFFEAF5FC)
    val skyRight = Color(0xFFC5E3F7)
    val hiddenText = stringResource(R.string.vault_private_value_hidden)
    val hasStructuredSpecs = listOf(
        document.rcBodyType,
        document.rcColor,
        document.rcSeatingCapacity,
        document.rcUnladenWeight,
        document.rcCubicCapHpWheelBase,
        document.rcMfgMonthYear,
        document.rcCylinders,
        document.rcFinancier,
        document.rcAuthority,
    ).any(String::isNotBlank)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = skyMid,
        shadowElevation = 3.dp,
        border = BorderStroke(1.2.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 216.dp)
                .background(
                    Brush.horizontalGradient(colors = listOf(skyLeft, skyMid, skyRight)),
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Top bar: decorative circles | Regn. Number | Non-official badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        VehicleRcCornerDots()
                        Column {
                            Text(
                                text = stringResource(R.string.vault_rc_regn_number),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp),
                                color = mutedInk,
                            )
                            Text(
                                text = formattedNumber.ifBlank { "XX 00 XX 0000" },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    NonOfficialDocumentBadge(R.string.vault_not_official_rc)
                }

                HorizontalDivider(thickness = 0.8.dp, color = borderColor.copy(alpha = 0.45f))
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {

            // Main Back Body: Left (Sample QR + Mfg + Cylinders) | Right (Vehicle Specs grid)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SampleQrBox(borderColor = borderColor, inkColor = mutedInk)
                    DlMiniField(
                        label = stringResource(R.string.vault_rc_mfg_month_year),
                        value = document.rcMfgMonthYear.ifBlank { "—" },
                        ink = ink,
                        mutedInk = mutedInk,
                    )
                    DlMiniField(
                        label = stringResource(R.string.vault_rc_cylinders),
                        value = document.rcCylinders.ifBlank { "—" },
                        ink = ink,
                        mutedInk = mutedInk,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DlMiniField(
                            label = stringResource(R.string.vault_rc_body_type),
                            value = document.rcBodyType.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(1f),
                        )
                        DlMiniField(
                            label = stringResource(R.string.vault_rc_color),
                            value = document.rcColor.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DlMiniField(
                            label = stringResource(R.string.vault_rc_seating),
                            value = document.rcSeatingCapacity.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(1f),
                        )
                        DlMiniField(
                            label = stringResource(R.string.vault_rc_unladen_weight),
                            value = document.rcUnladenWeight.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    DlMiniField(
                        label = stringResource(R.string.vault_rc_cubic_hp_wb),
                        value = document.rcCubicCapHpWheelBase.ifBlank { "—" },
                        ink = ink,
                        mutedInk = mutedInk,
                    )
                    DlMiniField(
                        label = stringResource(R.string.vault_rc_financier),
                        value = document.rcFinancier.ifBlank { "—" },
                        ink = ink,
                        mutedInk = mutedInk,
                    )
                    if (!hasStructuredSpecs && document.vehicleSpecifications.isBlank()) {
                        Text(
                            text = stringResource(R.string.vault_vehicle_no_specs),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                            color = mutedInk,
                        )
                    }
                }
            }

            // Backward compatibility: show freeform vehicleSpecifications if saved
            if (document.vehicleSpecifications.isNotBlank()) {
                HorizontalDivider(thickness = 0.6.dp, color = borderColor.copy(alpha = 0.35f))
                DlMiniField(
                    label = stringResource(R.string.vault_rc_specs_legacy_label),
                    value = document.vehicleSpecifications,
                    ink = ink,
                    mutedInk = mutedInk,
                )
            }

            // Notes (hidden until revealed)
            if (document.notes.isNotBlank()) {
                Text(
                    text = if (revealed) document.notes else hiddenText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.6.sp),
                    color = mutedInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HorizontalDivider(thickness = 0.6.dp, color = borderColor.copy(alpha = 0.35f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.vault_vehicle_summary_disclaimer),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                        color = mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.vault_rc_authority),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.sp),
                            color = mutedInk,
                        )
                        Text(
                            text = document.rcAuthority.ifBlank {
                                stringResource(R.string.vault_rc_authority_fallback)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.2.sp),
                            fontWeight = FontWeight.Bold,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleSensitiveField(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp),
            color = Color(0xFF475569),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 8.2.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DrivingLicenceCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        DrivingLicenceSummaryFace(document, formattedNumber, revealed)
        DrivingLicenceNotesFace(document, formattedNumber, revealed)
    }
}

@Composable
private fun DrivingLicenceSummaryFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
) {
    val ink = Color(0xFF0F172A)
    val mutedInk = Color(0xFF475569)
    val borderColor = Color(0xFF475569)
    val skyTop = Color(0xFFFFFFFF)
    val skyMid = Color(0xFFEAF5FC)
    val skyBottom = Color(0xFFC5E3F7)
    val stateCode = document.dlStateCode.trim().uppercase(Locale.ROOT).take(2).ifBlank { "XX" }
    val holderName = document.holderName.takeIf(String::isNotBlank)
        ?: stringResource(R.string.vault_holder_name_fallback)
    val hiddenText = stringResource(R.string.vault_private_value_hidden)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = skyMid,
        shadowElevation = 3.dp,
        border = BorderStroke(1.2.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 216.dp)
                .background(
                    Brush.verticalGradient(colors = listOf(skyTop, skyMid, skyBottom)),
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Header: Sample Emblem | Title + Issued by | State Code Circle | Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SampleEmblemBadge(color = ink, sizeDp = 28)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = stringResource(R.string.vault_dl_title_summary),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (document.secondaryLabel.isNotBlank()) {
                        Text(
                            text = stringResource(
                                R.string.vault_dl_issued_by,
                                document.secondaryLabel,
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = mutedInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(Color(0xFFF59E0B), CircleShape)
                        .border(1.dp, Color(0xFF92400E), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stateCode,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF1E293B),
                    )
                }
            }

            // Body: Left Details | Right Sample Photo + Holder Signature
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formattedNumber.ifBlank { "••••••••0000" },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.7.sp,
                                fontSize = 12.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        NonOfficialDocumentBadge(R.string.vault_not_official_licence)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DlMiniField(
                            label = stringResource(R.string.vault_dl_issue_date),
                            value = document.dateOfIssue.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(1f),
                        )
                        DlMiniField(
                            label = stringResource(R.string.vault_dl_validity_nt),
                            value = document.expiryDate.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(1f),
                        )
                        DlMiniField(
                            label = stringResource(R.string.vault_dl_validity_tr),
                            value = document.dlValidityTr.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Text(
                        text = "Name: $holderName",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.5.sp),
                        fontWeight = FontWeight.Bold,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DlMiniField(
                            label = "DOB",
                            value = document.issueOrDob.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(1.1f),
                        )
                        DlMiniField(
                            label = stringResource(R.string.vault_dl_blood_group),
                            value = document.dlBloodGroup.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(0.9f),
                        )
                        DlMiniField(
                            label = stringResource(R.string.vault_dl_organ_donor),
                            value = document.dlOrganDonor.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(0.9f),
                        )
                    }

                    if (document.fatherName.isNotBlank()) {
                        Text(
                            text = "${stringResource(R.string.vault_dl_relation)}: ${document.fatherName}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.2.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    HscSamplePhotoBox(borderColor = borderColor, inkColor = mutedInk)
                    DlMiniSignature(
                        label = stringResource(R.string.vault_dl_holder_sig),
                        ink = ink,
                        mutedInk = mutedInk,
                        alt = false,
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                HorizontalDivider(thickness = 0.6.dp, color = borderColor.copy(alpha = 0.35f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${stringResource(R.string.vault_dl_address)}:",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                            fontWeight = FontWeight.Bold,
                            color = mutedInk,
                        )
                        Text(
                            text = when {
                                document.address.isBlank() -> "—"
                                !revealed -> hiddenText
                                else -> document.address
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.sp,
                                lineHeight = 10.sp,
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = ink,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (document.dlFirstIssueDate.isNotBlank()) {
                        Text(
                            text = stringResource(
                                R.string.vault_dl_first_issue,
                                document.dlFirstIssueDate,
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = mutedInk,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.vault_driving_summary_disclaimer),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.2.sp),
                    color = Color(0xFF9A3412),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DrivingLicenceNotesFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
) {
    val ink = Color(0xFF0F172A)
    val mutedInk = Color(0xFF475569)
    val borderColor = Color(0xFF475569)
    val tableHeaderBg = Color(0xFFD5E9F7)
    val skyTop = Color(0xFFFFFFFF)
    val skyMid = Color(0xFFEAF5FC)
    val skyBottom = Color(0xFFC5E3F7)
    val classes = remember(document.dlClassesText) {
        VaultDocumentFormatter.parseDlClasses(document.dlClassesText)
    }
    val hiddenText = stringResource(R.string.vault_private_value_hidden)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = skyMid,
        shadowElevation = 3.dp,
        border = BorderStroke(1.2.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 224.dp)
                .background(
                    Brush.verticalGradient(colors = listOf(skyTop, skyMid, skyBottom)),
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${stringResource(R.string.vault_dl_no_prefix)} ${
                        formattedNumber.ifBlank { "••••••••0000" }
                    }",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                NonOfficialDocumentBadge(R.string.vault_not_official_licence)
            }

            // QR + ADPVEH / Hazardous / Hill row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SampleQrBox(borderColor = borderColor, inkColor = mutedInk)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DlMiniField(
                        label = stringResource(R.string.vault_dl_adpveh),
                        value = document.dlAdpvehNo.ifBlank { "—" },
                        ink = ink,
                        mutedInk = mutedInk,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DlMiniField(
                            label = stringResource(R.string.vault_dl_hazardous),
                            value = document.dlHazardousValidity.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(1f),
                        )
                        DlMiniField(
                            label = stringResource(R.string.vault_dl_hill),
                            value = document.dlHillValidity.ifBlank { "—" },
                            ink = ink,
                            mutedInk = mutedInk,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Vehicle Classes Table
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.8.dp, borderColor.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    .clip(RoundedCornerShape(4.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tableHeaderBg)
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DlTableHeader(stringResource(R.string.vault_dl_col_code), ink, Modifier.weight(0.95f))
                    DlTableHeader(stringResource(R.string.vault_dl_col_issued_by), ink, Modifier.weight(0.8f))
                    DlTableHeader(stringResource(R.string.vault_dl_col_date), ink, Modifier.weight(1.05f))
                    DlTableHeader(stringResource(R.string.vault_dl_col_cat), ink, Modifier.weight(0.55f))
                    DlTableHeader(stringResource(R.string.vault_dl_col_badge), ink, Modifier.weight(0.75f))
                    DlTableHeader(stringResource(R.string.vault_dl_col_badge_date), ink, Modifier.weight(0.9f))
                    DlTableHeader(stringResource(R.string.vault_dl_col_badge_by), ink, Modifier.weight(0.65f))
                }

                if (classes.isEmpty()) {
                    Text(
                        text = document.networkOrVariant.ifBlank {
                            stringResource(R.string.vault_dl_empty_classes)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.2.sp),
                        color = mutedInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xAAFFFFFF))
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                    )
                } else {
                    classes.forEachIndexed { index, row ->
                        if (index > 0) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = borderColor.copy(alpha = 0.35f),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xAAFFFFFF))
                                .padding(horizontal = 4.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DlTableCell(row.code, ink, Modifier.weight(0.95f), bold = true)
                            DlTableCell(row.issuedBy, ink, Modifier.weight(0.8f))
                            DlTableCell(row.dateOfIssue, ink, Modifier.weight(1.05f))
                            DlTableCell(row.category, ink, Modifier.weight(0.55f))
                            DlTableCell(row.badgeNumber, ink, Modifier.weight(0.75f))
                            DlTableCell(row.badgeDate, ink, Modifier.weight(0.9f))
                            DlTableCell(row.badgeIssuedBy, ink, Modifier.weight(0.65f))
                        }
                    }
                }
            }

            // Bottom row: Emergency contact | Sample Authority signature
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                DlMiniField(
                    label = stringResource(R.string.vault_dl_emergency_contact),
                    value = when {
                        document.dlEmergencyContact.isBlank() -> "—"
                        !revealed -> hiddenText
                        else -> document.dlEmergencyContact
                    },
                    ink = ink,
                    mutedInk = mutedInk,
                    modifier = Modifier.weight(1f),
                )
                Column(horizontalAlignment = Alignment.End) {
                    DlMiniSignature(
                        label = stringResource(R.string.vault_dl_authority_sig),
                        ink = ink,
                        mutedInk = mutedInk,
                        alt = true,
                    )
                    if (document.secondaryLabel.isNotBlank()) {
                        Text(
                            text = document.secondaryLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp),
                            color = mutedInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.vault_driving_summary_disclaimer),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.2.sp),
                color = Color(0xFF9A3412),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DlMiniField(
    label: String,
    value: String,
    ink: Color,
    mutedInk: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(0.5.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.5.sp, lineHeight = 8.sp),
            color = mutedInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.8.sp, lineHeight = 9.5.sp),
            fontWeight = FontWeight.Bold,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DlTableHeader(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.sp, lineHeight = 7.5.sp),
        fontWeight = FontWeight.Bold,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun DlTableCell(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
) {
    Text(
        text = text.ifBlank { "—" },
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.2.sp, lineHeight = 7.5.sp),
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun DlMiniSignature(
    label: String,
    ink: Color,
    mutedInk: Color,
    alt: Boolean,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(68.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp),
        ) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                if (alt) {
                    moveTo(w * 0.1f, h * 0.72f)
                    cubicTo(w * 0.25f, h * 0.12f, w * 0.45f, h * 0.88f, w * 0.62f, h * 0.34f)
                    cubicTo(w * 0.72f, h * 0.18f, w * 0.8f, h * 0.68f, w * 0.9f, h * 0.46f)
                } else {
                    moveTo(w * 0.12f, h * 0.65f)
                    cubicTo(w * 0.28f, h * 0.2f, w * 0.4f, h * 0.82f, w * 0.56f, h * 0.4f)
                    cubicTo(w * 0.68f, h * 0.25f, w * 0.76f, h * 0.66f, w * 0.88f, h * 0.52f)
                }
            }
            drawPath(
                path = path,
                color = ink.copy(alpha = 0.48f),
                style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
            )
            drawLine(
                color = mutedInk.copy(alpha = 0.5f),
                start = Offset(w * 0.04f, h * 0.9f),
                end = Offset(w * 0.96f, h * 0.9f),
                strokeWidth = 0.7.dp.toPx(),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 5.4.sp, lineHeight = 6.5.sp),
            fontWeight = FontWeight.Bold,
            color = mutedInk,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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

@Composable
private fun BirthCertificateCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val paperBg = Color(0xFFFDFEFB)
    val headerTint = Color(0xFFF1F5FA)
    val frameColor = Color(0xFF334155)
    val innerFrameColor = Color(0xFFBFD0E2)
    val hairlineColor = Color(0xFFD5DFEA)
    val inkPrimary = Color(0xFF0F172A)
    val inkSecondary = Color(0xFF475569)
    val accentBlue = Color(0xFF1E3A8A)
    val sealInk = Color(0xFF6B5B7B)
    val hiddenText = stringResource(R.string.vault_private_value_hidden)

    val formattedMotherUid = VaultDocumentFormatter.formatNumber(
        type = VaultDocumentType.AADHAAR,
        rawNumber = document.motherUid,
        revealed = revealed,
    )
    val formattedFatherUid = VaultDocumentFormatter.formatNumber(
        type = VaultDocumentType.AADHAAR,
        rawNumber = document.fatherUid,
        revealed = revealed,
    )
    val dobDisplay = listOf(
        document.issueOrDob.trim(),
        document.birthDateWords.trim(),
    ).filter(String::isNotEmpty).joinToString("\n").ifBlank { "—" }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = paperBg,
        border = BorderStroke(1.4.dp, frameColor),
        shadowElevation = 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp)
                .border(0.9.dp, innerFrameColor, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Header band with subtle pale blue tint
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerTint, RoundedCornerShape(6.dp))
                        .border(0.6.dp, hairlineColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        SampleEmblemBadge(color = inkSecondary, sizeDp = 34)
                        SampleEmblemBadge(color = accentBlue, sizeDp = 38)
                        SampleTagBox(borderColor = accentBlue, textColor = accentBlue)
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.vault_birth_header_ta),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = accentBlue,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.vault_birth_header_en),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 9.5.sp,
                                letterSpacing = 0.55.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = accentBlue,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = document.birthIssuingOffice.ifBlank {
                                stringResource(R.string.vault_birth_sub_header)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            fontWeight = if (document.birthIssuingOffice.isNotBlank()) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                            color = inkSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        NonOfficialDocumentBadge(R.string.vault_not_official_birth_certificate)
                    }
                }

                // Document Title
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = stringResource(R.string.vault_birth_title_ta),
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp),
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.vault_birth_title_en),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 10.5.sp,
                            letterSpacing = 0.75.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = accentBlue,
                        textAlign = TextAlign.Center,
                    )
                }

                // Non-official bilingual intro note
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(1.5.dp),
                ) {
                    Text(
                        text = stringResource(R.string.vault_birth_intro_ta),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 7.8.sp,
                            lineHeight = 11.sp,
                        ),
                        color = inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.vault_birth_intro_en),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 7.5.sp,
                            lineHeight = 10.sp,
                        ),
                        color = inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                HorizontalDivider(thickness = 0.75.dp, color = innerFrameColor)

                // Identity row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BirthCertificateFieldCell(
                        label = stringResource(R.string.vault_birth_label_name),
                        value = document.holderName.ifBlank { "—" },
                        labelColor = accentBlue,
                        valueColor = inkPrimary,
                        modifier = Modifier.weight(1.25f),
                    )
                    BirthCertificateFieldCell(
                        label = stringResource(R.string.vault_birth_label_sex),
                        value = document.networkOrVariant.ifBlank { "—" },
                        labelColor = accentBlue,
                        valueColor = inkPrimary,
                        modifier = Modifier.weight(0.85f),
                    )
                }

                HorizontalDivider(thickness = 0.5.dp, color = hairlineColor)

                // Birth details row (DOB + words | Place)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BirthCertificateFieldCell(
                        label = stringResource(R.string.vault_birth_label_dob),
                        value = dobDisplay,
                        labelColor = accentBlue,
                        valueColor = inkPrimary,
                        modifier = Modifier.weight(1.1f),
                    )
                    BirthCertificateFieldCell(
                        label = stringResource(R.string.vault_birth_label_place),
                        value = document.secondaryLabel.ifBlank { "—" },
                        labelColor = accentBlue,
                        valueColor = inkPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }

                HorizontalDivider(thickness = 0.5.dp, color = hairlineColor)

                // Parents row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BirthCertificateFieldCell(
                        label = stringResource(R.string.vault_birth_label_mother),
                        value = document.motherName.ifBlank { "—" },
                        labelColor = accentBlue,
                        valueColor = inkPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    BirthCertificateFieldCell(
                        label = stringResource(R.string.vault_birth_label_father),
                        value = document.fatherName.ifBlank { "—" },
                        labelColor = accentBlue,
                        valueColor = inkPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Parent UIDs row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BirthCertificateFieldCell(
                        label = stringResource(R.string.vault_birth_label_mother_uid),
                        value = formattedMotherUid.ifBlank { "—" },
                        labelColor = inkSecondary,
                        valueColor = inkPrimary,
                        monospace = true,
                        modifier = Modifier.weight(1f),
                    )
                    BirthCertificateFieldCell(
                        label = stringResource(R.string.vault_birth_label_father_uid),
                        value = formattedFatherUid.ifBlank { "—" },
                        labelColor = inkSecondary,
                        valueColor = inkPrimary,
                        monospace = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                HorizontalDivider(thickness = 0.5.dp, color = hairlineColor)

                // Addresses row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BirthCertificateFieldCell(
                        label = stringResource(R.string.vault_birth_label_address_birth),
                        value = when {
                            document.address.isBlank() -> "—"
                            !revealed -> hiddenText
                            else -> document.address
                        },
                        labelColor = accentBlue,
                        valueColor = inkPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    BirthCertificateFieldCell(
                        label = stringResource(R.string.vault_birth_label_address_perm),
                        value = when {
                            document.permanentAddress.isBlank() -> "—"
                            !revealed -> hiddenText
                            else -> document.permanentAddress
                        },
                        labelColor = accentBlue,
                        valueColor = inkPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }

                HorizontalDivider(thickness = 0.75.dp, color = innerFrameColor)

                // Registration row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BirthCertificateFieldCell(
                        label = stringResource(R.string.vault_birth_label_reg_no),
                        value = formattedNumber.ifBlank { "—" },
                        labelColor = accentBlue,
                        valueColor = inkPrimary,
                        monospace = true,
                        modifier = Modifier.weight(1.1f),
                    )
                    BirthCertificateFieldCell(
                        label = stringResource(R.string.vault_birth_label_reg_date),
                        value = document.expiryDate.ifBlank { "—" },
                        labelColor = accentBlue,
                        valueColor = inkPrimary,
                        modifier = Modifier.weight(0.9f),
                    )
                }

                // Bottom section: Remarks + Date of Issue + Sample QR | Sample Seal | Sample Signature
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(
                        modifier = Modifier.weight(1.05f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        BirthCertificateFieldCell(
                            label = stringResource(R.string.vault_birth_label_remarks),
                            value = document.notes.ifBlank { "—" },
                            labelColor = inkSecondary,
                            valueColor = inkPrimary,
                        )
                        BirthCertificateFieldCell(
                            label = stringResource(R.string.vault_birth_label_issue_date),
                            value = document.dateOfIssue.ifBlank { "—" },
                            labelColor = inkSecondary,
                            valueColor = inkPrimary,
                        )
                        SampleQrBox(borderColor = frameColor, inkColor = inkSecondary)
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.95f)
                            .padding(bottom = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SampleSealStamp(
                            dateLabel = document.dateOfIssue.ifBlank { "--/--/----" },
                            color = sealInk,
                        )
                    }

                    SampleSignatureArea(
                        inkColor = inkPrimary,
                        secondaryColor = accentBlue,
                        modifier = Modifier.weight(1.1f),
                    )
                }

                HorizontalDivider(thickness = 0.75.dp, color = innerFrameColor)

                Text(
                    text = stringResource(R.string.vault_birth_certificate_disclaimer),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF9A3412),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun BirthCertificateFieldCell(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier,
    monospace: Boolean = false,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 7.5.sp,
                lineHeight = 10.sp,
            ),
            fontWeight = FontWeight.SemiBold,
            color = labelColor,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 9.5.sp,
                lineHeight = 12.5.sp,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            ),
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
    }
}

@Composable
private fun SampleEmblemBadge(
    color: Color,
    sizeDp: Int = 38,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier.size(sizeDp.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 1.5.dp.toPx())
                val radius = size.minDimension / 2f - 2.dp.toPx()
                drawCircle(
                    color = color.copy(alpha = 0.65f),
                    radius = radius,
                    style = stroke,
                )
                drawCircle(
                    color = color.copy(alpha = 0.35f),
                    radius = radius * 0.72f,
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)),
                    ),
                )
                val cx = size.width / 2f
                val cy = size.height / 2f
                val d = radius * 0.36f
                val diamond = Path().apply {
                    moveTo(cx, cy - d)
                    lineTo(cx + d, cy)
                    lineTo(cx, cy + d)
                    lineTo(cx - d, cy)
                    close()
                }
                drawPath(diamond, color = color.copy(alpha = 0.55f), style = stroke)
            }
        }
        Text(
            text = stringResource(R.string.vault_birth_sample_emblem),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 6.sp,
                lineHeight = 7.sp,
                letterSpacing = 0.4.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = color.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SampleTagBox(
    borderColor: Color,
    textColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = Color(0xFFF1F5F9),
        border = BorderStroke(
            width = 1.dp,
            color = borderColor.copy(alpha = 0.6f),
        ),
    ) {
        Text(
            text = stringResource(R.string.vault_birth_sample_tag),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 6.5.sp,
                lineHeight = 8.sp,
                letterSpacing = 0.4.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = textColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun SampleQrBox(
    borderColor: Color,
    inkColor: Color,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .border(1.dp, borderColor.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .background(Color(0xFFF8FAFC), RoundedCornerShape(4.dp))
                .padding(5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cell = size.width / 7f
                val pattern = listOf(
                    0 to 0, 1 to 0, 2 to 0, 4 to 0, 6 to 0,
                    0 to 1, 2 to 1, 5 to 1,
                    0 to 2, 1 to 2, 2 to 2, 4 to 2, 6 to 2,
                    3 to 3, 5 to 3,
                    0 to 4, 2 to 4, 4 to 4, 6 to 4,
                    1 to 5, 3 to 5, 5 to 5,
                    0 to 6, 2 to 6, 4 to 6, 6 to 6,
                )
                pattern.forEach { pair ->
                    drawRect(
                        color = inkColor.copy(alpha = 0.25f),
                        topLeft = Offset(pair.first * cell, pair.second * cell),
                        size = Size(cell * 0.85f, cell * 0.85f),
                    )
                }
            }
            Text(
                text = "SAMPLE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 6.5.sp,
                    letterSpacing = 0.4.sp,
                ),
                fontWeight = FontWeight.ExtraBold,
                color = inkColor,
                modifier = Modifier
                    .background(Color(0xE6FFFFFF), RoundedCornerShape(2.dp))
                    .padding(horizontal = 3.dp, vertical = 1.dp),
            )
        }
        Text(
            text = stringResource(R.string.vault_birth_sample_qr),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 6.5.sp,
                letterSpacing = 0.3.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = inkColor,
        )
    }
}

@Composable
private fun SampleSealStamp(
    dateLabel: String,
    color: Color,
) {
    Box(
        modifier = Modifier.size(68.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val outer = size.minDimension / 2f - 2.dp.toPx()
            drawCircle(
                color = color.copy(alpha = 0.55f),
                radius = outer,
                style = Stroke(
                    width = 1.4.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)),
                ),
            )
            drawCircle(
                color = color.copy(alpha = 0.4f),
                radius = outer * 0.78f,
                style = Stroke(width = 0.9.dp.toPx()),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = stringResource(R.string.vault_birth_sample_seal),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 6.5.sp,
                    lineHeight = 7.5.sp,
                    letterSpacing = 0.4.sp,
                ),
                fontWeight = FontWeight.ExtraBold,
                color = color,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.vault_birth_seal_date_placeholder, dateLabel),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 5.5.sp,
                    lineHeight = 6.5.sp,
                ),
                color = color.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SampleSignatureArea(
    inkColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp),
        ) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                moveTo(w * 0.12f, h * 0.72f)
                cubicTo(w * 0.25f, h * 0.18f, w * 0.36f, h * 0.82f, w * 0.48f, h * 0.42f)
                cubicTo(w * 0.56f, h * 0.15f, w * 0.68f, h * 0.76f, w * 0.86f, h * 0.54f)
            }
            drawPath(
                path = path,
                color = inkColor.copy(alpha = 0.45f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
            )
            drawLine(
                color = secondaryColor.copy(alpha = 0.5f),
                start = Offset(w * 0.08f, h * 0.86f),
                end = Offset(w * 0.92f, h * 0.86f),
                strokeWidth = 0.9.dp.toPx(),
            )
        }
        Text(
            text = stringResource(R.string.vault_birth_sample_signature),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 6.5.sp,
                letterSpacing = 0.4.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = secondaryColor,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.vault_birth_issuing_authority),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 6.5.sp,
                lineHeight = 8.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = inkColor,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.vault_birth_placeholder_only),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 6.sp,
                lineHeight = 7.5.sp,
            ),
            color = secondaryColor,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HscMarksheetCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val outerRose = Color(0xFFB85C75)
    val softRoseBg = Color(0xFFF6E6EC)
    val tableHeaderBg = Color(0xFFD995A8)
    val borderTint = Color(0xFF8C5365)
    val mintTop = Color(0xFFECF4E8)
    val paperMid = Color(0xFFFAFBF7)
    val blushBottom = Color(0xFFF8EEF2)
    val inkPrimary = Color(0xFF1E293B)
    val inkSecondary = Color(0xFF475569)
    val accentMaroon = Color(0xFF7F1D3A)
    val hiddenShort = stringResource(R.string.vault_hsc_hidden_short)
    val subjects = remember(document.hscSubjectsText) {
        VaultDocumentFormatter.parseHscSubjects(document.hscSubjectsText)
    }
    val serialDisplay = when {
        document.hscSerialNumber.isBlank() -> "SAMPLE"
        !revealed -> "••••" + document.hscSerialNumber.trim().takeLast(3)
        else -> document.hscSerialNumber.trim()
    }
    val dobDisplay = when {
        document.hscDateOfBirth.isBlank() -> "—"
        !revealed -> hiddenShort
        else -> document.hscDateOfBirth.trim()
    }
    val tmrDisplay = when {
        document.hscTmrCodeDate.isBlank() -> "—"
        !revealed -> hiddenShort
        else -> document.hscTmrCodeDate.trim()
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = paperMid,
        border = BorderStroke(3.dp, outerRose.copy(alpha = 0.72f)),
        shadowElevation = 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(mintTop, paperMid, paperMid, blushBottom),
                    ),
                )
                .padding(5.dp)
                .border(1.dp, borderTint.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                // Top row: Sample Photo | Sample Emblem + Sl. No. | Sample QR
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    HscSamplePhotoBox(
                        borderColor = borderTint,
                        inkColor = inkSecondary,
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        SampleEmblemBadge(color = accentMaroon, sizeDp = 36)
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = Color(0xFFFDF2F4),
                            border = BorderStroke(0.75.dp, borderTint.copy(alpha = 0.5f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.vault_hsc_sl_no_label),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 5.5.sp,
                                        lineHeight = 6.5.sp,
                                    ),
                                    color = inkSecondary,
                                    textAlign = TextAlign.End,
                                )
                                Text(
                                    text = serialDisplay,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = inkPrimary,
                                )
                            }
                        }
                    }

                    SampleQrBox(borderColor = borderTint, inkColor = inkSecondary)
                }

                // Bilingual Header & Title
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = stringResource(R.string.vault_hsc_header_ta),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = accentMaroon,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.vault_hsc_header_en),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.sp,
                            letterSpacing = 0.5.sp,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = accentMaroon,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.vault_hsc_title_ta),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.vault_hsc_title_en),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 11.5.sp,
                            letterSpacing = 0.5.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = accentMaroon,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.vault_hsc_stream),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.vault_hsc_sub_header),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                        color = inkSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(2.dp))
                    NonOfficialDocumentBadge(R.string.vault_not_official_hsc)
                }

                // Candidate & Exam Session summary line
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0x88FFFFFF),
                    border = BorderStroke(0.6.dp, borderTint.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${stringResource(R.string.vault_hsc_candidate_prefix)} ${
                                    document.holderName.ifBlank { "—" }
                                }",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1.3f),
                            )
                            Text(
                                text = "${stringResource(R.string.vault_hsc_session_prefix)} ${
                                    document.issueOrDob.ifBlank { "—" }
                                }",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                fontWeight = FontWeight.Bold,
                                color = inkPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.9f),
                            )
                        }
                        Text(
                            text = stringResource(R.string.vault_hsc_intro_ta),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 7.sp,
                                lineHeight = 9.5.sp,
                            ),
                            color = inkSecondary,
                        )
                        Text(
                            text = stringResource(R.string.vault_hsc_intro_en),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 7.sp,
                                lineHeight = 9.sp,
                            ),
                            color = inkSecondary,
                        )
                    }
                }

                // Marks Table with faint centered Sample Seal watermark
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.9.dp, borderTint.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                        .clip(RoundedCornerShape(4.dp)),
                ) {
                    // Header bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tableHeaderBg.copy(alpha = 0.62f))
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.vault_hsc_col_subject),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.6.sp,
                                lineHeight = 9.2.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = accentMaroon,
                            modifier = Modifier.weight(1.35f),
                        )
                        Text(
                            text = stringResource(R.string.vault_hsc_col_theory),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.sp,
                                lineHeight = 8.4.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = accentMaroon,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(0.6f),
                        )
                        Text(
                            text = stringResource(R.string.vault_hsc_col_practical),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.sp,
                                lineHeight = 8.4.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = accentMaroon,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(0.55f),
                        )
                        Text(
                            text = stringResource(R.string.vault_hsc_col_marks),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.4.sp,
                                lineHeight = 8.8.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = accentMaroon,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1.75f),
                        )
                    }

                    // Rows + watermark overlay
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0x99FFFFFF)),
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(modifier = Modifier.size(66.dp)) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val r = size.minDimension / 2f - 2.dp.toPx()
                                    drawCircle(
                                        color = outerRose.copy(alpha = 0.22f),
                                        radius = r,
                                        style = Stroke(
                                            width = 1.4.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)),
                                        ),
                                    )
                                    drawCircle(
                                        color = outerRose.copy(alpha = 0.16f),
                                        radius = r * 0.74f,
                                        style = Stroke(width = 0.8.dp.toPx()),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.vault_birth_sample_seal),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 6.sp,
                                        lineHeight = 7.sp,
                                        letterSpacing = 0.4.sp,
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = outerRose.copy(alpha = 0.34f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (subjects.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.vault_hsc_empty_subjects),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 8.6.sp,
                                        lineHeight = 11.5.sp,
                                    ),
                                    color = inkSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 16.dp),
                                )
                            } else {
                                subjects.forEachIndexed { index, row ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = borderTint.copy(alpha = 0.25f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = row.subject,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.6.sp,
                                                lineHeight = 10.5.sp,
                                            ),
                                            fontWeight = FontWeight.SemiBold,
                                            color = inkPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1.35f),
                                        )
                                        Text(
                                            text = row.theory.ifBlank { "—" },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.4.sp,
                                                fontFamily = FontFamily.Monospace,
                                            ),
                                            color = inkPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.weight(0.6f),
                                        )
                                        Text(
                                            text = row.practical.ifBlank { "—" },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.4.sp,
                                                fontFamily = FontFamily.Monospace,
                                            ),
                                            color = inkPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.weight(0.55f),
                                        )
                                        Row(
                                            modifier = Modifier.weight(1.75f),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = row.total.ifBlank { "—" },
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 8.6.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                ),
                                                fontWeight = FontWeight.Bold,
                                                color = inkPrimary,
                                            )
                                            Text(
                                                text = row.words,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 7.sp,
                                                ),
                                                color = inkSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (row.result.isNotBlank()) {
                                                Text(
                                                    text = "(${row.result})",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 7.5.sp,
                                                    ),
                                                    fontWeight = FontWeight.Bold,
                                                    color = accentMaroon,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Total Marks row
                    HorizontalDivider(thickness = 0.8.dp, color = borderTint.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(softRoseBg.copy(alpha = 0.7f))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.vault_hsc_label_total),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 6.5.sp,
                                lineHeight = 8.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = accentMaroon,
                            modifier = Modifier.weight(1.35f),
                        )
                        Row(
                            modifier = Modifier.weight(2.9f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = document.hscTotalMarks.ifBlank { "—" },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = inkPrimary,
                            )
                            Text(
                                text = document.hscTotalMarksWords,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 6.8.sp,
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (document.hscResult.isNotBlank()) {
                                Text(
                                    text = "(${document.hscResult})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 7.5.sp,
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentMaroon,
                                )
                            }
                        }
                    }

                    // Details grid matching reference rows
                    HorizontalDivider(thickness = 0.8.dp, color = borderTint.copy(alpha = 0.55f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xBBFFFFFF))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HscDetailCell(
                            label = stringResource(R.string.vault_hsc_label_dob),
                            value = dobDisplay,
                            labelColor = accentMaroon,
                            valueColor = inkPrimary,
                            monospace = revealed && document.hscDateOfBirth.isNotBlank(),
                            modifier = Modifier.weight(0.95f),
                        )
                        HscDetailCell(
                            label = stringResource(R.string.vault_hsc_label_reg_no),
                            value = formattedNumber.ifBlank { "—" },
                            labelColor = accentMaroon,
                            valueColor = inkPrimary,
                            monospace = true,
                            modifier = Modifier.weight(1f),
                        )
                        HscDetailCell(
                            label = stringResource(R.string.vault_hsc_label_tmr),
                            value = tmrDisplay,
                            labelColor = accentMaroon,
                            valueColor = inkPrimary,
                            monospace = revealed && document.hscTmrCodeDate.isNotBlank(),
                            modifier = Modifier.weight(1.25f),
                        )
                    }

                    HorizontalDivider(thickness = 0.6.dp, color = borderTint.copy(alpha = 0.4f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xBBFFFFFF))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HscDetailCell(
                            label = stringResource(R.string.vault_hsc_label_medium),
                            value = document.hscMedium.ifBlank { "—" },
                            labelColor = accentMaroon,
                            valueColor = inkPrimary,
                            modifier = Modifier.weight(1.5f),
                        )
                        HscDetailCell(
                            label = stringResource(R.string.vault_hsc_label_group),
                            value = document.hscGroupCode.ifBlank { "—" },
                            labelColor = accentMaroon,
                            valueColor = inkPrimary,
                            monospace = true,
                            modifier = Modifier.weight(0.9f),
                        )
                    }

                    HorizontalDivider(thickness = 0.6.dp, color = borderTint.copy(alpha = 0.4f))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xBBFFFFFF))
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                    ) {
                        HscDetailCell(
                            label = stringResource(R.string.vault_hsc_label_school),
                            value = document.secondaryLabel.ifBlank { "—" },
                            labelColor = accentMaroon,
                            valueColor = inkPrimary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // Wide non-scannable Sample Barcode placeholder
                HscSampleBarcodeBox(
                    borderColor = borderTint,
                    inkColor = inkSecondary,
                )

                // Footer strip: Sample Candidate Signature | Sample Authority Signature
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(softRoseBg.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    HscSignatureBlock(
                        tamilLabel = stringResource(R.string.vault_hsc_candidate_sig_ta),
                        englishLabel = stringResource(R.string.vault_hsc_candidate_sig_en),
                        inkColor = inkPrimary,
                        secondaryColor = accentMaroon,
                        modifier = Modifier.weight(1f),
                        waveAlt = false,
                    )
                    Spacer(Modifier.width(14.dp))
                    HscSignatureBlock(
                        tamilLabel = stringResource(R.string.vault_hsc_authority_sig_ta),
                        englishLabel = stringResource(R.string.vault_hsc_authority_sig_en),
                        inkColor = inkPrimary,
                        secondaryColor = accentMaroon,
                        modifier = Modifier.weight(1f),
                        waveAlt = true,
                    )
                }

                Text(
                    text = stringResource(R.string.vault_hsc_disclaimer),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF9A3412),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun HscSamplePhotoBox(
    borderColor: Color,
    inkColor: Color,
) {
    Column(
        modifier = Modifier
            .width(48.dp)
            .border(0.9.dp, borderColor.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
            .background(Color(0xFFF1F5F9), RoundedCornerShape(4.dp))
            .padding(vertical = 5.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Person,
            contentDescription = null,
            tint = inkColor.copy(alpha = 0.45f),
            modifier = Modifier.size(26.dp),
        )
        Text(
            text = stringResource(R.string.vault_hsc_sample_photo),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 6.sp,
                lineHeight = 7.sp,
                letterSpacing = 0.3.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = inkColor.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HscDetailCell(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier,
    monospace: Boolean = false,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 6.sp,
                lineHeight = 7.5.sp,
            ),
            fontWeight = FontWeight.SemiBold,
            color = labelColor,
            textAlign = TextAlign.Center,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.sp,
                lineHeight = 10.sp,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            ),
            fontWeight = FontWeight.Bold,
            color = valueColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HscSampleBarcodeBox(
    borderColor: Color,
    inkColor: Color,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .height(32.dp)
            .border(0.8.dp, borderColor.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
            .background(Color(0xFFFDFDFD), RoundedCornerShape(3.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val weights = floatArrayOf(
                2f, 1f, 3f, 1f, 1f, 2f, 1f, 3f, 2f, 1f,
                1f, 2f, 3f, 1f, 2f, 1f, 1f, 3f, 1f, 2f,
                1f, 1f, 2f, 3f, 1f, 2f, 1f, 1f, 2f, 1f,
            )
            val total = weights.sum()
            val unitWidth = size.width / total
            var cursor = 0f
            for (idx in weights.indices) {
                val barW = weights[idx] * unitWidth
                if (idx % 2 == 0) {
                    drawRect(
                        color = inkColor.copy(alpha = 0.28f),
                        topLeft = Offset(cursor, 0f),
                        size = Size((barW * 0.85f).coerceAtLeast(1f), size.height),
                    )
                }
                cursor += barW
            }
        }
        Text(
            text = stringResource(R.string.vault_hsc_sample_barcode),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 7.sp,
                letterSpacing = 0.6.sp,
            ),
            fontWeight = FontWeight.ExtraBold,
            color = inkColor,
            modifier = Modifier
                .background(Color(0xECFFFFFF), RoundedCornerShape(2.dp))
                .padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun HscSignatureBlock(
    tamilLabel: String,
    englishLabel: String,
    inkColor: Color,
    secondaryColor: Color,
    waveAlt: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
        ) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                if (waveAlt) {
                    moveTo(w * 0.14f, h * 0.68f)
                    cubicTo(w * 0.28f, h * 0.14f, w * 0.42f, h * 0.86f, w * 0.56f, h * 0.36f)
                    cubicTo(w * 0.66f, h * 0.16f, w * 0.74f, h * 0.72f, w * 0.88f, h * 0.48f)
                } else {
                    moveTo(w * 0.16f, h * 0.62f)
                    cubicTo(w * 0.26f, h * 0.26f, w * 0.38f, h * 0.78f, w * 0.52f, h * 0.44f)
                    cubicTo(w * 0.64f, h * 0.28f, w * 0.72f, h * 0.68f, w * 0.84f, h * 0.56f)
                }
            }
            drawPath(
                path = path,
                color = inkColor.copy(alpha = 0.45f),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
            )
            drawLine(
                color = secondaryColor.copy(alpha = 0.45f),
                start = Offset(w * 0.08f, h * 0.88f),
                end = Offset(w * 0.92f, h * 0.88f),
                strokeWidth = 0.8.dp.toPx(),
            )
        }
        Text(
            text = tamilLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 6.5.sp,
                lineHeight = 8.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = secondaryColor,
            textAlign = TextAlign.Center,
        )
        Text(
            text = englishLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 5.8.sp,
                lineHeight = 7.sp,
                letterSpacing = 0.25.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = inkColor,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SslcMarksheetCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val outerBorder = Color(0xFF334155)
    val tableHeaderBg = Color(0xFFDAD5C7)
    val cellBg = Color(0x99FFFFFF)
    val parchmentTop = Color(0xFFF3F2E8)
    val parchmentMid = Color(0xFFFAF9F3)
    val sageBottom = Color(0xFFEBECE2)
    val inkPrimary = Color(0xFF0F172A)
    val inkSecondary = Color(0xFF475569)
    val accentSlate = Color(0xFF1E293B)
    val hiddenShort = stringResource(R.string.vault_hsc_hidden_short)
    val subjects = remember(document.hscSubjectsText) {
        VaultDocumentFormatter.parseHscSubjects(document.hscSubjectsText)
    }
    val serialDisplay = when {
        document.hscSerialNumber.isBlank() -> "SAMPLE"
        !revealed -> "••••" + document.hscSerialNumber.trim().takeLast(3)
        else -> document.hscSerialNumber.trim()
    }
    val dobDisplay = when {
        document.hscDateOfBirth.isBlank() -> "—"
        !revealed -> hiddenShort
        else -> document.hscDateOfBirth.trim()
    }
    val examNoDisplay = when {
        document.sslcExamNo.isBlank() -> "—"
        !revealed -> "••••" + document.sslcExamNo.trim().takeLast(3)
        else -> document.sslcExamNo.trim()
    }
    val tmrDisplay = when {
        document.hscTmrCodeDate.isBlank() -> "—"
        !revealed -> hiddenShort
        else -> document.hscTmrCodeDate.trim()
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = parchmentMid,
        border = BorderStroke(2.dp, outerBorder),
        shadowElevation = 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(parchmentTop, parchmentMid, parchmentMid, sageBottom),
                    ),
                )
                .padding(5.dp)
                .border(0.9.dp, outerBorder.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Top row: Sample Photo | Sample Emblem + Sl. No. SEC | Sample QR
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    HscSamplePhotoBox(
                        borderColor = outerBorder,
                        inkColor = inkSecondary,
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        SampleEmblemBadge(color = accentSlate, sizeDp = 36)
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = Color(0xFFF4F3EE),
                            border = BorderStroke(0.75.dp, outerBorder.copy(alpha = 0.55f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.vault_sslc_sl_no_label),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 5.5.sp,
                                        lineHeight = 6.5.sp,
                                    ),
                                    color = inkSecondary,
                                    textAlign = TextAlign.End,
                                )
                                Text(
                                    text = serialDisplay,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = inkPrimary,
                                )
                            }
                        }
                    }

                    SampleQrBox(borderColor = outerBorder, inkColor = inkSecondary)
                }

                // Bilingual Header & Title
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = stringResource(R.string.vault_hsc_header_ta),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = accentSlate,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.vault_hsc_header_en),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.sp,
                            letterSpacing = 0.5.sp,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = accentSlate,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.vault_sslc_title_ta),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.8.sp),
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.vault_sslc_title_en),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 11.sp,
                            letterSpacing = 0.45.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = accentSlate,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.vault_sslc_standard),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.vault_hsc_sub_header),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                        color = inkSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(2.dp))
                    NonOfficialDocumentBadge(R.string.vault_not_official_sslc)
                }

                // Candidate Name | Session boxed bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.9.dp, outerBorder.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                        .background(cellBg, RoundedCornerShape(3.dp)),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.65f)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.vault_sslc_candidate_label),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = inkSecondary,
                        )
                        Text(
                            text = document.holderName.ifBlank { "—" },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(0.8.dp)
                            .height(34.dp)
                            .background(outerBorder.copy(alpha = 0.55f)),
                    )
                    Column(
                        modifier = Modifier
                            .weight(0.85f)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.vault_sslc_session_label),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = inkSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = document.issueOrDob.ifBlank { "—" },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = inkPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Non-official bilingual intro note
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = stringResource(R.string.vault_hsc_intro_ta),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 7.sp,
                            lineHeight = 9.5.sp,
                        ),
                        color = inkSecondary,
                    )
                    Text(
                        text = stringResource(R.string.vault_hsc_intro_en),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 7.sp,
                            lineHeight = 9.sp,
                        ),
                        color = inkSecondary,
                    )
                }

                // Marks Table (100 max) + Details Grid
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.9.dp, outerBorder.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                        .clip(RoundedCornerShape(4.dp)),
                ) {
                    // Header bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tableHeaderBg.copy(alpha = 0.82f))
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.vault_hsc_col_subject),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.5.sp,
                                lineHeight = 9.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = inkPrimary,
                            modifier = Modifier.weight(1.45f),
                        )
                        Text(
                            text = stringResource(R.string.vault_sslc_col_theory),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 6.8.sp,
                                lineHeight = 8.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = inkPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(0.55f),
                        )
                        Text(
                            text = stringResource(R.string.vault_sslc_col_practical),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 6.8.sp,
                                lineHeight = 8.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = inkPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(0.55f),
                        )
                        Text(
                            text = stringResource(R.string.vault_sslc_col_marks),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.sp,
                                lineHeight = 8.4.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = inkPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1.75f),
                        )
                    }

                    // Subject Rows + faint dashed SAMPLE SEAL watermark
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(cellBg),
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(modifier = Modifier.size(66.dp)) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val r = size.minDimension / 2f - 2.dp.toPx()
                                    drawCircle(
                                        color = outerBorder.copy(alpha = 0.2f),
                                        radius = r,
                                        style = Stroke(
                                            width = 1.3.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)),
                                        ),
                                    )
                                    drawCircle(
                                        color = outerBorder.copy(alpha = 0.14f),
                                        radius = r * 0.74f,
                                        style = Stroke(width = 0.8.dp.toPx()),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.vault_birth_sample_seal),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 6.sp,
                                        lineHeight = 7.sp,
                                        letterSpacing = 0.4.sp,
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = outerBorder.copy(alpha = 0.34f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (subjects.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.vault_hsc_empty_subjects),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 8.6.sp,
                                        lineHeight = 11.5.sp,
                                    ),
                                    color = inkSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 16.dp),
                                )
                            } else {
                                subjects.forEachIndexed { index, row ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = outerBorder.copy(alpha = 0.25f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = row.subject,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.5.sp,
                                                lineHeight = 10.5.sp,
                                            ),
                                            fontWeight = FontWeight.SemiBold,
                                            color = inkPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1.45f),
                                        )
                                        Text(
                                            text = row.theory.ifBlank { "—" },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.3.sp,
                                                fontFamily = FontFamily.Monospace,
                                            ),
                                            color = inkPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.weight(0.55f),
                                        )
                                        Text(
                                            text = row.practical.ifBlank { "—" },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.3.sp,
                                                fontFamily = FontFamily.Monospace,
                                            ),
                                            color = inkPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.weight(0.55f),
                                        )
                                        Row(
                                            modifier = Modifier.weight(1.75f),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = row.total.ifBlank { "—" },
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 8.5.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                ),
                                                fontWeight = FontWeight.Bold,
                                                color = inkPrimary,
                                            )
                                            Text(
                                                text = row.words,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 7.sp,
                                                ),
                                                color = inkSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (row.result.isNotBlank()) {
                                                Text(
                                                    text = "(${row.result})",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 7.5.sp,
                                                    ),
                                                    fontWeight = FontWeight.Bold,
                                                    color = accentSlate,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Total Marks row
                    HorizontalDivider(thickness = 0.8.dp, color = outerBorder.copy(alpha = 0.65f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tableHeaderBg.copy(alpha = 0.45f))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.vault_sslc_label_total),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                            fontWeight = FontWeight.Bold,
                            color = inkPrimary,
                            modifier = Modifier.weight(1.7f),
                        )
                        Row(
                            modifier = Modifier.weight(2.3f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = document.hscTotalMarks.ifBlank { "—" },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = inkPrimary,
                            )
                            Text(
                                text = document.hscTotalMarksWords,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Row 1: DOB | Exam No. | Medium of Instruction
                    HorizontalDivider(thickness = 0.8.dp, color = outerBorder.copy(alpha = 0.55f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(cellBg)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HscDetailCell(
                            label = stringResource(R.string.vault_hsc_label_dob),
                            value = dobDisplay,
                            labelColor = inkSecondary,
                            valueColor = inkPrimary,
                            monospace = revealed && document.hscDateOfBirth.isNotBlank(),
                            modifier = Modifier.weight(1f),
                        )
                        HscDetailCell(
                            label = stringResource(R.string.vault_sslc_label_exam_no),
                            value = examNoDisplay,
                            labelColor = inkSecondary,
                            valueColor = inkPrimary,
                            monospace = true,
                            modifier = Modifier.weight(1f),
                        )
                        HscDetailCell(
                            label = stringResource(R.string.vault_hsc_label_medium),
                            value = document.hscMedium.ifBlank { "—" },
                            labelColor = inkSecondary,
                            valueColor = inkPrimary,
                            modifier = Modifier.weight(1.2f),
                        )
                    }

                    // Row 2: Permanent Register No. | TMR Code No. & Date
                    HorizontalDivider(thickness = 0.6.dp, color = outerBorder.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(cellBg)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HscDetailCell(
                            label = stringResource(R.string.vault_sslc_label_perm_reg_no),
                            value = formattedNumber.ifBlank { "—" },
                            labelColor = inkSecondary,
                            valueColor = inkPrimary,
                            monospace = true,
                            modifier = Modifier.weight(1f),
                        )
                        HscDetailCell(
                            label = stringResource(R.string.vault_sslc_label_tmr),
                            value = tmrDisplay,
                            labelColor = inkSecondary,
                            valueColor = inkPrimary,
                            monospace = revealed && document.hscTmrCodeDate.isNotBlank(),
                            modifier = Modifier.weight(1.1f),
                        )
                    }

                    // Row 3: School Name
                    HorizontalDivider(thickness = 0.6.dp, color = outerBorder.copy(alpha = 0.45f))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(cellBg)
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                    ) {
                        HscDetailCell(
                            label = stringResource(R.string.vault_hsc_label_school),
                            value = document.secondaryLabel.ifBlank { "—" },
                            labelColor = inkSecondary,
                            valueColor = inkPrimary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // Footer strip: Sample Candidate Signature | Sample Authority Signature (no barcode for SSLC)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tableHeaderBg.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    HscSignatureBlock(
                        tamilLabel = stringResource(R.string.vault_hsc_candidate_sig_ta),
                        englishLabel = stringResource(R.string.vault_hsc_candidate_sig_en),
                        inkColor = inkPrimary,
                        secondaryColor = inkSecondary,
                        modifier = Modifier.weight(1f),
                        waveAlt = false,
                    )
                    Spacer(Modifier.width(14.dp))
                    HscSignatureBlock(
                        tamilLabel = stringResource(R.string.vault_hsc_authority_sig_ta),
                        englishLabel = stringResource(R.string.vault_hsc_authority_sig_en),
                        inkColor = inkPrimary,
                        secondaryColor = inkSecondary,
                        modifier = Modifier.weight(1f),
                        waveAlt = true,
                    )
                }

                Text(
                    text = stringResource(R.string.vault_sslc_disclaimer),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF9A3412),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun TransferCertificateCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val paperBg = Color(0xFFFFFEFC)
    val ink = Color(0xFF111827)
    val mutedInk = Color(0xFF374151)
    val subtleInk = Color(0xFF6B7280)
    val borderColor = Color(0xFF334155)
    val hiddenText = stringResource(R.string.vault_private_value_hidden)

    val institutionName = document.secondaryLabel.ifBlank {
        document.title.takeIf { it.isNotBlank() && it != document.type.defaultTitle }
            ?: stringResource(R.string.vault_tc_institution_fallback)
    }.uppercase(Locale.ROOT)
    val admissionDisplay = when {
        document.tcAdmissionNo.isBlank() -> "—"
        !revealed -> VaultDocumentFormatter.formatNumber(
            type = VaultDocumentType.OTHER,
            rawNumber = document.tcAdmissionNo,
            revealed = false,
        )
        else -> document.tcAdmissionNo.trim().uppercase(Locale.ROOT)
    }
    val dobValue = buildString {
        append(document.issueOrDob.ifBlank { "—" })
        if (document.birthDateWords.isNotBlank()) {
            append("\n")
            append(document.birthDateWords.trim().uppercase(Locale.ROOT))
        }
    }
    val communityDisplay = when {
        document.tcNationalityReligionCaste.isBlank() -> "—"
        !revealed -> hiddenText
        else -> document.tcNationalityReligionCaste.trim().uppercase(Locale.ROOT)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = paperBg,
        shadowElevation = 2.dp,
        border = BorderStroke(1.2.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Top bar: Non-official badge (left) + optional institution phone (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NonOfficialDocumentBadge(R.string.vault_not_official_tc)
                if (document.tcInstitutionPhone.isNotBlank()) {
                    Text(
                        text = "${stringResource(R.string.vault_tc_phone_prefix)} : ${document.tcInstitutionPhone.trim()}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = mutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            // Institution letterhead: Sample emblem + institution name, affiliation & address
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SampleEmblemBadge(color = ink, sizeDp = 36)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.5.dp),
                ) {
                    Text(
                        text = institutionName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = FontFamily.Serif,
                            fontSize = 12.5.sp,
                            letterSpacing = 0.4.sp,
                            lineHeight = 15.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = ink,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (document.tcInstitutionSubtitle.isNotBlank()) {
                        Text(
                            text = document.tcInstitutionSubtitle.trim(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.4.sp,
                                lineHeight = 9.5.sp,
                            ),
                            color = mutedInk,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (document.address.isNotBlank()) {
                        Text(
                            text = document.address.trim().uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.2.sp,
                                lineHeight = 9.5.sp,
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = mutedInk,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
            }

            // Boxed TRANSFER CERTIFICATE heading
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .border(1.2.dp, ink, RoundedCornerShape(3.dp))
                        .padding(horizontal = 12.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = stringResource(R.string.vault_tc_heading),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Serif,
                            fontSize = 11.5.sp,
                            letterSpacing = 0.9.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = ink,
                    )
                }
            }

            // T.C. No. (left) | ADMN No. (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${stringResource(R.string.vault_tc_no_label)}  ${
                        formattedNumber.ifBlank { "—" }
                    }",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontSize = 9.5.sp,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${stringResource(R.string.vault_tc_admn_no_label)}  $admissionDisplay",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontSize = 9.5.sp,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            HorizontalDivider(thickness = 0.7.dp, color = borderColor.copy(alpha = 0.4f))

            // Formal 2-column colon-aligned detail rows
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.5.dp),
            ) {
                TcDetailRow(
                    label = stringResource(R.string.vault_tc_lbl_student),
                    value = document.holderName.ifBlank { "—" }.uppercase(Locale.ROOT),
                    ink = ink,
                    mutedInk = mutedInk,
                )
                TcDetailRow(
                    label = stringResource(R.string.vault_tc_lbl_sex),
                    value = document.networkOrVariant.ifBlank { "—" }.uppercase(Locale.ROOT),
                    ink = ink,
                    mutedInk = mutedInk,
                )
                TcDetailRow(
                    label = stringResource(R.string.vault_tc_lbl_parent),
                    value = document.fatherName.ifBlank { "—" }.uppercase(Locale.ROOT),
                    ink = ink,
                    mutedInk = mutedInk,
                )
                TcDetailRow(
                    label = stringResource(R.string.vault_tc_lbl_community),
                    value = communityDisplay,
                    ink = if (revealed && document.tcNationalityReligionCaste.isNotBlank()) ink else subtleInk,
                    mutedInk = mutedInk,
                )
                TcDetailRow(
                    label = stringResource(R.string.vault_tc_lbl_dob),
                    value = dobValue,
                    ink = ink,
                    mutedInk = mutedInk,
                )
                TcDetailRow(
                    label = stringResource(R.string.vault_tc_lbl_admission_date),
                    value = document.tcDateOfAdmission.ifBlank { "—" }.uppercase(Locale.ROOT),
                    ink = ink,
                    mutedInk = mutedInk,
                )
                TcDetailRow(
                    label = stringResource(R.string.vault_tc_lbl_leaving_date),
                    value = document.tcDateOfLeaving.ifBlank { "—" }.uppercase(Locale.ROOT),
                    ink = ink,
                    mutedInk = mutedInk,
                )
                TcDetailRow(
                    label = stringResource(R.string.vault_tc_lbl_class),
                    value = document.tcClassStudying.ifBlank { "—" }.uppercase(Locale.ROOT),
                    ink = ink,
                    mutedInk = mutedInk,
                )
                TcDetailRow(
                    label = stringResource(R.string.vault_tc_lbl_promotion),
                    value = document.tcQualifiedForPromotion.ifBlank { "—" }.uppercase(Locale.ROOT),
                    ink = ink,
                    mutedInk = mutedInk,
                )
                TcDetailRow(
                    label = stringResource(R.string.vault_tc_lbl_fees),
                    value = document.tcFeesPaid.ifBlank { "—" }.uppercase(Locale.ROOT),
                    ink = ink,
                    mutedInk = mutedInk,
                )
                TcDetailRow(
                    label = stringResource(R.string.vault_tc_lbl_application_date),
                    value = document.dateOfIssue.ifBlank { "—" }.uppercase(Locale.ROOT),
                    ink = ink,
                    mutedInk = mutedInk,
                )
                TcDetailRow(
                    label = stringResource(R.string.vault_tc_lbl_reason),
                    value = document.tcReasonForLeaving.ifBlank { "—" }.uppercase(Locale.ROOT),
                    ink = ink,
                    mutedInk = mutedInk,
                )
                TcDetailRow(
                    label = stringResource(R.string.vault_tc_lbl_conduct),
                    value = document.tcConductAndCharacter.ifBlank { "—" }.uppercase(Locale.ROOT),
                    ink = ink,
                    mutedInk = mutedInk,
                )
            }

            if (document.notes.isNotBlank()) {
                HorizontalDivider(thickness = 0.6.dp, color = borderColor.copy(alpha = 0.3f))
                Text(
                    text = if (revealed) document.notes else hiddenText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.4.sp),
                    color = mutedInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Bottom Footer: Station & Date | Dashed Oval Sample Stamp | Principal Sample Signature
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(
                    modifier = Modifier.weight(0.95f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "${stringResource(R.string.vault_tc_station_label)}: ${
                            document.tcStation.ifBlank { "—" }
                        }",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Serif,
                            fontSize = 7.8.sp,
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${stringResource(R.string.vault_tc_date_label)}: ${
                            document.tcIssueDate.ifBlank { "—" }
                        }",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Serif,
                            fontSize = 7.8.sp,
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Neutral dashed oval sample stamp placeholder (no real institution seal)
                Box(
                    modifier = Modifier
                        .size(width = 86.dp, height = 46.dp)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawOval(
                            color = subtleInk.copy(alpha = 0.65f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 1.dp.toPx(),
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                    floatArrayOf(5f, 4f),
                                ),
                            ),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.vault_tc_sample_stamp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 6.2.sp,
                                lineHeight = 7.6.sp,
                                letterSpacing = 0.6.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = subtleInk.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center,
                        )
                        if (document.tcIssueDate.isNotBlank()) {
                            Text(
                                text = document.tcIssueDate.trim().uppercase(Locale.ROOT),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 5.8.sp,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = mutedInk.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1.05f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    DlMiniSignature(
                        label = stringResource(R.string.vault_tc_sample_sig),
                        ink = ink,
                        mutedInk = mutedInk,
                        alt = true,
                    )
                    Text(
                        text = stringResource(R.string.vault_tc_principal_label),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Serif,
                            fontSize = 8.sp,
                            letterSpacing = 0.6.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = ink,
                    )
                    if (document.secondaryLabel.isNotBlank()) {
                        Text(
                            text = document.secondaryLabel.trim().uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 5.8.sp,
                                lineHeight = 7.2.sp,
                            ),
                            color = mutedInk,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.6.dp, color = borderColor.copy(alpha = 0.35f))

            Text(
                text = stringResource(R.string.vault_tc_disclaimer),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                fontWeight = FontWeight.Medium,
                color = Color(0xFF9A3412),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TcDetailRow(
    label: String,
    value: String,
    ink: Color,
    mutedInk: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Serif,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                fontSize = 8.2.sp,
                lineHeight = 10.5.sp,
            ),
            color = mutedInk,
            modifier = Modifier.weight(0.46f),
        )
        Text(
            text = ":",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Serif,
                fontSize = 8.2.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = ink,
            modifier = Modifier.padding(horizontal = 5.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Serif,
                fontSize = 8.2.sp,
                lineHeight = 10.5.sp,
            ),
            fontWeight = FontWeight.Bold,
            color = ink,
            modifier = Modifier.weight(0.54f),
        )
    }
}

@Composable
private fun SubjectMarksEditor(
    value: String,
    onValueChange: (String) -> Unit,
    isAcademic: Boolean,
    rawPlaceholderRes: Int,
    resetKey: String,
) {
    var rows by remember(resetKey) {
        mutableStateOf(VaultDocumentFormatter.parseHscSubjects(value))
    }
    var showRaw by remember(resetKey) { mutableStateOf(false) }

    fun pushRows(updated: List<HscSubjectRow>) {
        rows = updated
        onValueChange(VaultDocumentFormatter.formatHscSubjects(updated))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.vault_marks_section_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(onClick = { showRaw = !showRaw }) {
                Text(
                    stringResource(
                        if (showRaw) R.string.vault_marks_raw_toggle_hide
                        else R.string.vault_marks_raw_toggle_show,
                    ),
                )
            }
        }

        if (showRaw) {
            OutlinedTextField(
                value = value,
                onValueChange = { updatedRaw ->
                    onValueChange(updatedRaw)
                    rows = VaultDocumentFormatter.parseHscSubjects(updatedRaw)
                },
                label = { Text(stringResource(R.string.vault_hsc_field_subjects)) },
                placeholder = { Text(stringResource(rawPlaceholderRes)) },
                minLines = 3,
                maxLines = 8,
                shape = FinVaultShapes.compact,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            rows.forEachIndexed { index, row ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.compact,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(FinVaultSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
                        ) {
                            OutlinedTextField(
                                value = row.subject,
                                onValueChange = { next ->
                                    pushRows(
                                        rows.toMutableList().also {
                                            it[index] = row.copy(subject = next)
                                        },
                                    )
                                },
                                label = { Text(stringResource(R.string.vault_marks_field_subject)) },
                                singleLine = true,
                                shape = FinVaultShapes.compact,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    pushRows(rows.toMutableList().also { it.removeAt(index) })
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = stringResource(R.string.vault_marks_remove_subject),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
                        ) {
                            OutlinedTextField(
                                value = row.theory,
                                onValueChange = { next ->
                                    pushRows(
                                        rows.toMutableList().also {
                                            it[index] = row.copy(theory = next)
                                        },
                                    )
                                },
                                label = {
                                    Text(
                                        stringResource(
                                            if (isAcademic) R.string.vault_sem_field_code
                                            else R.string.vault_marks_field_theory,
                                        ),
                                    )
                                },
                                singleLine = true,
                                shape = FinVaultShapes.compact,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = row.practical,
                                onValueChange = { next ->
                                    pushRows(
                                        rows.toMutableList().also {
                                            it[index] = row.copy(practical = next)
                                        },
                                    )
                                },
                                label = {
                                    Text(
                                        stringResource(
                                            if (isAcademic) R.string.vault_sem_field_credits
                                            else R.string.vault_marks_field_practical,
                                        ),
                                    )
                                },
                                singleLine = true,
                                shape = FinVaultShapes.compact,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = row.total,
                                onValueChange = { next ->
                                    pushRows(
                                        rows.toMutableList().also {
                                            it[index] = row.copy(total = next)
                                        },
                                    )
                                },
                                label = {
                                    Text(
                                        stringResource(
                                            if (isAcademic) R.string.vault_sem_field_marks
                                            else R.string.vault_marks_field_total,
                                        ),
                                    )
                                },
                                singleLine = true,
                                shape = FinVaultShapes.compact,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
                        ) {
                            OutlinedTextField(
                                value = row.words,
                                onValueChange = { next ->
                                    pushRows(
                                        rows.toMutableList().also {
                                            it[index] = row.copy(words = next)
                                        },
                                    )
                                },
                                label = {
                                    Text(
                                        stringResource(
                                            if (isAcademic) R.string.vault_sem_field_points
                                            else R.string.vault_marks_field_words,
                                        ),
                                    )
                                },
                                singleLine = true,
                                shape = FinVaultShapes.compact,
                                modifier = Modifier.weight(1.4f),
                            )
                            OutlinedTextField(
                                value = row.result,
                                onValueChange = { next ->
                                    pushRows(
                                        rows.toMutableList().also {
                                            it[index] = row.copy(result = next)
                                        },
                                    )
                                },
                                label = { Text(stringResource(R.string.vault_marks_field_result)) },
                                singleLine = true,
                                shape = FinVaultShapes.compact,
                                modifier = Modifier.weight(0.6f),
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { pushRows(rows + HscSubjectRow(subject = "")) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(FinVaultSpacing.xs))
                Text(stringResource(R.string.vault_marks_add_subject))
            }
        }
    }
}

@Composable
private fun AcademicMarksheetCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val paperTop = Color(0xFFF8FAFC)
    val paperBottom = Color(0xFFEFF4F9)
    val headerBg = Color(0xFFDBEAFE)
    val borderColor = Color(0xFF475569)
    val inkPrimary = Color(0xFF0F172A)
    val inkSecondary = Color(0xFF334155)
    val accent = Color(0xFF1E3A8A)
    val isConsolidated = document.type == VaultDocumentType.CONSOLIDATED_MARKSHEET
    val subjects = remember(document.hscSubjectsText) {
        VaultDocumentFormatter.parseHscSubjects(document.hscSubjectsText)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = paperTop,
        shadowElevation = 2.dp,
        border = BorderStroke(1.3.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(paperTop, Color.White, paperBottom)))
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header: Emblem + Title + Institution + Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SampleEmblemBadge(color = accent, sizeDp = 30)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.5.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (isConsolidated) R.string.vault_consolidated_title
                            else R.string.vault_sem_title,
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 10.8.sp,
                            letterSpacing = 0.5.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (document.secondaryLabel.isNotBlank()) {
                        Text(
                            text = document.secondaryLabel.trim(),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.4.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = inkPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (document.hscMedium.isNotBlank()) {
                        Text(
                            text = document.hscMedium.trim(),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.6.sp),
                            color = inkSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                NonOfficialDocumentBadge(R.string.vault_not_official_sslc)
            }

            // Candidate summary bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xAAF1F5F9), RoundedCornerShape(4.dp))
                    .border(0.7.dp, borderColor.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1.25f)) {
                    Text(
                        text = stringResource(R.string.vault_sem_lbl_student),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                        color = inkSecondary,
                    )
                    Text(
                        text = document.holderName.ifBlank { "—" },
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.2.sp),
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.vault_sem_lbl_reg_no),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                        color = inkSecondary,
                    )
                    Text(
                        text = formattedNumber.ifBlank { "—" },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.8.sp,
                            fontFamily = if (revealed) FontFamily.Monospace else FontFamily.Default,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(modifier = Modifier.weight(0.85f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.vault_sem_lbl_period),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                        color = inkSecondary,
                    )
                    Text(
                        text = document.issueOrDob.ifBlank { "—" },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.6.sp),
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Subject-wise marks table
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.9.dp, borderColor.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    .clip(RoundedCornerShape(4.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBg)
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.vault_sem_col_subject),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.4.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                        modifier = Modifier.weight(1.7f),
                    )
                    Text(
                        text = stringResource(R.string.vault_sem_col_code),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.8f),
                    )
                    Text(
                        text = stringResource(R.string.vault_sem_col_credits),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.6f),
                    )
                    Text(
                        text = stringResource(R.string.vault_sem_col_marks),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.85f),
                    )
                    Text(
                        text = stringResource(R.string.vault_sem_col_points),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.45f),
                    )
                    Text(
                        text = stringResource(R.string.vault_sem_col_result),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.45f),
                    )
                }

                if (subjects.isEmpty()) {
                    Text(
                        text = stringResource(R.string.vault_sem_empty_subjects),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 8.6.sp,
                            lineHeight = 11.5.sp,
                        ),
                        color = inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                            .padding(horizontal = 10.dp, vertical = 16.dp),
                    )
                } else {
                    subjects.forEachIndexed { index, row ->
                        if (index > 0) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = borderColor.copy(alpha = 0.25f),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (index % 2 == 0) Color.White else Color(0xFFF1F5F9),
                                )
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = row.subject,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    lineHeight = 10.5.sp,
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = inkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1.7f),
                            )
                            Text(
                                text = row.theory.ifBlank { "—" },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 7.8.sp,
                                    fontFamily = FontFamily.Monospace,
                                ),
                                color = inkSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(0.8f),
                            )
                            Text(
                                text = row.practical.ifBlank { "—" },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace,
                                ),
                                color = inkPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.6f),
                            )
                            Text(
                                text = row.total.ifBlank { "—" },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = inkPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.85f),
                            )
                            Text(
                                text = row.words.ifBlank { "—" },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.8.sp),
                                color = inkSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(0.45f),
                            )
                            Text(
                                text = row.result.ifBlank { "—" },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.8.sp),
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.45f),
                            )
                        }
                    }
                }

                // Footer Total / Result row
                if (document.hscTotalMarks.isNotBlank() || document.hscResult.isNotBlank()) {
                    HorizontalDivider(thickness = 0.8.dp, color = borderColor.copy(alpha = 0.55f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(headerBg.copy(alpha = 0.55f))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${stringResource(R.string.vault_sem_lbl_total)}: ${
                                document.hscTotalMarks.ifBlank { "—" }
                            }",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.6.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = inkPrimary,
                        )
                        if (document.hscResult.isNotBlank()) {
                            Text(
                                text = "${stringResource(R.string.vault_sem_lbl_result)}: ${document.hscResult.trim()}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.6.sp),
                                fontWeight = FontWeight.ExtraBold,
                                color = accent,
                            )
                        }
                    }
                }
            }

            if (document.notes.isNotBlank()) {
                Text(
                    text = if (revealed) document.notes else stringResource(R.string.vault_private_value_hidden),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.8.sp),
                    color = inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = stringResource(R.string.vault_sem_disclaimer),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.2.sp),
                fontWeight = FontWeight.Medium,
                color = Color(0xFF9A3412),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SemCoursesEditor(
    value: String,
    onValueChange: (String) -> Unit,
    resetKey: String,
    lastColLabelRes: Int = R.string.vault_sem_field_c_result,
    rawLabelRes: Int = R.string.vault_sem_courses_raw_label,
    rawPlaceholderRes: Int = R.string.vault_sem_courses_raw_placeholder,
) {
    var rows by remember(resetKey) {
        mutableStateOf(VaultDocumentFormatter.parseSemCourses(value))
    }
    var showRaw by remember(resetKey) { mutableStateOf(false) }

    fun pushRows(updated: List<SemCourseRow>) {
        rows = updated
        onValueChange(VaultDocumentFormatter.formatSemCourses(updated))
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.vault_sem_courses_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(onClick = { showRaw = !showRaw }) {
                Text(
                    stringResource(
                        if (showRaw) R.string.vault_marks_raw_toggle_hide
                        else R.string.vault_marks_raw_toggle_show,
                    ),
                )
            }
        }

        if (showRaw) {
            OutlinedTextField(
                value = value,
                onValueChange = { updatedRaw ->
                    onValueChange(updatedRaw)
                    rows = VaultDocumentFormatter.parseSemCourses(updatedRaw)
                },
                label = { Text(stringResource(rawLabelRes)) },
                placeholder = { Text(stringResource(rawPlaceholderRes)) },
                minLines = 3,
                maxLines = 8,
                shape = FinVaultShapes.compact,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            rows.forEachIndexed { index, row ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.compact,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(FinVaultSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
                        ) {
                            OutlinedTextField(
                                value = row.title,
                                onValueChange = { next ->
                                    pushRows(rows.toMutableList().also { it[index] = row.copy(title = next) })
                                },
                                label = { Text(stringResource(R.string.vault_sem_field_c_title)) },
                                singleLine = true,
                                shape = FinVaultShapes.compact,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    pushRows(rows.toMutableList().also { it.removeAt(index) })
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = stringResource(R.string.vault_marks_remove_subject),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
                        ) {
                            OutlinedTextField(
                                value = row.sem,
                                onValueChange = { next ->
                                    pushRows(rows.toMutableList().also { it[index] = row.copy(sem = next) })
                                },
                                label = { Text(stringResource(R.string.vault_sem_field_c_sem)) },
                                singleLine = true,
                                shape = FinVaultShapes.compact,
                                modifier = Modifier.weight(0.6f),
                            )
                            OutlinedTextField(
                                value = row.code,
                                onValueChange = { next ->
                                    pushRows(rows.toMutableList().also { it[index] = row.copy(code = next) })
                                },
                                label = { Text(stringResource(R.string.vault_sem_field_c_code)) },
                                singleLine = true,
                                shape = FinVaultShapes.compact,
                                modifier = Modifier.weight(1.2f),
                            )
                            OutlinedTextField(
                                value = row.credits,
                                onValueChange = { next ->
                                    pushRows(rows.toMutableList().also { it[index] = row.copy(credits = next) })
                                },
                                label = { Text(stringResource(R.string.vault_sem_field_c_credits)) },
                                singleLine = true,
                                shape = FinVaultShapes.compact,
                                modifier = Modifier.weight(0.7f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
                        ) {
                            OutlinedTextField(
                                value = row.grade,
                                onValueChange = { next ->
                                    pushRows(rows.toMutableList().also { it[index] = row.copy(grade = next) })
                                },
                                label = { Text(stringResource(R.string.vault_sem_field_c_grade)) },
                                singleLine = true,
                                shape = FinVaultShapes.compact,
                                modifier = Modifier.weight(0.9f),
                            )
                            OutlinedTextField(
                                value = row.gradePoint,
                                onValueChange = { next ->
                                    pushRows(rows.toMutableList().also { it[index] = row.copy(gradePoint = next) })
                                },
                                label = { Text(stringResource(R.string.vault_sem_field_c_gp)) },
                                singleLine = true,
                                shape = FinVaultShapes.compact,
                                modifier = Modifier.weight(0.8f),
                            )
                            OutlinedTextField(
                                value = row.result,
                                onValueChange = { next ->
                                    pushRows(rows.toMutableList().also { it[index] = row.copy(result = next) })
                                },
                                label = { Text(stringResource(lastColLabelRes)) },
                                singleLine = true,
                                shape = FinVaultShapes.compact,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { pushRows(rows + SemCourseRow(sem = "")) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(FinVaultSpacing.xs))
                Text(stringResource(R.string.vault_sem_add_course))
            }
        }
    }
}

private fun normalizeSemesterRoman(raw: String): String {
    val t = raw.trim().uppercase(Locale.ROOT)
    return when (t) {
        "1", "I" -> "I"
        "2", "II" -> "II"
        "3", "III" -> "III"
        "4", "IV" -> "IV"
        "5", "V" -> "V"
        "6", "VI" -> "VI"
        "7", "VII" -> "VII"
        "8", "VIII" -> "VIII"
        else -> t
    }
}

@Composable
private fun SemesterMarksheetCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val outerFrame = Color(0xFF47607E)
    val tintTop = Color(0xFFEAF1F8)
    val tintMid = Color(0xFFF6F9FC)
    val tintBottom = Color(0xFFE5EDF6)
    val gridHeaderBg = Color(0xFFD6E2F0)
    val borderTint = Color(0xFF536982)
    val inkPrimary = Color(0xFF0F172A)
    val inkSecondary = Color(0xFF334155)
    val accentBlue = Color(0xFF1E3A5F)
    val hiddenShort = stringResource(R.string.vault_hsc_hidden_short)

    val courses = remember(document.hscSubjectsText) {
        VaultDocumentFormatter.parseSemCourses(document.hscSubjectsText)
    }
    val institutionName = document.secondaryLabel.ifBlank {
        document.title.takeIf { it.isNotBlank() && it != document.type.defaultTitle }
            ?: stringResource(R.string.vault_sem_institution_fallback)
    }.uppercase(Locale.ROOT)
    val serialDisplay = when {
        document.hscSerialNumber.isBlank() -> "—"
        !revealed -> VaultDocumentFormatter.formatNumber(
            VaultDocumentType.OTHER,
            document.hscSerialNumber,
            revealed = false,
        )
        else -> document.hscSerialNumber.trim().uppercase(Locale.ROOT)
    }
    val folioDisplay = when {
        document.semFolioNo.isBlank() -> "—"
        !revealed -> VaultDocumentFormatter.formatNumber(
            VaultDocumentType.OTHER,
            document.semFolioNo,
            revealed = false,
        )
        else -> document.semFolioNo.trim().uppercase(Locale.ROOT)
    }
    val dobDisplay = when {
        document.hscDateOfBirth.isBlank() -> "—"
        !revealed -> hiddenShort
        else -> document.hscDateOfBirth.trim()
    }
    val activeSemRoman = normalizeSemesterRoman(document.semCurrentSemester)
    val semesters = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII")

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = tintMid,
        shadowElevation = 2.dp,
        border = BorderStroke(3.dp, outerFrame.copy(alpha = 0.78f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(tintTop, tintMid, tintMid, tintBottom)))
                .padding(5.dp)
                .border(1.dp, borderTint.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                .padding(horizontal = 8.dp, vertical = 9.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                // Top Letterhead: Left Emblem | College Name, Exam Heading, Statement of Grades | Right Emblem + Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    SampleEmblemBadge(color = accentBlue, sizeDp = 30)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.5.dp),
                    ) {
                        Text(
                            text = institutionName,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = FontFamily.Serif,
                                fontSize = 10.2.sp,
                                letterSpacing = 0.35.sp,
                                lineHeight = 12.2.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = accentBlue,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (document.semInstitutionSubtitle.isNotBlank()) {
                            Text(
                                text = document.semInstitutionSubtitle.trim(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 6.4.sp,
                                    lineHeight = 8.sp,
                                ),
                                color = inkSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (document.semExamHeading.isNotBlank()) {
                            Text(
                                text = document.semExamHeading.trim().uppercase(Locale.ROOT),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 7.8.sp,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = inkPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = stringResource(R.string.vault_sem_statement_title),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Serif,
                                fontSize = 9.sp,
                                letterSpacing = 0.5.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = accentBlue,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.vault_sem_cbcs_subtitle),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.2.sp),
                            color = inkSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        SampleEmblemBadge(color = borderTint, sizeDp = 24)
                        NonOfficialDocumentBadge(R.string.vault_not_official_sem)
                    }
                }

                // S. No. (left) | FOLIO No. (right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${stringResource(R.string.vault_sem_sno_label)} $serialDisplay",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 7.6.sp,
                            fontFamily = FontFamily.Monospace,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${stringResource(R.string.vault_sem_folio_label)} $folioDisplay",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 7.6.sp,
                            fontFamily = FontFamily.Monospace,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Candidate Details Boxed Grid + Right Sample Photo
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.9.dp, borderTint.copy(alpha = 0.75f), RoundedCornerShape(3.dp))
                        .background(Color(0xBBFFFFFF), RoundedCornerShape(3.dp)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        // Row 1: Name | Register No.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 5.dp, vertical = 3.dp),
                        ) {
                            SemMetaCell(
                                label = stringResource(R.string.vault_sem_lbl_candidate),
                                value = document.holderName.ifBlank { "—" }.uppercase(Locale.ROOT),
                                inkPrimary = inkPrimary,
                                inkSecondary = inkSecondary,
                                modifier = Modifier.weight(1.25f),
                            )
                            SemMetaCell(
                                label = stringResource(R.string.vault_sem_lbl_reg_no),
                                value = formattedNumber.ifBlank { "—" },
                                inkPrimary = inkPrimary,
                                inkSecondary = inkSecondary,
                                monospace = revealed && formattedNumber.isNotBlank(),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        HorizontalDivider(thickness = 0.6.dp, color = borderTint.copy(alpha = 0.4f))
                        // Row 2: DOB | Gender | Month & Year
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 5.dp, vertical = 3.dp),
                        ) {
                            SemMetaCell(
                                label = stringResource(R.string.vault_sem_lbl_dob),
                                value = dobDisplay,
                                inkPrimary = inkPrimary,
                                inkSecondary = inkSecondary,
                                modifier = Modifier.weight(0.95f),
                            )
                            SemMetaCell(
                                label = stringResource(R.string.vault_sem_lbl_gender),
                                value = document.semGender.ifBlank { "—" }.uppercase(Locale.ROOT),
                                inkPrimary = inkPrimary,
                                inkSecondary = inkSecondary,
                                modifier = Modifier.weight(0.65f),
                            )
                            SemMetaCell(
                                label = stringResource(R.string.vault_sem_lbl_exam_month),
                                value = document.issueOrDob.ifBlank { "—" }.uppercase(Locale.ROOT),
                                inkPrimary = inkPrimary,
                                inkSecondary = inkSecondary,
                                modifier = Modifier.weight(0.9f),
                            )
                        }
                        HorizontalDivider(thickness = 0.6.dp, color = borderTint.copy(alpha = 0.4f))
                        // Row 3: Date of Publication | Regulations
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 5.dp, vertical = 3.dp),
                        ) {
                            SemMetaCell(
                                label = stringResource(R.string.vault_sem_lbl_pub_date),
                                value = document.semPublicationDate.ifBlank { "—" },
                                inkPrimary = inkPrimary,
                                inkSecondary = inkSecondary,
                                modifier = Modifier.weight(1.25f),
                            )
                            SemMetaCell(
                                label = stringResource(R.string.vault_sem_lbl_regulations),
                                value = document.semRegulations.ifBlank { "—" },
                                inkPrimary = inkPrimary,
                                inkSecondary = inkSecondary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        HorizontalDivider(thickness = 0.6.dp, color = borderTint.copy(alpha = 0.4f))
                        // Row 4: Programme & Branch
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 5.dp, vertical = 3.dp),
                        ) {
                            SemMetaCell(
                                label = stringResource(R.string.vault_sem_lbl_programme),
                                value = document.hscMedium.ifBlank { "—" }.uppercase(Locale.ROOT),
                                inkPrimary = inkPrimary,
                                inkSecondary = inkSecondary,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 5.dp, vertical = 5.dp),
                    ) {
                        HscSamplePhotoBox(borderColor = borderTint, inkColor = inkSecondary)
                    }
                }

                // 7-Column CBCS Course Table + faint SAMPLE SEAL watermark + END OF STATEMENT
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.9.dp, borderTint.copy(alpha = 0.78f), RoundedCornerShape(3.dp))
                        .clip(RoundedCornerShape(3.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(gridHeaderBg)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SemTableHead(stringResource(R.string.vault_sem_col_sem_no), accentBlue, Modifier.weight(0.45f))
                        SemTableHead(stringResource(R.string.vault_sem_col_course_code), accentBlue, Modifier.weight(0.85f))
                        SemTableHead(stringResource(R.string.vault_sem_col_course_title), accentBlue, Modifier.weight(2.1f), TextAlign.Start)
                        SemTableHead(stringResource(R.string.vault_sem_col_cbcs_credits), accentBlue, Modifier.weight(0.55f))
                        SemTableHead(stringResource(R.string.vault_sem_col_letter_grade), accentBlue, Modifier.weight(0.55f))
                        SemTableHead(stringResource(R.string.vault_sem_col_grade_point), accentBlue, Modifier.weight(0.52f))
                        SemTableHead(stringResource(R.string.vault_sem_col_cbcs_result), accentBlue, Modifier.weight(0.62f))
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xBBFFFFFF))
                            .heightIn(min = 128.dp),
                    ) {
                        // Subtle circular SAMPLE SEAL watermark
                        Box(
                            modifier = Modifier
                                .matchParentSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(modifier = Modifier.size(62.dp)) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val r = size.minDimension / 2f - 2.dp.toPx()
                                    drawCircle(
                                        color = outerFrame.copy(alpha = 0.16f),
                                        radius = r,
                                        style = Stroke(
                                            width = 1.2.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)),
                                        ),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.vault_sem_sample_seal),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 5.8.sp,
                                        lineHeight = 7.sp,
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = outerFrame.copy(alpha = 0.25f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                        ) {
                            if (courses.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.vault_sem_empty_subjects),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 8.4.sp,
                                        lineHeight = 11.sp,
                                    ),
                                    color = inkSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 22.dp),
                                )
                            } else {
                                courses.forEachIndexed { index, row ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            thickness = 0.4.dp,
                                            color = borderTint.copy(alpha = 0.2f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        SemTableCell(row.sem.ifBlank { document.semCurrentSemester.ifBlank { "—" } }, inkPrimary, Modifier.weight(0.45f))
                                        SemTableCell(row.code.ifBlank { "—" }, inkSecondary, Modifier.weight(0.85f), monospace = true)
                                        Text(
                                            text = row.title.ifBlank { "—" },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 7.8.sp,
                                                lineHeight = 9.8.sp,
                                            ),
                                            fontWeight = FontWeight.SemiBold,
                                            color = inkPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(2.1f)
                                                .padding(horizontal = 2.dp),
                                        )
                                        SemTableCell(row.credits.ifBlank { "—" }, inkPrimary, Modifier.weight(0.55f), monospace = true)
                                        SemTableCell(row.grade.ifBlank { "—" }, inkPrimary, Modifier.weight(0.55f), bold = true)
                                        SemTableCell(row.gradePoint.ifBlank { "—" }, inkPrimary, Modifier.weight(0.52f), monospace = true)
                                        SemTableCell(row.result.ifBlank { "—" }, accentBlue, Modifier.weight(0.62f), bold = true)
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.vault_sem_end_statement),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 7.sp,
                                        letterSpacing = 0.6.sp,
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = inkSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                )
                            }
                        }
                    }
                }

                // Semester I–VIII Summary Matrix
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.9.dp, borderTint.copy(alpha = 0.78f), RoundedCornerShape(3.dp))
                        .clip(RoundedCornerShape(3.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(gridHeaderBg)
                            .padding(horizontal = 4.dp, vertical = 2.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.vault_sem_summary_semester),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.4.sp),
                            fontWeight = FontWeight.Bold,
                            color = inkPrimary,
                            modifier = Modifier.weight(2.15f),
                        )
                        semesters.forEach { roman ->
                            Text(
                                text = roman,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.2.sp),
                                fontWeight = if (roman == activeSemRoman) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (roman == activeSemRoman) accentBlue else inkSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.55f),
                            )
                        }
                    }
                    val matrixRows = listOf(
                        stringResource(R.string.vault_sem_summary_cr_reg) to document.semCreditsRegistered,
                        stringResource(R.string.vault_sem_summary_cr_earned) to document.semCreditsEarned,
                        stringResource(R.string.vault_sem_summary_gp_earned) to document.semGradePointsEarned,
                        stringResource(R.string.vault_sem_summary_gpa) to document.hscTotalMarks,
                    )
                    matrixRows.forEach { (rowLabel, rowValue) ->
                        HorizontalDivider(thickness = 0.5.dp, color = borderTint.copy(alpha = 0.38f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xCCFFFFFF))
                                .padding(horizontal = 4.dp, vertical = 2.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = rowLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.2.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(2.15f),
                            )
                            semesters.forEach { roman ->
                                val showVal = roman == activeSemRoman && rowValue.isNotBlank()
                                Text(
                                    text = if (showVal) rowValue else "",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 6.1.sp,
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = accentBlue,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .weight(0.55f)
                                        .background(
                                            if (roman == activeSemRoman) gridHeaderBg.copy(alpha = 0.45f)
                                            else Color.Transparent,
                                        ),
                                )
                            }
                        }
                    }
                    // Cumulative bar
                    HorizontalDivider(thickness = 0.7.dp, color = borderTint.copy(alpha = 0.55f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(gridHeaderBg.copy(alpha = 0.5f))
                            .padding(horizontal = 5.dp, vertical = 3.5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${stringResource(R.string.vault_sem_cum_credits)}: ${
                                document.semCumulativeCredits.ifBlank { "—" }
                            }",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.2.sp),
                            fontWeight = FontWeight.Bold,
                            color = inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.05f),
                        )
                        Text(
                            text = "${stringResource(R.string.vault_sem_cum_cgpa)}: ${
                                document.semCgpa.ifBlank { "—" }
                            }",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.2.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = accentBlue,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${stringResource(R.string.vault_sem_medium_label)}: ${
                                document.semMediumOfInstruction.ifBlank { "—" }.uppercase(Locale.ROOT)
                            }",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.sp),
                            fontWeight = FontWeight.Bold,
                            color = inkPrimary,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.95f),
                        )
                    }
                }

                // Bottom Footer: Sample Barcode + Date + Circular Seal | Candidate Sig | Controller Sig
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(
                        modifier = Modifier.weight(1.1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        // Decorative non-scannable sample barcode strip
                        Column(horizontalAlignment = Alignment.Start) {
                            Canvas(
                                modifier = Modifier
                                    .width(74.dp)
                                    .height(18.dp),
                            ) {
                                val widths = floatArrayOf(2f, 1f, 3f, 1f, 2f, 2f, 1f, 3f, 1f, 1f, 2f, 3f, 1f, 2f)
                                var x = 0f
                                widths.forEachIndexed { idx, w ->
                                    val barW = w * 1.6.dp.toPx()
                                    if (idx % 2 == 0) {
                                        drawRect(
                                            color = inkPrimary.copy(alpha = 0.72f),
                                            topLeft = Offset(x, 0f),
                                            size = Size(barW, size.height),
                                        )
                                    }
                                    x += barW + 1.dp.toPx()
                                    if (x >= size.width) return@forEachIndexed
                                }
                            }
                            Text(
                                text = stringResource(R.string.vault_sem_barcode_placeholder),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 5.2.sp,
                                    letterSpacing = 0.4.sp,
                                ),
                                color = inkSecondary,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${stringResource(R.string.vault_sem_date_label)}: ${
                                    document.semDate.ifBlank { "—" }
                                }",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.6.sp),
                                fontWeight = FontWeight.Bold,
                                color = inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Box(
                                modifier = Modifier.size(30.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        color = borderTint.copy(alpha = 0.55f),
                                        style = Stroke(
                                            width = 0.9.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f)),
                                        ),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.vault_sem_sample_seal),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 4.6.sp,
                                        lineHeight = 5.5.sp,
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = borderTint,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(0.95f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        DlMiniSignature(
                            label = stringResource(R.string.vault_sem_sample_sig),
                            ink = inkPrimary,
                            mutedInk = inkSecondary,
                            alt = false,
                        )
                        Text(
                            text = stringResource(R.string.vault_sem_candidate_sig),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 5.8.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = inkSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1.05f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        DlMiniSignature(
                            label = stringResource(R.string.vault_sem_sample_sig),
                            ink = accentBlue,
                            mutedInk = inkSecondary,
                            alt = true,
                        )
                        Text(
                            text = stringResource(R.string.vault_sem_controller_sig),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 5.8.sp,
                                lineHeight = 7.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = accentBlue,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.vault_sem_disclaimer),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF9A3412),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SemMetaCell(
    label: String,
    value: String,
    inkPrimary: Color,
    inkSecondary: Color,
    modifier: Modifier = Modifier,
    monospace: Boolean = false,
) {
    Column(modifier = modifier.padding(end = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 5.5.sp, lineHeight = 6.8.sp),
            color = inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 7.2.sp,
                lineHeight = 8.8.sp,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            ),
            fontWeight = FontWeight.Bold,
            color = inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SemTableHead(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Center,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 5.9.sp, lineHeight = 7.2.sp),
        fontWeight = FontWeight.ExtraBold,
        color = color,
        textAlign = align,
        modifier = modifier.padding(horizontal = 1.dp),
    )
}

@Composable
private fun SemTableCell(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    monospace: Boolean = false,
    bold: Boolean = false,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 7.2.sp,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
        ),
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(horizontal = 1.dp),
    )
}

@Composable
private fun ConsolidatedMarksheetCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val paperBg = Color(0xFFFDFBF5)
    val paperTint = Color(0xFFF6F1E6)
    val roseTint = Color(0xFFF3DCE1)
    val roseLight = Color(0xFFFAF0F2)
    val borderColor = Color(0xFF8C7A74)
    val inkPrimary = Color(0xFF1F2937)
    val inkSecondary = Color(0xFF4B5563)
    val accentMaroon = Color(0xFF6B3A46)
    val hiddenShort = stringResource(R.string.vault_hsc_hidden_short)

    val courses = remember(document.hscSubjectsText) {
        VaultDocumentFormatter.parseSemCourses(document.hscSubjectsText)
    }
    val universityName = document.secondaryLabel.ifBlank {
        document.title.takeIf { it.isNotBlank() && it != document.type.defaultTitle }
            ?: stringResource(R.string.vault_cons_university_fallback)
    }.uppercase(Locale.ROOT)
    val folioDisplay = when {
        document.semFolioNo.isBlank() -> "—"
        !revealed -> VaultDocumentFormatter.formatNumber(
            VaultDocumentType.OTHER,
            document.semFolioNo,
            revealed = false,
        )
        else -> document.semFolioNo.trim().uppercase(Locale.ROOT)
    }
    val dobDisplay = when {
        document.hscDateOfBirth.isBlank() -> "—"
        !revealed -> hiddenShort
        else -> document.hscDateOfBirth.trim()
    }
    val cgpaDisplay = document.semCgpa.ifBlank { document.hscTotalMarks }.ifBlank { "—" }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = paperBg,
        shadowElevation = 2.dp,
        border = BorderStroke(1.3.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(paperBg, paperTint, paperBg)))
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Top Letterhead: Left Emblem | University & Heading | Folio + Sample Photo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    SampleEmblemBadge(color = accentMaroon, sizeDp = 30)
                    NonOfficialDocumentBadge(R.string.vault_not_official_sem)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.5.dp),
                ) {
                    Text(
                        text = universityName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = FontFamily.Serif,
                            fontSize = 10.8.sp,
                            letterSpacing = 0.4.sp,
                            lineHeight = 13.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = inkPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (document.semExamHeading.isNotBlank()) {
                        Text(
                            text = document.semExamHeading.trim().uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Serif,
                                fontSize = 7.6.sp,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = inkSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = stringResource(R.string.vault_cons_heading),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Serif,
                            fontSize = 8.8.sp,
                            letterSpacing = 0.4.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = accentMaroon,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "${stringResource(R.string.vault_sem_folio_label)}: $folioDisplay",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 6.8.sp,
                            fontFamily = FontFamily.Monospace,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                HscSamplePhotoBox(borderColor = borderColor, inkColor = inkSecondary)
            }

            // Soft Rose-Tinted Candidate Metadata Grid (matches consolidated paper sheet)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.9.dp, borderColor, RoundedCornerShape(3.dp))
                    .clip(RoundedCornerShape(3.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(roseLight)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SemMetaCell(
                        label = stringResource(R.string.vault_sem_lbl_candidate),
                        value = document.holderName.ifBlank { "—" }.uppercase(Locale.ROOT),
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        modifier = Modifier.weight(1.3f),
                    )
                    SemMetaCell(
                        label = stringResource(R.string.vault_sem_lbl_reg_no),
                        value = formattedNumber.ifBlank { "—" },
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        monospace = revealed && formattedNumber.isNotBlank(),
                        modifier = Modifier
                            .weight(1.05f)
                            .background(roseTint, RoundedCornerShape(2.dp))
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                    )
                    SemMetaCell(
                        label = stringResource(R.string.vault_sem_lbl_regulations),
                        value = document.semRegulations.ifBlank { "—" },
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        modifier = Modifier
                            .weight(0.65f)
                            .background(roseTint, RoundedCornerShape(2.dp))
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                    )
                }
                HorizontalDivider(thickness = 0.6.dp, color = borderColor.copy(alpha = 0.55f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(roseLight)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SemMetaCell(
                        label = stringResource(R.string.vault_cons_lbl_college),
                        value = document.semInstitutionSubtitle.ifBlank { "—" }.uppercase(Locale.ROOT),
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        modifier = Modifier.weight(1.3f),
                    )
                    SemMetaCell(
                        label = stringResource(R.string.vault_sem_lbl_gender),
                        value = document.semGender.ifBlank { "—" }.uppercase(Locale.ROOT),
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        modifier = Modifier
                            .weight(0.75f)
                            .background(roseTint, RoundedCornerShape(2.dp))
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                    )
                    SemMetaCell(
                        label = stringResource(R.string.vault_sem_lbl_dob),
                        value = dobDisplay,
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        modifier = Modifier
                            .weight(0.95f)
                            .background(roseTint, RoundedCornerShape(2.dp))
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                    )
                }
                HorizontalDivider(thickness = 0.6.dp, color = borderColor.copy(alpha = 0.55f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(roseLight)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SemMetaCell(
                        label = stringResource(R.string.vault_sem_lbl_programme),
                        value = document.hscMedium.ifBlank { "—" },
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        modifier = Modifier.weight(1.3f),
                    )
                    SemMetaCell(
                        label = stringResource(R.string.vault_cons_lbl_last_appearance),
                        value = document.issueOrDob.ifBlank { "—" }.uppercase(Locale.ROOT),
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        modifier = Modifier
                            .weight(0.95f)
                            .background(roseTint, RoundedCornerShape(2.dp))
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                    )
                    SemMetaCell(
                        label = stringResource(R.string.vault_sem_medium_label),
                        value = document.semMediumOfInstruction.ifBlank { "—" },
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        modifier = Modifier.weight(0.75f),
                    )
                }
            }

            // Mobile-friendly single full-width Consolidated Grades table
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.9.dp, borderColor, RoundedCornerShape(3.dp))
                    .clip(RoundedCornerShape(3.dp)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(roseTint.copy(alpha = 0.72f))
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SemTableHead(stringResource(R.string.vault_cons_col_sem), accentMaroon, Modifier.weight(0.45f))
                    SemTableHead(stringResource(R.string.vault_cons_col_code), accentMaroon, Modifier.weight(0.85f))
                    SemTableHead(stringResource(R.string.vault_cons_col_title), accentMaroon, Modifier.weight(2.1f), TextAlign.Start)
                    SemTableHead(stringResource(R.string.vault_cons_col_c), accentMaroon, Modifier.weight(0.4f))
                    SemTableHead(stringResource(R.string.vault_cons_col_lg), accentMaroon, Modifier.weight(0.45f))
                    SemTableHead(stringResource(R.string.vault_cons_col_gp), accentMaroon, Modifier.weight(0.45f))
                    SemTableHead(stringResource(R.string.vault_cons_col_passing), accentMaroon, Modifier.weight(0.85f))
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(paperBg)
                        .heightIn(min = 128.dp),
                ) {
                    // Subtle circular dashed SAMPLE SEAL placeholder
                    Box(
                        modifier = Modifier.matchParentSize(),
                        contentAlignment = Alignment.BottomEnd,
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(end = 14.dp, bottom = 10.dp)
                                .size(54.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    color = accentMaroon.copy(alpha = 0.25f),
                                    style = Stroke(
                                        width = 1.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 3f)),
                                    ),
                                )
                            }
                            Text(
                                text = stringResource(R.string.vault_sem_sample_seal),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 5.4.sp,
                                    lineHeight = 6.5.sp,
                                ),
                                fontWeight = FontWeight.Bold,
                                color = accentMaroon.copy(alpha = 0.42f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (courses.isEmpty()) {
                            Text(
                                text = stringResource(R.string.vault_cons_empty_courses),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 8.4.sp,
                                    lineHeight = 11.sp,
                                ),
                                color = inkSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 20.dp),
                            )
                        } else {
                            courses.forEachIndexed { index, row ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        thickness = 0.4.dp,
                                        color = borderColor.copy(alpha = 0.22f),
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (index % 2 == 0) Color.Transparent
                                            else roseLight.copy(alpha = 0.45f),
                                        )
                                        .padding(horizontal = 4.dp, vertical = 3.5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SemTableCell(row.sem.ifBlank { "—" }, inkPrimary, Modifier.weight(0.45f))
                                    SemTableCell(row.code.ifBlank { "—" }, inkSecondary, Modifier.weight(0.85f), monospace = true)
                                    Text(
                                        text = row.title.ifBlank { "—" },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 7.7.sp,
                                            lineHeight = 9.6.sp,
                                        ),
                                        fontWeight = FontWeight.SemiBold,
                                        color = inkPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(2.1f)
                                            .padding(horizontal = 2.dp),
                                    )
                                    SemTableCell(row.credits.ifBlank { "—" }, inkPrimary, Modifier.weight(0.4f), monospace = true)
                                    SemTableCell(row.grade.ifBlank { "—" }, inkPrimary, Modifier.weight(0.45f), bold = true)
                                    SemTableCell(row.gradePoint.ifBlank { "—" }, inkPrimary, Modifier.weight(0.45f), monospace = true)
                                    SemTableCell(row.result.ifBlank { "—" }, inkSecondary, Modifier.weight(0.85f))
                                }
                            }
                        }

                        // Centered End of Statement + CGPA + Classification summary
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            if (courses.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.vault_cons_end_statement),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Serif,
                                        fontSize = 7.2.sp,
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = inkSecondary,
                                )
                            }
                            Text(
                                text = "${stringResource(R.string.vault_cons_cgpa_label)} : $cgpaDisplay",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 8.8.sp,
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = inkPrimary,
                            )
                            if (document.hscResult.isNotBlank()) {
                                Text(
                                    text = "${stringResource(R.string.vault_cons_classification_label)} : ${
                                        document.hscResult.trim().uppercase(Locale.ROOT)
                                    }",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Serif,
                                        fontSize = 8.2.sp,
                                    ),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentMaroon,
                                )
                            }
                            if (document.semCumulativeCredits.isNotBlank()) {
                                Text(
                                    text = "${stringResource(R.string.vault_sem_cum_credits)} : ${document.semCumulativeCredits.trim()}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp),
                                    color = inkSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // Legend + Date | Controller of Examinations placeholder
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.vault_cons_legend),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 5.9.sp),
                    color = inkSecondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(
                        modifier = Modifier.weight(1.25f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        // Compact generic sample grading scale table
                        val grades = listOf("S" to "10", "A" to "9", "B" to "8", "C" to "7", "D" to "6", "E" to "5")
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.6.dp, borderColor.copy(alpha = 0.65f), RoundedCornerShape(2.dp)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(roseLight)
                                    .padding(horizontal = 3.dp, vertical = 1.5.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.vault_cons_scale_lg),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 5.6.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = inkSecondary,
                                    modifier = Modifier.weight(0.9f),
                                )
                                grades.forEach { (lg, _) ->
                                    Text(
                                        text = lg,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 5.6.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = inkPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(0.6f),
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.4.dp, color = borderColor.copy(alpha = 0.4f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 3.dp, vertical = 1.5.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.vault_cons_scale_gp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 5.6.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = inkSecondary,
                                    modifier = Modifier.weight(0.9f),
                                )
                                grades.forEach { (_, gp) ->
                                    Text(
                                        text = gp,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 5.6.sp,
                                            fontFamily = FontFamily.Monospace,
                                        ),
                                        color = inkPrimary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(0.6f),
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${stringResource(R.string.vault_sem_date_label)}: ${
                                document.semDate.ifBlank { "—" }
                            }",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                            fontWeight = FontWeight.Bold,
                            color = inkPrimary,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(0.95f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        DlMiniSignature(
                            label = stringResource(R.string.vault_sem_sample_sig),
                            ink = accentMaroon,
                            mutedInk = inkSecondary,
                            alt = true,
                        )
                        Text(
                            text = stringResource(R.string.vault_sem_controller_sig),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 5.8.sp,
                                lineHeight = 7.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = accentMaroon,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.vault_sem_disclaimer),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                fontWeight = FontWeight.Medium,
                color = Color(0xFF9A3412),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CourseCompletionCertificateCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val paperBg = Color(0xFFFFFFFF)
    val navy = Color(0xFF0F2F5E)
    val inkPrimary = Color(0xFF1F2937)
    val mutedInk = Color(0xFF475569)
    val ruleColor = Color(0xFF64748B)
    val footerRuleColor = Color(0xFFCBD5E1)
    val stampBlue = Color(0xFF1D4ED8)
    val borderColor = Color(0xFFD6DCE5)

    val departmentName = document.semInstitutionSubtitle
        .ifBlank { stringResource(R.string.vault_cc_department_fallback) }
        .trim()
        .uppercase(Locale.ROOT)
    val institutionName = document.secondaryLabel
        .ifBlank { stringResource(R.string.vault_cc_institution_fallback) }
        .trim()
        .uppercase(Locale.ROOT)
    val authorityTitle = document.ccAuthorityTitle
        .ifBlank { stringResource(R.string.vault_cc_authority_title_fallback) }
        .trim()
    val displayHolder = document.holderName
        .ifBlank { "—" }
        .trim()
        .uppercase(Locale.ROOT)
    val courseName = document.hscMedium
        .ifBlank { "the prescribed programme" }
        .trim()
    val academicPeriod = document.issueOrDob
        .ifBlank { "the academic period" }
        .trim()
    val examMonth = document.semExamHeading.trim()
    val resultStatus = document.hscResult.trim()
    val conduct = document.tcConductAndCharacter
        .ifBlank { "good" }
        .trim()
    val customBody = document.ccCustomBody.trim()
    val showRegisterNo = document.documentNumber.isNotBlank()
    val registerNoText = when {
        !showRegisterNo -> ""
        revealed -> document.documentNumber.trim()
        else -> formattedNumber
    }

    val footerParts = buildList {
        if (document.address.isNotBlank()) add(document.address.trim())
        if (document.tcInstitutionPhone.isNotBlank()) {
            add("Phone: ${document.tcInstitutionPhone.trim()}")
        }
        if (document.ccContactEmail.isNotBlank()) {
            add("Email: ${document.ccContactEmail.trim()}")
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = paperBg,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top badge row so the letterhead stays crisp and clearly non-official
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NonOfficialDocumentBadge(R.string.vault_not_official_cc)
            }

            // Letterhead: Left department/school, Right emblem + institution name
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = departmentName,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.4.sp,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = navy,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(0.9f),
                ) {
                    SampleEmblemBadge(color = navy, sizeDp = 30)
                    Text(
                        text = institutionName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            letterSpacing = 0.3.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = navy,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = ruleColor)

            // Top-left authority name & designation
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                if (document.ccAuthorityName.isNotBlank()) {
                    Text(
                        text = document.ccAuthorityName.trim().uppercase(Locale.ROOT),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 8.6.sp,
                            letterSpacing = 0.3.sp,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = authorityTitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = mutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Double-bordered centered heading box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .border(1.3.dp, inkPrimary)
                        .padding(2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .border(0.8.dp, inkPrimary)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.vault_cc_heading),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 9.8.sp,
                                letterSpacing = 0.8.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = inkPrimary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Formal body paragraph (auto-composed unless user provides a custom override)
            if (customBody.isNotBlank()) {
                Text(
                    text = customBody,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 9.2.sp,
                        lineHeight = 15.sp,
                    ),
                    color = inkPrimary,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                val bodyText = buildAnnotatedString {
                    append("This is to certify that ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = inkPrimary)) {
                        append(displayHolder)
                    }
                    if (registerNoText.isNotBlank()) {
                        append(", (Register No. ")
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                            ),
                        ) {
                            append(registerNoText)
                        }
                        append(")")
                    }
                    append(", was admitted in ")
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        append(courseName)
                    }
                    append(". The student has undergone the prescribed course of instruction during the academic period ")
                    append(academicPeriod)
                    if (examMonth.isNotBlank()) {
                        append(" and appeared for the final University Examination held in ")
                        append(examMonth)
                    }
                    append(".")
                    if (resultStatus.isNotBlank()) {
                        append("\n\nResult status: ")
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                            append(resultStatus)
                        }
                        append(".")
                    }
                    append("\n\nConduct and character are ")
                    append(conduct)
                    append(".")
                }
                Text(
                    text = bodyText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 9.2.sp,
                        lineHeight = 15.sp,
                    ),
                    color = inkPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom stamp (left) & signature (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Box(
                    modifier = Modifier.size(60.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = stampBlue.copy(alpha = 0.7f),
                            style = Stroke(
                                width = 1.1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 3f)),
                            ),
                        )
                        drawCircle(
                            color = stampBlue.copy(alpha = 0.45f),
                            radius = size.minDimension * 0.37f,
                            style = Stroke(
                                width = 0.7.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f)),
                            ),
                        )
                    }
                    Text(
                        text = stringResource(R.string.vault_cc_sample_stamp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 6.sp,
                            lineHeight = 7.4.sp,
                            letterSpacing = 0.4.sp,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = stampBlue.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    DlMiniSignature(
                        label = stringResource(R.string.vault_cc_sample_sig),
                        ink = stampBlue,
                        mutedInk = mutedInk,
                        alt = true,
                    )
                    Text(
                        text = authorityTitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.6.sp),
                        fontWeight = FontWeight.Bold,
                        color = inkPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (footerParts.isNotEmpty()) {
                HorizontalDivider(thickness = 0.8.dp, color = footerRuleColor)
                Text(
                    text = footerParts.joinToString("  •  "),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 6.8.sp,
                        lineHeight = 9.sp,
                    ),
                    color = mutedInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Text(
                text = stringResource(R.string.vault_cc_disclaimer),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.8.sp),
                fontWeight = FontWeight.Medium,
                color = Color(0xFF9A3412),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DegreeCertificateCardFace(
    document: VaultDocument,
    formattedNumber: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
) {
    val paperBg = Color(0xFFFDFBF6)
    val footerBg = Color(0xFFECE9E2)
    val borderColor = Color(0xFFD6CEBE)
    val footerRule = Color(0xFFCFC9BC)
    val maroon = Color(0xFF7B1E2B)
    val inkPrimary = Color(0xFF1F242D)
    val mutedInk = Color(0xFF5A5650)
    val sealRed = Color(0xFFD03838)

    val universityName = document.secondaryLabel
        .ifBlank { stringResource(R.string.vault_deg_university_fallback) }
        .trim()
    val holderName = document.holderName
        .ifBlank { "—" }
        .trim()
        .uppercase(Locale.ROOT)
    val degreeTitle = document.tcClassStudying
        .ifBlank { "DEGREE" }
        .trim()
        .uppercase(Locale.ROOT)
    val branch = document.hscMedium.trim().uppercase(Locale.ROOT)
    val faculty = document.semInstitutionSubtitle.trim()
    val classification = document.hscResult.trim().uppercase(Locale.ROOT)
    val examMonth = document.semExamHeading.trim().uppercase(Locale.ROOT)
    val place = document.tcStation.trim()
    val issueDate = document.issueOrDob.trim()
    val customBody = document.ccCustomBody.trim()
    val regNoText = when {
        document.documentNumber.isBlank() -> ""
        revealed -> document.documentNumber.trim()
        else -> formattedNumber
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = paperBg,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NonOfficialDocumentBadge(R.string.vault_not_official_deg)
                }

                // Ornamental flourish arch framing the university display title
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 66.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val w = size.width
                        val h = size.height
                        val stroke = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                        val thinStroke = Stroke(width = 0.75.dp.toPx(), cap = StrokeCap.Round)
                        val ink = maroon.copy(alpha = 0.72f)
                        val gold = Color(0xFFB5893D).copy(alpha = 0.5f)

                        // Upper symmetric arch curves
                        val upper = Path().apply {
                            moveTo(w * 0.04f, h * 0.52f)
                            cubicTo(w * 0.14f, h * 0.04f, w * 0.36f, h * 0.08f, w * 0.5f, h * 0.12f)
                            cubicTo(w * 0.64f, h * 0.08f, w * 0.86f, h * 0.04f, w * 0.96f, h * 0.52f)
                        }
                        drawPath(upper, color = ink, style = stroke)

                        val upperInner = Path().apply {
                            moveTo(w * 0.1f, h * 0.44f)
                            cubicTo(w * 0.2f, h * 0.16f, w * 0.38f, h * 0.18f, w * 0.5f, h * 0.2f)
                            cubicTo(w * 0.62f, h * 0.18f, w * 0.8f, h * 0.16f, w * 0.9f, h * 0.44f)
                        }
                        drawPath(upperInner, color = gold, style = thinStroke)

                        // Lower symmetric flourish curves
                        val lower = Path().apply {
                            moveTo(w * 0.04f, h * 0.6f)
                            cubicTo(w * 0.18f, h * 0.94f, w * 0.36f, h * 0.9f, w * 0.5f, h * 0.86f)
                            cubicTo(w * 0.64f, h * 0.9f, w * 0.82f, h * 0.94f, w * 0.96f, h * 0.6f)
                        }
                        drawPath(lower, color = ink, style = stroke)

                        // Side curls & crown diamond
                        drawCircle(color = ink, radius = 2.6.dp.toPx(), center = Offset(w * 0.05f, h * 0.56f), style = thinStroke)
                        drawCircle(color = ink, radius = 2.6.dp.toPx(), center = Offset(w * 0.95f, h * 0.56f), style = thinStroke)
                        val crest = Path().apply {
                            moveTo(w * 0.5f, h * 0.02f)
                            lineTo(w * 0.515f, h * 0.1f)
                            lineTo(w * 0.5f, h * 0.16f)
                            lineTo(w * 0.485f, h * 0.1f)
                            close()
                        }
                        drawPath(crest, color = maroon.copy(alpha = 0.6f))
                    }
                    Text(
                        text = universityName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            fontFamily = FontFamily.Serif,
                            letterSpacing = 0.5.sp,
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = maroon,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 26.dp, vertical = 14.dp),
                    )
                }

                // Centered generic sample emblem + right-aligned sample photo box
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(modifier = Modifier.width(48.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        SampleEmblemBadge(color = maroon.copy(alpha = 0.85f), sizeDp = 38)
                    }
                    HscSamplePhotoBox(
                        borderColor = maroon,
                        inkColor = inkPrimary,
                    )
                }

                // Left-aligned Register Number (masked unless revealed)
                if (regNoText.isNotBlank()) {
                    Text(
                        text = "${stringResource(R.string.vault_deg_reg_prefix)} $regNoText",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.4.sp,
                            fontFamily = FontFamily.Monospace,
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Formal italic/serif citation body with bold uppercase highlights
                if (customBody.isNotBlank()) {
                    Text(
                        text = customBody,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 15.5.sp,
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                        ),
                        color = inkPrimary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    val citation = buildAnnotatedString {
                        val italicStyle = SpanStyle(
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.Normal,
                            color = inkPrimary,
                        )
                        val boldStyle = SpanStyle(
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Normal,
                            fontWeight = FontWeight.Bold,
                            color = inkPrimary,
                        )
                        withStyle(italicStyle) { append("The Syndicate of the ") }
                        withStyle(italicStyle.copy(fontWeight = FontWeight.SemiBold)) {
                            append(universityName)
                        }
                        withStyle(italicStyle) { append(" hereby makes known that ") }
                        withStyle(boldStyle) { append(holderName) }
                        withStyle(italicStyle) { append(" has been admitted to the ") }
                        withStyle(boldStyle) {
                            append(
                                if (degreeTitle.startsWith("DEGREE OF")) degreeTitle
                                else "DEGREE OF $degreeTitle",
                            )
                        }
                        if (branch.isNotBlank()) {
                            withStyle(italicStyle) { append(" in ") }
                            withStyle(boldStyle) { append(branch) }
                        }
                        if (faculty.isNotBlank()) {
                            withStyle(italicStyle) { append(" under the ") }
                            withStyle(italicStyle.copy(fontWeight = FontWeight.SemiBold)) {
                                append(faculty)
                            }
                        }
                        withStyle(italicStyle) {
                            append(
                                ", having completed the prescribed programme of study and having been certified by the duly appointed examiners to be qualified to receive the same",
                            )
                        }
                        if (classification.isNotBlank()) {
                            withStyle(italicStyle) { append(", and has been placed in ") }
                            withStyle(boldStyle) { append(classification) }
                        }
                        if (examMonth.isNotBlank()) {
                            withStyle(italicStyle) { append(" at the Examination held in ") }
                            withStyle(boldStyle) { append(examMonth) }
                        }
                        withStyle(italicStyle) { append(".") }
                    }
                    Text(
                        text = citation,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 16.sp,
                            fontFamily = FontFamily.Serif,
                        ),
                        textAlign = TextAlign.Start,
                        color = inkPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Lower row: serrated red sample seal placeholder (left) + caption (right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(64.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val outerR = size.minDimension * 0.48f
                            val innerR = size.minDimension * 0.4f
                            val points = 24
                            val star = Path()
                            for (i in 0 until points * 2) {
                                val r = if (i % 2 == 0) outerR else innerR
                                val angle = (i * PI / points) - PI / 2.0
                                val x = cx + (r * cos(angle)).toFloat()
                                val y = cy + (r * sin(angle)).toFloat()
                                if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
                            }
                            star.close()
                            drawPath(star, color = sealRed.copy(alpha = 0.85f))
                            drawCircle(
                                color = Color.White.copy(alpha = 0.82f),
                                radius = size.minDimension * 0.28f,
                                style = Stroke(
                                    width = 0.9.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f)),
                                ),
                            )
                        }
                        Text(
                            text = stringResource(R.string.vault_deg_sample_seal),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 6.sp,
                                lineHeight = 7.2.sp,
                                letterSpacing = 0.35.sp,
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Text(
                        text = stringResource(R.string.vault_deg_seal_caption),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.4.sp,
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                        ),
                        color = inkPrimary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }

            // Muted footer band with place/date + 3 sample authority signature columns
            HorizontalDivider(thickness = 0.9.dp, color = footerRule)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(footerBg)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                if (place.isNotBlank() || issueDate.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = place,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.2.sp,
                                fontFamily = FontFamily.Serif,
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = issueDate,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 7.2.sp,
                                fontFamily = FontFamily.Serif,
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    DegAuthoritySignatureSlot(
                        title = stringResource(R.string.vault_deg_sig_controller),
                        ink = inkPrimary,
                        mutedInk = mutedInk,
                        variant = 0,
                        modifier = Modifier.weight(1.1f),
                    )
                    DegAuthoritySignatureSlot(
                        title = stringResource(R.string.vault_deg_sig_registrar),
                        ink = inkPrimary,
                        mutedInk = mutedInk,
                        variant = 1,
                        modifier = Modifier.weight(0.95f),
                    )
                    DegAuthoritySignatureSlot(
                        title = stringResource(R.string.vault_deg_sig_vc),
                        ink = inkPrimary,
                        mutedInk = mutedInk,
                        variant = 2,
                        modifier = Modifier.weight(0.95f),
                    )
                }
                Text(
                    text = stringResource(R.string.vault_deg_disclaimer),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 6.6.sp),
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF9A3412),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun DegAuthoritySignatureSlot(
    title: String,
    ink: Color,
    mutedInk: Color,
    variant: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .padding(horizontal = 4.dp),
        ) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                when (variant) {
                    0 -> {
                        moveTo(w * 0.1f, h * 0.72f)
                        quadraticTo(w * 0.25f, h * 0.1f, w * 0.42f, h * 0.65f)
                        quadraticTo(w * 0.62f, h * 0.22f, w * 0.9f, h * 0.56f)
                    }
                    1 -> {
                        moveTo(w * 0.08f, h * 0.78f)
                        cubicTo(w * 0.3f, h * 0.18f, w * 0.55f, h * 0.85f, w * 0.9f, h * 0.26f)
                    }
                    else -> {
                        moveTo(w * 0.12f, h * 0.32f)
                        lineTo(w * 0.28f, h * 0.82f)
                        quadraticTo(w * 0.5f, h * 0.18f, w * 0.78f, h * 0.72f)
                        lineTo(w * 0.9f, h * 0.25f)
                    }
                }
            }
            drawPath(
                path = path,
                color = ink.copy(alpha = 0.68f),
                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
            )
            drawLine(
                color = mutedInk.copy(alpha = 0.4f),
                start = Offset(0f, h - 1f),
                end = Offset(w, h - 1f),
                strokeWidth = 0.6.dp.toPx(),
            )
        }
        Text(
            text = stringResource(R.string.vault_deg_sample_sig),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 4.6.sp,
                letterSpacing = 0.25.sp,
            ),
            color = mutedInk.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 6.5.sp,
                lineHeight = 7.6.sp,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
            ),
            fontWeight = FontWeight.Bold,
            color = ink,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
