package com.hunter.system.ui

import com.hunter.system.data.GameState
import java.time.DayOfWeek
import java.time.LocalDate

/** The System talks to you. It is not nice about it. */
object Taunts {
    private val daily = mapOf(
        DayOfWeek.MONDAY to "The weak scroll. The strong level up.",
        DayOfWeek.TUESDAY to "Pain is temporary. Rank is permanent.",
        DayOfWeek.WEDNESDAY to "Nobody is coming to carry you. Arise.",
        DayOfWeek.THURSDAY to "Every skipped quest feeds the person you refuse to be.",
        DayOfWeek.FRIDAY to "Today you are either stronger or sorry.",
        DayOfWeek.SATURDAY to "Rest day? The monsters do not rest.",
        DayOfWeek.SUNDAY to "Review. Reload. Rise again."
    )

    private val quotes = listOf(
        "I alone level up.",
        "The only one who can beat you is the you of yesterday.",
        "Discipline is choosing between what you want now and what you want most.",
        "You do not rise to your goals. You fall to your systems.",
        "Comfort is the dungeon that never ends.",
        "Be the Hunter, not the prey of your phone.",
        "Small quests. Cleared daily. That is how monarchs are made.",
        "Your future rank is decided by tonight's choice.",
        "Fatigue is a gate. Walk through it.",
        "Nobody remembers the ones who stayed in bed.",
        "Strength is built in the hours nobody applauds.",
        "Every Hunter started at E-rank."
    )

    fun quoteOfDay(date: LocalDate): String = quotes[date.dayOfYear % quotes.size]

    fun pick(state: GameState, missed: Int, day: DayOfWeek): String = when {
        state.penalties.isNotEmpty() -> "THE SYSTEM DOES NOT FORGET. CLEAR YOUR PENALTY."
        missed > 0 -> "You failed a quest. Weakness is a choice."
        state.streak >= 3 -> "${state.streak} days in a row. Do not break the chain."
        else -> daily[day] ?: "Arise."
    }
}
