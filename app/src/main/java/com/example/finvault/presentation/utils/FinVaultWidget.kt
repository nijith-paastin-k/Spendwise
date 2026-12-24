package com.example.finvault.presentation.utils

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
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.core.net.toUri
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.graphics.Color
import com.example.finvault.presentation.MainActivity
import com.example.finvault.R

import com.example.finvault.domain.model.AuthRepository
import com.example.finvault.domain.model.BudgetPreferenceRepository
import com.example.finvault.domain.model.CurrencyFormatter
import com.example.finvault.domain.model.CurrencyPreferenceRepository
import com.example.finvault.domain.model.EmiRepository
import com.example.finvault.domain.repository.ImportedTransactionStore
import com.example.finvault.domain.usecase.CashFlowForecast
import com.example.finvault.domain.usecase.ImportedTransactionAnalytics
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.math.BigDecimal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@EntryPoint
@InstallIn(SingletonComponent::class)
interface FinVaultWidgetEntryPoint {
    fun authRepository(): AuthRepository
    fun importedTransactionStore(): ImportedTransactionStore
    fun emiRepository(): EmiRepository
    fun budgetPreferenceRepository(): BudgetPreferenceRepository
    fun currencyPreferenceRepository(): CurrencyPreferenceRepository
}

data class FinVaultWidgetSnapshot(
    val periodLabel: String,
    val spentFormatted: String,
    val incomeFormatted: String,
    val netFormatted: String,
    val netIsNegative: Boolean,
    val monthlyEmiFormatted: String,
    val activeEmiCount: Int,
    val hasBudget: Boolean,
    val budgetUsedFraction: Float,
    val budgetStatusLabel: String,
    val budgetIsOver: Boolean,
    val hasData: Boolean,
)

private object WidgetColors {
    val cardBg = ColorProvider(day = Color(0xFFF7F9F5), night = Color(0xFF111820))
    val tileBg = ColorProvider(day = Color(0xFFEDF1EB), night = Color(0xFF1B232E))
    val brand = ColorProvider(day = Color(0xFF14191F), night = Color(0xFFC6FF3D))
    val textMuted = ColorProvider(day = Color(0xFF525C66), night = Color(0xFF9AA6AE))
    val income = ColorProvider(day = Color(0xFF1F6E47), night = Color(0xFF91D5AE))
    val expense = ColorProvider(day = Color(0xFFAD3A46), night = Color(0xFFFFB4AB))
    val track = ColorProvider(day = Color(0xFFDCE2DC), night = Color(0xFF293340))
    val pillBg = ColorProvider(day = Color(0xFFE4F5B8), night = Color(0xFF24310D))
}

class FinVaultSummaryWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(RESPONSIVE_SIZES)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        provideContent {
            GlanceTheme {
                FinVaultWidgetContent(snapshot = snapshot)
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

    private suspend fun loadSnapshot(context: Context): FinVaultWidgetSnapshot {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                FinVaultWidgetEntryPoint::class.java,
            )
            val currencyPrefs = entryPoint.currencyPreferenceRepository().currencyPreferences.first()
            val budgetPrefs = entryPoint.budgetPreferenceRepository().budgetPreferences.first()
            val activeAccountId = entryPoint.authRepository().currentAccount.first()?.id
            val transactions = entryPoint.importedTransactionStore().readTransactionsForAccount(activeAccountId)
            val emiPlans = entryPoint.emiRepository().plans.first()
            val summary = ImportedTransactionAnalytics.summarize(transactions, currencyPrefs)
            val latestMonth = summary.latestMonth
            val activeEmis = emiPlans.filterNot { it.isCompleted }
            val monthlyEmi = activeEmis.fold(BigDecimal.ZERO) { acc, plan -> acc + plan.monthlyAmount }
            val zero = CurrencyFormatter.format(BigDecimal.ZERO, currencyPrefs, allowCompact = true)

            val forecast = CashFlowForecast.calculate(
                transactions = transactions,
                budgetPreferences = budgetPrefs,
                activeMonthlyEmi = monthlyEmi,
            )
            val budgetLimit = budgetPrefs.monthlyOverallBudget?.takeIf { it > BigDecimal.ZERO }
            val budgetUsedFraction = if (budgetLimit != null) {
                forecast.spentInCycle
                    .divide(budgetLimit, 4, java.math.RoundingMode.HALF_UP)
                    .toFloat()
                    .coerceIn(0f, 1f)
            } else {
                0f
            }
            val budgetStatusLabel = if (forecast.hasBudget && forecast.remainingBudget != null) {
                val formatted = CurrencyFormatter.format(
                    forecast.remainingBudget.abs(),
                    currencyPrefs,
                    allowCompact = true,
                )
                if (forecast.isOverBudget) {
                    "${context.getString(R.string.widget_budget_over_label)} $formatted"
                } else {
                    "${context.getString(R.string.widget_budget_remaining_label)} $formatted"
                }
            } else {
                ""
            }

            FinVaultWidgetSnapshot(
                periodLabel = latestMonth?.label.orEmpty(),
                spentFormatted = latestMonth?.expenseFormatted ?: zero,
                incomeFormatted = latestMonth?.incomeFormatted ?: zero,
                netFormatted = latestMonth?.netMovementFormatted ?: zero,
                netIsNegative = latestMonth != null && latestMonth.income < latestMonth.expense,
                monthlyEmiFormatted = CurrencyFormatter.format(monthlyEmi, currencyPrefs, allowCompact = true),
                activeEmiCount = activeEmis.size,
                hasBudget = forecast.hasBudget && forecast.remainingBudget != null,
                budgetUsedFraction = budgetUsedFraction,
                budgetStatusLabel = budgetStatusLabel,
                budgetIsOver = forecast.isOverBudget,
                hasData = summary.hasData || activeEmis.isNotEmpty(),
            )
        } catch (exception: Exception) {
            AppLog.e(TAG, "loadSnapshot :: Failed loading widget snapshot", exception)
            FinVaultWidgetSnapshot(
                periodLabel = "",
                spentFormatted = "-",
                incomeFormatted = "-",
                netFormatted = "-",
                netIsNegative = false,
                monthlyEmiFormatted = "-",
                activeEmiCount = 0,
                hasBudget = false,
                budgetUsedFraction = 0f,
                budgetStatusLabel = "",
                budgetIsOver = false,
                hasData = false,
            )
        }
    }

    companion object {
        private const val TAG = "FINVAULT WIDGET"
        private val COMPACT_SIZE = DpSize(120.dp, 110.dp)
        private val WIDE_SIZE = DpSize(240.dp, 110.dp)
        private val LARGE_SIZE = DpSize(240.dp, 200.dp)
        val RESPONSIVE_SIZES = setOf(COMPACT_SIZE, WIDE_SIZE, LARGE_SIZE)
    }
}

