package com.hunter.system.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class QuestActions(
    val complete: (Block) -> Unit,
    val start: (Block) -> Unit,
    val startFocus: (Block) -> Unit,
    val abandonFocus: () -> Unit,
    val clearPenalty: (String) -> Unit
)

private fun statusColor(s: QuestStatus): Color = when (s) {
    QuestStatus.ACTIVE -> HunterColors.Neon
    QuestStatus.DONE -> HunterColors.Green
    QuestStatus.MISSED -> HunterColors.Danger
    QuestStatus.UPCOMING -> HunterColors.Violet
}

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
    val quests = blocks.filter { !it.locked }
    fun statusOf(b: Block) = b.status(nowMin, Engine.keyOf(today, b.id) in state.done)
    val doneCount = quests.count { Engine.keyOf(today, it.id) in state.done }
    val listState = rememberLazyListState()
    var selectedId by remember { mutableStateOf<String?>(null) }
    val selected = blocks.firstOrNull { it.id == selectedId }
    if (selected != null) {
        QuestDetailDialog(selected, now, state, pomo != null, actions) { selectedId = null }
    }

    val headerCount = 1 + (if (pomo != null) 1 else 0) +
        (if (com.hunter.system.data.Plan.plannedDay(today)?.dropped.orEmpty().isNotEmpty()) 1 else 0) +
        (if (state.penalties.isNotEmpty()) 1 + state.penalties.size else 0)
    LaunchedEffect(Unit) {
        val active = blocks.indexOfFirst { !it.locked && statusOf(it) == QuestStatus.ACTIVE }
        val fallback = blocks.indexOfFirst { nowMin < it.endMin }.coerceAtLeast(0)
        val target = headerCount + (if (active >= 0) active else fallback)
        delay(450)
        listState.animateScrollToItem(maxOf(0, target - 1))
    }

    LazyColumn(
        state = listState,
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            Column(Modifier.padding(top = 12.dp, bottom = 16.dp)) {
                Text("QUEST LOG", style = MaterialTheme.typography.titleLarge, color = HunterColors.Neon)
                Spacer(Modifier.height(4.dp))
                DimText("$doneCount of ${quests.size} cleared. Miss a window and you lose XP and a penalty quest is issued.")
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    quests.forEach { q ->
                        val st = statusOf(q)
                        Box(
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 1.5.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (st == QuestStatus.UPCOMING) HunterColors.PanelHi else statusColor(st))
                        )
                    }
                }
            }
        }

        val skipped = com.hunter.system.data.Plan.plannedDay(today)?.dropped.orEmpty()
        if (skipped.isNotEmpty()) {
            item {
                Box(Modifier.padding(bottom = 16.dp)) {
                    SystemPanel(accent = HunterColors.Gold) {
                        PanelTitle("DAY REARRANGED", HunterColors.Gold)
                        DimText("A special occasion left no room for: " + skipped.joinToString(", ") + ". They are skipped today with no penalty.")
                    }
                }
            }
        }

        if (pomo != null) {
            item {
                Box(Modifier.padding(bottom = 16.dp)) { PomodoroPanel(pomo, blocks, now, actions) }
            }
        }

        if (state.penalties.isNotEmpty()) {
            item {
                Text(
                    "PENALTY ZONE",
                    color = HunterColors.Danger,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            itemsIndexed(state.penalties, key = { _, p -> "pen-" + p.id }) { _, p ->
                Box(Modifier.padding(bottom = 12.dp)) { PenaltyCard(p, actions) }
            }
        }

        itemsIndexed(blocks, key = { _, b -> b.id }) { i, block ->
            val key = Engine.keyOf(today, block.id)
            val st = if (block.locked) QuestStatus.UPCOMING else statusOf(block)
            val active = !block.locked && st == QuestStatus.ACTIVE
            val color = if (block.locked) HunterColors.Dim else statusColor(st)
            TimelineRow(
                color = color,
                active = active,
                lineAbove = i > 0,
                lineBelow = i < blocks.lastIndex
            ) {
                Box(Modifier.clickable { selectedId = block.id }) {
                    when {
                        block.locked -> LockedRow(block)
                        active -> ActiveQuest(block, now, state.pomodoros[key] ?: 0, state.started[key], pomo != null, actions)
                        else -> CompactQuest(block, st)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** One row of the timeline: a glowing node on a vertical line, with content to the right. */
@Composable
private fun TimelineRow(
    color: Color,
    active: Boolean,
    lineAbove: Boolean,
    lineBelow: Boolean,
    content: @Composable () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "node")
    val pulse = transition.animateFloat(
        initialValue = 1f,
        targetValue = if (active) 1.7f else 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse"
    )
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(
            Modifier
                .width(30.dp)
                .fillMaxHeight()
                .drawBehind {
                    val cx = size.width / 2f
                    val cy = 22.dp.toPx()
                    val w = 2.dp.toPx()
                    val lineColor = color.copy(alpha = 0.35f)
                    if (lineAbove) drawLine(lineColor, Offset(cx, 0f), Offset(cx, cy), w)
                    if (lineBelow) drawLine(lineColor, Offset(cx, cy), Offset(cx, size.height), w)
                    drawCircle(color.copy(alpha = 0.25f), 9.dp.toPx() * pulse.value, Offset(cx, cy))
                    drawCircle(color, 5.dp.toPx(), Offset(cx, cy))
                }
        )
        Box(Modifier.weight(1f).padding(bottom = 12.dp)) { content() }
    }
}

@Composable
private fun LockedRow(block: Block) {
    Column(Modifier.padding(top = 12.dp)) {
        Text(block.timeRange(), color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall)
        Text(block.title, color = HunterColors.Dim, style = MaterialTheme.typography.titleMedium)
        if (block.category == com.hunter.system.data.Category.OCCASION) {
            Text(block.detail, color = HunterColors.Gold, style = MaterialTheme.typography.bodyMedium)
            Text("Quests are rearranged around this.", color = HunterColors.Dim.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
        } else {
            Text("Quests suspended", color = HunterColors.Dim.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun CompactQuest(block: Block, status: QuestStatus) {
    val c = statusColor(status)
    val tag = when (status) {
        QuestStatus.DONE -> "CLEARED"
        QuestStatus.MISSED -> "FAILED"
        else -> "OPENS ${formatTime(block.startMin)}"
    }
    GlassCard(accent = c, modifier = Modifier.padding(top = 4.dp)) {
        Column {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(block.timeRange(), color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                Text(tag, color = c, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(2.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (status == QuestStatus.DONE) "✔ " else "") + block.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (status == QuestStatus.DONE) HunterColors.Green else HunterColors.Text,
                    modifier = Modifier.weight(1f)
                )
                Text("+${block.xp} XP", color = HunterColors.Gold, style = MaterialTheme.typography.labelSmall)
            }
            if (status == QuestStatus.MISSED) {
                Spacer(Modifier.height(2.dp))
                Text("XP lost. Penalty issued.", color = HunterColors.Danger, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** The quest you should be doing right now: big, glowing, with a live countdown. */
@Composable
private fun ActiveQuest(
    block: Block,
    now: LocalDateTime,
    pomosDone: Int,
    startedMs: Long?,
    focusRunning: Boolean,
    actions: QuestActions
) {
    val secsNow = (now.hour * 60 + now.minute) * 60 + now.second
    val left = (block.endMin * 60 - secsNow).coerceAtLeast(0)
    val total = block.durationMin * 60
    val needsFocus = block.pomodoros > 0 && pomosDone < block.pomodoros
    val label = if (left >= 3600) "${left / 3600}h ${(left % 3600) / 60}m" else "%d:%02d".format(left / 60, left % 60)

    SystemPanel(accent = HunterColors.Neon, pulse = true, modifier = Modifier.padding(top = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TimeRing(
                progress = 1f - left.toFloat() / total,
                color = if (left < 600) HunterColors.Ember else HunterColors.Neon,
                ringSize = 92.dp
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.titleMedium)
                    Text("LEFT", color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("[ ACTIVE QUEST ]", color = HunterColors.Neon, style = MaterialTheme.typography.labelSmall)
                Text(block.title, style = MaterialTheme.typography.titleLarge)
                Text(block.timeRange(), color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(block.detail, color = HunterColors.Text, style = MaterialTheme.typography.bodyMedium)

        if (block.pomodoros > 0) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                for (i in 0 until block.pomodoros) {
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (i < pomosDone) HunterColors.Green else HunterColors.PanelHi)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Spacer(Modifier.width(4.dp))
                DimText("${minOf(pomosDone, block.pomodoros)} / ${block.pomodoros} focus sessions")
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("+${block.xp} XP", color = HunterColors.Gold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (needsFocus) {
                HunterButton("START FOCUS", HunterColors.Violet, enabled = !focusRunning, pulse = true) {
                    actions.startFocus(block)
                }
            } else if (startedMs == null) {
                HunterButton("START QUEST", HunterColors.Neon, pulse = true) { actions.start(block) }
            } else {
                val el = (now.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() - startedMs) / 1000
                Text(elapsedLabel(el), color = HunterColors.Green, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(10.dp))
                HunterButton("COMPLETE", HunterColors.Green, pulse = true) { actions.complete(block) }
            }
        }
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

    SystemPanel(accent = accent, pulse = focus) {
        PanelTitle(if (focus) "FOCUS MODE" else "BREAK", accent)
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            TimeRing(
                progress = 1f - remainingMs.toFloat() / totalMs,
                color = accent,
                ringSize = 170.dp,
                stroke = 10.dp
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("%02d:%02d".format(secs / 60, secs % 60), style = MaterialTheme.typography.headlineMedium, color = accent)
                    Text(title, color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.height(10.dp))
            if (focus) {
                DimText("Phone down. Do not leave. Abandoning costs ${Engine.ABANDON_LOSS} XP.")
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = actions.abandonFocus) {
                    Text("ABANDON (-${Engine.ABANDON_LOSS} XP)", color = HunterColors.Danger)
                }
            } else {
                DimText("Stretch. Drink water. Tap START FOCUS on the quest for the next session.")
            }
        }
    }
}

@Composable
private fun PenaltyCard(p: Penalty, actions: QuestActions) {
    val expires = Instant.ofEpochMilli(p.expiresAtMs).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("MMM d, h:mm a"))
    SystemPanel(accent = HunterColors.Danger, pulse = true) {
        Text(p.title, color = HunterColors.Danger, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(p.detail, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(6.dp))
        DimText("Expires $expires. If it expires: -${p.xpLoss * 2} XP.")
        Spacer(Modifier.height(10.dp))
        HunterButton("PENALTY DONE", HunterColors.Danger) { actions.clearPenalty(p.id) }
    }
}
