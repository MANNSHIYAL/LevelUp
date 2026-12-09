package com.hunter.system.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** One day of the weekly report. [counted] is false for days that have not happened or predate the install. */
data class DayReview(
    val date: LocalDate,
    val counted: Boolean,
    val questsDone: Int,
    val questsTotal: Int,
    val xpEarned: Int,
    val xpPossible: Int
) {
    val percent: Int get() = if (xpPossible == 0) 0 else (xpEarned * 100 / xpPossible)
}

data class WeekReview(
    val days: List<DayReview>,
    val average: Int,
    val grade: String,
    val questsDone: Int,
    val questsTotal: Int,
    val best: DayReview?,
    val worst: DayReview?,
    val verdict: String
)

/** Pure calculation over the saved game state, so it can be tested without a phone. */
object WeeklyReview {
    fun gradeFor(avg: Int) = when {
        avg >= 95 -> "S"
        avg >= 85 -> "A"
        avg >= 70 -> "B"
        avg >= 55 -> "C"
        avg >= 40 -> "D"
        else -> "F"
    }

    fun verdictFor(grade: String, counted: Int) = when {
        counted == 0 -> "The week has not begun. Make the first day count."
        grade == "S" -> "Flawless. The System bows."
        grade == "A" -> "Strong week, Hunter. One more push for S."
        grade == "B" -> "Solid, but the weak hours are showing. Close them."
        grade == "C" -> "Average. Average Hunters stay in E-rank."
        grade == "D" -> "Slipping. The gate is watching."
        else -> "A failed week. Tomorrow you start again, harder."
    }

    fun build(s: GameState, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): WeekReview {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val installDay = Instant.ofEpochMilli(s.installAtMs).atZone(zone).toLocalDate()
        val days = (0..6).map { i ->
            val d = monday.plusDays(i.toLong())
            val blocks = Schedule.forDay(d.dayOfWeek).filter { !it.locked }
            val done = blocks.filter { Engine.keyOf(d, it.id) in s.done }
            DayReview(
                date = d,
                counted = !d.isAfter(today) && !d.isBefore(installDay),
                questsDone = done.size,
                questsTotal = blocks.size,
                xpEarned = done.sumOf { it.xp },
                xpPossible = blocks.sumOf { it.xp }
            )
        }
        val counted = days.filter { it.counted }
        val avg = if (counted.isEmpty()) 0 else counted.sumOf { it.percent } / counted.size
        val grade = gradeFor(avg)
        return WeekReview(
            days = days,
            average = avg,
            grade = grade,
            questsDone = counted.sumOf { it.questsDone },
            questsTotal = counted.sumOf { it.questsTotal },
            best = counted.maxByOrNull { it.percent },
            worst = counted.minByOrNull { it.percent },
            verdict = verdictFor(grade, counted.size)
        )
    }
}
