package com.example.finvault.presentation.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.finvault.R
import com.example.finvault.presentation.utils.FinVaultDateFormatter
import com.example.finvault.presentation.utils.FinVaultSystemNotifier
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationMessage
import com.example.finvault.presentation.utils.EmptyState
import com.example.finvault.presentation.utils.FinVaultCard
import com.example.finvault.presentation.utils.FinVaultGlassIconButton
import com.example.finvault.presentation.utils.FinVaultGlassPill
import com.example.finvault.presentation.utils.isFinVaultDarkSurface
import com.example.finvault.presentation.utils.finvaultGlassBorder
import com.example.finvault.presentation.utils.finvaultGlassSheen
import com.example.finvault.presentation.utils.finvaultGlassSurfaceBrush
import com.example.finvault.presentation.utils.AppToast
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing

data class NotificationsUiState(
    val selectedCategory: NotificationCategory = NotificationCategory.INBOX,
    val messages: List<NotificationMessage> = emptyList(),
    val isRefreshingReminders: Boolean = false,
) {
    val visibleMessages: List<NotificationMessage>
        get() = messages.filter { it.category == selectedCategory }

    val unreadCount: Int
        get() = messages.count { !it.isRead && it.category != NotificationCategory.TRASH }

    fun countFor(category: NotificationCategory): Int =
        messages.count { it.category == category }

    fun unreadCountFor(category: NotificationCategory): Int =
        messages.count { !it.isRead && it.category == category }
}

sealed interface NotificationsIntent {
    data class CategorySelected(val category: NotificationCategory) : NotificationsIntent
    data class MessageOpened(val id: String) : NotificationsIntent
    data object MarkAllRead : NotificationsIntent
    data class MoveToTrash(val id: String) : NotificationsIntent
    data class RestoreToInbox(val id: String) : NotificationsIntent
    data class DeletePermanently(val id: String) : NotificationsIntent
    data object ClearSelectedCategory : NotificationsIntent
    data object RefreshReminders : NotificationsIntent
}

@Composable
fun NotificationsScreen(
    state: NotificationsUiState,
    onIntent: (NotificationsIntent) -> Unit,
    onPermissionGranted: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(FinVaultSystemNotifier.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted && FinVaultSystemNotifier.hasNotificationPermission(context)
        if (granted) {
            onPermissionGranted()
        } else {
            AppToast.showInfo(messageRes = R.string.notifications_permission_denied)
        }
    }

    val isTrash = state.selectedCategory == NotificationCategory.TRASH
    val visible = state.visibleMessages

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = FinVaultSpacing.screen,
            end = FinVaultSpacing.screen,
            top = FinVaultSpacing.md,
            bottom = FinVaultSpacing.xl,
        ),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
    ) {
        item {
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.notifications_screen_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (state.unreadCount > 0) {
                        Text(
                            text = "${state.unreadCount} unread",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                FinVaultGlassIconButton(
                    onClick = { onIntent(NotificationsIntent.RefreshReminders) },
                    icon = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.notifications_check_reminders),
                )
                if (visible.any { !it.isRead }) {
                    FinVaultGlassIconButton(
                        onClick = { onIntent(NotificationsIntent.MarkAllRead) },
                        icon = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.notifications_mark_all_read),
                    )
                }
            }
        }

        if (!hasPermission) {
            item {
                PermissionBannerCard(
                    onEnableClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            hasPermission = FinVaultSystemNotifier.hasNotificationPermission(context)
                        }
                    },
                )
            }
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
            ) {
                items(NotificationCategory.entries, key = { it.name }) { category ->
                    val isSelected = category == state.selectedCategory
                    val count = state.countFor(category)
                    val unread = state.unreadCountFor(category)
                    FolderFilterChip(
                        label = stringResource(category.labelRes()),
                        count = count,
                        hasUnread = unread > 0,
                        selected = isSelected,
                        onClick = { onIntent(NotificationsIntent.CategorySelected(category)) },
                    )
                }
            }
        }

        if (isTrash && visible.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { onIntent(NotificationsIntent.ClearSelectedCategory) }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(FinVaultDimensions.iconSm),
                        )
                        Spacer(modifier = Modifier.size(FinVaultSpacing.xxs))
                        Text(stringResource(R.string.notifications_clear_folder))
                    }
                }
            }
        }

        if (visible.isEmpty()) {
            item {
                EmptyState(
                    title = stringResource(R.string.notifications_empty_title),
                    message = stringResource(R.string.notifications_empty_body),
                    icon = Icons.Filled.Notifications,
                )
            }
        } else {
            items(visible, key = { it.id }) { message ->
                NotificationMessageCard(
                    message = message,
                    isTrash = isTrash,
                    onClick = { onIntent(NotificationsIntent.MessageOpened(message.id)) },
                    onTrash = { onIntent(NotificationsIntent.MoveToTrash(message.id)) },
                    onRestore = { onIntent(NotificationsIntent.RestoreToInbox(message.id)) },
                    onDelete = { onIntent(NotificationsIntent.DeletePermanently(message.id)) },
                )
            }
        }
    }
}

