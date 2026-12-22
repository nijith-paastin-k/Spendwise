package com.example.spendwise.core.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.domain.preferences.CurrencyPreferenceRepository
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.preferences.ExchangeRateRepository
import com.example.spendwise.ui.widget.SpendwiseWidgetUpdater
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ExchangeRateRefreshEntryPoint {
    fun currencyPreferenceRepository(): CurrencyPreferenceRepository
    fun exchangeRateRepository(): ExchangeRateRepository
}

class ExchangeRateRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                ExchangeRateRefreshEntryPoint::class.java,
            )
            val prefsRepo = entryPoint.currencyPreferenceRepository()
            val prefs = prefsRepo.currencyPreferences.first()
            if (!shouldRefreshRates(prefs, System.currentTimeMillis())) {
                return Result.success()
            }
            val result = entryPoint.exchangeRateRepository().fetchLatestRates(prefs.baseCurrency)
            result.fold(
                onSuccess = { snapshot ->
                    val latest = prefsRepo.currencyPreferences.first()
                    if (latest.baseCurrency == snapshot.baseCurrency) {
                        prefsRepo.setCurrencyPreferences(
                            latest.copy(
                                exchangeRates = snapshot.rates,
                                ratesUpdatedAtMillis = snapshot.updatedAtMillis,
                            ),
                        )
                    }
                    SpendwiseWidgetUpdater.updateAll(applicationContext)
                    Result.success()
                },
                onFailure = { error ->
                    AppLog.w(TAG, "doWork :: Failed refreshing exchange rates", error)
                    Result.retry()
                },
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            AppLog.e(TAG, "doWork :: Unexpected error refreshing exchange rates", exception)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "RATE REFRESH WORKER"
        private const val PERIODIC_WORK_NAME = "exchange_rate_refresh_periodic"
        const val STALE_AFTER_MILLIS = 23L * 60L * 60L * 1000L

        fun shouldRefreshRates(
            preferences: CurrencyPreferences,
            nowMillis: Long,
        ): Boolean {
            if (!preferences.convertAmounts) return false
            val updatedAt = preferences.ratesUpdatedAtMillis ?: return true
            return preferences.exchangeRates.isEmpty() || (nowMillis - updatedAt) >= STALE_AFTER_MILLIS
        }

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<ExchangeRateRefreshWorker>(
                repeatInterval = 24,
                repeatIntervalTimeUnit = TimeUnit.HOURS,
            )
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
