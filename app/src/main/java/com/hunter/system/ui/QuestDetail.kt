package com.hunter.system.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.hunter.system.data.Block
import com.hunter.system.data.Engine
import com.hunter.system.data.GameState
import com.hunter.system.data.QuestStatus
import com.hunter.system.data.status
import com.hunter.system.data.timeRange
import java.time.LocalDateTime
import java.time.ZoneId

/** "12:05" style clock for an elapsed number of seconds. */
fun elapsedLabel(totalSec: Long): String {
    val s = totalSec.coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
    else "%02d:%02d".format(s / 60, s % 60)
}

@Composable
private fun Section(title: String, color: Color, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color.copy(alpha = 0.08f))
            .border(1.dp, color.copy(alpha = 0.35f), shape)
            .padding(12.dp)
    ) {
        Text(title, color = color, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))
        content()
    }
}

/** Full details of one quest: what to do, the reward, the penalty for failing it, and the timer. */
@Composable
fun QuestDetailDialog(
    block: Block,
    now: LocalDateTime,
    state: GameState,
    focusRunning: Boolean,
    actions: QuestActions,
    onClose: () -> Unit
) {
    val today = now.toLocalDate()
    val key = Engine.keyOf(today, block.id)
    val nowMin = now.hour * 60 + now.minute
    val done = key in state.done
    val st = block.status(nowMin, done)
    val startedMs = state.started[key]
    val nowMs = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val pomosDone = state.pomodoros[key] ?: 0
    val needsFocus = block.pomodoros > 0 && pomosDone < block.pomodoros
    val pen = Engine.penaltyInfo(block)
    val accent = when (st) {
        QuestStatus.DONE -> HunterColors.Green
        QuestStatus.MISSED -> HunterColors.Danger
        QuestStatus.ACTIVE -> HunterColors.Neon
        QuestStatus.UPCOMING -> HunterColors.Violet
    }
    val statusText = when (st) {
        QuestStatus.DONE -> "CLEARED"
        QuestStatus.MISSED -> "FAILED"
        QuestStatus.ACTIVE -> if (startedMs != null) "IN PROGRESS" else "OPEN NOW"
        QuestStatus.UPCOMING -> "UPCOMING"
    }
    val record = state.history.lastOrNull { it.key == key && it.result == "DONE" }

    Dialog(onDismissRequest = onClose) {
        SystemPanel(accent = accent) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("[ QUEST ]", color = accent, style = MaterialTheme.typography.labelSmall)
                        Text(block.title, style = MaterialTheme.typography.titleLarge)
                        Text(block.timeRange() + "  ·  ${block.durationMin} min", color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall)
                    }
                    Chip(statusText, accent)
                }

                Section("WHAT TO DO", HunterColors.Neon) {
                    Text(block.detail, style = MaterialTheme.typography.bodyMedium)
                    if (block.pomodoros > 0) {
                        Spacer(Modifier.height(6.dp))
                        DimText("Focus sessions: ${minOf(pomosDone, block.pomodoros)} of ${block.pomodoros} (25 min each).")
                    }
                }

                Section("REWARD", HunterColors.Gold) {
                    Text("+${block.xp} XP (before streak and spirit buffs)", style = MaterialTheme.typography.bodyMedium)
                    val stat = block.category.stat
                    DimText(if (stat != null) "Feeds ${stat.full}. Bonds the ${block.category.label} spirit." else "No stat reward.")
                }

                if (Engine.earlyBonusEligible(block)) {
                    val lo = (block.durationMin * Engine.EARLY_MIN_FRACTION).toInt()
                    val hi = (block.durationMin * Engine.EARLY_MAX_FRACTION).toInt()
                    Section("EARLY FINISH BONUS", HunterColors.Ember) {
                        Text(
                            "Press START, then finish honestly in $lo to $hi minutes for up to +${(Engine.EARLY_MAX_PERCENT * 100).toInt()}% XP. Faster than $lo minutes counts as no effort and earns nothing.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Section("IF YOU FAIL", HunterColors.Danger) {
                    Text("-${pen.xpLoss} XP the moment the window closes.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(pen.title, color = HunterColors.Danger, style = MaterialTheme.typography.titleMedium)
                    Text(pen.detail, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    DimText("Do the penalty before the next day ends or the loss doubles to -${pen.xpLoss * 2} XP.")
                }

                if (block.category == com.hunter.system.data.Category.FITNESS) {
                    val bodySnap by com.hunter.system.health.Body.snapshot.collectAsState()
                    if (bodySnap.granted) {
                        val mins = com.hunter.system.health.Body.exerciseMinutesIn(today, block.startMin, block.endMin)
                        Section("SAMSUNG HEALTH", HunterColors.Violet) {
                            Text(
                                if (mins > 0) "✔ $mins min of exercise was recorded in this window." else "No workout recorded in this window yet.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                if (startedMs != null && !done) {
                    val sec = (nowMs - startedMs) / 1000
                    Section("TIMER", HunterColors.Green) {
                        Text(elapsedLabel(sec), style = MaterialTheme.typography.displaySmall, color = HunterColors.Green)
                        DimText("Started ${java.time.Instant.ofEpochMilli(startedMs).atZone(ZoneId.systemDefault()).toLocalTime().withNano(0)}")
                    }
                }
                if (done && record != null) {
                    Section("RESULT", HunterColors.Green) {
                        Text(
                            if (record.timed) "Done in ${elapsedLabel(record.seconds.toLong())} (planned ${record.plannedMin} min)" else "Cleared without the timer.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        DimText("+${record.xp} XP earned" + if (record.bonusXp > 0) " + ${record.bonusXp} early bonus." else ".")
                    }
                }

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    HunterButton("CLOSE", HunterColors.Dim, onClick = onClose)
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    if (st == QuestStatus.ACTIVE && !done) {
                        when {
                            needsFocus -> HunterButton("START FOCUS", HunterColors.Violet, enabled = !focusRunning, pulse = true) {
                                actions.startFocus(block)
                                onClose()
                            }
                            startedMs == null -> HunterButton("START QUEST", HunterColors.Neon, pulse = true) { actions.start(block) }
                            else -> HunterButton("COMPLETE QUEST", HunterColors.Green, pulse = true) {
                                actions.complete(block)
                            }
                        }
                    }
                }
                if (st == QuestStatus.UPCOMING) DimText("This quest opens at ${com.hunter.system.data.formatTime(block.startMin)}.")
            }
        }
    }
}
