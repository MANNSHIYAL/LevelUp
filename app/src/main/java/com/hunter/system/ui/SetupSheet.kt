package com.hunter.system.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hunter.system.block.GuardStatus
import java.time.LocalDateTime

/** What still has to be switched on. Nothing here locks you in: every item can be turned off in Android settings. */
object SetupChecks {
    fun missing(ctx: Context): List<String> {
        val out = ArrayList<String>()
        if (!GuardStatus.isGuardEnabled(ctx)) out.add("Hunter Guard (blocks apps and websites)")
        return out
    }
}

private fun open(ctx: Context, intent: Intent) {
    try {
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        // That settings page does not exist on this phone.
    }
}

/** Small card on the status screen: the Guard is on, or how to turn it on. */
@Composable
fun GuardCard(onOpenSetup: () -> Unit) {
    val ctx = LocalContext.current
    val missing = SetupChecks.missing(ctx)
    if (missing.isEmpty()) {
        GlassCard(accent = HunterColors.Green) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("◈ GUARD ON", color = HunterColors.Green, style = MaterialTheme.typography.labelLarge)
                    DimText("Sealed apps and websites are enforced. Edit them on the GATE tab.")
                }
                TextButton(onClick = onOpenSetup) { Text("SETUP", color = HunterColors.Dim) }
            }
        }
    } else {
        GlassCard(accent = HunterColors.Danger) {
            Column {
                Text("[ GUARD IS OFF ]", color = HunterColors.Danger, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                DimText("Apps and websites are NOT being blocked until you turn the Guard on.")
                Spacer(Modifier.height(10.dp))
                HunterButton("OPEN SETUP", HunterColors.Danger, pulse = true, onClick = onOpenSetup)
            }
        }
    }
}

@Composable
private fun Step(n: Int, title: String, done: Boolean, content: @Composable () -> Unit) {
    val c = if (done) HunterColors.Green else HunterColors.Neon
    GlassCard(accent = c) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (done) "✔" else "$n", color = c, style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(32.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Chip(if (done) "DONE" else "TO DO", c)
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

/** Android needs the person holding the phone to switch the Guard on. */
@Composable
fun SetupSheet(now: LocalDateTime, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val guardOn = GuardStatus.isGuardEnabled(ctx)

    Box(
        Modifier
            .fillMaxSize()
            .background(HunterColors.Bg.copy(alpha = 0.97f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
    ) {
        LazyColumn(
            modifier = Modifier.statusBarsPadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("SETUP", style = MaterialTheme.typography.headlineMedium, color = HunterColors.Neon)
                        DimText("Two switches. You stay in full control: both can be turned off in Android settings at any time.")
                    }
                    TextButton(onClick = onClose) { Text("CLOSE", color = HunterColors.Dim) }
                }
            }
            item {
                Step(1, "Hunter Guard", guardOn) {
                    DimText("Blocks the sealed apps, and sealed websites in Chrome, Samsung Internet, Firefox, Brave and Edge. It only reads which app is open and the browser's address bar. It does not use a VPN.")
                    if (!guardOn) {
                        Spacer(Modifier.height(8.dp))
                        HunterButton("OPEN ACCESSIBILITY", HunterColors.Neon) {
                            open(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                        Spacer(Modifier.height(6.dp))
                        DimText("Find Hunter Guard in the list and switch it on.")
                    }
                    Spacer(Modifier.height(8.dp))
                    DimText("Banking apps: a few banks refuse to open while any accessibility service is on. If yours does, switch the Guard off in Accessibility settings while you bank, then back on.")
                }
            }
            item {
                Step(2, "Quest alerts", com.hunter.system.reminders.NotificationHelper.areEnabled(ctx)) {
                    ReminderPanel()
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
