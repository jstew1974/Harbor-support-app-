package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.example.core.configureAppCheck
import com.example.notifications.MedicationReminderWorker
import com.example.ui.AppNavigation
import com.example.ui.theme.HarborTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        // Ensure medication reminder notification channel exists
        runCatching { MedicationReminderWorker.ensureNotificationChannel(this) }

        val initialTab = intent?.getStringExtra(MedicationReminderWorker.EXTRA_OPEN_TAB)

        enableEdgeToEdge()
        setContent {
            HarborTheme {
                AppNavigation(initialTab = initialTab)
            }
        }
    }
}
