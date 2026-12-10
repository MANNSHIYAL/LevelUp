package com.hunter.system.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** All game rules live here as pure functions: old state in, new state out. */
object Engine {
    const val STREAK_THRESHOLD = 0.8
    const val PERFECT_BONUS_XP = 50
    const val PERFECT_BONUS_GOLD = 25
    const val ABANDON_LOSS = 5
    private const val MAX_LOG = 40

    private val zone: ZoneId get() = ZoneId.systemDefault()

    private fun ms(t: LocalDateTime) = t.atZone(zone).toInstant().toEpochMilli()

    fun keyOf(date: LocalDate, blockId: String) = "$date:$blockId"

    fun xpMultiplier(streak: Int) = 1.0 + min(streak, 10) * 0.05

    private fun GameState.addLog(msg: String) = copy(log = (listOf(msg) + log).take(MAX_LOG))

    /** Presses START on a quest: the exact time taken is measured from here. */
    fun startQuest(s: GameState, block: Block, at: LocalDateTime): GameState {
        if (block.locked) return s
        val key = keyOf(at.toLocalDate(), block.id)
        val nowMin = at.hour * 60 + at.minute
        if (key in s.done || key in s.started || nowMin < block.startMin || nowMin >= block.endMin) return s
        return s.copy(started = s.started + (key to ms(at))).addLog("Quest started: ${block.title}")
    }

    private fun GameState.record(r: QuestRecord) =
        copy(history = (history + r).takeLast(MAX_HISTORY))

    /** Only quests where doing it faster is honest effort. Study, meals, sleep and life blocks never qualify. */
    fun earlyBonusEligible(b: Block) = !b.locked && b.pomodoros == 0 &&
        b.category in setOf(Category.WAKE, Category.FITNESS, Category.PREP, Category.REVIEW)

    const val EARLY_MIN_FRACTION = 0.4   // anything faster than this is not real effort
    const val EARLY_MAX_FRACTION = 0.9   // must save at least 10% of the time
    const val EARLY_MAX_PERCENT = 0.5    // best case: +50% XP

    /** Share of the XP awarded as a bonus for finishing [seconds] into a quest planned for [plannedMin]. */
    fun earlyBonusRate(b: Block, seconds: Int, timed: Boolean): Double {
        if (!timed || !earlyBonusEligible(b) || b.durationMin <= 0) return 0.0
        val frac = seconds / (b.durationMin * 60.0)
        if (frac < EARLY_MIN_FRACTION || frac >= EARLY_MAX_FRACTION) return 0.0
        return min(EARLY_MAX_PERCENT, 1.0 - frac)
    }

    /** What failing a quest costs, shown in the quest popup before it happens. */
    data class PenaltyInfo(val title: String, val detail: String, val xpLoss: Int)

    fun penaltyInfo(b: Block): PenaltyInfo {
        val (title, detail) = penaltyFor(b)
        return PenaltyInfo(title, detail, max(5, b.xp / 2))
    }

