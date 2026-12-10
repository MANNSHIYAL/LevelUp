package com.hunter.system.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One line of the read-only review of a past day. */
data class ReviewRow(
    val title: String,
    val startMin: Int,
    val endMin: Int,
    val done: Boolean,
    val timed: Boolean,
    val seconds: Int,
    val plannedMin: Int,
    val xp: Int,
    val bonusXp: Int
)

data class DayView(
    val date: LocalDate,
    val rows: List<ReviewRow>,
    val done: Int,
    val total: Int,
    val netXp: Int,
    val detailed: Boolean
)

/** Builds the previous-days review from saved history. Nothing here can change the game. */
object Review {
    fun day(s: GameState, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): DayView {
        val ds = date.toString()
        val recs = s.history.filter { it.date == ds }
        if (recs.isNotEmpty()) {
            // A quest can appear twice only if data was edited; keep the latest per block.
            val latest = recs.groupBy { it.blockId }.map { it.value.last() }.sortedBy { it.startMin }
            val rows = latest.map {
                ReviewRow(it.title, it.startMin, it.endMin, it.result == "DONE", it.timed, it.seconds, it.plannedMin, it.xp, it.bonusXp)
            }
            return DayView(date, rows, rows.count { it.done }, rows.size, rows.sumOf { it.xp + it.bonusXp }, true)
        }
        // Days from before history existed: rebuild from the schedule and the cleared set.
        val install = Instant.ofEpochMilli(s.installAtMs).atZone(zone).toLocalDate()
        if (date.isBefore(install)) return DayView(date, emptyList(), 0, 0, 0, false)
        val rows = Plan.questsFor(date).map {
            val d = Engine.keyOf(date, it.id) in s.done
            ReviewRow(it.title, it.startMin, it.endMin, d, false, 0, it.durationMin, if (d) it.xp else 0, 0)
        }
        return DayView(date, rows, rows.count { it.done }, rows.size, rows.sumOf { it.xp }, false)
    }

    /** Previous days that can be reviewed, newest first. */
    fun days(s: GameState, today: LocalDate, count: Int = 14, zone: ZoneId = ZoneId.systemDefault()): List<LocalDate> {
        val install = Instant.ofEpochMilli(s.installAtMs).atZone(zone).toLocalDate()
        return (1..count).map { today.minusDays(it.toLong()) }.filter { !it.isBefore(install) }
    }
}
