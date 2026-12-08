package com.hunter.system.ui

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hunter.system.block.BlockConfig
import com.hunter.system.block.BlockDefaults
import com.hunter.system.block.BlockPolicy
import com.hunter.system.block.BlockStore
import com.hunter.system.block.GuardStatus
import com.hunter.system.block.WebShield
import com.hunter.system.data.GameState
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
    val shieldOn = WebShield.active
    val usedMs = BlockStore.usedMs(ctx)
    val budget = BlockPolicy.budgetMin(cfg, state, now.toLocalDate())
    val usedMin = usedMs / 60_000L
    val leftMin = (budget - usedMin).coerceAtLeast(0)
    val verdict = BlockPolicy.check(cfg, state, pomo, now, usedMs)
    val open = verdict is BlockPolicy.Verdict.Allow

    val vpnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        WebShield.startIfPermitted(ctx)
    }

    LazyColumn(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            StaggerIn(0) {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Portal(open)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (open) "GATE OPEN" else "GATE SEALED",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (open) HunterColors.Green else HunterColors.Danger
                    )
                    Spacer(Modifier.height(6.dp))
                    when (verdict) {
                        is BlockPolicy.Verdict.Allow ->
                            Text("Enter if you must. The clock is running.", color = HunterColors.Text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                        is BlockPolicy.Verdict.Deny -> {
                            Text(verdict.title, color = HunterColors.Danger, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))
                            Text(verdict.reason, color = HunterColors.Dim, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }

        item {
            StaggerIn(1) {
                GlassCard(accent = if (leftMin <= 5) HunterColors.Danger else HunterColors.Green) {
                    Column {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("TODAY'S BUDGET", color = HunterColors.Dim, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                            CountUp(leftMin.toInt(), suffix = " min left", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(8.dp))
                        GlowBar(
                            if (budget == 0) 1f else usedMin.toFloat() / budget,
                            colors = if (leftMin <= 5) listOf(HunterColors.Danger, HunterColors.Ember) else listOf(HunterColors.Green, HunterColors.Neon)
                        )
                        Spacer(Modifier.height(4.dp))
                        DimText("Used $usedMin of $budget min. Free windows are chores and leisure slots only.")
                    }
                }
            }
        }

        item {
            StaggerIn(2) {
                val ok = guardOn && adminOn && shieldOn
                SystemPanel(accent = if (ok) HunterColors.Green else HunterColors.Danger, pulse = !ok) {
                    PanelTitle("DEFENSES", if (ok) HunterColors.Green else HunterColors.Danger)
                    Spacer(Modifier.height(10.dp))

                    Text("Apps: " + if (guardOn) "SEALED" else "NOT PROTECTED", color = if (guardOn) HunterColors.Green else HunterColors.Danger, style = MaterialTheme.typography.titleMedium)
                    if (!guardOn) {
                        DimText("Open Accessibility, find Hunter Guard and switch it on. It only sees which app is open.")
                        Spacer(Modifier.height(6.dp))
                        HunterButton("TURN ON GUARD", HunterColors.Neon) {
                            launch(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    Text("Websites: " + if (shieldOn) "SEALED" else "NOT PROTECTED", color = if (shieldOn) HunterColors.Green else HunterColors.Danger, style = MaterialTheme.typography.titleMedium)
                    if (!shieldOn) {
                        DimText("Starts a local VPN that only filters website lookups. Your traffic is not sent to anyone.")
                        Spacer(Modifier.height(6.dp))
                        HunterButton("ENABLE WEB SHIELD", HunterColors.Violet) {
                            val i = VpnService.prepare(ctx)
                            if (i != null) vpnLauncher.launch(i) else WebShield.start(ctx)
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    Text("Uninstall shield: " + if (adminOn) "ON" else "OFF", color = if (adminOn) HunterColors.Green else HunterColors.Danger, style = MaterialTheme.typography.titleMedium)
                    if (!adminOn) {
                        DimText("Stops the app from being uninstalled on a weak moment.")
                        Spacer(Modifier.height(6.dp))
                        HunterButton("RAISE SHIELD", HunterColors.Gold) {
                            launch(
                                ctx,
                                Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, GuardStatus.adminComponent(ctx))
                                    .putExtra(
                                        DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                        "Prevents the Hunter System from being uninstalled on a weak moment."
                                    )
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    DimText(
                        if (cfg.tamperLock) "Tamper lock: ON. Settings for this app are sealed."
                        else "Tamper lock: OFF. Until the desktop controller arrives (Step 6) you can still switch these off in Settings. That is on you, Hunter."
                    )
                }
            }
        }

        item {
            StaggerIn(3) {
                Column {
                    Text("SEALED APPS", color = HunterColors.Violet, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    BlockDefaults.apps.filterKeys { it in cfg.blockedApps }.forEach { (pkg, name) ->
                        val here = installed(ctx, pkg)
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(name, style = MaterialTheme.typography.bodyLarge, color = if (here) HunterColors.Text else HunterColors.Dim)
                            Text(
                                if (here) "SEALED" else "not installed",
                                color = if (here) HunterColors.Danger else HunterColors.Dim,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("SEALED WEBSITES", color = HunterColors.Violet, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    DimText(cfg.blockedSites.sorted().joinToString("  ·  "))
                    Spacer(Modifier.height(8.dp))
                    DimText("There is no button here to edit these lists or the ${cfg.dailyBudgetMin} min budget (rules v${cfg.version}). Only the desktop controller will be able to.")
                }
            }
        }

        item {
            StaggerIn(4) {
                Column {
                    ReminderPanel()
                    Spacer(Modifier.height(8.dp))
                    DimText("Web Shield note: if a website still opens, turn off \"Secure DNS\" in Chrome's settings and set Android's Private DNS to Automatic or Off. Those features can hide lookups from the filter.")
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
