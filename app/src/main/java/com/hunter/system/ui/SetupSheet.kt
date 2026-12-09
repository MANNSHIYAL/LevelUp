package com.hunter.system.ui

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hunter.system.block.BlockStore
import com.hunter.system.block.GuardStatus
import com.hunter.system.block.WebShield
import com.hunter.system.link.LinkProtocol
import com.hunter.system.link.LinkServer
import java.time.LocalDateTime

/** What still has to be done on the phone before the Architect can take over. */
object SetupChecks {
    fun missing(ctx: Context): List<String> {
        val out = ArrayList<String>()
        if (!GuardStatus.isGuardEnabled(ctx)) out.add("Hunter Guard (blocks apps)")
        if (!WebShield.active) out.add("Web Shield (blocks websites)")
        if (!GuardStatus.isAdminActive(ctx)) out.add("Uninstall shield")
        if (!LinkServer.isPaired(ctx)) out.add("Link to the desktop Architect")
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

/** Small card on the status screen: sealed, or what is missing. */
@Composable
fun LinkCard(now: LocalDateTime, onOpenSetup: () -> Unit) {
    val ctx = LocalContext.current
    val missing = SetupChecks.missing(ctx)
    if (missing.isEmpty()) {
        GlassCard(accent = HunterColors.Green) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("◈ SEALED", color = HunterColors.Green, style = MaterialTheme.typography.labelLarge)
                    DimText("Linked to ${LinkServer.pcName(ctx)}. The Architect on your PC controls the gate, the sealed apps and websites, and the daily budget.")
                }
                TextButton(onClick = onOpenSetup) { Text("SETUP", color = HunterColors.Dim) }
            }
        }
    } else {
        GlassCard(accent = HunterColors.Danger) {
            Column {
                Text("[ SYSTEM NOT SEALED ]", color = HunterColors.Danger, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                missing.forEach { DimText("• $it") }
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

private fun timeLeft(ms: Long): String {
    val m = (ms / 60_000L).coerceAtLeast(0L)
    return "${m / 60}h ${m % 60}m"
}

/**
 * The only screen left on the phone for the Gate. Android requires the person holding the phone to
 * grant these permissions; everything else about the Gate is on the desktop.
 */
@Composable
fun SetupSheet(now: LocalDateTime, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val guardOn = GuardStatus.isGuardEnabled(ctx)
    val shieldOn = WebShield.active
    val adminOn = GuardStatus.isAdminActive(ctx)
    val paired = LinkServer.isPaired(ctx)
    val tamper = BlockStore.load(ctx).tamperLock

    // The device-admin screen quits at once if it is started as a new task, so it must be
    // launched for a result from this activity (no NEW_TASK flag).
    val adminLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    val adminIntent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, GuardStatus.adminComponent(ctx))
        .putExtra(
            DevicePolicyManager.EXTRA_ADD_EXPLANATION,
            "Prevents the Hunter System from being uninstalled on a weak moment."
        )

    val vpnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        WebShield.startIfPermitted(ctx)
    }
    LaunchedEffect(paired) {
        LinkServer.ensureStarted(ctx)
        if (!paired) LinkServer.openPairingIfNeeded(ctx)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(HunterColors.Bg.copy(alpha = 0.97f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
    ) {
        LazyColumn(
            Modifier.statusBarsPadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("SYSTEM SETUP", style = MaterialTheme.typography.titleLarge, color = HunterColors.Neon, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text("CLOSE", color = HunterColors.Dim) }
                }
                DimText("Android only lets the person holding the phone grant these permissions. Finish steps 1 to 4, then link the desktop Architect (step 5). After that, every rule is set from your PC.")
            }

            item {
                Step(1, "Hunter Guard: seal apps", guardOn) {
                    if (guardOn) DimText("Social apps are sealed whenever the Gate is closed.")
                    else {
                        DimText("Open Accessibility, find Hunter Guard and switch it on. It only sees which app is open.")
                        Spacer(Modifier.height(8.dp))
                        HunterButton("OPEN ACCESSIBILITY", HunterColors.Neon) { open(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                    }
                }
            }

            item {
                Step(2, "Web Shield: seal websites", shieldOn) {
                    if (shieldOn) DimText("Website lookups are filtered by a local VPN. Nothing leaves your phone except normal lookups.")
                    else {
                        DimText("Starts a local VPN that only filters website lookups. You will see one Android permission prompt.")
                        Spacer(Modifier.height(8.dp))
                        HunterButton("ENABLE WEB SHIELD", HunterColors.Violet) {
                            val i = VpnService.prepare(ctx)
                            if (i != null) vpnLauncher.launch(i) else WebShield.start(ctx)
                        }
                    }
                }
            }

            item {
                Step(3, "Uninstall shield", adminOn) {
                    if (adminOn) DimText("The app cannot be uninstalled while the shield is up.")
                    else {
                        DimText("Stops the app being uninstalled on a weak moment.")
                        Spacer(Modifier.height(8.dp))
                        HunterButton("RAISE SHIELD", HunterColors.Gold) {
                            try {
                                adminLauncher.launch(adminIntent)
                            } catch (e: Exception) {
                                // Fall back to the security settings list on unusual phones.
                                open(ctx, Intent(Settings.ACTION_SECURITY_SETTINGS))
                            }
                        }
                    }
                }
            }

            item {
                Step(4, "Quest alerts", true) { ReminderPanel() }
            }

            item {
                Step(5, "Link the desktop Architect", paired) {
                    if (!paired) {
                        val snap = LinkServer.pairingSnapshot(ctx)
                        if (snap == null) {
                            DimText("The pairing code expired.")
                            Spacer(Modifier.height(8.dp))
                            HunterButton("NEW CODE", HunterColors.Violet) { LinkServer.newPairingCode(ctx) }
                        } else {
                            val left = ((snap.second - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                            Text(
                                snap.first.chunked(3).joinToString(" "),
                                color = HunterColors.Gold,
                                style = MaterialTheme.typography.headlineMedium
                            )
                            DimText("Code expires in ${left / 60}:${"%02d".format(left % 60)}")
                            Spacer(Modifier.height(8.dp))
                            val addrs = LinkServer.addresses()
                            Text(
                                if (addrs.isEmpty()) "No Wi-Fi address found. Connect to Wi-Fi."
                                else "Phone address: " + addrs.joinToString("   /   ") { "$it:${LinkProtocol.PORT}" },
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(Modifier.height(6.dp))
                            DimText("On your PC, open the Architect app, choose BIND, and enter this address and code. Phone and PC must be on the same Wi-Fi. Do steps 1 to 4 first: once linked, the tamper lock seals this app's Settings pages.")
                        }
                    } else {
                        Text("Linked to ${LinkServer.pcName(ctx)}", style = MaterialTheme.typography.titleMedium, color = HunterColors.Green)
                        Spacer(Modifier.height(4.dp))
                        DimText(
                            if (tamper) "Tamper lock: ON. Android's Settings pages for this app, Hunter Guard and the VPN are sealed. If a permission ever needs fixing, ask the Architect on the PC to lift the lock."
                            else "Tamper lock: OFF (the Architect lifted it)."
                        )
                        Spacer(Modifier.height(12.dp))
                        val at = LinkServer.emergencyUnlockAt(ctx)
                        if (at == 0L) {
                            var armed by remember { mutableStateOf(false) }
                            DimText("Lost access to the PC? Emergency unlock removes the link after a 72 hour wait. There is no faster way.")
                            Spacer(Modifier.height(8.dp))
                            HunterButton(
                                if (armed) "TAP AGAIN TO START THE 72H WAIT" else "I LOST ACCESS TO THE PC",
                                HunterColors.Danger
                            ) {
                                if (armed) {
                                    LinkServer.startEmergency(ctx)
                                    armed = false
                                } else {
                                    armed = true
                                }
                            }
                        } else {
                            Text(
                                "EMERGENCY UNLOCK in ${timeLeft(at - System.currentTimeMillis())}",
                                color = HunterColors.Danger,
                                style = MaterialTheme.typography.titleMedium
                            )
                            DimText("When the timer ends the link and tamper lock are removed. The Architect can cancel it, and so can you.")
                            Spacer(Modifier.height(8.dp))
                            HunterButton("CANCEL EMERGENCY UNLOCK", HunterColors.Green) { LinkServer.cancelEmergency(ctx) }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}
