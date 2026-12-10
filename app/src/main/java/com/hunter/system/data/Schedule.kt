package com.hunter.system.data

import java.time.DayOfWeek

/** Stat each quest category feeds, like the Hunter stats in the System window. */
enum class Stat(val short: String, val full: String) {
    STR("STR", "Strength"),
    INT("INT", "Intelligence"),
    VIT("VIT", "Vitality"),
    DIS("DIS", "Discipline"),
    SENSE("SNS", "Sense")
}

enum class Category(val label: String, val stat: Stat?) {
    WAKE("Wake Ritual", Stat.DIS),
    FITNESS("Training", Stat.STR),
    STUDY("Study", Stat.INT),
    REVIEW("Recall", Stat.INT),
    MEAL("Fuel", Stat.VIT),
    PREP("Preparation", Stat.DIS),
    LEISURE("Life", Stat.SENSE),
    SLEEP("Recovery", Stat.VIT),
    OFFICE("Dungeon: Office", null),
    CHORES("Chores", null),
    OCCASION("Special Occasion", null)
}

/** One time slot of the day. Times are minutes since midnight. */
data class Block(
    val id: String,
    val startMin: Int,
    val endMin: Int,
    val title: String,
    val detail: String,
    val category: Category,
    val xp: Int,
    /** Locked blocks (office, chores, night sleep) have no quest and give no XP. */
    val locked: Boolean = false,
    /** Focus sessions (25 min each) that must be finished before the quest can be cleared. */
    val pomodoros: Int = 0
) {
    val durationMin get() = endMin - startMin
}

enum class QuestStatus { UPCOMING, ACTIVE, DONE, MISSED }

fun Block.status(nowMin: Int, done: Boolean): QuestStatus = when {
    done -> QuestStatus.DONE
    nowMin < startMin -> QuestStatus.UPCOMING
    nowMin < endMin -> QuestStatus.ACTIVE
    else -> QuestStatus.MISSED
}

fun formatTime(min: Int): String {
    val h24 = (min / 60) % 24
    val m = min % 60
    val suffix = if (h24 < 12) "AM" else "PM"
    val h12 = if (h24 % 12 == 0) 12 else h24 % 12
    return "%d:%02d %s".format(h12, m, suffix)
}

fun Block.timeRange(): String = "${formatTime(startMin)} - ${formatTime(endMin)}"

private fun t(h: Int, m: Int = 0) = h * 60 + m

/** Fitness plan. Weekdays are 45 minutes, weekends are 60. */
fun workoutFor(day: DayOfWeek): Pair<String, String> = when (day) {
    DayOfWeek.MONDAY -> "Push Day" to "Push-ups 4x15, pike push-ups 3x10, dips 3x12, plank 3x45s."
    DayOfWeek.TUESDAY -> "Pull Day" to "Pull-ups or rows 4x10, curls 3x12, reverse snow angels 3x15, dead hang 3x30s."
    DayOfWeek.WEDNESDAY -> "Leg Day" to "Squats 4x20, lunges 3x12 each leg, glute bridges 3x20, calf raises 3x25."
    DayOfWeek.THURSDAY -> "Core + Skipping" to "Skipping 3x2 min, then leg raises 3x15, crunches 3x20, mountain climbers 3x40s."
    DayOfWeek.FRIDAY -> "Full-Body Circuit" to "5 rounds: 12 burpees, 15 squats, 10 push-ups, 30s plank. Rest 60s between rounds."
    DayOfWeek.SATURDAY -> "Long Run / Cycle" to "45-60 min steady run, brisk walk-run or cycle. Finish with 10 min stretching."
    DayOfWeek.SUNDAY -> "Mobility + Core" to "30 min yoga or mobility flow, 15 min core circuit, 10 min foam rolling or stretching."
}

/** The morning run. Weekdays are 25 minutes including warm-up, Sunday is 30 easy minutes. */
fun runFor(day: DayOfWeek): Pair<String, String> = when (day) {
    DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY -> "Easy Run" to "25 min at a pace where you can still talk. 3 min brisk walk first. Walk-run if you need to, but keep moving."
    DayOfWeek.TUESDAY -> "Interval Run" to "5 min easy jog, then 6 rounds of 1 min fast and 1 min easy, then 3 min cool-down walk."
    DayOfWeek.THURSDAY -> "Tempo Run" to "5 min easy jog, 14 min steady and slightly uncomfortable, 6 min easy jog to cool down."
    DayOfWeek.FRIDAY -> "Run + Strides" to "20 min easy run, then 4 strides of 20 seconds fast with walking recovery."
    DayOfWeek.SATURDAY -> "Long Run" to "Covered by today's long training session."
    DayOfWeek.SUNDAY -> "Easy Run" to "30 min easy jog or run-walk. Keep it relaxed, it is a recovery run."
}

