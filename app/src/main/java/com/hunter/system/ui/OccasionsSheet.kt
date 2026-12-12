package com.hunter.system.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hunter.system.data.Occasion
import com.hunter.system.data.OccasionRules
import com.hunter.system.data.Plan
import com.hunter.system.data.PlanHost
import com.hunter.system.data.formatTime
import java.time.LocalDate

@Composable
private fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = HunterColors.Dim, style = MaterialTheme.typography.labelLarge)
        TextButton(onClick = onMinus) { Text("◀", color = HunterColors.Gold) }
        Text(value, style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onPlus) { Text("▶", color = HunterColors.Gold) }
    }
}

/** Declare and cancel special occasions. The day's quests are re-planned around them. */
@Composable
fun OccasionsSheet(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val today = LocalDate.now()
    var occasions by remember { mutableStateOf(Plan.occasions()) }
    var title by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(today) }
    var start by remember { mutableStateOf(12 * 60) }
    var end by remember { mutableStateOf(15 * 60) }
    var error by remember { mutableStateOf("") }

    fun save(list: List<Occasion>) {
        PlanHost.setOccasions(ctx, list)
        occasions = Plan.occasions()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(HunterColors.Bg.copy(alpha = 0.98f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
    ) {
        LazyColumn(
            modifier = Modifier.statusBarsPadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("SPECIAL OCCASIONS", style = MaterialTheme.typography.headlineSmall, color = HunterColors.Gold)
                        DimText("The day's quests move into the remaining free time. If they do not all fit they shrink, then the least important are skipped with no penalty.")
                    }
                    TextButton(onClick = onClose) { Text("CLOSE", color = HunterColors.Dim) }
                }
            }
            item {
                SystemPanel(accent = HunterColors.Gold) {
                    PanelTitle("DECLARE ONE", HunterColors.Gold)
                    OutlinedTextField(title, { title = it.take(60); error = "" }, singleLine = true, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(detail, { detail = it.take(300) }, label = { Text("Details (optional)") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Stepper("DATE", date.toString(), { if (date.isAfter(today)) date = date.minusDays(1) }, { date = date.plusDays(1) })
                    Stepper("FROM", formatTime(start), { start = (start - 15).coerceAtLeast(0) }, { start = (start + 15).coerceAtMost(1425); if (end <= start) end = (start + 15).coerceAtMost(1440) })
                    Stepper("UNTIL", formatTime(end % 1440), { end = (end - 15).coerceAtLeast(start + 15) }, { end = (end + 15).coerceAtMost(1440) })
                    if (error.isNotEmpty()) Text(error, color = HunterColors.Danger, style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(8.dp))
                    HunterButton("ADD OCCASION", HunterColors.Gold) {
                        if (title.isBlank()) { error = "Give it a name."; return@HunterButton }
                        val mine = occasions.map { mapOf("id" to it.id, "title" to it.title, "detail" to it.detail, "date" to it.date, "startMin" to it.startMin, "endMin" to it.endMin) }
                        val add = mapOf(
                            "id" to "o" + System.currentTimeMillis().toString(36), "title" to title, "detail" to detail,
                            "date" to date.toString(), "startMin" to start, "endMin" to end
                        )
                        val (parsed, err) = OccasionRules.parse(mine + add, today, occasions)
                        if (err != null || parsed == null) { error = err ?: "Invalid occasion."; return@HunterButton }
                        save(parsed)
                        title = ""; detail = ""; error = ""
                    }
                }
            }
            val upcoming = occasions.filter { it.date >= today.toString() }.sortedWith(compareBy({ it.date }, { it.startMin }))
            if (upcoming.isEmpty()) item { DimText("No special occasions are declared.") }
            items(upcoming, key = { it.id }) { o ->
                SystemPanel(accent = HunterColors.Violet) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(o.title, style = MaterialTheme.typography.titleMedium)
                            DimText("${o.date} · ${formatTime(o.startMin)} - ${formatTime(o.endMin % 1440)}")
                            if (o.detail.isNotBlank()) DimText(o.detail)
                        }
                        TextButton(onClick = { save(occasions.filter { it.id != o.id }) }) { Text("CANCEL", color = HunterColors.Danger) }
                    }
                    val d = LocalDate.parse(o.date)
                    Spacer(Modifier.height(6.dp))
                    Plan.forDate(d).filter { !(it.locked && it.category == com.hunter.system.data.Category.SLEEP) }.forEach {
                        Text(
                            "${formatTime(it.startMin)} - ${formatTime(it.endMin % 1440)}  ${it.title}",
                            color = if (it.category == com.hunter.system.data.Category.OCCASION) HunterColors.Gold else if (it.locked) HunterColors.Dim else HunterColors.Text,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    val dropped = Plan.plannedDay(d)?.dropped.orEmpty()
                    if (dropped.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Skipped, no room (no penalty): " + dropped.joinToString(", "), color = HunterColors.Danger, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
