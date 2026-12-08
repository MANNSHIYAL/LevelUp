package com.hunter.system.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hunter.system.data.GameState
import com.hunter.system.data.Leveling
import com.hunter.system.data.Spirits

@Composable
fun SpiritScreen(state: GameState, modifier: Modifier = Modifier) {
    val hunterLevel = Leveling.info(state.totalXp).level

    LazyColumn(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(12.dp))
            Text("SPIRIT ARMY", style = MaterialTheme.typography.titleLarge, color = HunterColors.Gold)
            DimText("Each spirit bonds with one kind of quest. Clear those quests and it grows, boosting your XP. Fail them and it weakens. The Dragon grows with everything.")
        }

        itemsIndexed(Spirits.all, key = { _, sp -> sp.id }) { index, sp ->
            val awake = Spirits.unlocked(sp, hunterLevel)
            val bond = state.spiritBond[sp.id] ?: 0
            val lvl = Spirits.level(bond)
            val accent = if (awake) HunterColors.Gold else HunterColors.Dim

            StaggerIn(index) {
            SystemPanel(accent = accent) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SpiritAvatar(sp.emoji, awake, size = 72.dp, color = HunterColors.Gold)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(sp.name, style = MaterialTheme.typography.titleLarge, color = if (awake) HunterColors.Text else HunterColors.Dim)
                        Text(sp.title, color = accent, style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(sp.blurb, color = HunterColors.Dim, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (awake) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Chip("SPIRIT LV $lvl", HunterColors.Gold)
                        Spacer(Modifier.width(8.dp))
                        Chip("+${Spirits.buffPercent(sp, bond)}% XP", HunterColors.Green)
                    }
                    Spacer(Modifier.height(8.dp))
                    GlowBar(Spirits.progress(bond), colors = listOf(HunterColors.Gold, HunterColors.Ember), height = 8.dp)
                    Spacer(Modifier.height(4.dp))
                    val scope = if (sp.allQuests) "every quest" else sp.categories.joinToString(" / ") { it.label }
                    DimText("Bonded to: $scope · bond $bond")
                } else {
                    Chip("SLEEPING · AWAKENS AT LV ${sp.unlockLevel}", HunterColors.Dim)
                    Spacer(Modifier.height(6.dp))
                    DimText("You are level $hunterLevel. Keep clearing quests.")
                }
            }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