private fun weekdayBlocks(day: DayOfWeek): List<Block> {
    val (wName, wDetail) = workoutFor(day)
    val (rName, rDetail) = runFor(day)
    return listOf(
        Block("night_sleep", 0, t(5, 30), "Recovery Sleep", "Rest. Your body levels up while you sleep.", Category.SLEEP, 0, locked = true),
        Block("wake", t(5, 30), t(5, 40), "Wake Up Ritual", "Out of bed on the first alarm. No snooze. Drink water, make the bed, put on your running shoes. Phone stays away from the bed.", Category.WAKE, 15),
        Block("run", t(5, 40), t(6, 5), "Morning Run: $rName", rDetail, Category.FITNESS, 30),
        Block("workout", t(6, 5), t(6, 45), "Training: $wName", wDetail, Category.FITNESS, 50),
        Block("study_am", t(6, 45), t(7, 40), "Dawn Study (2 Pomodoros)", "25 min focus, 5 min break, 25 min focus. Phone in another room. Topic from your exam plan.", Category.STUDY, 50, pomodoros = 2),
        Block("getready", t(7, 40), t(8, 0), "Shower & Get Ready", "Quick shower, dress, pack your bag, charge your phone.", Category.PREP, 10),
        Block("breakfast", t(8, 0), t(8, 30), "Breakfast + Day Intent", "Eat properly. Read your top 3 goals for today out loud.", Category.MEAL, 10),
        Block("office", t(8, 30), t(19, 30), "Dungeon: Office", "Quests suspended. Work hard. Social media stays sealed.", Category.OFFICE, 0, locked = true),
        Block("chores", t(19, 30), t(20, 30), "Fresh Up & Chores", "Free time for chores. Quests suspended.", Category.CHORES, 0, locked = true),
        Block("dinner", t(20, 30), t(21, 0), "Dinner", "Eat without a screen.", Category.MEAL, 10),
        Block("study_pm", t(21, 0), t(22, 0), "Deep Study Session", "Two Pomodoros. Hardest topic first. Phone on Do Not Disturb, face down.", Category.STUDY, 60, pomodoros = 2),
        Block("recall", t(22, 0), t(22, 20), "Active Recall", "Close the book. Write down everything you remember from today. Flashcards or past-paper questions.", Category.REVIEW, 25),
        Block("plan", t(22, 20), t(22, 30), "Plan Tomorrow & Journal", "Set tomorrow's top 3 goals. Write 3 lines: win, miss, fix.", Category.REVIEW, 15),
        Block("lights_out", t(22, 30), t(24, 0), "Lights Out", "Phone on charge outside the bedroom. Sleep by 10:30 PM for 7 hours.", Category.SLEEP, 20)
    )
}

private fun weekendBlocks(day: DayOfWeek): List<Block> {
    val (wName, wDetail) = workoutFor(day)
    val sunday = day == DayOfWeek.SUNDAY
    return listOf(
        Block("night_sleep", 0, t(6, 0), "Recovery Sleep", "Rest. Your body levels up while you sleep.", Category.SLEEP, 0, locked = true),
        Block("wake", t(6, 0), t(6, 15), "Wake Up Ritual", "Out of bed on the first alarm. Water, make the bed, open the curtains.", Category.WAKE, 15),
        *(if (sunday) arrayOf(
            Block("run", t(6, 15), t(6, 45), "Morning Run: Easy Run", runFor(day).second, Category.FITNESS, 30),
            Block("workout", t(6, 45), t(7, 15), "Training: $wName", "30 min yoga or mobility flow, then 10 min foam rolling or stretching.", Category.FITNESS, 40)
        ) else arrayOf(
            Block("workout", t(6, 15), t(7, 15), "Training: $wName", wDetail, Category.FITNESS, 60)
        )),
        Block("breakfast", t(7, 15), t(8, 0), "Shower + Breakfast", "Shower and eat a real breakfast.", Category.MEAL, 10),
        Block("study1", t(8, 0), t(10, 0), "Deep Study I", "Four Pomodoros on your hardest subject. Phone in another room.", Category.STUDY, 80, pomodoros = 4),
        Block("walk", t(10, 0), t(10, 15), "Reset Walk", "Walk outside for 15 minutes. No phone.", Category.LEISURE, 5),
        Block("study2", t(10, 15), t(12, 15), "Deep Study II", "Four Pomodoros. Cover a new topic or chapter.", Category.STUDY, 80, pomodoros = 4),
        Block("lunch", t(12, 15), t(13, 0), "Lunch", "Eat without a screen.", Category.MEAL, 10),
        Block("chores", t(13, 0), t(14, 0), "Chores & Errands", "Clean, laundry, groceries. Quests suspended.", Category.CHORES, 0, locked = true),
        Block("mock", t(14, 0), t(16, 0), "Mock Test / Past Papers", "Timed test conditions. Review every mistake afterwards.", Category.STUDY, 80),
        Block("outdoor", t(16, 0), t(17, 0), "Outdoor Activity / Hobby", "Sport, a walk, or a hobby that is not a screen.", Category.LEISURE, 20),
        Block("social", t(17, 0), t(18, 0), "Family & Friends", "Real people, phone away. This replaces scrolling.", Category.LEISURE, 15),
        Block("read", t(18, 0), t(19, 0), "Read / Skill Project", "Read a book or work on a skill project for 60 minutes.", Category.LEISURE, 25),
        if (sunday)
            Block("review", t(19, 0), t(20, 0), "Weekly Review & Plan", "What worked, what slipped, and what changes next week. Plan the 5 office days.", Category.REVIEW, 40)
        else
            Block("hobby", t(19, 0), t(20, 0), "Creative Hour", "Music, drawing, cooking or a game that is not on your phone.", Category.LEISURE, 15),
        Block("dinner", t(20, 0), t(20, 30), "Dinner", "Eat without a screen.", Category.MEAL, 10),
        Block("revision", t(20, 30), t(21, 30), "Revision Session", "Review the week's notes and flashcards.", Category.REVIEW, 40),
        Block("winddown", t(21, 30), t(22, 30), "Wind Down", "Stretch, journal, read a paper book. Dim the lights.", Category.PREP, 15),
        Block("lights_out", t(22, 30), t(24, 0), "Lights Out", "Phone on charge outside the bedroom.", Category.SLEEP, 20)
    )
}

object Schedule {
    fun isWeekend(day: DayOfWeek) = day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY

    fun forDay(day: DayOfWeek): List<Block> =
        if (isWeekend(day)) weekendBlocks(day) else weekdayBlocks(day)

    fun totalXp(day: DayOfWeek): Int = forDay(day).filter { !it.locked }.sumOf { it.xp }
}
