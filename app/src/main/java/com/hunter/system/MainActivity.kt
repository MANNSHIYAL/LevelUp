package com.hunter.system

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.hunter.system.block.WebShield
import com.hunter.system.link.LinkServer
import com.hunter.system.reminders.NotificationHelper
import com.hunter.system.reminders.Reminders
import com.hunter.system.ui.HunterApp
import com.hunter.system.ui.HunterTheme

class MainActivity : ComponentActivity() {

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            Reminders.scheduleAll(this)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.hunter.system.data.PlanHost.ensure(this)
        enableEdgeToEdge()
        NotificationHelper.ensureChannels(this)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            HunterTheme { HunterApp() }
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-plan alarms whenever the app is opened (also picks up permission changes).
        Reminders.scheduleAll(this)
        if (!WebShield.active) WebShield.startIfPermitted(this)
        LinkServer.ensureStarted(this)
    }
}
