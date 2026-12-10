package com.hunter.system.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hunter.system.data.Engine
import com.hunter.system.data.Schedule
import com.hunter.system.data.Store
import com.hunter.system.data.formatTime
import java.time.LocalDate
import kotlin.math.max

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Reminders.ACTION_REFRESH -> Reminders.scheduleAll(context)
            Reminders.ACTION_ALERT -> handleAlert(context, intent)
        }
    }

    private fun handleAlert(context: Context, intent: Intent) {
        val blockId = intent.getStringExtra(Reminders.EXTRA_BLOCK) ?: return
        val dateStr = intent.getStringExtra(Reminders.EXTRA_DATE) ?: return
        val type = intent.getStringExtra(Reminders.EXTRA_TYPE) ?: return
        val date = try {
            LocalDate.parse(dateStr)
        } catch (e: Exception) {
            return
        }
        com.hunter.system.data.PlanHost.ensure(context)
        val block = com.hunter.system.data.Plan.forDate(date).firstOrNull { it.id == blockId } ?: return

        val state = Store(context).load(System.currentTimeMillis(), LocalDate.now())
        if (Engine.keyOf(date, blockId) in state.done) return

        val id = "$dateStr:$blockId:$type".hashCode()
        when (type) {
            Reminders.TYPE_PRE -> NotificationHelper.show(
                context, id,
                "[ INCOMING QUEST ] ${block.title}",
                "Opens in 5 minutes at ${formatTime(block.startMin)}. Get ready, Hunter."
            )
            Reminders.TYPE_START -> NotificationHelper.show(
                context, id,
                "[ QUEST OPEN ] ${block.title}",
                "+${block.xp} XP. Clear it before ${formatTime(block.endMin)}. ${block.detail}",
                alarm = block.id == "wake"
            )
            Reminders.TYPE_WARN -> {
                val left = Reminders.warnOffsetMinutes(block)
                val loss = max(5, block.xp / 2)
                NotificationHelper.show(
                    context, id,
                    "[ WARNING ] ${block.title}",
                    "$left minutes left. Fail and the System takes $loss XP and issues a penalty quest."
                )
            }
        }
    }
}
