package com.hunter.system.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hunter.system.QuestViewModel
import com.hunter.system.data.Leveling
import com.hunter.system.data.Penalty
import com.hunter.system.data.Schedule
import com.hunter.system.data.Spirits

private class Cheer(val title: String, val sub: String)

private val NAV_ITEMS = listOf(
    "◈" to "STATUS",
    "⚔" to "QUESTS",
    "🐺" to "SPIRITS",
    "⛩" to "GATE",
    "◆" to "SHOP"
)

@Composable
fun HunterApp(vm: QuestViewModel = viewModel()) {
    val now by vm.now.collectAsState()
    val state by vm.state.collectAsState()
    val pomo by vm.pomo.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var splash by rememberSaveable { mutableStateOf(true) }

    val blocks = remember(now.toLocalDate()) { Schedule.forDay(now.dayOfWeek) }
    val actions = remember {
        QuestActions(
            complete = { vm.completeQuest(it) },
            startFocus = { vm.startFocus(it) },
            abandonFocus = { vm.abandonFocus() },
            clearPenalty = { vm.clearPenalty(it) }
        )
    }

    // Level-up popup. The first value seen is the starting level, so nothing pops on launch.
    val info = Leveling.info(state.totalXp)
    var lastLevel by remember { mutableIntStateOf(info.level) }
    var levelMsg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(info.level) {
        if (info.level > lastLevel) {
            val woke = Spirits.all.filter { it.unlockLevel > lastLevel && it.unlockLevel <= info.level }
            levelMsg = buildString {
                append("You reached LEVEL ${info.level}  (${info.rank}).")
                woke.forEach { append("\n\n${it.emoji} ${it.name}, ${it.title}, has awakened!") }
            }
        }
        lastLevel = info.level
    }

    // Burst when a quest is cleared.
    var prevDone by remember { mutableIntStateOf(state.done.size) }
    var cheer by remember { mutableStateOf<Cheer?>(null) }
    LaunchedEffect(state.done.size) {
        if (state.done.size > prevDone) {
            cheer = Cheer("QUEST CLEARED", state.log.firstOrNull() ?: "Well done, Hunter.")
        }
        prevDone = state.done.size
    }

    // Red takeover when a new penalty quest is issued.
    var prevPen by remember { mutableIntStateOf(state.penalties.size) }
    var takeover by remember { mutableStateOf<Penalty?>(null) }
    LaunchedEffect(state.penalties.size) {
        if (state.penalties.size > prevPen) takeover = state.penalties.lastOrNull()
        prevPen = state.penalties.size
    }

    val questCount = blocks.count { !it.locked }

    Box(Modifier.fillMaxSize()) {
        GameBackground {
            Crossfade(targetState = splash, animationSpec = tween(600), label = "splash") { showSplash ->
                if (showSplash) {
                    Awakening(state, questCount, Taunts.quoteOfDay(now.toLocalDate())) { splash = false }
                } else {
                    Scaffold(
                        containerColor = Color.Transparent,
                        bottomBar = { HunterNavBar(tab) { tab = it } }
                    ) { padding ->
                        val m = Modifier.padding(padding)
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = {
                                (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 24 }) togetherWith
                                    fadeOut(tween(120))
                            },
                            label = "tabs"
                        ) { t ->
                            when (t) {
                                0 -> StatusScreen(now, blocks, state, m)
                                1 -> QuestScreen(now, blocks, state, pomo, actions, m)
                                2 -> SpiritScreen(state, m)
                                3 -> GateScreen(now, state, pomo, m)
                                else -> ShopScreen(state, onBuy = { vm.buy(it) }, onUse = { vm.use(it) }, modifier = m)
                            }
                        }
                    }
                }
            }
        }

        if (!splash) {
            cheer?.let { c ->
                Celebration(c.title, c.sub, HunterColors.Gold) { cheer = null }
            }
            takeover?.let { p ->
                PenaltyTakeover(p.title, p.detail, p.xpLoss) { takeover = null }
            }
        }
    }

    levelMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { levelMsg = null },
            containerColor = HunterColors.Panel,
            title = { Text("LEVEL UP!", color = HunterColors.Gold) },
            text = { Text(msg, color = HunterColors.Text) },
            confirmButton = {
                TextButton(onClick = { levelMsg = null }) { Text("ARISE", color = HunterColors.Neon) }
            }
        )
    }
}

/** Bottom bar with a glowing line that slides to the selected tab. */
@Composable
private fun HunterNavBar(selected: Int, onSelect: (Int) -> Unit) {
    val pos by animateFloatAsState(
        selected.toFloat(),
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "navpos"
    )
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF005070D))))
            .navigationBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val w = size.width / NAV_ITEMS.size
                    val cx = w * (pos + 0.5f)
                    drawLine(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, HunterColors.Neon, Color.Transparent),
                            startX = cx - w * 0.6f,
                            endX = cx + w * 0.6f
                        ),
                        Offset(cx - w * 0.6f, 0f),
                        Offset(cx + w * 0.6f, 0f),
                        3.dp.toPx()
                    )
                }
        ) {
            NAV_ITEMS.forEachIndexed { i, item ->
                val sel = i == selected
                val sc by animateFloatAsState(
                    if (sel) 1.25f else 1f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "icon"
                )
                Column(
                    Modifier
                        .weight(1f)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(item.first, fontSize = 20.sp, modifier = Modifier.scale(sc))
                    Text(
                        item.second,
                        color = if (sel) HunterColors.Neon else HunterColors.Dim,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
