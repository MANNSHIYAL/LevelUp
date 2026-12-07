package com.hunter.system.ui

import com.hunter.system.data.GameState
import java.time.DayOfWeek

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

    fun pick(state: GameState, missed: Int, day: DayOfWeek): String = when {
        state.penalties.isNotEmpty() -> "THE SYSTEM DOES NOT FORGET. CLEAR YOUR PENALTY."
        missed > 0 -> "You failed a quest. Weakness is a choice."
        state.streak >= 3 -> "${state.streak} days in a row. Do not break the chain."
        else -> daily[day] ?: "Arise."
    }
}
