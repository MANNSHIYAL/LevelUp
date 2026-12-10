package com.hunter.system.data

import android.content.Context
import com.hunter.system.reminders.Reminders
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

/** Keeps the occasions and the adjusted days on disk, and loads them for every part of the app. */
object PlanHost {
    @Volatile private var loaded = false

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("plan", Context.MODE_PRIVATE)

    /** Call from every entry point (activity, services, receivers). Cheap after the first call. */
    fun ensure(ctx: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val raw = prefs(ctx).getString("plan", null)
            if (raw != null) {
                try {
                    val (occ, days) = parse(JSONObject(raw))
                    Plan.install(occ, days)
                } catch (e: Exception) {
                    Plan.install(emptyList(), emptyMap())
                }
            }
            loaded = true
        }
    }

    /** Replaces the occasions, re-plans every affected day and tells the reminders. */
    @Synchronized
    fun setOccasions(ctx: Context, occasions: List<Occasion>) {
        ensure(ctx)
        val now = LocalDateTime.now()
        val st = Store(ctx).load(System.currentTimeMillis(), now.toLocalDate())
        val frozen = { d: LocalDate, b: Block ->
            val k = Engine.keyOf(d, b.id)
            k in st.done || k in st.settled || k in st.started
        }
        val days = Planner.replanAll(occasions, now.toLocalDate(), now.hour * 60 + now.minute, frozen)
        prefs(ctx).edit().putString("plan", toJson(occasions, days).toString()).apply()
        Plan.install(occasions, days)
        try { Reminders.scheduleAll(ctx) } catch (e: Exception) { /* alarms are refreshed at midnight anyway */ }
    }

    private fun toJson(occ: List<Occasion>, days: Map<String, PlannedDay>): JSONObject {
        val o = JSONArray()
        occ.forEach {
            o.put(
                JSONObject().put("id", it.id).put("title", it.title).put("detail", it.detail)
                    .put("date", it.date).put("s", it.startMin).put("e", it.endMin)
            )
        }
        val d = JSONArray()
        days.values.forEach { pd ->
            val slots = JSONObject()
            pd.slots.forEach { (id, s) ->
                slots.put(id, JSONArray().put(s.startMin).put(s.endMin).put(s.pomodoros).put(s.xp))
            }
            d.put(JSONObject().put("date", pd.date).put("slots", slots).put("dropped", JSONArray(pd.dropped)))
        }
        return JSONObject().put("occasions", o).put("days", d)
    }

    private fun parse(j: JSONObject): Pair<List<Occasion>, Map<String, PlannedDay>> {
        val oa = j.optJSONArray("occasions") ?: JSONArray()
        val occ = (0 until oa.length()).map {
            val x = oa.getJSONObject(it)
            Occasion(x.getString("id"), x.getString("title"), x.optString("detail", ""), x.getString("date"), x.getInt("s"), x.getInt("e"))
        }
        val da = j.optJSONArray("days") ?: JSONArray()
        val days = LinkedHashMap<String, PlannedDay>()
        for (i in 0 until da.length()) {
            val x = da.getJSONObject(i)
            val so = x.getJSONObject("slots")
            val slots = LinkedHashMap<String, Slot>()
            val keys = so.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val a = so.getJSONArray(k)
                slots[k] = Slot(a.getInt(0), a.getInt(1), a.getInt(2), a.getInt(3))
            }
            val dr = x.optJSONArray("dropped") ?: JSONArray()
            days[x.getString("date")] = PlannedDay(x.getString("date"), slots, (0 until dr.length()).map { dr.getString(it) })
        }
        return occ to days
    }
}
