package com.hunter.system.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hunter.system.data.GameState
import com.hunter.system.data.WeeklyReview
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private fun gradeColor(g: String): Color = when (g) {
    "S", "A" -> HunterColors.Green
    "B" -> HunterColors.Neon
    "C" -> HunterColors.Gold
    else -> HunterColors.Danger
}

/** This week at a glance: seven bars, a grade and a verdict. */
@Composable
fun WeeklyCard(state: GameState, today: LocalDate) {
    val r = WeeklyReview.build(state, today)
    val gc = gradeColor(r.grade)
    SystemPanel(accent = gc) {
        PanelTitle("WEEKLY REVIEW", gc)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(r.verdict, color = HunterColors.Dim, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${r.questsDone} of ${r.questsTotal} quests cleared · ${r.average}% average",
                    color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(r.grade, color = gc, style = MaterialTheme.typography.displayMedium)
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().height(90.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            r.days.forEach { d ->
                val c = when {
                    !d.counted -> HunterColors.Dim
                    d.percent >= 80 -> HunterColors.Green
                    d.percent >= 50 -> HunterColors.Gold
                    else -> HunterColors.Danger
                }
                val frac = if (d.counted) (d.percent / 100f).coerceIn(0.04f, 1f) else 0.04f
                val isToday = d.date == today
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(frac)
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.copy(alpha = if (isToday) 1f else 0.7f))
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            r.days.forEach { d ->
                Text(
                    d.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    color = if (d.date == today) HunterColors.Neon else HunterColors.Dim,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
        val best = r.best
        val worst = r.worst
        if (best != null && worst != null && best.date != worst.date) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Best: ${best.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())} (${best.percent}%) · " +
                    "Weakest: ${worst.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())} (${worst.percent}%)",
                color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
