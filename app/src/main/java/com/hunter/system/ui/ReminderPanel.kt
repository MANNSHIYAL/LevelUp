package com.hunter.system.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hunter.system.reminders.NotificationHelper
import com.hunter.system.reminders.Reminders

private fun open(ctx: Context, intent: Intent) {
    try {
        ctx.startActivity(intent)
    } catch (e: Exception) {
        // Settings screen not available on this phone.
    }
}

@Composable
fun ReminderPanel() {
    val ctx = LocalContext.current
    val notifOn = NotificationHelper.areEnabled(ctx)
    val exactOn = Reminders.canScheduleExact(ctx)
    val healthy = notifOn && exactOn
    val accent = if (healthy) HunterColors.Green else HunterColors.Danger

    SystemPanel(accent = accent) {
        PanelTitle("ALERTS", accent)
        Spacer(Modifier.height(8.dp))
        Text(
            if (notifOn) "Notifications: ON" else "Notifications: OFF. You will miss every quest.",
            color = if (notifOn) HunterColors.Green else HunterColors.Danger,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            if (exactOn) "Exact alarms: ON" else "Exact alarms: OFF. Alerts may arrive late.",
            color = if (exactOn) HunterColors.Green else HunterColors.Danger,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(4.dp))
        DimText("Each quest alerts 5 min before it opens, when it opens, and shortly before its deadline.")
        Spacer(Modifier.height(10.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    NotificationHelper.show(
                        ctx, 9001,
                        "[ SYSTEM ] Test alert",
                        "Alerts are working. Now go clear a quest, Hunter."
                    )
                },
                modifier = Modifier.weight(1f)
            ) { Text("TEST", style = MaterialTheme.typography.labelSmall) }

            OutlinedButton(
                onClick = {
                    open(
                        ctx,
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                    )
                },
                modifier = Modifier.weight(1f)
            ) { Text("NOTIFS", style = MaterialTheme.typography.labelSmall) }

            OutlinedButton(
                onClick = { open(ctx, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
                modifier = Modifier.weight(1f)
            ) { Text("BATTERY", style = MaterialTheme.typography.labelSmall) }
        }

        if (!exactOn && Build.VERSION.SDK_INT >= 31) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    open(
                        ctx,
                        Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:${ctx.packageName}")
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("ALLOW EXACT ALARMS", style = MaterialTheme.typography.labelSmall) }
        }

        Spacer(Modifier.height(8.dp))
        DimText("Tip: on Xiaomi, Oppo, Vivo, Realme and Samsung phones, set this app's battery to Unrestricted and turn on Autostart, or alerts can be killed.")
    }
}
