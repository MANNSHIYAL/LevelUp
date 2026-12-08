package com.hunter.system.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Slowly drifting purple and blue glow behind every screen. */
@Composable
fun GameBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val t = rememberInfiniteTransition(label = "bg")
    val shift by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "shift"
    )
    Box(
        modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF05070D), Color(0xFF0A1030), Color(0xFF05070D))
                )
            )
            .drawBehind {
                val r = size.width * 0.85f
                val c1 = Offset(size.width * (0.15f + 0.7f * shift), size.height * 0.12f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(HunterColors.Violet.copy(alpha = 0.30f), Color.Transparent),
                        center = c1,
                        radius = r
                    ),
                    radius = r,
                    center = c1
                )
                val c2 = Offset(size.width * (0.85f - 0.7f * shift), size.height * 0.9f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(HunterColors.Neon.copy(alpha = 0.18f), Color.Transparent),
                        center = c2,
                        radius = r
                    ),
                    radius = r,
                    center = c2
                )
            }
    ) {
        ParticleField(HunterColors.Neon)
        content()
    }
}

/** The System window: dark glass panel with glowing corner brackets. */
@Composable
fun SystemPanel(
    modifier: Modifier = Modifier,
    accent: Color = HunterColors.Neon,
    pulse: Boolean = false,
    content: @Composable () -> Unit
) {
    val t = rememberInfiniteTransition(label = "panel")
    val a by t.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "pulse"
    )
    val glow = if (pulse) a else 1f
    val shape = RoundedCornerShape(6.dp)

    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(HunterColors.PanelHi.copy(alpha = 0.92f), HunterColors.Panel.copy(alpha = 0.96f))
                )
            )
            .border(1.dp, accent.copy(alpha = 0.35f * glow + 0.15f), shape)
            .drawBehind {
                val len = 18.dp.toPx()
                val w = 2.5.dp.toPx()
                val c = accent.copy(alpha = glow)
                val r = size.width
                val b = size.height
                drawLine(c, Offset(0f, 0f), Offset(len, 0f), w)
                drawLine(c, Offset(0f, 0f), Offset(0f, len), w)
                drawLine(c, Offset(r, 0f), Offset(r - len, 0f), w)
                drawLine(c, Offset(r, 0f), Offset(r, len), w)
                drawLine(c, Offset(0f, b), Offset(len, b), w)
                drawLine(c, Offset(0f, b), Offset(0f, b - len), w)
                drawLine(c, Offset(r, b), Offset(r - len, b), w)
                drawLine(c, Offset(r, b), Offset(r, b - len), w)
            }
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun PanelTitle(text: String, color: Color = HunterColors.Neon) {
    Text(
        text = "◤ $text",
        color = color,
        style = MaterialTheme.typography.labelLarge
    )
}

@Composable
fun GlowBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp,
    colors: List<Color> = listOf(HunterColors.Neon, HunterColors.Violet)
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(700), label = "bar")
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(Color(0xFF0A1428))
            .border(1.dp, colors.first().copy(alpha = 0.25f), shape)
    ) {
        if (p > 0.001f) {
            Box(
                Modifier
                    .fillMaxWidth(p)
                    .fillMaxHeight()
                    .clip(shape)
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
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier
    )
}

@Composable
fun Chip(text: String, color: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Text(
        text = text,
        color = color,
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier
            .background(color.copy(alpha = 0.14f), shape)
            .border(1.dp, color.copy(alpha = 0.6f), shape)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/** Circular XP ring with the hunter level in the middle. */
@Composable
fun HunterRing(
    progress: Float,
    level: Int,
    color: Color,
    modifier: Modifier = Modifier.size(124.dp)
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(1000, easing = FastOutSlowInEasing), label = "ring")
    val t = rememberInfiniteTransition(label = "ringglow")
    val glow by t.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "glow"
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 11.dp.toPx()
            val inset = stroke / 2f
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = Color(0xFF0A1428), startAngle = -90f, sweepAngle = 360f, useCenter = false,
                topLeft = Offset(inset, inset), size = arc, style = Stroke(stroke)
            )
            drawArc(
                color = color.copy(alpha = glow), startAngle = -90f, sweepAngle = 360f * p, useCenter = false,
                topLeft = Offset(inset, inset), size = arc, style = Stroke(stroke * 1.9f, cap = StrokeCap.Round)
            )
            drawArc(
                color = color, startAngle = -90f, sweepAngle = 360f * p, useCenter = false,
                topLeft = Offset(inset, inset), size = arc, style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("LEVEL", color = HunterColors.Dim, style = MaterialTheme.typography.labelSmall)
            Text(
                "$level",
                color = HunterColors.Text,
                fontSize = 38.sp,
                style = MaterialTheme.typography.headlineMedium
            )
        }
    }
}

/** A spirit animal that floats and breathes an aura when awake. */
@Composable
fun SpiritAvatar(
    emoji: String,
    awake: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    color: Color = HunterColors.Neon
) {
    val t = rememberInfiniteTransition(label = "spirit")
    val bob by t.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )
    val aura by t.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "aura"
    )
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        if (awake) {
            Box(
                Modifier
                    .size(size)
                    .scale(aura)
                    .background(
                        Brush.radialGradient(listOf(color.copy(alpha = 0.5f), Color.Transparent)),
                        CircleShape
                    )
            )
        } else {
            Box(Modifier.size(size).background(HunterColors.PanelHi, CircleShape))
        }
        Text(
            text = if (awake) emoji else "🔒",
            fontSize = (size.value * 0.5f).sp,
            modifier = Modifier
                .offset(y = if (awake) bob.dp else 0.dp)
                .alpha(if (awake) 1f else 0.55f)
        )
    }
}
