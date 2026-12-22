package com.example.spendwise.ui.notifications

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
import com.example.spendwise.R
import com.example.spendwise.core.format.SpendwiseDateFormatter
import com.example.spendwise.core.notifications.SpendwiseSystemNotifier
import com.example.spendwise.domain.notifications.NotificationMessage
import com.example.spendwise.domain.preferences.NotificationCategory
import com.example.spendwise.ui.designsystem.EmptyState
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.designsystem.SpendwiseGlassIconButton
import com.example.spendwise.ui.designsystem.SpendwiseGlassPill
import com.example.spendwise.ui.designsystem.isSpendwiseDarkSurface
import com.example.spendwise.ui.designsystem.spendwiseGlassBorder
import com.example.spendwise.ui.designsystem.spendwiseGlassSheen
import com.example.spendwise.ui.designsystem.spendwiseGlassSurfaceBrush
import com.example.spendwise.ui.theme.AppToast
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing

@Composable
fun NotificationsScreen(
    state: NotificationsUiState,
    onIntent: (NotificationsIntent) -> Unit,
    onPermissionGranted: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(SpendwiseSystemNotifier.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted && SpendwiseSystemNotifier.hasNotificationPermission(context)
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
            start = SpendwiseSpacing.screen,
            end = SpendwiseSpacing.screen,
            top = SpendwiseSpacing.md,
            bottom = SpendwiseSpacing.xl,
        ),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
            ) {
                SpendwiseGlassIconButton(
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
                SpendwiseGlassIconButton(
                    onClick = { onIntent(NotificationsIntent.RefreshReminders) },
                    icon = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.notifications_check_reminders),
                )
                if (visible.any { !it.isRead }) {
                    SpendwiseGlassIconButton(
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
                            hasPermission = SpendwiseSystemNotifier.hasNotificationPermission(context)
                        }
                    },
                )
            }
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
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
                            modifier = Modifier.size(SpendwiseDimensions.iconSm),
                        )
                        Spacer(modifier = Modifier.size(SpendwiseSpacing.xxs))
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
    SpendwiseCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm),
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
                    modifier = Modifier.size(SpendwiseDimensions.iconMd),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs),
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
                shape = SpendwiseShapes.badge,
                contentPadding = PaddingValues(
                    horizontal = SpendwiseSpacing.sm,
                    vertical = SpendwiseSpacing.xs,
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
    val isDark = isSpendwiseDarkSurface()
    val accent = MaterialTheme.colorScheme.primary
    val bgBrush = if (selected) {
        spendwiseGlassSurfaceBrush(
            isDark = isDark,
            topAlpha = if (isDark) 0.34f else 0.24f,
            bottomAlpha = if (isDark) 0.20f else 0.14f,
        )
    } else {
        spendwiseGlassSurfaceBrush(isDark = isDark)
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) accent.copy(alpha = if (isDark) 0.22f else 0.14f)
        else MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.44f else 0.72f),
        border = BorderStroke(
            SpendwiseDimensions.hairline,
            spendwiseGlassBorder(isDark = isDark, accentColor = if (selected) accent else null),
        ),
    ) {
        Row(
            modifier = Modifier
                .background(bgBrush)
                .background(spendwiseGlassSheen(isDark = isDark))
                .padding(horizontal = SpendwiseSpacing.sm, vertical = SpendwiseSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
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
    val isDark = isSpendwiseDarkSurface()
    val formattedTimestamp = remember(message.timestampMillis) {
        SpendwiseDateFormatter.formatDateTime(message.timestampMillis)
    }

    SpendwiseCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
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
                SpendwiseGlassPill(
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
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isTrash) {
                    Box(
                        modifier = Modifier
                            .clip(SpendwiseShapes.badge)
                            .border(
                                SpendwiseDimensions.hairline,
                                spendwiseGlassBorder(isDark = isDark),
                                SpendwiseShapes.badge,
                            )
                            .clickable(onClick = onRestore)
                            .padding(horizontal = SpendwiseSpacing.xs, vertical = SpendwiseSpacing.xxs),
                    ) {
                        Text(
                            text = stringResource(R.string.notifications_restore),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(SpendwiseShapes.badge)
                            .border(
                                SpendwiseDimensions.hairline,
                                spendwiseGlassBorder(
                                    isDark = isDark,
                                    accentColor = MaterialTheme.colorScheme.error,
                                ),
                                SpendwiseShapes.badge,
                            )
                            .clickable(onClick = onDelete)
                            .padding(horizontal = SpendwiseSpacing.xs, vertical = SpendwiseSpacing.xxs),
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
                            .clip(SpendwiseShapes.badge)
                            .border(
                                SpendwiseDimensions.hairline,
                                spendwiseGlassBorder(isDark = isDark),
                                SpendwiseShapes.badge,
                            )
                            .clickable(onClick = onTrash)
                            .padding(horizontal = SpendwiseSpacing.xs, vertical = SpendwiseSpacing.xxs),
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
