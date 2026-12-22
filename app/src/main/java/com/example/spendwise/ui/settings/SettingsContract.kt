package com.example.spendwise.ui.settings

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.spendwise.R

enum class SettingEntry(
    @StringRes val titleRes: Int,
    @StringRes val supportingTextRes: Int,
    val icon: ImageVector? = null,
    val iconText: String? = null
) {
    CURRENCY(R.string.currency, R.string.currency_summary, iconText = "₹"),
    CATEGORIES(
        R.string.categories,
        R.string.categories_summary,
        icon = Icons.AutoMirrored.Filled.List
    ),
    PAYMENT_METHODS(
        R.string.payment_methods,
        R.string.payment_methods_summary,
        icon = Icons.Filled.ShoppingCart
    ),
    NOTIFICATIONS(
        R.string.notifications,
        R.string.notifications_summary,
        icon = Icons.Filled.Notifications
    ),
    EXPORT(
        R.string.export_data,
        R.string.export_summary,
        icon = Icons.Filled.Share
    ),
    BACKUP(
        R.string.local_backup,
        R.string.backup_summary,
        icon = Icons.Filled.Refresh
    ),
    PRIVACY(
        R.string.privacy,
        R.string.privacy_summary,
        icon = Icons.Filled.Lock
    ),
    ABOUT(
        R.string.about_spendwise,
        R.string.about_summary,
        icon = Icons.Filled.Info
    ),
    ACCOUNT(
        R.string.account_access_title,
        R.string.account_access_summary,
        icon = Icons.Filled.Lock
    ),
    APP_LOCK(
        R.string.app_lock_title,
        R.string.app_lock_summary,
        icon = Icons.Filled.Lock
    )
}
