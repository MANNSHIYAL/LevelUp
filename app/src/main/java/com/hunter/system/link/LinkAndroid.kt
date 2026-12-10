package com.hunter.system.link

import android.content.Context
import android.content.Intent
import com.hunter.system.block.BlockConfig
import com.hunter.system.block.BlockDefaults
import com.hunter.system.block.BlockPolicy
import com.hunter.system.block.BlockStore
import com.hunter.system.block.GuardStatus
import com.hunter.system.block.WebShield
import com.hunter.system.data.Leveling
import com.hunter.system.data.Schedule
import com.hunter.system.data.Spirits
import com.hunter.system.data.Store
import com.hunter.system.data.status
import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet4Address
import java.net.NetworkInterface
import java.time.LocalDateTime
import java.util.Base64
import java.util.Collections
import kotlin.math.max

/** Keeps the pairing secret on the phone (never backed up: allowBackup is off). */
class PrefsVault(ctx: Context) : LinkVault {
    private val p = ctx.applicationContext.getSharedPreferences("link", Context.MODE_PRIVATE)

    override fun secret(): ByteArray? {
        val raw = p.getString("secret", null) ?: return null
        return try {
            Base64.getDecoder().decode(raw)
        } catch (e: Exception) {
            null
        }
    }

    override fun pcName(): String = p.getString("pc", "") ?: ""

    override fun setSecret(secret: ByteArray?, pcName: String) {
        val e = p.edit()
        if (secret == null) {
            e.remove("secret").remove("pc")
        } else {
            e.putString("secret", Base64.getEncoder().encodeToString(secret)).putString("pc", pcName)
        }
        e.commit()
    }

    override fun emergencyUnlockAt(): Long = p.getLong("emergencyAt", 0L)

    override fun setEmergencyUnlockAt(ms: Long) {
        p.edit().putLong("emergencyAt", ms).commit()
    }
}

/** Reads the phone's state for the desktop, and applies the rules the desktop sends. */
class AndroidBackend(private val ctx: Context) : LinkBackend {

