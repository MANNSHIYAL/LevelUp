package com.hunter.system.block

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.hunter.system.R
import com.hunter.system.data.GameState
import com.hunter.system.data.PomodoroState
import com.hunter.system.data.Store
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Watches which app is on screen. If it is a blocked app and the rules say no, it covers the
 * screen with a full-screen overlay and sends the player home. Time spent in a blocked app
 * (when allowed) is counted against the daily budget.
 */
class GuardService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val store by lazy { Store(this) }

    private var overlay: View? = null
    private var overlayKey = ""
    private var lastTick = 0L

    private var cachedState: GameState? = null
    private var cachedPomo: PomodoroState? = null
    private var cachedAt = 0L

    private val tick = object : Runnable {
        override fun run() {
            evaluate()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        com.hunter.system.data.PlanHost.ensure(this)
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) evaluate()
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        removeOverlay()
        super.onDestroy()
    }

    private fun loadState(): GameState {
        val t = SystemClock.elapsedRealtime()
        val cached = cachedState
        if (cached == null || t - cachedAt > 3000) {
            val s = store.load(System.currentTimeMillis(), LocalDate.now())
            cachedState = s
            cachedPomo = store.loadPomo()
            cachedAt = t
            return s
        }
        return cached
    }

    private fun evaluate() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (!pm.isInteractive) {
            removeOverlay()
            lastTick = 0L
            return
        }

        val now = SystemClock.elapsedRealtime()
        val dt = if (lastTick == 0L) 0L else (now - lastTick)
        lastTick = now

        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString() ?: return
        if (pkg == packageName) {
            removeOverlay()
            return
        }

        val cfg = BlockStore.load(this)

        // Either a blocked app is open, or a blocked website is open in a supported browser.
        val what = when {
            pkg in cfg.blockedApps -> "app"
            pkg in BROWSER_URL_IDS && cfg.blockedSites.isNotEmpty() && blockedSiteOpen(root, pkg, cfg.blockedSites) -> "site"
            else -> null
        }
        if (what == null) {
            removeOverlay()
            return
        }

        val state = loadState()
        val verdict = BlockPolicy.check(
            cfg, state, cachedPomo, LocalDateTime.now(), BlockStore.usedMs(this)
        )
        when (verdict) {
            is BlockPolicy.Verdict.Allow -> {
                removeOverlay()
                if (dt > 0) BlockStore.addUsed(this, dt.coerceAtMost(3000L))
            }
            is BlockPolicy.Verdict.Deny -> showOverlay(verdict.title, verdict.reason)
        }
    }

    /** Reads the browser's address bar and checks it against the blocked sites. */
    private fun blockedSiteOpen(root: android.view.accessibility.AccessibilityNodeInfo, pkg: String, sites: Set<String>): Boolean {
        val ids = BROWSER_URL_IDS[pkg] ?: return false
        for (id in ids) {
            val nodes = try { root.findAccessibilityNodeInfosByViewId(id) } catch (e: Exception) { emptyList() }
            for (n in nodes) {
                val host = hostOf(n.text?.toString() ?: continue) ?: continue
                if (sites.any { host == it || host.endsWith(".$it") }) return true
            }
        }
        return false
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun showOverlay(title: String, reason: String) {
        val key = "$title|$reason"
        if (overlay != null && overlayKey == key) return
        removeOverlay()

        val me = this@GuardService
        val root = LinearLayout(me)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        root.setBackgroundColor(Color.parseColor("#F205070D"))
        root.setPadding(dp(28), dp(28), dp(28), dp(28))

        val tag = TextView(me)
        tag.text = "[ SYSTEM ]"
        tag.setTextColor(Color.parseColor("#00D4FF"))
        tag.textSize = 14f
        tag.typeface = Typeface.MONOSPACE
        tag.gravity = Gravity.CENTER
        root.addView(tag)

        val head = TextView(me)
        head.text = title
        head.setTextColor(Color.parseColor("#FF3B5C"))
        head.textSize = 30f
        head.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        head.gravity = Gravity.CENTER
        head.setPadding(0, dp(16), 0, dp(12))
        root.addView(head)

        val body = TextView(me)
        body.text = reason
        body.setTextColor(Color.parseColor("#E6F1FF"))
        body.textSize = 16f
        body.gravity = Gravity.CENTER
        root.addView(body)

        val taunt = TextView(me)
        taunt.text = "The weak scroll. The strong level up."
        taunt.setTextColor(Color.parseColor("#8FA3BF"))
        taunt.textSize = 13f
        taunt.typeface = Typeface.MONOSPACE
        taunt.gravity = Gravity.CENTER
        taunt.setPadding(0, dp(20), 0, dp(24))
        root.addView(taunt)

        val btn = Button(me)
        btn.text = "RETREAT"
        btn.setOnClickListener { performGlobalAction(GLOBAL_ACTION_HOME) }
        root.addView(
            btn,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        try {
            (getSystemService(WINDOW_SERVICE) as WindowManager).addView(root, lp)
            overlay = root
            overlayKey = key
            handler.postDelayed({ performGlobalAction(GLOBAL_ACTION_HOME) }, 1200)
        } catch (e: Exception) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    private fun removeOverlay() {
        val v = overlay ?: return
        try {
            (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(v)
        } catch (e: Exception) {
            // Already gone.
        }
        overlay = null
        overlayKey = ""
    }

    companion object {
        /** Address bar view ids of common browsers. If a browser is missing here its sites are not blocked. */
        private val BROWSER_URL_IDS = mapOf(
            "com.android.chrome" to listOf("com.android.chrome:id/url_bar"),
            "com.sec.android.app.sbrowser" to listOf(
                "com.sec.android.app.sbrowser:id/location_bar_edit_text",
                "com.sec.android.app.sbrowser:id/sbrowser_url_bar"
            ),
            "org.mozilla.firefox" to listOf("org.mozilla.firefox:id/mozac_browser_toolbar_url_view", "org.mozilla.firefox:id/url_bar_title"),
            "com.brave.browser" to listOf("com.brave.browser:id/url_bar"),
            "com.microsoft.emmx" to listOf("com.microsoft.emmx:id/url_bar"),
            "com.opera.browser" to listOf("com.opera.browser:id/url_field"),
            "com.duckduckgo.mobile.android" to listOf("com.duckduckgo.mobile.android:id/omnibarTextInput"),
            "com.google.android.googlequicksearchbox" to listOf("com.google.android.googlequicksearchbox:id/url_bar")
        )

        /** "https://m.instagram.com/x?y" or "instagram.com/x" to "m.instagram.com". Null if it is not an address. */
        fun hostOf(text: String): String? {
            var t = text.trim().lowercase()
            if (t.isEmpty() || t.contains(' ')) return null
            t = t.substringAfter("://")
            t = t.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
            t = t.removePrefix("www.")
            return if (t.contains('.') && t.length > 3) t else null
        }
    }
}
