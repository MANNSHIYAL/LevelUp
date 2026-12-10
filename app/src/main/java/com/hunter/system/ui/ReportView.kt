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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hunter.system.data.Category
import com.hunter.system.data.ProgressReport

/** Adds the progress report items to a LazyColumn. */
fun LazyListScope.reportItems(r: ProgressReport) {
    item {
        val c = if (r.percent >= 80) HunterColors.Green else if (r.percent >= 55) HunterColors.Gold else HunterColors.Danger
        GlassCard(accent = c) {
            Column {
                Text("LAST ${r.days} DAYS", color = c, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${r.percent}%", color = c, style = MaterialTheme.typography.displayMedium)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("${r.done} cleared · ${r.missed} missed", style = MaterialTheme.typography.bodyMedium)
                        DimText("${r.xpEarned} net XP, ${r.bonusXp} from early finishes")
                        if (r.timed > 0) DimText("Timed quests: ${r.timed}, average ${r.avgTimePercent}% of planned time")
                    }
                }
            }
        }
    }
    item {
        SystemPanel(accent = HunterColors.Violet) {
            PanelTitle("BY WEEKDAY", HunterColors.Violet)
            val names = listOf("M", "T", "W", "T", "F", "S", "S")
            Row(Modifier.fillMaxWidth().height(80.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                r.byWeekday.forEach { p ->
                    val col = when { p < 0 -> HunterColors.PanelHi; p >= 80 -> HunterColors.Green; p >= 50 -> HunterColors.Gold; else -> HunterColors.Danger }
                    Box(
                        Modifier.weight(1f).fillMaxHeight(if (p < 0) 0.04f else (p / 100f).coerceIn(0.04f, 1f))
                            .clip(RoundedCornerShape(6.dp)).background(col)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                names.forEach { Text(it, Modifier.weight(1f), color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center) }
            }
            if (r.thisWeekPercent >= 0) {
                Spacer(Modifier.height(8.dp))
                DimText("This week ${r.thisWeekPercent}%" + if (r.lastWeekPercent >= 0) " · last week ${r.lastWeekPercent}%" else "")
            }
        }
    }
    if (r.byCategory.isNotEmpty()) {
        item {
            SystemPanel(accent = HunterColors.Neon) {
                PanelTitle("BY QUEST TYPE", HunterColors.Neon)
                r.byCategory.forEach { c ->
                    val label = runCatching { Category.valueOf(c.category).label }.getOrDefault(c.category)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text("${c.percent}%  (${c.done}/${c.total})", color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.height(3.dp))
                    GlowBar(c.percent / 100f, height = 8.dp)
                    if (c.avgSeconds > 0) DimText("Average ${elapsedLabel(c.avgSeconds.toLong())} of ${c.avgPlannedMin} min planned")
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
    item {
        SystemPanel(accent = HunterColors.Gold) {
            PanelTitle("WHAT THE SYSTEM SEES", HunterColors.Gold)
            r.insights.forEach {
                Text("• $it", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}
