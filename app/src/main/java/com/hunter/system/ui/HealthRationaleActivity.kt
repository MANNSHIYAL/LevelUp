package com.hunter.system.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Shown by Health Connect when it asks why this app reads steps and workouts. */
class HealthRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Column(Modifier.padding(24.dp)) {
                Text("Why Hunter System reads your health data")
                Text(
                    "It reads today's step count and your recorded workouts (from Samsung Health, through Health Connect) " +
                        "to show them on your Status screen and in the desktop controller. Nothing is uploaded anywhere. " +
                        "The data stays on this phone and is sent only to your own computer when you link it.",
                    Modifier.padding(top = 12.dp)
                )
            }
        }
    }
}
