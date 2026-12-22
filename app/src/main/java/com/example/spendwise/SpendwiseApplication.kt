package com.example.spendwise

import android.app.Application
import com.example.spendwise.core.notifications.EmiReminderWorker
import com.example.spendwise.core.notifications.SpendwiseSystemNotifier
import com.example.spendwise.core.work.ExchangeRateRefreshWorker
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SpendwiseApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SpendwiseSystemNotifier.ensureChannels(this)
        EmiReminderWorker.schedulePeriodic(this)
        ExchangeRateRefreshWorker.schedulePeriodic(this)
    }
}
