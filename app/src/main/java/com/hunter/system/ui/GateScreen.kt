package com.hunter.system.ui

import android.content.Context
import android.content.Intent
import android.app.admin.DevicePolicyManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hunter.system.block.BlockConfig
import com.hunter.system.block.BlockDefaults
import com.hunter.system.block.BlockPolicy
import com.hunter.system.block.BlockStore
import com.hunter.system.block.GuardStatus
import com.hunter.system.data.GameState
import com.hunter.system.data.Phase
import com.hunter.system.data.PomodoroState
import java.time.LocalDateTime

private fun launch(ctx: Context, intent: Intent) {
    try {
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        // Settings page not available on this phone.
    }
}

private fun installed(ctx: Context, pkg: String): Boolean = try {
    ctx.packageManager.getPackageInfo(pkg, 0)
    true
} catch (e: Exception) {
    false
}

@Composable
fun GateScreen(
    now: LocalDateTime,
    state: GameState,
    pomo: PomodoroState?,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val cfg: BlockConfig = BlockStore.load(ctx)
    val guardOn = GuardStatus.isGuardEnabled(ctx)
    val adminOn = GuardStatus.isAdminActive(ctx)
    val usedMs = BlockStore.usedMs(ctx)
    val budget = BlockPolicy.budgetMin(cfg, state, now.toLocalDate())
    val usedMin = usedMs / 60_000L
    val leftMin = (budget - usedMin).coerceAtLeast(0)
    val verdict = BlockPolicy.check(cfg, state, pomo, now, usedMs)
    val open = verdict is BlockPolicy.Verdict.Allow

    LazyColumn(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.height(12.dp))
            Text("THE GATE", style = MaterialTheme.typography.titleLarge, color = HunterColors.Neon)
            DimText("Social media is a dungeon. You may enter only in free windows, and only for a limited time.")
        }

        item {
            val accent = if (open) HunterColors.Green else HunterColors.Danger
            SystemPanel(accent = accent, pulse = !open) {
                PanelTitle(if (open) "GATE OPEN" else "GATE SEALED", accent)
                Spacer(Modifier.height(8.dp))
                when (verdict) {
                    is BlockPolicy.Verdict.Allow ->
                        Text("You may enter. The clock is running while you are inside.", style = MaterialTheme.typography.titleMedium)
                    is BlockPolicy.Verdict.Deny -> {
                        Text(verdict.title, color = HunterColors.Danger, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(4.dp))
                        Text(verdict.reason, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(12.dp))
                GlowBar(
                    if (budget == 0) 1f else usedMin.toFloat() / budget,
                    colors = if (leftMin <= 5) listOf(HunterColors.Danger, HunterColors.Ember) else listOf(HunterColors.Green, HunterColors.Neon)
                )
                Spacer(Modifier.height(4.dp))
                DimText("Used $usedMin of $budget min today · $leftMin min left")
                Spacer(Modifier.height(4.dp))
                DimText("Free windows: chores time and leisure slots only. Never during office, study, workouts or while a penalty is pending.")
            }
        }

        item {
            val accent = if (guardOn && adminOn) HunterColors.Green else HunterColors.Danger
            SystemPanel(accent = accent) {
                PanelTitle("GUARD SETUP", accent)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (guardOn) "Hunter Guard: ON" else "Hunter Guard: OFF. Nothing is blocked.",
                    color = if (guardOn) HunterColors.Green else HunterColors.Danger,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!guardOn) {
                    Spacer(Modifier.height(4.dp))
                    DimText("Open Accessibility, find Hunter Guard under installed or downloaded apps, and switch it on. The app uses this only to see which app is open.")
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { launch(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                        colors = ButtonDefaults.buttonColors(containerColor = HunterColors.Neon, contentColor = HunterColors.Bg)
                    ) { Text("TURN ON GUARD") }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (adminOn) "Uninstall shield: ON" else "Uninstall shield: OFF",
                    color = if (adminOn) HunterColors.Green else HunterColors.Danger,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!adminOn) {
                    Spacer(Modifier.height(4.dp))
                    DimText("Stops the app being uninstalled while the shield is on.")
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            launch(
                                ctx,
                                Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, GuardStatus.adminComponent(ctx))
                                    .putExtra(
                                        DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                        "Prevents the Hunter System from being uninstalled on a weak moment."
                                    )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HunterColors.Violet, contentColor = HunterColors.Text)
                    ) { Text("RAISE SHIELD") }
                }
                Spacer(Modifier.height(10.dp))
                DimText(
                    if (cfg.tamperLock) "Tamper lock: ON. Settings for this app are sealed."
                    else "Tamper lock: OFF. Until the desktop controller arrives (Step 6), you can still switch Guard off in Settings. That is on you, Hunter."
                )
            }
        }

        item {
            SystemPanel(accent = HunterColors.Violet) {
                PanelTitle("SEALED APPS", HunterColors.Violet)
                Spacer(Modifier.height(8.dp))
                BlockDefaults.apps.filterKeys { it in cfg.blockedApps }.forEach { (pkg, name) ->
                    val here = installed(ctx, pkg)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, style = MaterialTheme.typography.bodyLarge, color = if (here) HunterColors.Text else HunterColors.Dim)
                        Text(
                            if (here) "SEALED" else "not installed",
                            color = if (here) HunterColors.Danger else HunterColors.Dim,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Spacer(Modifier.height(6.dp))
                DimText("Budget ${cfg.dailyBudgetMin} min/day (rules v${cfg.version}). There is no button here to change this list. Changes will only come from the desktop controller.")
            }
        }

        item { ReminderPanel() }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
