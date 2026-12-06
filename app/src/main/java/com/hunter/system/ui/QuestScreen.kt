package com.hunter.system.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hunter.system.data.BREAK_MS
import com.hunter.system.data.Block
import com.hunter.system.data.Engine
import com.hunter.system.data.FOCUS_MS
import com.hunter.system.data.GameState
import com.hunter.system.data.Penalty
import com.hunter.system.data.Phase
import com.hunter.system.data.PomodoroState
import com.hunter.system.data.QuestStatus
import com.hunter.system.data.formatTime
import com.hunter.system.data.status
import com.hunter.system.data.timeRange
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class QuestActions(
    val complete: (Block) -> Unit,
    val startFocus: (Block) -> Unit,
    val abandonFocus: () -> Unit,
    val clearPenalty: (String) -> Unit
)

@Composable
fun QuestScreen(
    now: LocalDateTime,
    blocks: List<Block>,
    state: GameState,
    pomo: PomodoroState?,
    actions: QuestActions,
    modifier: Modifier = Modifier
) {
    val nowMin = now.hour * 60 + now.minute
    val today = now.toLocalDate()

    LazyColumn(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(12.dp))
            Text("TODAY'S QUESTS", style = MaterialTheme.typography.titleLarge, color = HunterColors.Neon)
            DimText("Clear each quest inside its time window. Miss it and you lose XP and get a penalty quest.")
        }

        if (pomo != null) {
            item { PomodoroPanel(pomo, blocks, now, actions) }
        }

        if (state.penalties.isNotEmpty()) {
            item { PanelTitle("PENALTY ZONE", HunterColors.Danger) }
            items(state.penalties, key = { it.id }) { PenaltyCard(it, actions) }
        }

        items(blocks, key = { it.id }) { block ->
            if (block.locked) {
                LockedRow(block)
            } else {
                val key = Engine.keyOf(today, block.id)
                QuestCard(
                    block = block,
                    status = block.status(nowMin, key in state.done),
                    pomosDone = state.pomodoros[key] ?: 0,
                    focusRunning = pomo != null,
                    actions = actions
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PomodoroPanel(p: PomodoroState, blocks: List<Block>, now: LocalDateTime, actions: QuestActions) {
    val title = blocks.firstOrNull { it.id == p.blockId }?.title ?: "Study"
    val nowMs = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val remainingMs = (p.endsAtMs - nowMs).coerceAtLeast(0L)
    val totalMs = if (p.phase == Phase.FOCUS) FOCUS_MS else BREAK_MS
    val secs = remainingMs / 1000
    val focus = p.phase == Phase.FOCUS
    val accent = if (focus) HunterColors.Neon else HunterColors.Green

    SystemPanel(accent = accent) {
        PanelTitle(if (focus) "FOCUS MODE" else "BREAK", accent)
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text("%02d:%02d".format(secs / 60, secs % 60), style = MaterialTheme.typography.headlineMedium, color = accent)
        Spacer(Modifier.height(8.dp))
        GlowBar(1f - remainingMs.toFloat() / totalMs, colors = listOf(accent, HunterColors.Violet))
        Spacer(Modifier.height(8.dp))
        if (focus) {
            DimText("Phone down. Do not leave. Abandoning costs ${Engine.ABANDON_LOSS} XP.")
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = actions.abandonFocus) {
                Text("ABANDON (-${Engine.ABANDON_LOSS} XP)", color = HunterColors.Danger)
            }
        } else {
            DimText("Stretch, drink water. Next session starts when you tap START FOCUS.")
        }
    }
}

@Composable
private fun PenaltyCard(p: Penalty, actions: QuestActions) {
    val expires = Instant.ofEpochMilli(p.expiresAtMs).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("MMM d, h:mm a"))
    SystemPanel(accent = HunterColors.Danger) {
        Text(p.title, color = HunterColors.Danger, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(p.detail, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(6.dp))
        DimText("Expires $expires. If it expires: -${p.xpLoss * 2} XP.")
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { actions.clearPenalty(p.id) },
            colors = ButtonDefaults.buttonColors(containerColor = HunterColors.Danger, contentColor = HunterColors.Text)
        ) { Text("PENALTY DONE") }
    }
}

@Composable
private fun LockedRow(block: Block) {
    SystemPanel(accent = HunterColors.Dim) {
        Text(block.timeRange(), color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall)
        Text(block.title, color = HunterColors.Dim, style = MaterialTheme.typography.titleMedium)
        DimText("Quests suspended")
    }
}

@Composable
private fun QuestCard(
    block: Block,
    status: QuestStatus,
    pomosDone: Int,
    focusRunning: Boolean,
    actions: QuestActions
) {
    val accent = when (status) {
        QuestStatus.ACTIVE -> HunterColors.Neon
        QuestStatus.DONE -> HunterColors.Green
        QuestStatus.MISSED -> HunterColors.Danger
        QuestStatus.UPCOMING -> HunterColors.Violet
    }
    val tag = when (status) {
        QuestStatus.ACTIVE -> "ACTIVE"
        QuestStatus.DONE -> "CLEARED"
        QuestStatus.MISSED -> "FAILED"
        QuestStatus.UPCOMING -> "LOCKED"
    }
    val needsFocus = block.pomodoros > 0 && pomosDone < block.pomodoros

    SystemPanel(accent = accent) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(block.timeRange(), color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text("[ $tag ]", color = accent, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(4.dp))
        Text(block.title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(block.detail, color = HunterColors.Dim, style = MaterialTheme.typography.bodyMedium)
        if (block.pomodoros > 0) {
            Spacer(Modifier.height(8.dp))
            GlowBar(
                pomosDone.toFloat() / block.pomodoros,
                height = 8.dp,
                colors = listOf(HunterColors.Green, HunterColors.Neon)
            )
            Spacer(Modifier.height(4.dp))
            DimText("Focus sessions: ${minOf(pomosDone, block.pomodoros)} / ${block.pomodoros}")
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("+${block.xp} XP", color = HunterColors.Gold, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            when (status) {
                QuestStatus.ACTIVE -> if (needsFocus) {
                    Button(
                        onClick = { actions.startFocus(block) },
                        enabled = !focusRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = HunterColors.Violet, contentColor = HunterColors.Text)
                    ) { Text("START FOCUS") }
                } else {
                    Button(
                        onClick = { actions.complete(block) },
                        colors = ButtonDefaults.buttonColors(containerColor = HunterColors.Neon, contentColor = HunterColors.Bg)
                    ) { Text("CLEAR QUEST") }
                }
                QuestStatus.UPCOMING -> DimText("Opens ${formatTime(block.startMin)}")
                QuestStatus.MISSED -> Text("Failed. XP lost.", color = HunterColors.Danger, style = MaterialTheme.typography.labelSmall)
                QuestStatus.DONE -> Text("XP claimed", color = HunterColors.Green, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
