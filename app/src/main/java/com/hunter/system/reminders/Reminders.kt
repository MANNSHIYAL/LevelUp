package com.hunter.system.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.hunter.system.data.Block
import com.hunter.system.data.Schedule
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.min

/**
 * Schedules an alarm for every quest alert in the next three days:
 *  - PRE   5 minutes before a quest opens
 *  - START when it opens
 *  - WARN  shortly before its deadline (skipped if the quest is already cleared)
 * A refresh alarm just after midnight keeps the window rolling forward.
 */
object Reminders {
    const val ACTION_ALERT = "com.hunter.system.ALERT"
    const val ACTION_REFRESH = "com.hunter.system.REFRESH"
    const val EXTRA_BLOCK = "block"
    const val EXTRA_DATE = "date"
    const val EXTRA_TYPE = "type"
    const val TYPE_PRE = "PRE"
    const val TYPE_START = "START"
    const val TYPE_WARN = "WARN"

    private const val REFRESH_CODE = 1
    private const val PRE_MINUTES = 5
    private const val DAYS_AHEAD = 2L

    data class Alert(val atMs: Long, val type: String, val block: Block, val date: LocalDate) {
        val code: Int get() = "$date:${block.id}:$type".hashCode()
    }

    private fun toMs(date: LocalDate, minuteOfDay: Int): Long =
        date.atStartOfDay().plusMinutes(minuteOfDay.toLong())
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun warnOffsetMinutes(block: Block): Int = min(10, block.durationMin / 3)

    fun upcoming(now: LocalDateTime): List<Alert> {
        val nowMs = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val out = ArrayList<Alert>()
        var d = now.toLocalDate()
        val last = d.plusDays(DAYS_AHEAD)
        while (!d.isAfter(last)) {
            for (b in com.hunter.system.data.Plan.forDate(d)) {
                if (b.locked) continue
                out.add(Alert(toMs(d, b.startMin - PRE_MINUTES), TYPE_PRE, b, d))
                out.add(Alert(toMs(d, b.startMin), TYPE_START, b, d))
                if (b.durationMin >= 15) {
                    out.add(Alert(toMs(d, b.endMin - warnOffsetMinutes(b)), TYPE_WARN, b, d))
                }
            }
            d = d.plusDays(1)
        }
        return out.filter { it.atMs > nowMs }.sortedBy { it.atMs }
    }

    fun canScheduleExact(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    fun scheduleAll(ctx: Context) {
        val app = ctx.applicationContext
        com.hunter.system.data.PlanHost.ensure(app)
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = LocalDateTime.now()

        for (a in upcoming(now)) {
            setAlarm(app, am, a.atMs, pending(app, ACTION_ALERT, a.code, a))
        }

        val nextRefresh = toMs(now.toLocalDate().plusDays(1), 1)
        setAlarm(app, am, nextRefresh, pending(app, ACTION_REFRESH, REFRESH_CODE, null))
    }

    private fun pending(ctx: Context, action: String, code: Int, alert: Alert?): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(action)
        if (alert != null) {
            i.putExtra(EXTRA_BLOCK, alert.block.id)
            i.putExtra(EXTRA_DATE, alert.date.toString())
            i.putExtra(EXTRA_TYPE, alert.type)
        }
        return PendingIntent.getBroadcast(
            ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun setAlarm(ctx: Context, am: AlarmManager, atMs: Long, pi: PendingIntent) {
        try {
            if (canScheduleExact(ctx)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pi)
        }
    }
}