    override fun statusJson(): String {
        val cfg = BlockStore.load(ctx)
        val store = Store(ctx)
        val now = LocalDateTime.now()
        val state = store.load(System.currentTimeMillis(), now.toLocalDate())
        val pomo = store.loadPomo()
        val usedMs = BlockStore.usedMs(ctx)
        val verdict = BlockPolicy.check(cfg, state, pomo, now, usedMs)
        val budget = BlockPolicy.budgetMin(cfg, state, now.toLocalDate())
        val usedMin = usedMs / 60_000L

        val gate = JSONObject()
            .put("open", verdict is BlockPolicy.Verdict.Allow)
            .put("budgetMin", budget)
            .put("usedMin", usedMin)
            .put("leftMin", max(0L, budget - usedMin))
            .put("bonusMin", budget - cfg.dailyBudgetMin)
        if (verdict is BlockPolicy.Verdict.Deny) {
            gate.put("title", verdict.title).put("reason", verdict.reason)
        } else {
            gate.put("title", "GATE OPEN").put("reason", "The Hunter may enter. The clock is running.")
        }

        val info = Leveling.info(state.totalXp)
        val player = JSONObject()
            .put("level", info.level)
            .put("rank", info.rank)
            .put("xp", info.xpIntoLevel)
            .put("xpNext", info.xpForNext)
            .put("totalXp", state.totalXp)
            .put("gold", state.gold)
            .put("streak", state.streak)
            .put("bestStreak", state.bestStreak)
            .put("penalties", state.penalties.size)

        val spirits = JSONArray()
        for (sp in Spirits.all) {
            val bond = state.spiritBond[sp.id] ?: 0
            spirits.put(
                JSONObject()
                    .put("id", sp.id)
                    .put("name", sp.name)
                    .put("emoji", sp.emoji)
                    .put("title", sp.title)
                    .put("awake", Spirits.unlocked(sp, info.level))
                    .put("unlockLevel", sp.unlockLevel)
                    .put("level", Spirits.level(bond))
                    .put("bond", bond)
                    .put("buff", Spirits.buffPercent(sp, bond))
            )
        }

        val nowMin = now.hour * 60 + now.minute
        val today = JSONArray()
        for (b in com.hunter.system.data.Plan.forDate(now.toLocalDate())) {
            val st = if (b.locked) {
                "LOCKED"
            } else {
                b.status(nowMin, "${now.toLocalDate()}:${b.id}" in state.done).name
            }
            today.put(
                JSONObject()
                    .put("id", b.id)
                    .put("title", b.title)
                    .put("startMin", b.startMin)
                    .put("endMin", b.endMin)
                    .put("xp", b.xp)
                    .put("status", st)
                    .put("free", b.category in BlockPolicy.freeCategories)
            )
        }

        val vault = PrefsVault(ctx)
        val emergency = vault.emergencyUnlockAt()

        return JSONObject()
            .put("app", LinkProtocol.APP_ID)
            .put("version", LinkProtocol.APP_VERSION)
            .put("serverTime", System.currentTimeMillis())
            .put("pc", vault.pcName())
            .put("gate", gate)
            .put(
                "defense",
                JSONObject()
                    .put("guard", GuardStatus.isGuardEnabled(ctx))
                    .put("shield", WebShield.active)
                    .put("admin", GuardStatus.isAdminActive(ctx))
            )
            .put(
                "config",
                JSONObject()
                    .put("apps", JSONArray(cfg.blockedApps.sorted()))
                    .put("sites", JSONArray(cfg.blockedSites.sorted()))
                    .put("budgetMin", cfg.dailyBudgetMin)
                    .put("tamperLock", cfg.tamperLock)
                    .put("version", cfg.version)
            )
            .put("catalog", catalog(cfg))
            .put("player", player)
            .put("spirits", spirits)
            .put("today", today)
            .put("week", weekJson(state))
            .put("occasions", occasionsJson())
            .put("report", reportJson(state))
            .put("plans", plansJson())
            .put("emergencyUnlockAt", emergency)
            .toString()
    }

    /** Every app with a launcher icon, plus the known social apps and anything already sealed. */

    private fun occasionsJson(): JSONArray {
        val a = JSONArray()
        com.hunter.system.data.Plan.occasions().forEach {
            a.put(
                JSONObject().put("id", it.id).put("title", it.title).put("detail", it.detail)
                    .put("date", it.date).put("startMin", it.startMin).put("endMin", it.endMin)
            )
        }
        return a
    }

    /** For every day that has an occasion: how the day looks now, and what had to be skipped. */
    private fun plansJson(): JSONObject {
        val today = java.time.LocalDate.now()
        val o = JSONObject()
        val dates = com.hunter.system.data.Plan.occasions().map { it.date }.toSet()
        for (ds in dates) {
            val d = try { java.time.LocalDate.parse(ds) } catch (e: Exception) { continue }
            if (d.isBefore(today)) continue
            val blocks = JSONArray()
            com.hunter.system.data.Plan.forDate(d).filter { it.category != com.hunter.system.data.Category.SLEEP || !it.locked }.forEach {
                blocks.put(
                    JSONObject().put("title", it.title).put("startMin", it.startMin).put("endMin", it.endMin)
                        .put("locked", it.locked).put("occasion", it.category == com.hunter.system.data.Category.OCCASION)
                )
            }
            val dropped = JSONArray(com.hunter.system.data.Plan.plannedDay(d)?.dropped.orEmpty())
            o.put(ds, JSONObject().put("blocks", blocks).put("dropped", dropped))
        }
        return o
    }