@Composable
private fun PermissionBannerCard(
    onEnableClick: () -> Unit,
) {
    FinVaultCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(FinVaultDimensions.iconMd),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs),
            ) {
                Text(
                    text = stringResource(R.string.notifications_permission_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.notifications_permission_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Button(
                onClick = onEnableClick,
                shape = FinVaultShapes.badge,
                contentPadding = PaddingValues(
                    horizontal = FinVaultSpacing.sm,
                    vertical = FinVaultSpacing.xs,
                ),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(
                    text = stringResource(R.string.notifications_permission_action),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FolderFilterChip(
    label: String,
    count: Int,
    hasUnread: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val isDark = isFinVaultDarkSurface()
    val accent = MaterialTheme.colorScheme.primary
    val bgBrush = if (selected) {
        finvaultGlassSurfaceBrush(
            isDark = isDark,
            topAlpha = if (isDark) 0.34f else 0.24f,
            bottomAlpha = if (isDark) 0.20f else 0.14f,
        )
    } else {
        finvaultGlassSurfaceBrush(isDark = isDark)
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) accent.copy(alpha = if (isDark) 0.22f else 0.14f)
        else MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.44f else 0.72f),
        border = BorderStroke(
            FinVaultDimensions.hairline,
            finvaultGlassBorder(isDark = isDark, accentColor = if (selected) accent else null),
        ),
    ) {
        Row(
            modifier = Modifier
                .background(bgBrush)
                .background(finvaultGlassSheen(isDark = isDark))
                .padding(horizontal = FinVaultSpacing.sm, vertical = FinVaultSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
        ) {
            if (hasUnread) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
            }
            Text(
                text = if (count > 0) "$label ($count)" else label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun NotificationMessageCard(
    message: NotificationMessage,
    isTrash: Boolean,
    onClick: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    val isDark = isFinVaultDarkSurface()
    val formattedTimestamp = remember(message.timestampMillis) {
        FinVaultDateFormatter.formatDateTime(message.timestampMillis)
    }

    FinVaultCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FinVaultShapes.card)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
            ) {
                if (!message.isRead) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                Text(
                    text = message.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (message.isRead) FontWeight.Medium else FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FinVaultGlassPill(
                    label = message.category.shortCode,
                    accentColor = if (!message.isRead) MaterialTheme.colorScheme.primary else null,
                    contentColor = if (!message.isRead) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (message.body.isNotBlank()) {
                Text(
                    text = message.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = formattedTimestamp,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isTrash) {
                    Box(
                        modifier = Modifier
                            .clip(FinVaultShapes.badge)
                            .border(
                                FinVaultDimensions.hairline,
                                finvaultGlassBorder(isDark = isDark),
                                FinVaultShapes.badge,
                            )
                            .clickable(onClick = onRestore)
                            .padding(horizontal = FinVaultSpacing.xs, vertical = FinVaultSpacing.xxs),
                    ) {
                        Text(
                            text = stringResource(R.string.notifications_restore),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(FinVaultShapes.badge)
                            .border(
                                FinVaultDimensions.hairline,
                                finvaultGlassBorder(
                                    isDark = isDark,
                                    accentColor = MaterialTheme.colorScheme.error,
                                ),
                                FinVaultShapes.badge,
                            )
                            .clickable(onClick = onDelete)
                            .padding(horizontal = FinVaultSpacing.xs, vertical = FinVaultSpacing.xxs),
                    ) {
                        Text(
                            text = stringResource(R.string.notifications_delete),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(FinVaultShapes.badge)
                            .border(
                                FinVaultDimensions.hairline,
                                finvaultGlassBorder(isDark = isDark),
                                FinVaultShapes.badge,
                            )
                            .clickable(onClick = onTrash)
                            .padding(horizontal = FinVaultSpacing.xs, vertical = FinVaultSpacing.xxs),
                    ) {
                        Text(
                            text = stringResource(R.string.notifications_move_to_trash),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }
    }
}

private fun NotificationCategory.labelRes(): Int = when (this) {
    NotificationCategory.INBOX -> R.string.notification_inbox
    NotificationCategory.SENT -> R.string.notification_sent
    NotificationCategory.SPAM -> R.string.notification_spam
    NotificationCategory.TRASH -> R.string.notification_trash
    NotificationCategory.DRAFT -> R.string.notification_draft
    NotificationCategory.SCHEDULED -> R.string.notification_scheduled
}