    /** Clears a quest if its window is open and any required focus sessions are done. */
    fun completeQuest(s: GameState, block: Block, at: LocalDateTime): GameState {
        if (block.locked) return s
        val date = at.toLocalDate()
        val key = keyOf(date, block.id)
        val nowMin = at.hour * 60 + at.minute
        if (key in s.done || nowMin < block.startMin || nowMin >= block.endMin) return s
        if ((s.pomodoros[key] ?: 0) < block.pomodoros) return s

        val buff = Spirits.xpBuff(s, block.category)
        val gain = (block.xp * xpMultiplier(s.streak) * (1.0 + buff)).roundToInt()
        val gold = gain / 2
        val stat = block.category.stat
        val stats = if (stat != null) {
            s.statPoints + (stat.name to ((s.statPoints[stat.name] ?: 0) + block.xp))
        } else s.statPoints

        val hunterLevel = Leveling.info(s.totalXp).level
        var bonds = s.spiritBond
        val own = Spirits.forCategory(block.category)
        if (own != null && Spirits.unlocked(own, hunterLevel)) {
            bonds = bonds + (own.id to ((bonds[own.id] ?: 0) + block.xp))
        }
        if (Spirits.unlocked(Spirits.dragon, hunterLevel)) {
            bonds = bonds + (Spirits.dragon.id to ((bonds[Spirits.dragon.id] ?: 0) + block.xp))
        }
        val note = if (buff > 0) " (spirits +${(buff * 100).roundToInt()}%)" else ""

        val startedMs = s.started[key] ?: 0L
        val finishedMs = ms(at)
        val seconds = if (startedMs > 0L) max(0L, (finishedMs - startedMs) / 1000).toInt() else 0
        val bonus = (gain * earlyBonusRate(block, seconds, startedMs > 0L)).roundToInt()
        var n = s.copy(
            totalXp = s.totalXp + gain + bonus,
            gold = s.gold + gold + bonus / 2,
            done = s.done + key,
            started = s.started - key,
            statPoints = stats,
            spiritBond = bonds
        ).addLog("+$gain XP, +$gold gold: ${block.title}$note")
            .record(
                QuestRecord(
                    date.toString(), block.id, block.title, block.category.name, block.durationMin,
                    startedMs, finishedMs, seconds, gain, bonus, "DONE", block.startMin, block.endMin
                )
            )
        if (bonus > 0) n = n.addLog("EARLY FINISH! +$bonus bonus XP for ${block.title}")

        val quests = Plan.questsFor(date)
        if (date.toString() !in n.bonusDays && quests.all { keyOf(date, it.id) in n.done }) {
            n = n.copy(
                totalXp = n.totalXp + PERFECT_BONUS_XP,
                gold = n.gold + PERFECT_BONUS_GOLD,
                bonusDays = n.bonusDays + date.toString()
            ).addLog("PERFECT DAY! +$PERFECT_BONUS_XP XP, +$PERFECT_BONUS_GOLD gold")
        }
        return n
    }

    fun addPomodoro(s: GameState, key: String): GameState {
        val count = (s.pomodoros[key] ?: 0) + 1
        return s.copy(pomodoros = s.pomodoros + (key to count)).addLog("Focus session complete ($count)")
    }

    fun abandonFocus(s: GameState): GameState {
        val lost = min(ABANDON_LOSS, s.totalXp)
        return s.copy(totalXp = s.totalXp - lost).addLog("Focus abandoned. -$lost XP")
    }

    fun clearPenalty(s: GameState, id: String): GameState {
        val p = s.penalties.firstOrNull { it.id == id } ?: return s
        return s.copy(penalties = s.penalties.filterNot { it.id == id }).addLog("Penalty cleared: ${p.title}")
    }

    fun buy(s: GameState, itemId: String): GameState {
        val item = Shop.find(itemId) ?: return s
        if (s.gold < item.cost) return s
        val count = (s.inventory[itemId] ?: 0) + 1
        return s.copy(gold = s.gold - item.cost, inventory = s.inventory + (itemId to count))
            .addLog("Bought: ${item.name}")
    }

    fun use(s: GameState, itemId: String, today: LocalDate = LocalDate.now()): GameState {
        val item = Shop.find(itemId) ?: return s
        val have = s.inventory[itemId] ?: 0
        if (have <= 0 || item.autoUse) return s
        if (itemId == "pardon") {
            val first = s.penalties.firstOrNull() ?: return s
            return s.copy(
                penalties = s.penalties.drop(1),
                inventory = s.inventory + (itemId to have - 1)
            ).addLog("Pardon used on: ${first.title}")
        }
        if (itemId == "social") {
            val k = today.toString()
            val extra = (s.socialBonus[k] ?: 0) + 10
            return s.copy(
                inventory = s.inventory + (itemId to have - 1),
                socialBonus = s.socialBonus + (k to extra)
            ).addLog("Social Pass used: +10 social minutes today")
        }
        return s.copy(inventory = s.inventory + (itemId to have - 1)).addLog("Used: ${item.name}")
    }

