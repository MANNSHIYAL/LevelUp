package com.hunter.system.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Mote(
    val x: Float,
    val y: Float,
    val speed: Int,
    val size: Float,
    val alpha: Float,
    val sway: Float,
    val phase: Float,
    val flick: Int
)

/** Glowing motes that drift upward forever, like mana in the dungeon air. Loops seamlessly. */
@Composable
fun ParticleField(color: Color, modifier: Modifier = Modifier, count: Int = 30) {
    val motes = remember(count) {
        val r = Random(42)
        List(count) {
            Mote(
                x = r.nextFloat(),
                y = r.nextFloat(),
                speed = 1 + r.nextInt(3),
                size = 1f + r.nextFloat() * 2.2f,
                alpha = 0.25f + r.nextFloat() * 0.6f,
                sway = 0.01f + r.nextFloat() * 0.03f,
                phase = r.nextFloat(),
                flick = 2 + r.nextInt(5)
            )
        }
    }
    val transition = rememberInfiniteTransition(label = "motes")
    val t = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(40000, easing = LinearEasing)),
        label = "t"
    )
    Canvas(modifier.fillMaxSize()) {
        val tv = t.value
        val w = size.width
        val h = size.height
        val twoPi = 2f * PI.toFloat()
        for (m in motes) {
            var y = (m.y - tv * m.speed) % 1f
            if (y < 0f) y += 1f
            val x = m.x + sin((tv * m.flick + m.phase) * twoPi) * m.sway
            val flick = 0.55f + 0.45f * sin((tv * m.flick * 2 + m.phase) * twoPi)
            drawCircle(
                color.copy(alpha = (m.alpha * flick).coerceIn(0f, 1f)),
                m.size.dp.toPx(),
                Offset(x * w, y * h)
            )
        }
    }
}

/** A number that rolls up to its value. */
@Composable
fun CountUp(
    target: Int,
    modifier: Modifier = Modifier,
    prefix: String = "",
    suffix: String = "",
    color: Color = HunterColors.Text,
    style: TextStyle = MaterialTheme.typography.titleLarge
) {
    val v by animateIntAsState(target, tween(900, easing = FastOutSlowInEasing), label = "count")
    Text("$prefix$v$suffix", modifier = modifier, color = color, style = style)
}

/** Fades and slides content up, a little later for each [index]. */
@Composable
fun StaggerIn(index: Int, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(minOf(index, 6) * 80L)
        shown = true
    }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(450)) + slideInVertically(tween(450)) { it / 5 }
    ) { content() }
}

