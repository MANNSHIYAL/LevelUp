package com.hunter.system.data

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

data class CategoryStat(val category: String, val done: Int, val missed: Int, val avgSeconds: Int, val avgPlannedMin: Int) {
    val total get() = done + missed
    val percent get() = if (total == 0) 0 else done * 100 / total
}

data class ProgressReport(
    val days: Int,
    val done: Int,
    val missed: Int,
    val percent: Int,
    val xpEarned: Int,
    val bonusXp: Int,
    val timed: Int,
    /** Average of (time taken / time planned) over timed quests, in percent. 0 when nothing was timed. */
    val avgTimePercent: Int,
    val byCategory: List<CategoryStat>,
    /** Monday..Sunday completion percent, -1 when there is no data for that weekday. */
    val byWeekday: List<Int>,
    val thisWeekPercent: Int,
    val lastWeekPercent: Int,
    val mostMissed: List<Pair<String, Int>>,
    val insights: List<String>
)

/** Turns the saved quest history into a progress report. Only days that have history are counted. */
object Report {
    private fun pct(done: Int, total: Int) = if (total == 0) -1 else done * 100 / total

    fun build(s: GameState, today: LocalDate, windowDays: Int = 28): ProgressReport {
        val from = today.minusDays(windowDays.toLong() - 1).toString()
        val recs = s.history.filter { it.date >= from && it.date <= today.toString() }
        val done = recs.filter { it.result == "DONE" }
        val missed = recs.filter { it.result == "MISSED" }
        val timed = done.filter { it.timed && it.plannedMin > 0 }
        val avgTime = if (timed.isEmpty()) 0
        else (timed.sumOf { it.seconds / (it.plannedMin * 60.0) } / timed.size * 100).roundToInt()

        val byCat = recs.groupBy { it.category }.map { (cat, rs) ->
            val d = rs.filter { it.result == "DONE" }
            val t = d.filter { it.timed }
            CategoryStat(
                cat, d.size, rs.size - d.size,
                if (t.isEmpty()) 0 else t.sumOf { it.seconds } / t.size,
                if (t.isEmpty()) 0 else t.sumOf { it.plannedMin } / t.size
            )
        }.sortedByDescending { it.total }

        val byWeekday = DayOfWeek.values().map { dow ->
            val r = recs.filter { LocalDate.parse(it.date).dayOfWeek == dow }
            pct(r.count { it.result == "DONE" }, r.size)
        }

        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        fun weekPct(start: LocalDate): Int {
            val a = start.toString(); val b = start.plusDays(6).toString()
            val r = recs.filter { it.date >= a && it.date <= b }
            return pct(r.count { it.result == "DONE" }, r.size)
        }
        val thisW = weekPct(monday)
        val lastW = weekPct(monday.minusDays(7))

        val mostMissed = missed.groupBy { it.title.substringBefore(":") }.map { it.key to it.value.size }
            .filter { it.second >= 2 }.sortedByDescending { it.second }.take(3)

        val total = recs.size
        val overall = if (total == 0) 0 else done.size * 100 / total
        val insights = ArrayList<String>()
        if (total == 0) {
            insights += "No quest history yet. Press START on quests so the System can learn your pace."
        } else {
            if (thisW >= 0 && lastW >= 0) {
                val diff = thisW - lastW
                insights += when {
                    diff >= 5 -> "This week is up $diff points on last week ($thisW% vs $lastW%). Keep climbing."
                    diff <= -5 -> "This week is down ${-diff} points on last week ($thisW% vs $lastW%). Find what changed."
                    else -> "This week is level with last week ($thisW% vs $lastW%)."
                }
            }
            val names = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
            val valid = byWeekday.withIndex().filter { it.value >= 0 }
            if (valid.size >= 3) {
                val best = valid.maxByOrNull { it.value }!!; val worst = valid.minByOrNull { it.value }!!
                if (best.value - worst.value >= 15) {
                    insights += "${names[best.index]} is your strongest day (${best.value}%). ${names[worst.index]} is your weakest (${worst.value}%)."
                }
            }
            val weakCat = byCat.filter { it.total >= 4 }.minByOrNull { it.percent }
            if (weakCat != null && weakCat.percent < 70) {
                val label = runCatching { Category.valueOf(weakCat.category).label }.getOrDefault(weakCat.category)
                insights += "$label quests are your weak spot: only ${weakCat.percent}% cleared."
            }
            mostMissed.firstOrNull()?.let { insights += "You missed \"${it.first}\" ${it.second} times. Make it easier to start, or move it." }
            if (timed.isNotEmpty()) {
                insights += when {
                    avgTime < 90 -> "Timed quests finish in $avgTime% of their planned time on average."
                    else -> "Timed quests use $avgTime% of their planned time on average, so the plan is about right."
                }
            }
            if (done.isNotEmpty() && timed.size * 2 < done.size) {
                insights += "Only ${timed.size} of ${done.size} cleared quests were timed. Press START each time for better reports."
            }
            val bonus = done.sumOf { it.bonusXp }
            if (bonus > 0) insights += "Early finishes earned $bonus bonus XP."
            if (overall >= 85) insights += "Overall $overall%. This is Hunter-level discipline."
        }

        return ProgressReport(
            windowDays, done.size, missed.size, overall,
            done.sumOf { it.xp } + done.sumOf { it.bonusXp } + missed.sumOf { it.xp },
            done.sumOf { it.bonusXp }, timed.size, avgTime, byCat, byWeekday, thisW, lastW, mostMissed, insights
        )
    }
}
