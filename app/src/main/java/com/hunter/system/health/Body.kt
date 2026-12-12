package com.hunter.system.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class Workout(val title: String, val startMs: Long, val endMs: Long) {
    val minutes get() = ((endMs - startMs) / 60_000L).toInt()
}

/** What Health Connect last told us. [date] says which day the numbers belong to. */
data class BodySnapshot(
    val available: Boolean = true,
    val granted: Boolean = false,
    val date: String = "",
    val steps: Long = 0,
    val workouts: List<Workout> = emptyList(),
    val updatedAt: Long = 0,
    /** ISO date to steps, newest 30 days. */
    val history: Map<String, Long> = emptyMap()
)

/** Reads steps and workouts that Samsung Health syncs into Health Connect. */
object Body {
    const val STEP_GOAL = 8000L

    val PERMISSIONS = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    )

    private val flow = MutableStateFlow(BodySnapshot())
    val snapshot: StateFlow<BodySnapshot> = flow
    @Volatile private var loaded = false

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("body", Context.MODE_PRIVATE)

    /** Loads the last saved numbers so the link server can answer even when the app is closed. */
    fun ensure(ctx: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            loaded = true
            val raw = prefs(ctx).getString("snap", null) ?: return
            try {
                val o = JSONObject(raw)
                val w = o.optJSONArray("w") ?: JSONArray()
                val h = o.optJSONObject("h") ?: JSONObject()
                val hist = HashMap<String, Long>()
                val it = h.keys()
                while (it.hasNext()) { val k = it.next(); hist[k] = h.getLong(k) }
                flow.value = BodySnapshot(
                    granted = o.optBoolean("g", false), date = o.optString("d", ""), steps = o.optLong("s", 0),
                    workouts = (0 until w.length()).map { i ->
                        val x = w.getJSONObject(i); Workout(x.getString("t"), x.getLong("a"), x.getLong("b"))
                    },
                    updatedAt = o.optLong("u", 0), history = hist
                )
            } catch (e: Exception) { /* start empty */ }
        }
    }

    private fun save(ctx: Context, s: BodySnapshot) {
        val w = JSONArray()
        s.workouts.forEach { w.put(JSONObject().put("t", it.title).put("a", it.startMs).put("b", it.endMs)) }
        val h = JSONObject()
        s.history.forEach { (k, v) -> h.put(k, v) }
        val o = JSONObject().put("g", s.granted).put("d", s.date).put("s", s.steps).put("w", w).put("u", s.updatedAt).put("h", h)
        prefs(ctx).edit().putString("snap", o.toString()).apply()
    }

    fun sdkAvailable(ctx: Context) =
        HealthConnectClient.getSdkStatus(ctx.applicationContext) == HealthConnectClient.SDK_AVAILABLE

    private fun nameOf(r: ExerciseSessionRecord): String {
        r.title?.takeIf { it.isNotBlank() }?.let { return it }
        return when (r.exerciseType) {
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Run"
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walk"
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Cycling"
            ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING -> "Strength training"
            ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
            else -> "Workout"
        }
    }

    /** Asks Health Connect for today's numbers. Safe to call often; it never throws. */
    suspend fun refresh(ctx: Context) {
        ensure(ctx)
        val app = ctx.applicationContext
        if (!sdkAvailable(app)) {
            flow.value = flow.value.copy(available = false)
            return
        }
        try {
            val client = HealthConnectClient.getOrCreate(app)
            val granted = client.permissionController.getGrantedPermissions().containsAll(PERMISSIONS)
            if (!granted) {
                flow.value = flow.value.copy(available = true, granted = false)
                save(app, flow.value)
                return
            }
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now()
            val start = today.atStartOfDay(zone).toInstant()
            val range = TimeRangeFilter.between(start, Instant.now())
            // aggregate() removes duplicates when several apps record the same steps.
            val steps = client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), range))[StepsRecord.COUNT_TOTAL] ?: 0L
            val sessions = client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range)).records
            val workouts = sessions.map { Workout(nameOf(it), it.startTime.toEpochMilli(), it.endTime.toEpochMilli()) }
                .sortedBy { it.startMs }
            val cutoff = today.minusDays(30).toString()
            val hist = (flow.value.history + (today.toString() to steps)).filterKeys { it >= cutoff }
            val snap = BodySnapshot(true, true, today.toString(), steps, workouts, System.currentTimeMillis(), hist)
            flow.value = snap
            save(app, snap)
        } catch (e: Exception) {
            // Keep the last numbers. Health Connect can be busy or updating.
        }
    }

    /** Minutes of recorded exercise that overlap a quest window today. */
    fun exerciseMinutesIn(date: LocalDate, startMin: Int, endMin: Int): Int {
        val s = flow.value
        if (s.date != date.toString()) return 0
        val zone = ZoneId.systemDefault()
        val a = date.atStartOfDay(zone).plusMinutes(startMin.toLong()).toInstant().toEpochMilli()
        val b = date.atStartOfDay(zone).plusMinutes(endMin.toLong()).toInstant().toEpochMilli()
        return s.workouts.sumOf { w ->
            val o = minOf(w.endMs, b) - maxOf(w.startMs, a)
            if (o > 0) (o / 60_000L).toInt() else 0
        }
    }
}
