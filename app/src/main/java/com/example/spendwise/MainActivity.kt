package com.example.spendwise

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import com.example.spendwise.core.navigation.SpendwiseLaunchExtras
import com.example.spendwise.core.notifications.SpendwiseSystemNotifier
import com.example.spendwise.ui.navigation.SpendwiseApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private var openNotificationsTrigger by mutableIntStateOf(0)
    private var openAddEntryTrigger by mutableIntStateOf(0)
    private var openAnalysisTrigger by mutableIntStateOf(0)
    private var openEmisTrigger by mutableIntStateOf(0)
    private var sharedImportUri by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleLaunchIntent(intent)
        enableEdgeToEdge()
        setContent {
            SpendwiseApp(
                openNotificationsTrigger = openNotificationsTrigger,
                openAddEntryTrigger = openAddEntryTrigger,
                openAnalysisTrigger = openAnalysisTrigger,
                openEmisTrigger = openEmisTrigger,
                sharedImportUri = sharedImportUri,
                onSharedImportConsumed = { sharedImportUri = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(SpendwiseSystemNotifier.EXTRA_OPEN_NOTIFICATIONS, false)) {
            openNotificationsTrigger++
        }
        if (intent.getBooleanExtra(SpendwiseLaunchExtras.EXTRA_OPEN_ADD_ENTRY, false)) {
            openAddEntryTrigger++
        }
        if (intent.getBooleanExtra(SpendwiseLaunchExtras.EXTRA_OPEN_ANALYSIS, false)) {
            openAnalysisTrigger++
        }
        if (intent.getBooleanExtra(SpendwiseLaunchExtras.EXTRA_OPEN_EMIS, false)) {
            openEmisTrigger++
        }
        if (intent.action == Intent.ACTION_SEND) {
            val streamUri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            if (streamUri != null) {
                sharedImportUri = streamUri.toString()
            }
        }
    }
}
