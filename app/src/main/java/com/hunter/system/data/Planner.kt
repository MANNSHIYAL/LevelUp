package com.hunter.system.data

import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A special occasion set from the desktop controller. Single day, minutes since midnight. */
data class Occasion(
    val id: String,
    val title: String,
    val detail: String,
    val date: String,
    val startMin: Int,
    val endMin: Int
)

/** Where one quest sits on an adjusted day. */
data class Slot(val startMin: Int, val endMin: Int, val pomodoros: Int, val xp: Int)

/** The stored result of re-planning one day around its occasions. */
data class PlannedDay(
    val date: String,
    val slots: Map<String, Slot>,
    /** Titles of quests that no longer fit anywhere that day. They are skipped without penalty. */
    val dropped: List<String>
)

/**
 * The plan every part of the app reads. [Planner.replan] computes it when occasions change;
 * the result is stored, so quests you already did never move and every screen agrees.
 */
object Plan {
    @Volatile private var occasions: List<Occasion> = emptyList()
    @Volatile private var days: Map<String, PlannedDay> = emptyMap()

    /** Goes up whenever the plan changes, so screens know to rebuild. */
    @Volatile var version: Int = 0
        private set

    fun install(occ: List<Occasion>, planned: Map<String, PlannedDay>) {
        occasions = occ
        days = planned
        version++
    }

    fun occasions(): List<Occasion> = occasions
    fun plannedDays(): Map<String, PlannedDay> = days
    fun plannedDay(date: LocalDate): PlannedDay? = days[date.toString()]

    /** Locked blocks of the day with the occasion windows cut out of them. */
    fun lockedPieces(date: LocalDate, occ: List<Occasion> = occasions): List<Block> {
        val today = occ.filter { it.date == date.toString() }
        var out = Schedule.forDay(date.dayOfWeek).filter { it.locked }
        for (o in today) {
            out = out.flatMap { b ->
                if (o.endMin <= b.startMin || o.startMin >= b.endMin) listOf(b)
                else {
                    val parts = mutableListOf<Block>()
                    if (o.startMin > b.startMin) parts += b.copy(id = b.id + "_a", endMin = o.startMin)
                    if (o.endMin < b.endMin) parts += b.copy(id = b.id + "_b", startMin = o.endMin)
                    parts
                }
            }
        }
        return out
    }

    fun occasionBlocks(date: LocalDate): List<Block> = occasions.filter { it.date == date.toString() }.map {
        Block("occ_" + it.id, it.startMin, it.endMin, it.title, it.detail.ifBlank { "A special occasion. Quests move around it." },
            Category.OCCASION, 0, locked = true)
    }

    /** The day's blocks as they are now: the normal schedule unless an occasion moved things. */
    fun forDate(date: LocalDate): List<Block> {
        val base = Schedule.forDay(date.dayOfWeek)
        val pd = days[date.toString()]
        val occ = occasionBlocks(date)
        if (pd == null && occ.isEmpty()) return base
        val quests = base.filter { !it.locked }.mapNotNull { b ->
            if (pd == null) b else pd.slots[b.id]?.let {
                b.copy(startMin = it.startMin, endMin = it.endMin, pomodoros = it.pomodoros, xp = it.xp)
            }
        }
        return (quests + lockedPieces(date) + occ).sortedWith(compareBy({ it.startMin }, { it.endMin }))
    }

    fun questsFor(date: LocalDate) = forDate(date).filter { !it.locked }
    fun totalXp(date: LocalDate) = questsFor(date).sumOf { it.xp }
}

object Planner {
    const val MIN_DURATION = 10

    private fun dropRank(c: Category) = when (c) {
        Category.LEISURE -> 0
        Category.PREP -> 1
        Category.REVIEW -> 2
        Category.FITNESS -> 3
        Category.STUDY -> 4
        Category.MEAL -> 5
        Category.WAKE -> 6
        Category.SLEEP -> 7
        else -> 8
    }

    private fun shrink(b: Block, f: Double): Slot {
        if (f >= 1.0) return Slot(b.startMin, b.endMin, b.pomodoros, b.xp)
        return if (b.pomodoros > 0) {
            val p = max(1, (b.pomodoros * f).roundToInt())
            val dur = min(b.durationMin, p * 30 - 5)
            Slot(0, dur, p, max(1, (b.xp * p.toDouble() / b.pomodoros).roundToInt()))
        } else {
            val dur = max(min(MIN_DURATION, b.durationMin), (b.durationMin * f).roundToInt())
            Slot(0, dur, 0, max(1, (b.xp * dur.toDouble() / b.durationMin).roundToInt()))
        }
    }

