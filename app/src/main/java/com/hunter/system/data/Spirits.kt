package com.hunter.system.data

import kotlin.math.min
import kotlin.math.sqrt

/**
 * A spirit animal bonds with the quests of its category. Clear those quests and it grows
 * stronger (bigger XP bonus). Fail them and it weakens. The Dragon grows with every quest.
 */
data class Spirit(
    val id: String,
    val name: String,
    val emoji: String,
    val title: String,
    val categories: Set<Category>,
    val unlockLevel: Int,
    val blurb: String,
    val allQuests: Boolean = false
)

object Spirits {
    val wolf = Spirit(
        "wolf", "Umbra", "🐺", "Shadow Wolf of Strength",
        setOf(Category.FITNESS), 1,
        "Runs beside you at dawn. Feeds on sweat."
    )
    val owl = Spirit(
        "owl", "Sage", "🦉", "Night Owl of Knowledge",
        setOf(Category.STUDY, Category.REVIEW), 1,
        "Watches over every page you read."
    )
    val tiger = Spirit(
        "tiger", "Ember", "🐯", "Tiger of Discipline",
        setOf(Category.WAKE, Category.PREP), 2,
        "Hates the snooze button. Loves a clean start."
    )
    val bear = Spirit(
        "bear", "Bastion", "🐻", "Iron Bear of Vitality",
        setOf(Category.MEAL, Category.SLEEP), 4,
        "Guards your meals and your sleep."
    )
    val fox = Spirit(
        "fox", "Mirage", "🦊", "Fox of Sense",
        setOf(Category.LEISURE), 6,
        "Reminds you that real life is off-screen."
    )
    val dragon = Spirit(
        "dragon", "Sovereign", "🐉", "Dragon of the Monarch",
        emptySet(), 10,
        "Awakens only for a true Hunter. Grows with every quest.",
        allQuests = true
    )

    val all = listOf(wolf, owl, tiger, bear, fox, dragon)

    fun forCategory(c: Category): Spirit? = all.firstOrNull { !it.allQuests && c in it.categories }

    fun unlocked(spirit: Spirit, hunterLevel: Int) = hunterLevel >= spirit.unlockLevel

    /** Spirit level 1 to 10 from bond points. */
    fun level(bond: Int): Int = min(10, 1 + sqrt(bond.coerceAtLeast(0) / 40.0).toInt())

    fun progress(bond: Int): Float {
        val l = level(bond)
        if (l >= 10) return 1f
        val lo = 40 * (l - 1) * (l - 1)
        val hi = 40 * l * l
        return (bond - lo).toFloat() / (hi - lo)
    }

    /** XP bonus percent this spirit gives on its own quests (Dragon: on all quests). */
    fun buffPercent(spirit: Spirit, bond: Int): Int =
        if (spirit.allQuests) level(bond) else 3 * level(bond)

    /** Total XP bonus (0.12 = +12%) for clearing a quest of [category]. */
    fun xpBuff(s: GameState, category: Category): Double {
        val hunterLevel = Leveling.info(s.totalXp).level
        var pct = 0
        val own = forCategory(category)
        if (own != null && unlocked(own, hunterLevel)) {
            pct += buffPercent(own, s.spiritBond[own.id] ?: 0)
        }
        if (unlocked(dragon, hunterLevel)) {
            pct += buffPercent(dragon, s.spiritBond[dragon.id] ?: 0)
        }
        return pct / 100.0
    }
}