    /** Punishes quests whose time ran out, expires old penalties and updates the streak. */
    fun settle(s0: GameState, now: LocalDateTime): GameState {
        var s = s0
        val nowMs = ms(now)
        val today = now.toLocalDate()
        val installDate = Instant.ofEpochMilli(s.installAtMs).atZone(zone).toLocalDate()

        var d = maxOf(installDate, today.minusDays(7))
        while (!d.isAfter(today)) {
            for (b in Plan.forDate(d)) {
                if (b.locked) continue
                val key = keyOf(d, b.id)
                val endAt = d.atStartOfDay().plusMinutes(b.endMin.toLong())
                val endMs = ms(endAt)
                if (endMs <= nowMs && endMs > s.installAtMs && key !in s.done && key !in s.settled) {
                    s = applyMiss(s, b, d, endAt)
                }
            }
            d = d.plusDays(1)
        }

        val expired = s.penalties.filter { it.expiresAtMs <= nowMs }
        if (expired.isNotEmpty()) {
            var xp = s.totalXp
            expired.forEach { xp = max(0, xp - it.xpLoss * 2) }
            s = s.copy(totalXp = xp, penalties = s.penalties.filter { it.expiresAtMs > nowMs })
                .addLog("PENALTY EXPIRED x${expired.size}. Double XP loss applied.")
        }

        var through = LocalDate.parse(s.streakThrough)
        val yesterday = today.minusDays(1)
        var guard = 0
        while (through.isBefore(yesterday) && guard < 30) {
            through = through.plusDays(1)
            guard++
            val quests = Plan.questsFor(through)
            val total = quests.sumOf { it.xp }
            val got = quests.filter { keyOf(through, it.id) in s.done }.sumOf { it.xp }
            val ok = total > 0 && got.toDouble() / total >= STREAK_THRESHOLD
            val shields = s.inventory["shield"] ?: 0
            s = when {
                ok -> {
                    val st = s.streak + 1
                    s.copy(streak = st, bestStreak = max(s.bestStreak, st)).addLog("Streak: $st days")
                }
                shields > 0 -> s.copy(inventory = s.inventory + ("shield" to shields - 1))
                    .addLog("Streak Shield consumed. Streak kept.")
                s.streak > 0 -> s.copy(streak = 0).addLog("Streak broken. Cleared less than 80% of the day.")
                else -> s
            }
        }
        s = s.copy(streakThrough = through.toString())

        val cutoff = today.minusDays(30).toString()
        s = s.copy(
            done = s.done.filter { it.take(10) >= cutoff }.toSet(),
            settled = s.settled.filter { it.take(10) >= cutoff }.toSet(),
            pomodoros = s.pomodoros.filterKeys { it.take(10) >= cutoff },
            started = s.started.filterKeys { it.take(10) >= cutoff }
        )
        return s
    }

    private fun applyMiss(s: GameState, b: Block, d: LocalDate, endAt: LocalDateTime): GameState {
        val loss = max(5, b.xp / 2)
        val lost = min(loss, s.totalXp)
        val (title, detail) = penaltyFor(b)
        val expires = ms(endAt.toLocalDate().plusDays(1).atTime(23, 59))
        val penalty = Penalty(keyOf(d, b.id), title, detail, loss, expires)
        val hunterLevel = Leveling.info(s.totalXp).level
        val own = Spirits.forCategory(b.category)
        val bonds = if (own != null && Spirits.unlocked(own, hunterLevel)) {
            s.spiritBond + (own.id to max(0, (s.spiritBond[own.id] ?: 0) - 10))
        } else s.spiritBond
        return s.copy(
            spiritBond = bonds,
            totalXp = s.totalXp - lost,
            settled = s.settled + penalty.id,
            penalties = s.penalties + penalty,
            started = s.started - penalty.id
        ).addLog("QUEST FAILED: ${b.title}. -$lost XP. Penalty quest issued.")
            .record(
                QuestRecord(
                    d.toString(), b.id, b.title, b.category.name, b.durationMin,
                    0L, ms(endAt), 0, -lost, 0, "MISSED", b.startMin, b.endMin
                )
            )
    }

    private fun penaltyFor(b: Block): Pair<String, String> = when (b.category) {
        Category.FITNESS -> "Penalty: Missed Training" to "Do 40 squats and 30 push-ups."
        Category.STUDY -> "Penalty: Missed Study" to "Study for one extra 25 minute session, phone in another room."
        Category.REVIEW -> "Penalty: Missed Recall" to "Write a 10 line summary of what you studied today."
        Category.WAKE, Category.PREP -> "Penalty: Discipline Lapse" to "Hold a 2 minute plank, then tidy your room for 10 minutes."
        Category.MEAL -> "Penalty: Fuel Neglected" to "Drink two glasses of water and take a 10 minute walk."
        Category.LEISURE -> "Penalty: Life Skipped" to "Spend 20 minutes on a screen-free activity."
        Category.SLEEP -> "Penalty: Late Night" to "Do a 10 minute screen-free wind-down before bed tonight."
        else -> "Penalty" to "Do 20 squats."
    }
}
