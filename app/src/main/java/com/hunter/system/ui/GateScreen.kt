package com.hunter.system.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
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

data class AppInfo(val pkg: String, val name: String)

private fun launcherApps(ctx: Context): List<AppInfo> {
    val pm = ctx.packageManager
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(i, 0)
        .map { AppInfo(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .distinctBy { it.pkg }
        .filter { it.pkg != ctx.packageName }
}

/** "https://www.Instagram.com/x" to "instagram.com". Null if it is not a website address. */
fun normalizeSite(raw: String): String? {
    var t = raw.trim().lowercase().substringAfter("://")
    t = t.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':').removePrefix("www.")
    return if (Regex("^([a-z0-9-]+\\.)+[a-z]{2,}$").matches(t)) t else null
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
    onOpenOccasions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    var cfg: BlockConfig by remember { mutableStateOf(BlockStore.load(ctx)) }
    fun change(n: BlockConfig) {
        val saved = n.copy(version = n.version + 1)
        BlockStore.save(ctx, saved)
        cfg = saved
    }
    val guardOn = GuardStatus.isGuardEnabled(ctx)
    var appQuery by remember { mutableStateOf("") }
    var showAllApps by remember { mutableStateOf(false) }
    var siteText by remember { mutableStateOf("") }
    var siteError by remember { mutableStateOf("") }
    val catalog = remember { launcherApps(ctx) }
    val usedMs = BlockStore.usedMs(ctx)
    val budget = BlockPolicy.budgetMin(cfg, state, now.toLocalDate())
    val usedMin = usedMs / 60_000L
    val leftMin = (budget - usedMin).coerceAtLeast(0)
    val verdict = BlockPolicy.check(cfg, state, pomo, now, usedMs)
    val open = verdict is BlockPolicy.Verdict.Allow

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
                SystemPanel(accent = if (guardOn) HunterColors.Green else HunterColors.Danger, pulse = !guardOn) {
                    PanelTitle("GUARD", if (guardOn) HunterColors.Green else HunterColors.Danger)
                    Spacer(Modifier.height(8.dp))
                    Text(if (guardOn) "ON: apps and websites are enforced" else "OFF: nothing is blocked", color = if (guardOn) HunterColors.Green else HunterColors.Danger, style = MaterialTheme.typography.titleMedium)
                    if (!guardOn) {
                        DimText("Open Accessibility, find Hunter Guard and switch it on. It only sees which app is open and the browser's address bar.")
                        Spacer(Modifier.height(6.dp))
                        HunterButton("TURN ON GUARD", HunterColors.Neon) {
                            launch(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    DimText("Nothing here is locked. You can turn the Guard off in Android settings any time, for example while using a bank app.")
                }
            }
        }

        item {
            StaggerIn(3) {
                SystemPanel(accent = HunterColors.Gold) {
                    PanelTitle("DAILY BUDGET", HunterColors.Gold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        TextButton(onClick = { change(cfg.copy(dailyBudgetMin = (cfg.dailyBudgetMin - 5).coerceAtLeast(0))) }) {
                            Text("−5", style = MaterialTheme.typography.titleLarge, color = HunterColors.Gold)
                        }
                        Text("${cfg.dailyBudgetMin} min", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 18.dp))
                        TextButton(onClick = { change(cfg.copy(dailyBudgetMin = (cfg.dailyBudgetMin + 5).coerceAtMost(240))) }) {
                            Text("+5", style = MaterialTheme.typography.titleLarge, color = HunterColors.Gold)
                        }
                    }
                    DimText("Zero seals the gate completely. Perfect days add bonus minutes on top.")
                }
            }
        }

        item {
            StaggerIn(4) {
                SystemPanel(accent = HunterColors.Violet) {
                    PanelTitle("SEALED APPS (${cfg.blockedApps.size})", HunterColors.Violet)
                    OutlinedTextField(
                        value = appQuery, onValueChange = { appQuery = it }, singleLine = true,
                        label = { Text("Search apps") }, modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = showAllApps, onCheckedChange = { showAllApps = it })
                        Spacer(Modifier.width(8.dp))
                        DimText(if (showAllApps) "Showing every app" else "Showing sealed and known distractions")
                    }
                }
            }
        }
        val q = appQuery.trim().lowercase()
        val shown = catalog.filter {
            (showAllApps || it.pkg in cfg.blockedApps || it.pkg in BlockDefaults.apps) &&
                (q.isEmpty() || it.name.lowercase().contains(q))
        }.sortedWith(compareByDescending<AppInfo> { it.pkg in cfg.blockedApps }.thenBy { it.name.lowercase() })
        items(shown, key = { it.pkg }) { app ->
            val on = app.pkg in cfg.blockedApps
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(app.name, color = if (on) HunterColors.Danger else HunterColors.Text, style = MaterialTheme.typography.bodyLarge)
                    DimText(app.pkg)
                }
                Switch(
                    checked = on,
                    onCheckedChange = { want ->
                        change(cfg.copy(blockedApps = if (want) cfg.blockedApps + app.pkg else cfg.blockedApps - app.pkg))
                    }
                )
            }
        }

        item {
            SystemPanel(accent = HunterColors.Violet) {
                PanelTitle("SEALED WEBSITES (${cfg.blockedSites.size})", HunterColors.Violet)
                DimText("Blocked when open in Chrome, Samsung Internet, Firefox, Brave, Edge, Opera or DuckDuckGo, including subdomains.")
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = siteText, onValueChange = { siteText = it; siteError = "" }, singleLine = true,
                        label = { Text("instagram.com") }, modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    HunterButton("SEAL", HunterColors.Violet) {
                        val n = normalizeSite(siteText)
                        if (n == null) siteError = "That is not a website address."
                        else {
                            change(cfg.copy(blockedSites = cfg.blockedSites + n))
                            siteText = ""
                        }
                    }
                }
                if (siteError.isNotEmpty()) Text(siteError, color = HunterColors.Danger, style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(8.dp))
                cfg.blockedSites.sorted().forEach { site ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(site, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        TextButton(onClick = { change(cfg.copy(blockedSites = cfg.blockedSites - site)) }) {
                            Text("✕", color = HunterColors.Danger)
                        }
                    }
                }
            }
        }

        item {
            StaggerIn(5) {
                SystemPanel(accent = HunterColors.Gold) {
                    PanelTitle("SPECIAL OCCASIONS", HunterColors.Gold)
                    DimText("Weddings, trips, exams of friends: tell the System and it moves the day's quests around. Cancel it and the day returns to normal.")
                    Spacer(Modifier.height(8.dp))
                    HunterButton("MANAGE OCCASIONS", HunterColors.Gold, onClick = onOpenOccasions)
                }
            }
        }

        item {
            StaggerIn(4) {
                Column {
                    ReminderPanel()
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
