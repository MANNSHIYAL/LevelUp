package com.hunter.system.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hunter.system.block.WebShield

/** Alarms are wiped on reboot, app update and clock changes, so schedule them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.scheduleAll(context)
        WebShield.startIfPermitted(context)
    }
}
