package com.hunter.system.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The glowing blue window frame used across the System UI. */
@Composable
fun SystemPanel(
    modifier: Modifier = Modifier,
    accent: Color = HunterColors.Neon,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(6.dp),
        colors = CardDefaults.cardColors(containerColor = HunterColors.Panel),
        border = BorderStroke(1.5.dp, Brush.linearGradient(listOf(accent, HunterColors.Violet.copy(alpha = 0.7f))))
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun PanelTitle(text: String, color: Color = HunterColors.Neon) {
    Text(
        text = "[ $text ]",
        color = color,
        style = androidx.compose.material3.MaterialTheme.typography.labelLarge
    )
}

@Composable
fun GlowBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp,
    colors: List<Color> = listOf(HunterColors.Neon, HunterColors.Violet)
) {
    val p = progress.coerceIn(0f, 1f)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(2.dp))
            .background(HunterColors.PanelHi)
    ) {
        if (p > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(p)
                    .fillMaxHeight()
                    .background(Brush.horizontalGradient(colors))
            )
        }
    }
}

@Composable
fun DimText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = HunterColors.Dim,
        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
        modifier = modifier
    )
}
