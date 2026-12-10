package com.hunter.system.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Saves the game in SharedPreferences as JSON, so progress survives restarts. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("hunter_state", Context.MODE_PRIVATE)

    fun load(nowMs: Long, today: LocalDate): GameState {
        val fresh = GameState(installAtMs = nowMs, streakThrough = today.toString())
        val raw = prefs.getString("state", null) ?: return fresh
        return try {
            parse(JSONObject(raw))
        } catch (e: Exception) {
            fresh
        }
    }

    fun save(s: GameState) {
        prefs.edit().putString("state", toJson(s).toString()).apply()
    }

    fun loadPomo(): PomodoroState? {
        val raw = prefs.getString("pomo", null) ?: return null
        return try {
            val o = JSONObject(raw)
            PomodoroState(
                o.getString("blockId"),
                o.getString("key"),
                Phase.valueOf(o.getString("phase")),
                o.getLong("endsAtMs")
            )
        } catch (e: Exception) {
            null
        }
    }

    fun savePomo(p: PomodoroState?) {
        val editor = prefs.edit()
        if (p == null) {
            editor.remove("pomo")
        } else {
            val o = JSONObject()
                .put("blockId", p.blockId)
                .put("key", p.key)
                .put("phase", p.phase.name)
                .put("endsAtMs", p.endsAtMs)
            editor.putString("pomo", o.toString())
        }
        editor.apply()
    }

    private fun toJson(s: GameState): JSONObject {
        val o = JSONObject()
        o.put("installAtMs", s.installAtMs)
        o.put("streakThrough", s.streakThrough)
        o.put("totalXp", s.totalXp)
        o.put("gold", s.gold)
        o.put("streak", s.streak)
        o.put("bestStreak", s.bestStreak)
        o.put("done", JSONArray(s.done.toList()))
        o.put("settled", JSONArray(s.settled.toList()))
        o.put("bonusDays", JSONArray(s.bonusDays.toList()))
        o.put("statPoints", intMapToJson(s.statPoints))
        o.put("pomodoros", intMapToJson(s.pomodoros))
        o.put("inventory", intMapToJson(s.inventory))
        o.put("spiritBond", intMapToJson(s.spiritBond))
        o.put("socialBonus", intMapToJson(s.socialBonus))
        o.put("log", JSONArray(s.log))
        val st = JSONObject()
        s.started.forEach { (k, v) -> st.put(k, v) }
        o.put("started", st)
        val hist = JSONArray()
        s.history.forEach { r ->
            hist.put(
                JSONObject().put("d", r.date).put("b", r.blockId).put("t", r.title).put("c", r.category)
                    .put("p", r.plannedMin).put("s", r.startedMs).put("f", r.finishedMs).put("n", r.seconds)
                    .put("x", r.xp).put("o", r.bonusXp).put("r", r.result).put("a", r.startMin).put("e", r.endMin)
            )
        }
        o.put("history", hist)
        val pens = JSONArray()
        s.penalties.forEach { p ->
            pens.put(
                JSONObject()
                    .put("id", p.id)
                    .put("title", p.title)
                    .put("detail", p.detail)
                    .put("xpLoss", p.xpLoss)
                    .put("expiresAtMs", p.expiresAtMs)
            )
        }
        o.put("penalties", pens)
        return o
    }

    private fun parse(o: JSONObject): GameState {
        val pens = o.optJSONArray("penalties") ?: JSONArray()
        val penalties = (0 until pens.length()).map { i ->
            val p = pens.getJSONObject(i)
            Penalty(
                p.getString("id"),
                p.getString("title"),
                p.getString("detail"),
                p.getInt("xpLoss"),
                p.getLong("expiresAtMs")
            )
        }
        return GameState(
            installAtMs = o.getLong("installAtMs"),
            streakThrough = o.getString("streakThrough"),
            totalXp = o.optInt("totalXp", 0),
            gold = o.optInt("gold", 0),
            streak = o.optInt("streak", 0),
            bestStreak = o.optInt("bestStreak", 0),
            done = stringSet(o.optJSONArray("done")),
            settled = stringSet(o.optJSONArray("settled")),
            bonusDays = stringSet(o.optJSONArray("bonusDays")),
            statPoints = intMap(o.optJSONObject("statPoints")),
            pomodoros = intMap(o.optJSONObject("pomodoros")),
            penalties = penalties,
            inventory = intMap(o.optJSONObject("inventory")),
            spiritBond = intMap(o.optJSONObject("spiritBond")),
            socialBonus = intMap(o.optJSONObject("socialBonus")),
            log = stringList(o.optJSONArray("log")),
            started = longMap(o.optJSONObject("started")),
            history = history(o.optJSONArray("history"))
        )
    }

    private fun longMap(o: JSONObject?): Map<String, Long> {
        if (o == null) return emptyMap()
        val out = HashMap<String, Long>()
        val it = o.keys()
        while (it.hasNext()) {
            val k = it.next()
            out[k] = o.getLong(k)
        }
        return out
    }

    private fun history(a: JSONArray?): List<QuestRecord> {
        if (a == null) return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            try {
                val r = a.getJSONObject(i)
                QuestRecord(
                    r.getString("d"), r.getString("b"), r.getString("t"), r.getString("c"),
                    r.getInt("p"), r.getLong("s"), r.getLong("f"), r.getInt("n"),
                    r.getInt("x"), r.getInt("o"), r.getString("r"),
                    r.optInt("a", 0), r.optInt("e", 0)
                )
            } catch (e: Exception) {
                null
            }
        }
    }

    private fun stringList(a: JSONArray?): List<String> =
        if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }

    private fun stringSet(a: JSONArray?): Set<String> = stringList(a).toSet()

    private fun intMap(o: JSONObject?): Map<String, Int> {
        if (o == null) return emptyMap()
        val out = HashMap<String, Int>()
        val it = o.keys()
        while (it.hasNext()) {
            val k = it.next()
            out[k] = o.getInt(k)
        }
        return out
    }

    private fun intMapToJson(m: Map<String, Int>): JSONObject {
        val o = JSONObject()
        m.forEach { (k, v) -> o.put(k, v) }
        return o
    }
}
