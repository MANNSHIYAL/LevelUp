package com.hunter.system.data

/** A punishment issued for a failed quest. Clear it before it expires or the loss doubles. */
data class Penalty(
    val id: String,
    val title: String,
    val detail: String,
    val xpLoss: Int,
    val expiresAtMs: Long
)

enum class Phase { FOCUS, BREAK }

data class PomodoroState(
    val blockId: String,
    val key: String,
    val phase: Phase,
    val endsAtMs: Long
)

const val FOCUS_MS = 25 * 60_000L
const val BREAK_MS = 5 * 60_000L

/** One finished or failed quest, kept for the review screens and reports. */
data class QuestRecord(
    val date: String,
    val blockId: String,
    val title: String,
    val category: String,
    val plannedMin: Int,
    /** 0 when the quest was cleared without pressing START. */
    val startedMs: Long,
    val finishedMs: Long,
    val seconds: Int,
    val xp: Int,
    val bonusXp: Int,
    /** "DONE" or "MISSED". */
    val result: String,
    /** The slot the quest had that day, minutes since midnight. 0 for old records. */
    val startMin: Int = 0,
    val endMin: Int = 0
) {
    val key get() = "$date:$blockId"
    val timed get() = startedMs > 0L
}

const val MAX_HISTORY = 800

/** Everything the player has earned or lost. Saved after every change. */
data class GameState(
    val installAtMs: Long,
    /** Last date (ISO) whose streak result has been counted. */
    val streakThrough: String,
    val totalXp: Int = 0,
    val gold: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    /** Keys look like "2026-12-07:workout". */
    val done: Set<String> = emptySet(),
    /** Quests already punished, so a failure is only punished once. */
    val settled: Set<String> = emptySet(),
    val bonusDays: Set<String> = emptySet(),
    val statPoints: Map<String, Int> = emptyMap(),
    val pomodoros: Map<String, Int> = emptyMap(),
    val penalties: List<Penalty> = emptyList(),
    val inventory: Map<String, Int> = emptyMap(),
    /** Spirit id to bond points. */
    val spiritBond: Map<String, Int> = emptyMap(),
    /** ISO date to extra social media minutes bought with Social Passes. */
    val socialBonus: Map<String, Int> = emptyMap(),
    val log: List<String> = emptyList(),
    /** Quest key to the epoch ms when START was pressed. */
    val started: Map<String, Long> = emptyMap(),
    val history: List<QuestRecord> = emptyList()
)

data class ShopItem(val id: String, val name: String, val desc: String, val cost: Int, val autoUse: Boolean = false)

object Shop {
    val items = listOf(
        ShopItem("pardon", "Penalty Pardon", "Wipes one pending penalty quest.", 100),
        ShopItem("shield", "Streak Shield", "Automatically saves your streak after one bad day.", 200, autoUse = true),
        ShopItem("social", "Social Pass (10 min)", "Adds 10 minutes to today's social media budget. Only works in free windows.", 60),
        ShopItem("treat", "Cheat Meal", "One meal of your choice, guilt free.", 80),
        ShopItem("movie", "Movie Night (1 hr)", "One hour of a show or film.", 150)
    )

    fun find(id: String) = items.firstOrNull { it.id == id }
}