    private fun reportJson(state: com.hunter.system.data.GameState): JSONObject {
        val r = com.hunter.system.data.Report.build(state, java.time.LocalDate.now())
        val cats = JSONArray()
        r.byCategory.forEach {
            val label = try { com.hunter.system.data.Category.valueOf(it.category).label } catch (e: Exception) { it.category }
            cats.put(
                JSONObject().put("name", label).put("done", it.done).put("missed", it.missed).put("percent", it.percent)
                    .put("avgSeconds", it.avgSeconds).put("avgPlannedMin", it.avgPlannedMin)
            )
        }
        return JSONObject().put("days", r.days).put("done", r.done).put("missed", r.missed).put("percent", r.percent)
            .put("xp", r.xpEarned).put("bonusXp", r.bonusXp).put("timed", r.timed).put("avgTimePercent", r.avgTimePercent)
            .put("thisWeek", r.thisWeekPercent).put("lastWeek", r.lastWeekPercent)
            .put("byWeekday", JSONArray(r.byWeekday)).put("categories", cats).put("insights", JSONArray(r.insights))
    }

    private fun weekJson(state: com.hunter.system.data.GameState): JSONObject {
        val r = com.hunter.system.data.WeeklyReview.build(state, java.time.LocalDate.now())
        val days = JSONArray()
        for (d in r.days) {
            days.put(
                JSONObject().put("date", d.date.toString()).put("counted", d.counted)
                    .put("done", d.questsDone).put("total", d.questsTotal).put("percent", d.percent)
            )
        }
        return JSONObject().put("grade", r.grade).put("average", r.average)
            .put("done", r.questsDone).put("total", r.questsTotal).put("verdict", r.verdict).put("days", days)
    }

    private fun catalog(cfg: BlockConfig): JSONArray {
        val pm = ctx.packageManager
        val found = LinkedHashMap<String, String>()
        try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            for (ri in pm.queryIntentActivities(intent, 0)) {
                val pkg = ri.activityInfo.packageName
                if (pkg != ctx.packageName) found[pkg] = ri.loadLabel(pm).toString()
            }
        } catch (e: Exception) {
            // Some phones restrict this query. The known apps below still appear.
        }
        val all = HashSet<String>()
        all.addAll(found.keys)
        all.addAll(BlockDefaults.apps.keys)
        all.addAll(cfg.blockedApps)

        val rows = all.map { pkg ->
            Triple(pkg, found[pkg] ?: BlockDefaults.apps[pkg] ?: pkg, pkg in found)
        }.sortedBy { it.second.lowercase() }.take(500)

        val out = JSONArray()
        for ((pkg, name, installed) in rows) {
            out.put(
                JSONObject()
                    .put("pkg", pkg)
                    .put("name", name)
                    .put("installed", installed)
                    .put("known", pkg in BlockDefaults.apps)
            )
        }
        return out
    }

    override fun applyConfig(cfg: Map<String, Any?>): String? {
        val cur = BlockStore.load(ctx)
        var apps = cur.blockedApps
        var sites = cur.blockedSites
        var budget = cur.dailyBudgetMin
        var tamper = cur.tamperLock

        if (cfg.containsKey("apps")) {
            val list = cfg["apps"] as? List<*> ?: return "apps must be a list"
            if (list.size > 300) return "too many apps"
            val set = LinkedHashSet<String>()
            for (x in list) {
                val s = (x as? String)?.trim() ?: return "bad package name"
                if (!PKG_RE.matches(s)) return "bad package name: $s"
                set.add(s)
            }
            apps = set
        }
        if (cfg.containsKey("sites")) {
            val list = cfg["sites"] as? List<*> ?: return "sites must be a list"
            if (list.size > 400) return "too many sites"
            val set = LinkedHashSet<String>()
            for (x in list) {
                val s = (x as? String)?.trim()?.lowercase() ?: return "bad site"
                if (!SITE_RE.matches(s)) return "bad site: $s"
                set.add(s)
            }
            sites = set
        }
        if (cfg.containsKey("budgetMin")) {
            val n = (cfg["budgetMin"] as? Number)?.toInt() ?: return "budgetMin must be a number"
            if (n < 0 || n > 240) return "budgetMin must be between 0 and 240"
            budget = n
        }
        if (cfg.containsKey("tamperLock")) {
            tamper = cfg["tamperLock"] as? Boolean ?: return "tamperLock must be true or false"
        }

        var newOccasions: List<com.hunter.system.data.Occasion>? = null
        if (cfg.containsKey("occasions")) {
            com.hunter.system.data.PlanHost.ensure(ctx)
            val list = cfg["occasions"] as? List<*> ?: return "occasions must be a list"
            val (parsed, err) = com.hunter.system.data.OccasionRules.parse(
                list, java.time.LocalDate.now(), com.hunter.system.data.Plan.occasions()
            )
            if (err != null) return err
            newOccasions = parsed
        }

        BlockStore.save(ctx, BlockConfig(apps, sites, budget, tamper, cur.version + 1))
        newOccasions?.let { com.hunter.system.data.PlanHost.setOccasions(ctx, it) }
        return null
    }

    override fun onPaired(pcName: String) {
        // Being linked turns the tamper lock on. The desktop can turn it off again.
        val cur = BlockStore.load(ctx)
        BlockStore.save(ctx, cur.copy(tamperLock = true, version = cur.version + 1))
    }

    override fun onUnpaired() {
        val cur = BlockStore.load(ctx)
        BlockStore.save(ctx, cur.copy(tamperLock = false, version = cur.version + 1))
    }

    companion object {
        private val PKG_RE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")
        private val SITE_RE = Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$")
    }
}

