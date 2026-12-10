package com.hunter.system.block

import com.hunter.system.data.Category
import com.hunter.system.data.GameState
import com.hunter.system.data.Phase
import com.hunter.system.data.PomodoroState
import com.hunter.system.data.Plan
import com.hunter.system.data.formatTime
import java.time.LocalDate
import java.time.LocalDateTime

/** Decides whether a blocked app may be used right now. Pure logic, no Android calls. */
object BlockPolicy {
    /** Social media can only be opened in these slots, and only while budget remains. */
    val freeCategories = setOf(Category.CHORES, Category.LEISURE, Category.OCCASION)

    sealed class Verdict {
        object Allow : Verdict()
        data class Deny(val title: String, val reason: String) : Verdict()
    }

    fun budgetMin(cfg: BlockConfig, state: GameState, today: LocalDate): Int =
        cfg.dailyBudgetMin + (state.socialBonus[today.toString()] ?: 0)

    fun check(
        cfg: BlockConfig,
        state: GameState,
        pomo: PomodoroState?,
        now: LocalDateTime,
        usedMs: Long
    ): Verdict {
        if (state.penalties.isNotEmpty()) {
            return Verdict.Deny(
                "PENALTY ZONE",
                "You have ${state.penalties.size} unfinished penalty quest(s). Clear them in the Hunter app first."
            )
        }
        if (pomo != null && pomo.phase == Phase.FOCUS) {
            return Verdict.Deny("FOCUS LOCK", "A focus session is running. Eyes on the work.")
        }

        val nowMin = now.hour * 60 + now.minute
        val block = Plan.forDate(now.toLocalDate()).firstOrNull { nowMin >= it.startMin && nowMin < it.endMin }
        if (block != null && block.category !in freeCategories) {
            val title = if (block.category == Category.OFFICE) "DUNGEON IN PROGRESS" else "FOCUS LOCK"
            return Verdict.Deny(
                title,
                "${block.title} runs until ${formatTime(block.endMin)}. Social media is sealed until then."
            )
        }

        val budget = budgetMin(cfg, state, now.toLocalDate())
        if (usedMs >= budget * 60_000L) {
            return Verdict.Deny(
                "DAILY BUDGET SPENT",
                "You used all $budget minutes today. The gate reopens tomorrow."
            )
        }
        return Verdict.Allow
    }
}
