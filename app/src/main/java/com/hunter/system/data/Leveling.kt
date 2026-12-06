package com.hunter.system.data

data class LevelInfo(
    val level: Int,
    val xpIntoLevel: Int,
    val xpForNext: Int,
    val rank: String
) {
    val progress: Float get() = if (xpForNext == 0) 0f else xpIntoLevel.toFloat() / xpForNext
}

object Leveling {
    /** XP needed to go from [level] to [level] + 1. */
    fun xpToNext(level: Int) = 100 + 40 * (level - 1)

    fun rankFor(level: Int): String = when {
        level < 5 -> "E-RANK"
        level < 10 -> "D-RANK"
        level < 20 -> "C-RANK"
        level < 30 -> "B-RANK"
        level < 45 -> "A-RANK"
        level < 60 -> "S-RANK"
        else -> "NATIONAL-LEVEL"
    }

    fun info(totalXp: Int): LevelInfo {
        var level = 1
        var left = totalXp.coerceAtLeast(0)
        while (left >= xpToNext(level)) {
            left -= xpToNext(level)
            level++
        }
        return LevelInfo(level, left, xpToNext(level), rankFor(level))
    }
}