    /**
     * Re-plans [date] around [occasions]. [frozen] are quests that must not move (done, failed,
     * started or already over); their current positions come from [current]. When [nowMin] is
     * given, nothing is placed earlier than that.
     * Returns null when the day has no occasion, which means "use the normal schedule".
     */
    fun replan(
        date: LocalDate,
        occasions: List<Occasion>,
        current: List<Block>,
        frozen: Set<String>,
        nowMin: Int?
    ): PlannedDay? {
        val ds = date.toString()
        val occ = occasions.filter { it.date == ds }
        if (occ.isEmpty()) return null

        // Obstacles: locked pieces with occasions cut out, the occasions, and frozen quests.
        val locked = Plan.lockedPieces(date, occasions)

        val base = Schedule.forDay(date.dayOfWeek).filter { !it.locked }
        val curById = current.associateBy { it.id }
        val slots = LinkedHashMap<String, Slot>()
        data class Ob(val s: Int, val e: Int)
        val obs = mutableListOf<Ob>()
        locked.forEach { obs += Ob(it.startMin, it.endMin) }
        occ.forEach { obs += Ob(it.startMin, it.endMin) }
        val flexible = mutableListOf<Block>()
        for (b in base) {
            if (b.id in frozen) {
                val c = curById[b.id] ?: b
                slots[b.id] = Slot(c.startMin, c.endMin, c.pomodoros, c.xp)
                obs += Ob(c.startMin, c.endMin)
            } else flexible += b
        }
        val floor = nowMin ?: 0
        val sortedObs = obs.sortedBy { it.s }

        // How far a quest may slide before it stops making sense (a wake ritual at 9 PM does not).
        fun maxDelay(c: Category) = when (c) {
            Category.WAKE -> 120
            Category.PREP -> 240
            else -> 600
        }

        /** Places [list]. Quests before the first one an occasion touches keep their original time. */
        fun place(list: List<Block>, f: Double): Pair<Map<String, Slot>, List<Block>>? {
            val pivot = list.indexOfFirst { q -> occ.any { it.startMin < q.endMin && it.endMin > q.startMin } }
            var cursor = 0
            val out = LinkedHashMap<String, Slot>()
            val skipped = mutableListOf<Block>()
            for ((i, b) in list.withIndex()) {
                if (pivot < 0 || i < pivot) {
                    out[b.id] = Slot(b.startMin, b.endMin, b.pomodoros, b.xp)
                    cursor = max(cursor, b.endMin)
                    continue
                }
                val sh = shrink(b, f)
                val dur = sh.endMin - sh.startMin
                var t = max(max(b.startMin, cursor), floor)
                var moved = true
                var guard = 0
                while (moved && guard++ < 100) {
                    moved = false
                    for (o in sortedObs) {
                        if (t < o.e && t + dur > o.s) { t = o.e; moved = true }
                    }
                }
                if (t - b.startMin > maxDelay(b.category)) { skipped += b; continue }
                if (t + dur > 1440) return null
                out[b.id] = Slot(t, t + dur, sh.pomodoros, sh.xp)
                cursor = t + dur
            }
            return out to skipped
        }

        var remaining = flexible.toList()
        val dropped = mutableListOf<String>()
        var result: Map<String, Slot>? = null
        while (true) {
            val factors = listOf(1.0, 0.9, 0.8, 0.7, 0.6, 0.5)
            val r = factors.firstNotNullOfOrNull { place(remaining, it) }
            if (r != null) {
                result = r.first
                r.second.forEach { dropped += it.title }
                break
            }
            if (remaining.isEmpty()) break
            val victim = remaining.withIndex().minWith(compareBy({ dropRank(it.value.category) }, { -it.index })).value
            dropped += victim.title
            remaining = remaining.filter { it.id != victim.id }
        }
        result?.let { slots.putAll(it) }
        return PlannedDay(ds, slots, dropped)
    }

    /**
     * Rebuilds the stored plan for all days that have occasions (and clears the others).
     * [isFrozen] says whether a quest of a date must keep its place.
     */
    fun replanAll(
        occasions: List<Occasion>,
        today: LocalDate,
        nowMin: Int,
        isFrozen: (LocalDate, Block) -> Boolean
    ): Map<String, PlannedDay> {
        val out = LinkedHashMap<String, PlannedDay>()
        val dates = occasions.map { it.date }.toSet().sorted()
        for (ds in dates) {
            val d = try { LocalDate.parse(ds) } catch (e: Exception) { continue }
            if (d.isBefore(today)) {
                Plan.plannedDay(d)?.let { out[ds] = it } // past days keep what they had
                continue
            }
            val current = Plan.forDate(d)
            val frozen = current.filter { !it.locked && (isFrozen(d, it) || (d == today && it.endMin <= nowMin)) }
                .map { it.id }.toSet()
            replan(d, occasions, current, frozen, if (d == today) nowMin else null)?.let { out[ds] = it }
        }
        return out
    }
}

/** Checks occasions that arrive from the desktop. The phone trusts nothing it receives. */
object OccasionRules {
    const val MAX = 60
    private val ID_RE = Regex("^[A-Za-z0-9_-]{1,40}$")

    /** Returns the occasions or an error message. [existing] are the ones the phone already has. */
    fun parse(raw: List<*>, today: LocalDate, existing: List<Occasion>): Pair<List<Occasion>?, String?> {
        if (raw.size > MAX) return null to "too many occasions (max $MAX)"
        val known = existing.map { it.id }.toSet()
        val out = ArrayList<Occasion>()
        for (x in raw) {
            val m = x as? Map<*, *> ?: return null to "bad occasion"
            val id = (m["id"] as? String) ?: return null to "occasion needs an id"
            if (!ID_RE.matches(id)) return null to "bad occasion id"
            val title = ((m["title"] as? String) ?: "").trim()
            if (title.isEmpty() || title.length > 60) return null to "occasion title must be 1 to 60 characters"
            val detail = ((m["detail"] as? String) ?: "").trim()
            if (detail.length > 300) return null to "occasion details are too long"
            val date = try { LocalDate.parse(m["date"] as? String ?: "") } catch (e: Exception) { return null to "bad occasion date" }
            val s = (m["startMin"] as? Number)?.toInt() ?: return null to "bad start time"
            val e = (m["endMin"] as? Number)?.toInt() ?: return null to "bad end time"
            if (s < 0 || s > 1439 || e < 1 || e > 1440 || e - s < 5) return null to "an occasion must last at least 5 minutes within one day"
            if (id !in known && date.isBefore(today)) return null to "new occasions cannot be in the past"
            if (out.any { it.id == id }) return null to "duplicate occasion id"
            if (out.any { it.date == date.toString() && it.startMin < e && it.endMin > s }) return null to "two occasions overlap on $date"
            out += Occasion(id, title, detail, date.toString(), s, e)
        }
        return out to null
    }
}
