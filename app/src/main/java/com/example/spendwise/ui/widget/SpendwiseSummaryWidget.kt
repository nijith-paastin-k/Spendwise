package com.example.spendwise.ui.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.spendwise.MainActivity
import com.example.spendwise.R
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.core.navigation.SpendwiseLaunchExtras
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.emi.EmiRepository
import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferenceRepository
import com.example.spendwise.domain.workbook.ImportedTransactionAnalytics
import com.example.spendwise.domain.workbook.ImportedTransactionStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.math.BigDecimal
import kotlinx.coroutines.flow.first

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SpendwiseWidgetEntryPoint {
    fun authRepository(): AuthRepository
    fun importedTransactionStore(): ImportedTransactionStore
    fun emiRepository(): EmiRepository
    fun currencyPreferenceRepository(): CurrencyPreferenceRepository
}

data class SpendwiseWidgetSnapshot(
    val periodLabel: String,
    val spentFormatted: String,
    val incomeFormatted: String,
    val netFormatted: String,
    val monthlyEmiFormatted: String,
    val activeEmiCount: Int,
    val hasData: Boolean,
)

class SpendwiseSummaryWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(RESPONSIVE_SIZES)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        provideContent {
            GlanceTheme {
                SpendwiseWidgetContent(snapshot = snapshot)
            }
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable,
    ) {
        AppLog.e(TAG, "onCompositionError :: Failed rendering widget $appWidgetId", throwable)
        val fallback = RemoteViews(context.packageName, R.layout.widget_error_fallback)
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }

    private suspend fun loadSnapshot(context: Context): SpendwiseWidgetSnapshot {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                SpendwiseWidgetEntryPoint::class.java,
            )
            val currencyPrefs = entryPoint.currencyPreferenceRepository().currencyPreferences.first()
            val activeAccountId = entryPoint.authRepository().currentAccount.first()?.id
            val transactions = entryPoint.importedTransactionStore().readTransactionsForAccount(activeAccountId)
            val emiPlans = entryPoint.emiRepository().plans.first()
            val summary = ImportedTransactionAnalytics.summarize(transactions, currencyPrefs)
            val latestMonth = summary.latestMonth
            val activeEmis = emiPlans.filterNot { it.isCompleted }
            val monthlyEmi = activeEmis.fold(BigDecimal.ZERO) { acc, plan -> acc + plan.monthlyAmount }
            val zero = CurrencyFormatter.format(BigDecimal.ZERO, currencyPrefs, allowCompact = true)

            SpendwiseWidgetSnapshot(
                periodLabel = latestMonth?.label.orEmpty(),
                spentFormatted = latestMonth?.expenseFormatted ?: zero,
                incomeFormatted = latestMonth?.incomeFormatted ?: zero,
                netFormatted = latestMonth?.netMovementFormatted ?: zero,
                monthlyEmiFormatted = CurrencyFormatter.format(monthlyEmi, currencyPrefs, allowCompact = true),
                activeEmiCount = activeEmis.size,
                hasData = summary.hasData || activeEmis.isNotEmpty(),
            )
        } catch (exception: Exception) {
            AppLog.e(TAG, "loadSnapshot :: Failed loading widget snapshot", exception)
            SpendwiseWidgetSnapshot(
                periodLabel = "",
                spentFormatted = "-",
                incomeFormatted = "-",
                netFormatted = "-",
                monthlyEmiFormatted = "-",
                activeEmiCount = 0,
                hasData = false,
            )
        }
    }

    companion object {
        private const val TAG = "SPENDWISE WIDGET"
        private val COMPACT_SIZE = DpSize(120.dp, 110.dp)
        private val WIDE_SIZE = DpSize(240.dp, 110.dp)
        private val LARGE_SIZE = DpSize(240.dp, 200.dp)
        val RESPONSIVE_SIZES = setOf(COMPACT_SIZE, WIDE_SIZE, LARGE_SIZE)
    }
}

@Composable
private fun SpendwiseWidgetContent(snapshot: SpendwiseWidgetSnapshot) {
    val context = LocalContext.current
    val size = LocalSize.current
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val addEntryIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(SpendwiseLaunchExtras.EXTRA_OPEN_ADD_ENTRY, true)
    }
    val isWide = size.width >= 200.dp
    val isLarge = size.height >= 170.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(16.dp)
            .background(GlanceTheme.colors.surface)
            .padding(14.dp)
            .clickable(actionStartActivity(openAppIntent)),
        verticalAlignment = Alignment.Top,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = context.getString(R.string.app_name),
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = context.getString(R.string.widget_add_entry_action),
                modifier = GlanceModifier
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .clickable(actionStartActivity(addEntryIntent)),
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = context.getString(R.string.widget_refresh_action),
                modifier = GlanceModifier
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .clickable(actionRunCallback<RefreshSummaryWidgetAction>()),
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        if (!snapshot.hasData) {
            Text(
                text = context.getString(R.string.widget_empty_hint),
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 12.sp,
                ),
            )
        } else {
            if (snapshot.periodLabel.isNotBlank()) {
                Text(
                    text = snapshot.periodLabel,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                    ),
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
            }

            if (isWide) {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    WidgetMetricBlock(
                        label = context.getString(R.string.widget_spent_label),
                        value = snapshot.spentFormatted,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    WidgetMetricBlock(
                        label = context.getString(R.string.widget_income_label),
                        value = snapshot.incomeFormatted,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                }
            } else {
                WidgetMetricBlock(
                    label = context.getString(R.string.widget_spent_label),
                    value = snapshot.spentFormatted,
                )
            }

            if (isLarge) {
                Spacer(modifier = GlanceModifier.height(10.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    WidgetMetricBlock(
                        label = context.getString(R.string.widget_net_label),
                        value = snapshot.netFormatted,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    WidgetMetricBlock(
                        label = context.getString(R.string.widget_emi_label),
                        value = snapshot.monthlyEmiFormatted,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetMetricBlock(
    label: String,
    value: String,
    modifier: GlanceModifier = GlanceModifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 11.sp,
            ),
        )
        Text(
            text = value,
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

class RefreshSummaryWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        SpendwiseSummaryWidget().update(context, glanceId)
    }
}

object SpendwiseWidgetUpdater {
    suspend fun updateAll(context: Context) {
        try {
            SpendwiseSummaryWidget().updateAll(context)
        } catch (exception: Exception) {
            AppLog.e("SPENDWISE WIDGET", "updateAll :: Failed updating widgets", exception)
        }
    }
}