@Composable
private fun FinVaultWidgetContent(snapshot: FinVaultWidgetSnapshot) {
    val context = LocalContext.current
    val size = LocalSize.current
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        action = FinVaultWidgetUpdater.ACTION_OPEN_APP
        data = "finvault://widget/open".toUri()
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val addEntryIntent = Intent(context, MainActivity::class.java).apply {
        action = FinVaultWidgetUpdater.ACTION_ADD_ENTRY
        data = "finvault://widget/add".toUri()
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(FinVaultLaunchExtras.EXTRA_OPEN_ADD_ENTRY, true)
    }
    val isWide = size.width >= 200.dp
    val isLarge = size.height >= 170.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(20.dp)
            .background(WidgetColors.cardBg)
            .padding(14.dp)
            .clickable(actionStartActivity(openAppIntent)),
        verticalAlignment = Alignment.Top,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = context.getString(R.string.app_name),
                    style = TextStyle(
                        color = WidgetColors.brand,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                if (snapshot.periodLabel.isNotBlank()) {
                    Text(
                        text = snapshot.periodLabel,
                        style = TextStyle(
                            color = WidgetColors.textMuted,
                            fontSize = 10.sp,
                        ),
                    )
                }
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            Box(
                modifier = GlanceModifier
                    .cornerRadius(10.dp)
                    .background(WidgetColors.pillBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .clickable(actionStartActivity(addEntryIntent)),
            ) {
                Text(
                    text = context.getString(R.string.widget_add_entry_action),
                    style = TextStyle(
                        color = WidgetColors.brand,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = "↻",
                modifier = GlanceModifier
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .clickable(actionRunCallback<RefreshSummaryWidgetAction>()),
                style = TextStyle(
                    color = WidgetColors.textMuted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        if (!snapshot.hasData) {
            Text(
                text = context.getString(R.string.widget_empty_hint),
                style = TextStyle(
                    color = WidgetColors.textMuted,
                    fontSize = 12.sp,
                ),
            )
        } else {
            if (isWide) {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    WidgetMetricTile(
                        label = context.getString(R.string.widget_spent_label),
                        value = snapshot.spentFormatted,
                        valueColor = WidgetColors.expense,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    WidgetMetricTile(
                        label = context.getString(R.string.widget_income_label),
                        value = snapshot.incomeFormatted,
                        valueColor = WidgetColors.income,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                }
            } else {
                WidgetMetricTile(
                    label = context.getString(R.string.widget_spent_label),
                    value = snapshot.spentFormatted,
                    valueColor = WidgetColors.expense,
                    modifier = GlanceModifier.fillMaxWidth(),
                )
            }

            if (isLarge) {
                Spacer(modifier = GlanceModifier.height(8.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    WidgetMetricTile(
                        label = context.getString(R.string.widget_net_label),
                        value = snapshot.netFormatted,
                        valueColor = if (snapshot.netIsNegative) WidgetColors.expense else WidgetColors.income,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    WidgetMetricTile(
                        label = if (snapshot.activeEmiCount > 0) {
                            "${context.getString(R.string.widget_emi_label)} (${snapshot.activeEmiCount})"
                        } else {
                            context.getString(R.string.widget_emi_label)
                        },
                        value = snapshot.monthlyEmiFormatted,
                        valueColor = WidgetColors.brand,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                }

                if (snapshot.hasBudget) {
                    Spacer(modifier = GlanceModifier.height(10.dp))
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = snapshot.budgetStatusLabel,
                            style = TextStyle(
                                color = if (snapshot.budgetIsOver) WidgetColors.expense else WidgetColors.textMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                        Spacer(modifier = GlanceModifier.defaultWeight())
                        Text(
                            text = "${(snapshot.budgetUsedFraction * 100f).toInt()}%",
                            style = TextStyle(
                                color = if (snapshot.budgetIsOver) WidgetColors.expense else WidgetColors.brand,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    WidgetProgressBar(
                        fraction = snapshot.budgetUsedFraction,
                        isOver = snapshot.budgetIsOver,
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetMetricTile(
    label: String,
    value: String,
    valueColor: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
) {
    Column(
        modifier = modifier
            .cornerRadius(12.dp)
            .background(WidgetColors.tileBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = WidgetColors.textMuted,
                fontSize = 10.sp,
            ),
            maxLines = 1,
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = value,
            style = TextStyle(
                color = valueColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun WidgetProgressBar(
    fraction: Float,
    isOver: Boolean,
) {
    val segments = 10
    val filledSegments = when {
        fraction <= 0f -> 0
        else -> (fraction.coerceIn(0f, 1f) * segments).toInt().coerceIn(1, segments)
    }
    val fillColor = if (isOver) WidgetColors.expense else WidgetColors.brand
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until segments) {
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .height(6.dp)
                    .cornerRadius(3.dp)
                    .background(if (index < filledSegments) fillColor else WidgetColors.track),
            ) {}
            if (index < segments - 1) {
                Spacer(modifier = GlanceModifier.width(2.dp))
            }
        }
    }
}

class RefreshSummaryWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        FinVaultSummaryWidget().update(context, glanceId)
    }
}

object FinVaultWidgetUpdater {
    const val ACTION_OPEN_APP = "com.example.finvault.widget.ACTION_OPEN_APP"
    const val ACTION_ADD_ENTRY = "com.example.finvault.widget.ACTION_ADD_ENTRY"

    private const val UPDATE_DEBOUNCE_MS = 180L
    private val updateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pendingJob: Job? = null
    private val jobLock = Any()

    fun requestUpdate(context: Context) {
        val appContext = context.applicationContext
        synchronized(jobLock) {
            pendingJob?.cancel()
            pendingJob = updateScope.launch {
                delay(UPDATE_DEBOUNCE_MS.milliseconds)
                updateAll(appContext)
            }
        }
    }

    suspend fun updateAll(context: Context) {
        try {
            FinVaultSummaryWidget().updateAll(context)
        } catch (exception: Exception) {
            AppLog.e("FINVAULT WIDGET", "updateAll :: Failed updating widgets", exception)
        }
    }
}

class FinVaultSummaryWidgetReceiver : androidx.glance.appwidget.GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FinVaultSummaryWidget()
}
