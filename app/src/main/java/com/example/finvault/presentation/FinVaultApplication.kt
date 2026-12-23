package com.example.finvault.presentation

import android.app.Application
import com.example.finvault.presentation.utils.EmiReminderWorker
import com.example.finvault.presentation.utils.ExchangeRateRefreshWorker
import com.example.finvault.presentation.utils.FinVaultSystemNotifier
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class FinVaultApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FinVaultSystemNotifier.ensureChannels(this)
        EmiReminderWorker.schedulePeriodic(this)
        ExchangeRateRefreshWorker.schedulePeriodic(this)
    }
}
