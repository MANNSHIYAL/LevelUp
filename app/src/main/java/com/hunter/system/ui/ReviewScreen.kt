package com.hunter.system.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hunter.system.data.GameState
import com.hunter.system.data.Review
import com.hunter.system.data.formatTime
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Previous days, read only. Nothing on this screen can change the game. */
@Composable
fun ReviewScreen(today: LocalDate, state: GameState, modifier: Modifier = Modifier) {
    val days = remember(today, state.installAtMs) { Review.days(state, today, 14) }
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    var showReport by remember { mutableStateOf(false) }
    val report = remember(today, state.history) { com.hunter.system.data.Report.build(state, today) }
    val date = picked ?: days.firstOrNull()

    LazyColumn(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(Modifier.padding(top = 12.dp)) {
                Text("PAST QUESTS", style = MaterialTheme.typography.titleLarge, color = HunterColors.Neon)
                Spacer(Modifier.height(4.dp))
                DimText("A read-only record. The past cannot be edited.")
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false to "DAYS", true to "REPORT").forEach { (isReport, label) ->
                    val on = showReport == isReport
                    Text(
                        label,
                        color = if (on) HunterColors.Bg else HunterColors.Neon,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .background(if (on) HunterColors.Neon else HunterColors.PanelHi, androidx.compose.foundation.shape.RoundedCornerShape(50))
                            .clickable { showReport = isReport }
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
            }
        }
        if (showReport) {
            reportItems(report)
            item { Spacer(Modifier.height(24.dp)) }
            return@LazyColumn
        }
        if (date == null) {
            item { DimText("No previous days yet. Come back tomorrow.") }
            return@LazyColumn
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(days) { d ->
                    val on = d == date
                    Text(
                        d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " " + d.dayOfMonth,
                        color = if (on) HunterColors.Bg else HunterColors.Neon,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .background(
                                if (on) HunterColors.Neon else HunterColors.PanelHi,
                                androidx.compose.foundation.shape.RoundedCornerShape(50)
                            )
                            .clickable { picked = d }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
        val v = Review.day(state, date)
        item {
            GlassCard(accent = if (v.total > 0 && v.done * 100 / v.total >= 80) HunterColors.Green else HunterColors.Gold) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(date.toString(), style = MaterialTheme.typography.titleMedium)
                        DimText("${v.done} of ${v.total} quests cleared")
                        if (!v.detailed) DimText("Recorded before timing existed, so no times are available.")
                    }
                    Text(
                        (if (v.netXp >= 0) "+" else "") + v.netXp + " XP",
                        color = if (v.netXp >= 0) HunterColors.Gold else HunterColors.Danger,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
        if (v.rows.isEmpty()) item { DimText("Nothing was recorded for this day.") }
        items(v.rows) { r ->
            val c = if (r.done) HunterColors.Green else HunterColors.Danger
            GlassCard(accent = c) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            (if (r.done) "✔ " else "✖ ") + r.title,
                            color = c,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            (if (r.xp >= 0) "+" else "") + r.xp + " XP",
                            color = if (r.xp >= 0) HunterColors.Gold else HunterColors.Danger,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (r.endMin > 0) {
                        DimText("${formatTime(r.startMin)} - ${formatTime(r.endMin)}")
                    }
                    if (r.done && r.timed) {
                        Text(
                            "Took ${elapsedLabel(r.seconds.toLong())} of ${r.plannedMin} min planned",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else if (r.done) {
                        DimText("Cleared without the timer.")
                    } else {
                        DimText("Missed. A penalty was issued.")
                    }
                    if (r.bonusXp > 0) {
                        Text("Early finish bonus +${r.bonusXp} XP", color = HunterColors.Gold, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
