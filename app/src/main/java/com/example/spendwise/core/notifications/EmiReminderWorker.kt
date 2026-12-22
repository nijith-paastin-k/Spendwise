package com.example.spendwise.core.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.emi.EmiRepository
import com.example.spendwise.domain.notifications.EmiReminderGenerator
import com.example.spendwise.domain.notifications.NotificationMessageRepository
import com.example.spendwise.domain.preferences.BudgetAlertEvaluator
import com.example.spendwise.domain.preferences.BudgetPreferenceRepository
import com.example.spendwise.domain.preferences.CurrencyPreferenceRepository
import com.example.spendwise.domain.preferences.NotificationPreferenceRepository
import com.example.spendwise.domain.workbook.ImportedTransactionStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

@EntryPoint
@InstallIn(SingletonComponent::class)
interface EmiReminderEntryPoint {
    fun authRepository(): AuthRepository
    fun emiRepository(): EmiRepository
    fun importedTransactionStore(): ImportedTransactionStore
    fun budgetPreferenceRepository(): BudgetPreferenceRepository
    fun notificationMessageRepository(): NotificationMessageRepository
    fun notificationPreferenceRepository(): NotificationPreferenceRepository
    fun currencyPreferenceRepository(): CurrencyPreferenceRepository
}

class EmiReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                EmiReminderEntryPoint::class.java,
            )
            val today = EmiReminderGenerator.currentUtcDateString()
            val nowMillis = System.currentTimeMillis()
            val plans = entryPoint.emiRepository().plans.first()
            val prefs = entryPoint.notificationPreferenceRepository().notificationPreferences.first()
            val currencyPrefs = entryPoint.currencyPreferenceRepository().currencyPreferences.first()
            val budgetPrefs = entryPoint.budgetPreferenceRepository().budgetPreferences.first()
            val activeAccountId = entryPoint.authRepository().currentAccount.first()?.id
            val transactions = entryPoint.importedTransactionStore().readTransactionsForAccount(activeAccountId)
            val messageRepo = entryPoint.notificationMessageRepository()

            val emiAlerts = EmiReminderGenerator.generate(
                plans = plans,
                asOfDate = today,
                currencyPreferences = currencyPrefs,
                nowMillis = nowMillis,
            )
            val budgetAlerts = BudgetAlertEvaluator.generateThresholdAlerts(
                transactions = transactions,
                budgetPreferences = budgetPrefs,
                asOfDate = today,
                currencyPreferences = currencyPrefs,
                nowMillis = nowMillis,
            )
            val newlyAdded = messageRepo.addMessagesIfAbsent(emiAlerts + budgetAlerts)
            newlyAdded
                .filter { it.category in prefs.enabledCategories }
                .forEach { message ->
                    SpendwiseSystemNotifier.postNotification(applicationContext, message)
                }
            Result.success()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            AppLog.e(TAG, "doWork :: Failed checking EMI and budget reminders", exception)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "EMI REMINDER WORKER"
        private const val PERIODIC_WORK_NAME = "emi_reminders_periodic"
        private const val IMMEDIATE_WORK_NAME = "emi_reminders_immediate"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<EmiReminderWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun runNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<EmiReminderWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
