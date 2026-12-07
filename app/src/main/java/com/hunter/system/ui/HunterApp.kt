package com.hunter.system.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hunter.system.QuestViewModel
import com.hunter.system.data.Leveling
import com.hunter.system.data.Schedule
import com.hunter.system.data.Spirits

@Composable
fun HunterApp(vm: QuestViewModel = viewModel()) {
    val now by vm.now.collectAsState()
    val state by vm.state.collectAsState()
    val pomo by vm.pomo.collectAsState()
    var tab by remember { mutableIntStateOf(0) }

    val blocks = remember(now.toLocalDate()) { Schedule.forDay(now.dayOfWeek) }
    val actions = remember {
        QuestActions(
            complete = { vm.completeQuest(it) },
            startFocus = { vm.startFocus(it) },
            abandonFocus = { vm.abandonFocus() },
            clearPenalty = { vm.clearPenalty(it) }
        )
    }

    // Level-up celebration. The first value seen is the starting level, so no popup on launch.
    val info = Leveling.info(state.totalXp)
    var lastLevel by remember { mutableIntStateOf(info.level) }
    var celebrate by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(info.level) {
        if (info.level > lastLevel) {
            val woke = Spirits.all.filter { it.unlockLevel > lastLevel && it.unlockLevel <= info.level }
            celebrate = buildString {
                append("You reached LEVEL ${info.level}  (${info.rank}).")
                woke.forEach { append("\n\n${it.emoji} ${it.name}, ${it.title}, has awakened!") }
            }
        }
        lastLevel = info.level
    }

    GameBackground {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                NavigationBar(containerColor = HunterColors.Panel.copy(alpha = 0.95f)) {
                    val colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = HunterColors.Neon,
                        selectedTextColor = HunterColors.Neon,
                        indicatorColor = HunterColors.PanelHi,
                        unselectedIconColor = HunterColors.Dim,
                        unselectedTextColor = HunterColors.Dim
                    )
                    val tabs = listOf(
                        "◈" to "STATUS",
                        "⚔" to "QUESTS",
                        "🐺" to "SPIRITS",
                        "⛩" to "GATE",
                        "◆" to "SHOP"
                    )
                    tabs.forEachIndexed { i, (icon, label) ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            colors = colors,
                            icon = { Text(icon) },
                            label = { Text(label, style = androidx.compose.material3.MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        ) { padding ->
            val m = Modifier.padding(padding)
            when (tab) {
                0 -> StatusScreen(now, blocks, state, m)
                1 -> QuestScreen(now, blocks, state, pomo, actions, m)
                2 -> SpiritScreen(state, m)
                3 -> GateScreen(now, state, pomo, m)
                else -> ShopScreen(state, onBuy = { vm.buy(it) }, onUse = { vm.use(it) }, modifier = m)
            }
        }
    }

    celebrate?.let { msg ->
        AlertDialog(
            onDismissRequest = { celebrate = null },
            containerColor = HunterColors.Panel,
            title = { Text("LEVEL UP!", color = HunterColors.Gold) },
            text = { Text(msg, color = HunterColors.Text) },
            confirmButton = {
                TextButton(onClick = { celebrate = null }) { Text("ARISE", color = HunterColors.Neon) }
            }
        )
    }
}
