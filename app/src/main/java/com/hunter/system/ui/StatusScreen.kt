package com.hunter.system.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hunter.system.data.Block
import com.hunter.system.data.Engine
import com.hunter.system.data.GameState
import com.hunter.system.data.Leveling
import com.hunter.system.data.QuestStatus
import com.hunter.system.data.Schedule
import com.hunter.system.data.Stat
import com.hunter.system.data.formatTime
import com.hunter.system.data.status
import java.time.LocalDateTime

@Composable
fun StatusScreen(
    now: LocalDateTime,
    blocks: List<Block>,
    state: GameState,
    modifier: Modifier = Modifier
) {
    val nowMin = now.hour * 60 + now.minute
    val today = now.toLocalDate()
    val quests = blocks.filter { !it.locked }
    fun done(b: Block) = Engine.keyOf(today, b.id) in state.done
    val earned = quests.filter { done(it) }.sumOf { it.xp }
    val total = Schedule.totalXp(now.dayOfWeek)
    val doneCount = quests.count { done(it) }
    val missed = quests.count { it.status(nowMin, done(it)) == QuestStatus.MISSED }
    val info = Leveling.info(state.totalXp)
    val current = blocks.firstOrNull { nowMin >= it.startMin && nowMin < it.endMin }
    val dayType = if (Schedule.isWeekend(now.dayOfWeek)) "REST DAY" else "WORK DAY"
    val danger = state.penalties.isNotEmpty() || missed > 0
    val mult = Engine.xpMultiplier(state.streak)
    val maxStat = maxOf(100, state.statPoints.values.maxOrNull() ?: 0)

    LazyColumn(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(12.dp)) }

        item {
            SystemPanel {
                PanelTitle("SYSTEM")
                Spacer(Modifier.height(8.dp))
                Text("PLAYER", color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall)
                Text("HUNTER", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("LV. ${info.level}", color = HunterColors.Neon, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(12.dp))
                    Text(info.rank + " HUNTER", color = HunterColors.Gold, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))
                GlowBar(info.progress)
                Spacer(Modifier.height(4.dp))
                DimText("XP ${info.xpIntoLevel} / ${info.xpForNext}   total ${state.totalXp}")
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text("GOLD ${state.gold}", color = HunterColors.Gold, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Text("STREAK ${state.streak}d", color = HunterColors.Green, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Text("x%.2f XP".format(mult), color = HunterColors.Violet, style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(4.dp))
                DimText("Best streak ${state.bestStreak} days. Clear 80% of a day's XP to extend it.")
            }
        }

        item {
            SystemPanel(accent = if (danger) HunterColors.Danger else HunterColors.Neon) {
                PanelTitle("DAILY QUEST", if (danger) HunterColors.Danger else HunterColors.Neon)
                Spacer(Modifier.height(6.dp))
                Text("${now.dayOfWeek.name} · $dayType", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                GlowBar(
                    if (total == 0) 0f else earned.toFloat() / total,
                    colors = listOf(HunterColors.Green, HunterColors.Neon)
                )
                Spacer(Modifier.height(4.dp))
                DimText("$doneCount / ${quests.size} quests cleared · $earned / $total base XP")
                if (state.penalties.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "PENALTY ZONE: ${state.penalties.size} penalty quest(s) pending. Clear them in the QUESTS tab before they expire.",
                        color = HunterColors.Danger,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        item {
            SystemPanel(accent = HunterColors.Violet) {
                PanelTitle("NOW", HunterColors.Violet)
                Spacer(Modifier.height(6.dp))
                if (current == null) {
                    Text("No active slot.", style = MaterialTheme.typography.titleMedium)
                } else {
                    Text(current.title, style = MaterialTheme.typography.titleMedium)
                    DimText("${formatTime(current.startMin)} to ${formatTime(current.endMin)}")
                    Spacer(Modifier.height(6.dp))
                    if (current.locked) {
                        DimText("Quests are suspended in this slot.")
                    } else {
                        Text(current.detail, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item {
            SystemPanel {
                PanelTitle("STATS")
                Spacer(Modifier.height(10.dp))
                Stat.values().forEach { stat ->
                    val pts = state.statPoints[stat.name] ?: 0
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stat.short, modifier = Modifier.width(44.dp), color = HunterColors.Neon, style = MaterialTheme.typography.labelLarge)
                        GlowBar(pts.toFloat() / maxStat, modifier = Modifier.weight(1f), height = 8.dp)
                        Text("  $pts", color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(52.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                }
                DimText("Lifetime stat points from cleared quests.")
            }
        }

        item {
            SystemPanel(accent = HunterColors.Dim) {
                PanelTitle("SYSTEM LOG", HunterColors.Dim)
                Spacer(Modifier.height(8.dp))
                if (state.log.isEmpty()) {
                    DimText("Nothing yet. Clear your first quest.")
                } else {
                    state.log.take(8).forEach {
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