/** Soft rounded card with a coloured wash. Lighter than [SystemPanel]. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accent: Color = HunterColors.Neon,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.16f), accent.copy(alpha = 0.04f))))
            .border(1.dp, accent.copy(alpha = 0.3f), shape)
            .padding(14.dp)
    ) { content() }
}

@Composable
fun HunterButton(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    pulse: Boolean = false,
    onClick: () -> Unit
) {
    val t = rememberInfiniteTransition(label = "btn")
    val s = t.animateFloat(
        initialValue = 1f,
        targetValue = if (pulse && enabled) 1.04f else 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "s"
    )
    val shape = RoundedCornerShape(10.dp)
    val fill = if (enabled) {
        Brush.horizontalGradient(listOf(color, color.copy(alpha = 0.65f)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF1A2540), Color(0xFF1A2540)))
    }
    Box(
        modifier
            .graphicsLayer {
                scaleX = s.value
                scaleY = s.value
            }
            .clip(shape)
            .background(fill)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (enabled) HunterColors.Bg else HunterColors.Dim,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

/** Circular countdown or progress ring with custom content in the middle. */
@Composable
fun TimeRing(
    progress: Float,
    color: Color,
    ringSize: Dp,
    modifier: Modifier = Modifier,
    stroke: Dp = 8.dp,
    content: @Composable () -> Unit
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(600), label = "timering")
    Box(modifier.size(ringSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val inset = s / 2f
            val arc = Size(this.size.width - s, this.size.height - s)
            drawArc(
                color = Color(0xFF0A1428), startAngle = -90f, sweepAngle = 360f, useCenter = false,
                topLeft = Offset(inset, inset), size = arc, style = Stroke(s)
            )
            drawArc(
                color = color, startAngle = -90f, sweepAngle = 360f * p, useCenter = false,
                topLeft = Offset(inset, inset), size = arc, style = Stroke(s, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

/** Pentagon stat chart that grows out from the centre, like the Hunter status window. */
@Composable
fun StatRadar(values: List<Pair<String, Int>>, modifier: Modifier = Modifier) {
    val maxV = maxOf(100, values.maxOfOrNull { it.second } ?: 0)
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(1300, easing = FastOutSlowInEasing)) }
    val tm = rememberTextMeasurer()
    val labelStyle = TextStyle(color = HunterColors.Text, fontSize = 11.sp, fontWeight = FontWeight.Bold)

    Canvas(modifier.fillMaxWidth().height(250.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = minOf(size.width, size.height) / 2f - 38.dp.toPx()
        val n = values.size
        fun angle(i: Int): Float = (-PI / 2.0 + i * 2.0 * PI / n).toFloat()
        fun pt(i: Int, f: Float): Offset =
            Offset(cx + cos(angle(i)) * radius * f, cy + sin(angle(i)) * radius * f)

        for (ring in 1..4) {
            val path = Path()
            for (i in 0 until n) {
                val p = pt(i, ring / 4f)
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            drawPath(path, Color.White.copy(alpha = 0.08f), style = Stroke(1.dp.toPx()))
        }
        for (i in 0 until n) {
            drawLine(Color.White.copy(alpha = 0.10f), Offset(cx, cy), pt(i, 1f), 1.dp.toPx())
        }

        val poly = Path()
        values.forEachIndexed { i, entry ->
            val f = (entry.second.toFloat() / maxV).coerceIn(0.05f, 1f) * grow.value
            val p = pt(i, f)
            if (i == 0) poly.moveTo(p.x, p.y) else poly.lineTo(p.x, p.y)
        }
        poly.close()
        drawPath(
            poly,
            Brush.radialGradient(
                listOf(HunterColors.Neon.copy(alpha = 0.55f), HunterColors.Violet.copy(alpha = 0.25f)),
                Offset(cx, cy),
                radius
            ),
            style = Fill
        )
        drawPath(poly, HunterColors.Neon, style = Stroke(2.5.dp.toPx(), join = StrokeJoin.Round))

        values.forEachIndexed { i, entry ->
            val f = (entry.second.toFloat() / maxV).coerceIn(0.05f, 1f) * grow.value
            drawCircle(HunterColors.Neon, 4.dp.toPx(), pt(i, f))
            val a = angle(i)
            val lp = pt(i, 1f)
            val m = tm.measure("${entry.first} ${entry.second}", labelStyle)
            drawText(
                m,
                topLeft = Offset(
                    lp.x + cos(a) * 20.dp.toPx() - m.size.width / 2f,
                    lp.y + sin(a) * 16.dp.toPx() - m.size.height / 2f
                )
            )
        }
    }
}

/** The dungeon gate. Rings spin; green when open, red when sealed. */
@Composable
fun Portal(open: Boolean, modifier: Modifier = Modifier) {
    val color = if (open) HunterColors.Green else HunterColors.Danger
    val t = rememberInfiniteTransition(label = "portal")
    val rot = t.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "rot"
    )
    val rot2 = t.animateFloat(
        initialValue = 360f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "rot2"
    )
    val pulse = t.animateFloat(
        initialValue = 0.9f, targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "pulse"
    )
    Box(modifier.size(190.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f - 8.dp.toPx()
            drawCircle(
                Brush.radialGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent), c, r * pulse.value),
                r * pulse.value,
                c
            )
            rotate(rot.value, c) {
                for (i in 0 until 4) {
                    drawArc(
                        color = color, startAngle = i * 90f, sweepAngle = 55f, useCenter = false,
                        topLeft = Offset(c.x - r, c.y - r), size = Size(2f * r, 2f * r),
                        style = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            rotate(rot2.value, c) {
                for (i in 0 until 6) {
                    drawArc(
                        color = color.copy(alpha = 0.6f), startAngle = i * 60f + 10f, sweepAngle = 30f, useCenter = false,
                        topLeft = Offset(c.x - r * 0.75f, c.y - r * 0.75f), size = Size(1.5f * r, 1.5f * r),
                        style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }
        Text(if (open) "⛩" else "🔒", fontSize = 48.sp)
    }
}

/** Full-screen burst when a quest is cleared. Auto-dismisses; tap to skip. */
@Composable
fun Celebration(title: String, subtitle: String, color: Color, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val pop = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) {
        launch {
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
        }
        progress.animateTo(1f, tween(1500, easing = FastOutSlowInEasing))
        delay(500)
        onDone()
    }
    val rays = remember {
        val r = Random(7)
        List(46) { floatArrayOf(r.nextFloat(), 0.45f + r.nextFloat() * 0.55f, 1.5f + r.nextFloat() * 3f) }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDone() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.75f
            val p = progress.value
            rays.forEachIndexed { i, r ->
                val a = (i / rays.size.toFloat() + r[0] * 0.05f) * 2f * PI.toFloat()
                val d = maxR * r[1] * p
                drawCircle(
                    color.copy(alpha = (1f - p).coerceIn(0f, 1f)),
                    r[2].dp.toPx(),
                    Offset(c.x + cos(a) * d, c.y + sin(a) * d)
                )
            }
            drawCircle(
                color.copy(alpha = (0.4f * (1f - p)).coerceIn(0f, 1f)),
                maxR * 0.5f * p + 10f,
                c,
                style = Stroke(4.dp.toPx())
            )
        }
        Column(
            Modifier.scale(pop.value).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("[ SYSTEM ]", color = HunterColors.Neon, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            Text(title, color = color, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Text(subtitle, color = HunterColors.Text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
    }
}

/** Red takeover shown the moment a quest is failed and a penalty quest is issued. */
@Composable
fun PenaltyTakeover(title: String, detail: String, loss: Int, onAccept: () -> Unit) {
    val shake = remember { Animatable(1f) }
    LaunchedEffect(Unit) { shake.animateTo(0f, tween(900)) }
    val t = rememberInfiniteTransition(label = "flicker")
    val flicker = t.animateFloat(
        initialValue = 0.55f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "f"
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(listOf(Color(0xFF3A0010), Color(0xFF0A0006)))
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .padding(28.dp)
                .graphicsLayer { translationX = sin(shake.value * 40f) * shake.value * 24f },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "[ QUEST FAILED ]",
                color = HunterColors.Danger,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = flicker.value }
            )
            Spacer(Modifier.height(14.dp))
            Text("PENALTY QUEST ISSUED", color = HunterColors.Text, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(18.dp))
            Text(title, color = HunterColors.Ember, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(detail, color = HunterColors.Text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Text("-$loss XP taken", color = HunterColors.Danger, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "Clear it before tomorrow ends or the loss doubles.",
                color = HunterColors.Dim,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            HunterButton("I ACCEPT", HunterColors.Danger, pulse = true, onClick = onAccept)
        }
    }
}
