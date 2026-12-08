package com.hunter.system.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hunter.system.data.GameState
import com.hunter.system.data.Leveling
import kotlinx.coroutines.delay

/** The opening screen. The System boots up, reads you your status, then lets you in. */
@Composable
fun Awakening(state: GameState, questCount: Int, quote: String, onEnter: () -> Unit) {
    val info = Leveling.info(state.totalXp)
    val rc = rankColor(info.rank)

    val script = remember {
        buildString {
            append("[ SYSTEM ]\n")
            append("Player detected.\n\n")
            append("RANK    ${info.rank}\n")
            append("LEVEL   ${info.level}\n")
            append("STREAK  ${state.streak} days\n\n")
            append("$questCount quests await today.\n")
            if (state.penalties.isNotEmpty()) append("${state.penalties.size} penalty quest(s) UNPAID.\n")
            append("\n\"$quote\"")
        }
    }
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(script) {
        while (shown < script.length) {
            delay(if (script[shown] == '\n') 200L else 22L)
            shown++
        }
    }
    val finished = shown >= script.length
    LaunchedEffect(finished) {
        if (finished) {
            delay(4000)
            onEnter()
        }
    }

    val ringScale = remember { Animatable(0.3f) }
    LaunchedEffect(Unit) {
        ringScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    val blink = rememberInfiniteTransition(label = "blink").animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "b"
    )

    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onEnter() }
    ) {
        ParticleField(rc, count = 55)
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 40.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HunterRing(info.progress, info.level, rc, Modifier.size(170.dp).scale(ringScale.value))
            Spacer(Modifier.height(28.dp))
            Text(
                script.take(shown),
                color = HunterColors.Text,
                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace, lineHeight = 24.sp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(28.dp))
            if (finished) {
                Text(
                    "▼ TAP TO ENTER",
                    color = rc,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.graphicsLayer { alpha = blink.value }
                )
            } else {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
