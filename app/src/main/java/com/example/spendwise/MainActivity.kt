package com.example.spendwise

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.example.spendwise.core.notifications.SpendwiseSystemNotifier
import com.example.spendwise.ui.navigation.SpendwiseApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private var openNotificationsTrigger by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra(SpendwiseSystemNotifier.EXTRA_OPEN_NOTIFICATIONS, false) == true) {
            openNotificationsTrigger++
        }
        enableEdgeToEdge()
        setContent {
            SpendwiseApp(openNotificationsTrigger = openNotificationsTrigger)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(SpendwiseSystemNotifier.EXTRA_OPEN_NOTIFICATIONS, false)) {
            openNotificationsTrigger++
        }
    }
}
