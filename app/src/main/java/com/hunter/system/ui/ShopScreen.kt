package com.hunter.system.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import com.hunter.system.data.GameState
import com.hunter.system.data.Shop

@Composable
fun ShopScreen(
    state: GameState,
    onBuy: (String) -> Unit,
    onUse: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(12.dp))
            Text("REWARD SHOP", style = MaterialTheme.typography.titleLarge, color = HunterColors.Neon)
            DimText("Earn gold by clearing quests. Spend it on rewards you have actually earned.")
            Spacer(Modifier.height(8.dp))
            Text("GOLD: ${state.gold}", color = HunterColors.Gold, style = MaterialTheme.typography.titleLarge)
        }

        items(Shop.items, key = { it.id }) { item ->
            val owned = state.inventory[item.id] ?: 0
            val canBuy = state.gold >= item.cost
            SystemPanel(accent = HunterColors.Gold) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(item.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("x$owned", color = HunterColors.Dim, style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(4.dp))
                Text(item.desc, color = HunterColors.Dim, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${item.cost} gold", color = HunterColors.Gold, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    if (owned > 0 && !item.autoUse) {
                        OutlinedButton(onClick = { onUse(item.id) }) { Text("USE") }
                        Spacer(Modifier.width(8.dp))
                    }
                    Button(
                        onClick = { onBuy(item.id) },
                        enabled = canBuy,
                        colors = ButtonDefaults.buttonColors(containerColor = HunterColors.Gold, contentColor = HunterColors.Bg)
                    ) { Text("BUY") }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
