package com.hunter.system.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hunter.system.data.Block
import com.hunter.system.data.Engine
import com.hunter.system.data.GameState
import com.hunter.system.data.Leveling
import com.hunter.system.data.Plan
import com.hunter.system.data.QuestStatus
import com.hunter.system.data.Schedule
import com.hunter.system.data.Spirits
import com.hunter.system.data.Stat
import com.hunter.system.data.status
import java.time.LocalDateTime

@Composable
private fun Tile(label: String, value: Int, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        CountUp(value, color = color, style = MaterialTheme.typography.headlineMedium)
        Text(label, color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun StatusScreen(
    now: LocalDateTime,
    blocks: List<Block>,
    state: GameState,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nowMin = now.hour * 60 + now.minute
    val today = now.toLocalDate()
    val quests = blocks.filter { !it.locked }
    fun done(b: Block) = Engine.keyOf(today, b.id) in state.done
    val earned = quests.filter { done(it) }.sumOf { it.xp }
    val total = Plan.totalXp(today)
    val doneCount = quests.count { done(it) }
    val missed = quests.count { it.status(nowMin, done(it)) == QuestStatus.MISSED }
    val info = Leveling.info(state.totalXp)
    val rc = rankColor(info.rank)
    val danger = state.penalties.isNotEmpty() || missed > 0
    val pct = if (total == 0) 0 else (earned * 100 / total)
    val current = blocks.firstOrNull { nowMin >= it.startMin && nowMin < it.endMin }
    val nextQuest = quests.firstOrNull { nowMin < it.startMin && !done(it) }
    val radar = Stat.values().map { it.short to (state.statPoints[it.name] ?: 0) }

    LazyColumn(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item { Spacer(Modifier.height(8.dp)) }

        // Hero: no box, the ring floats over the particles.
        item {
            StaggerIn(0) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    HunterRing(info.progress, info.level, rc, Modifier.size(200.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("HUNTER", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(6.dp))
                    Chip(info.rank + " HUNTER", rc)
                    Spacer(Modifier.height(6.dp))
                    DimText("XP ${info.xpIntoLevel} / ${info.xpForNext}  ·  total ${state.totalXp}")
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Tile("GOLD", state.gold, HunterColors.Gold)
                        Tile("STREAK", state.streak, HunterColors.Ember)
                        Tile("BEST", state.bestStreak, HunterColors.Violet)
                    }
                }
            }
        }

        // The System speaks.
        item {
            StaggerIn(1) {
                val c = if (danger) HunterColors.Danger else HunterColors.Neon
                GlassCard(accent = c) {
                    Column {
                        Text("[ SYSTEM ]", color = c, style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            Taunts.pick(state, missed, now.dayOfWeek),
                            style = MaterialTheme.typography.titleMedium,
                            fontStyle = FontStyle.Italic
                        )
                        Spacer(Modifier.height(6.dp))
                        DimText("“${Taunts.quoteOfDay(today)}”")
                    }
                }
            }
        }

        // Guard status, then steps and workouts.
        item { StaggerIn(2) { GuardCard(onOpenSetup) } }
        item { StaggerIn(2) { BodyCard() } }

        // Today's mission with a progress ring.
        item {
            StaggerIn(2) {
                val c = if (pct >= 80) HunterColors.Green else HunterColors.Neon
                GlassCard(accent = c) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TimeRing(
                            progress = if (total == 0) 0f else earned.toFloat() / total,
                            color = c,
                            ringSize = 96.dp
                        ) {
                            CountUp(pct, suffix = "%", style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text("TODAY'S MISSION", color = c, style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(4.dp))
                            Text("$doneCount of ${quests.size} quests cleared", style = MaterialTheme.typography.titleMedium)
                            DimText("$earned / $total base XP")
                            if (pct < 80) DimText("Reach 80% to keep your streak.")
                            else Text("Streak safe for today.", color = HunterColors.Green, style = MaterialTheme.typography.bodyMedium)
                            if (current != null && !current.locked) {
                                Spacer(Modifier.height(4.dp))
                                Text("Now: ${current.title}", color = HunterColors.Violet, style = MaterialTheme.typography.bodyMedium)
                            } else if (nextQuest != null) {
                                val mins = nextQuest.startMin - nowMin
                                Spacer(Modifier.height(4.dp))
                                DimText("Next in ${mins / 60}h ${mins % 60}m: ${nextQuest.title}")
                            }
                        }
                    }
                }
            }
        }

        if (state.penalties.isNotEmpty()) {
            item {
                StaggerIn(3) {
                    SystemPanel(accent = HunterColors.Danger, pulse = true) {
                        PanelTitle("PENALTY ZONE", HunterColors.Danger)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${state.penalties.size} penalty quest(s) pending. Social media is sealed until you clear them in the QUESTS tab.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        item { StaggerIn(3) { WeeklyCard(state, today) } }

        // Stat radar.
        item {
            StaggerIn(3) {
                SystemPanel(accent = HunterColors.Violet) {
                    PanelTitle("HUNTER STATS", HunterColors.Violet)
                    StatRadar(radar)
                    DimText("Lifetime points from cleared quests.")
                }
            }
        }

        // Spirit army.
        item {
            StaggerIn(4) {
                Column {
                    Text("SPIRIT ARMY", color = HunterColors.Gold, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Spirits.all.forEach { sp ->
                            val awake = Spirits.unlocked(sp, info.level)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                SpiritAvatar(sp.emoji, awake, size = 46.dp, color = HunterColors.Gold)
                                Text(
                                    if (awake) "Lv ${Spirits.level(state.spiritBond[sp.id] ?: 0)}" else "Lv ${sp.unlockLevel}+",
                                    color = if (awake) HunterColors.Gold else HunterColors.Dim,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            StaggerIn(5) {
                Column {
                    Text("SYSTEM LOG", color = HunterColors.Dim, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    if (state.log.isEmpty()) {
                        DimText("Nothing yet. Clear your first quest.")
                    } else {
                        state.log.take(6).forEach {
                            Text("› $it", color = HunterColors.Text, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
