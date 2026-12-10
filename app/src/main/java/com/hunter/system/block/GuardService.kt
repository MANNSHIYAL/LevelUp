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
import com.hunter.system.link.LinkServer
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
        LinkServer.ensureStarted(this)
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

        LinkServer.tick(this)
        val cfg = BlockStore.load(this)

        // Until the uninstall shield is raised the setup is unfinished, so the lock must not
        // close Android's "activate device admin" screen (it is in Settings and names this app).
        if (cfg.tamperLock && pkg in TAMPER_PACKAGES && GuardStatus.isAdminActive(this)) {
            val labels = listOf(getString(R.string.app_name), getString(R.string.guard_label), "Hunter Web Shield")
            if (labels.any { root.findAccessibilityNodeInfosByText(it).isNotEmpty() }) {
                showOverlay(
                    "TAMPER LOCK",
                    "Settings for the Hunter System are sealed by the Architect. Only the desktop controller can lift the lock."
                )
                return
            }
        }

        if (pkg !in cfg.blockedApps) {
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
        private val TAMPER_PACKAGES = setOf(
            // The package installers are not listed: they show the app's name when UPDATING it,
            // and the uninstall shield already stops removal.
            "com.android.settings"
        )
    }
}