/** One link server per app process. Started by the main screen and by the guard/web services. */
object LinkServer {
    private var router: LinkRouter? = null
    private var server: LinkHttpServer? = null

    @Synchronized
    fun router(ctx: Context): LinkRouter {
        router?.let { return it }
        val app = ctx.applicationContext
        com.hunter.system.data.PlanHost.ensure(app)
        val r = LinkRouter(PrefsVault(app), AndroidBackend(app))
        router = r
        return r
    }

    @Synchronized
    fun ensureStarted(ctx: Context) {
        if (server?.running == true) return
        val s = LinkHttpServer(LinkProtocol.PORT, router(ctx))
        if (s.start()) server = s
    }

    fun tick(ctx: Context) {
        router(ctx).tick()
    }

    fun isPaired(ctx: Context): Boolean {
        tick(ctx)
        return PrefsVault(ctx).secret() != null
    }

    fun pcName(ctx: Context): String = PrefsVault(ctx).pcName()

    /** Opens a pairing window if none is running. */
    fun openPairingIfNeeded(ctx: Context) {
        if (isPaired(ctx)) return
        val r = router(ctx)
        if (r.pairing.snapshot() == null) r.pairing.open()
    }

    fun newPairingCode(ctx: Context) {
        if (!isPaired(ctx)) router(ctx).pairing.open()
    }

    /** Current code and when it expires (epoch ms), or null. */
    fun pairingSnapshot(ctx: Context): Pair<String, Long>? = router(ctx).pairing.snapshot()

    fun addresses(): List<String> {
        val out = ArrayList<String>()
        try {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return out
            for (ni in Collections.list(ifaces)) {
                if (!ni.isUp || ni.isLoopback) continue
                for (a in Collections.list(ni.inetAddresses)) {
                    if (a is Inet4Address && !a.isLoopbackAddress) {
                        val h = a.hostAddress
                        if (h != null) out.add(h)
                    }
                }
            }
        } catch (e: Exception) {
            // No network.
        }
        return out.sortedByDescending { it.startsWith("192.168.") || it.startsWith("10.") || it.startsWith("172.") }
    }

    fun emergencyUnlockAt(ctx: Context): Long {
        tick(ctx)
        return PrefsVault(ctx).emergencyUnlockAt()
    }

    fun startEmergency(ctx: Context) {
        val v = PrefsVault(ctx)
        if (v.secret() != null && v.emergencyUnlockAt() == 0L) {
            v.setEmergencyUnlockAt(System.currentTimeMillis() + LinkProtocol.EMERGENCY_WAIT_MS)
        }
    }

    fun cancelEmergency(ctx: Context) {
        PrefsVault(ctx).setEmergencyUnlockAt(0L)
    }
}
