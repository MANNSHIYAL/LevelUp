package com.hunter.system.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.hunter.system.health.Body
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

/** Steps and workouts from Samsung Health, through Health Connect. */
@Composable
fun BodyCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snap by Body.snapshot.collectAsState()
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        scope.launch { withContext(Dispatchers.IO) { Body.refresh(ctx) } }
    }

    GlassCard(accent = HunterColors.Violet) {
        Column {
            Text("BODY", color = HunterColors.Violet, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            when {
                !snap.available -> {
                    DimText("Health Connect is not available on this phone. On Android 13 or older, install or update the Health Connect app from Google Play.")
                    Spacer(Modifier.height(8.dp))
                    HunterButton("GET HEALTH CONNECT", HunterColors.Violet) {
                        try {
                            ctx.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.apps.healthdata"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (e: Exception) { /* no Play Store */ }
                    }
                }
                !snap.granted -> {
                    DimText("See today's steps and workouts from Samsung Health. Read only, nothing leaves the phone.")
                    Spacer(Modifier.height(8.dp))
                    HunterButton("CONNECT SAMSUNG HEALTH", HunterColors.Violet, pulse = true) {
                        launcher.launch(Body.PERMISSIONS)
                    }
                    Spacer(Modifier.height(6.dp))
                    DimText("Also open Samsung Health > Settings > Connected services > Health Connect and allow steps and exercise to be shared.")
                }
                else -> {
                    val pct = (snap.steps * 100 / Body.STEP_GOAL).coerceIn(0, 100)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CountUp(snap.steps.toInt(), suffix = " steps", style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.width(10.dp))
                        DimText("goal ${Body.STEP_GOAL}")
                    }
                    Spacer(Modifier.height(6.dp))
                    GlowBar(pct / 100f, colors = listOf(HunterColors.Violet, HunterColors.Neon))
                    if (snap.workouts.isEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        DimText("No workout recorded yet today.")
                    }
                    snap.workouts.forEach { w ->
                        val t = Instant.ofEpochMilli(w.startMs).atZone(ZoneId.systemDefault()).toLocalTime()
                        Spacer(Modifier.height(4.dp))
                        Text("🏃 ${w.title} · ${w.minutes} min · ${t.hour}:${"%02d".format(t.minute)}", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (snap.updatedAt > 0) {
                        Spacer(Modifier.height(4.dp))
                        DimText("Updated ${(System.currentTimeMillis() - snap.updatedAt) / 60000} min ago")
                    }
                }
            }
        }
    }
}
