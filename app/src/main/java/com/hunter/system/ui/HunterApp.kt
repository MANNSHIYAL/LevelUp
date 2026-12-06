package com.hunter.system.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hunter.system.QuestViewModel
import com.hunter.system.data.Schedule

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

    Scaffold(
        containerColor = HunterColors.Bg,
        bottomBar = {
            NavigationBar(containerColor = HunterColors.Panel) {
                val colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = HunterColors.Neon,
                    selectedTextColor = HunterColors.Neon,
                    indicatorColor = HunterColors.PanelHi,
                    unselectedIconColor = HunterColors.Dim,
                    unselectedTextColor = HunterColors.Dim
                )
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 }, colors = colors,
                    icon = { Text("◈") }, label = { Text("STATUS") }
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = { tab = 1 }, colors = colors,
                    icon = { Text("⚔") }, label = { Text("QUESTS") }
                )
                NavigationBarItem(
                    selected = tab == 2, onClick = { tab = 2 }, colors = colors,
                    icon = { Text("◆") }, label = { Text("SHOP") }
                )
            }
        }
    ) { padding ->
        val m = Modifier.padding(padding)
        when (tab) {
            0 -> StatusScreen(now, blocks, state, m)
            1 -> QuestScreen(now, blocks, state, pomo, actions, m)
            else -> ShopScreen(state, onBuy = { vm.buy(it) }, onUse = { vm.use(it) }, modifier = m)
        }
    }
}
