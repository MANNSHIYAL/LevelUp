package com.hunter.system.block

import android.content.Context
import java.time.LocalDate

/**
 * The blocking rules. The phone only READS these. In Step 6 the desktop controller becomes
 * the only thing that can write them (see [BlockStore.save]).
 */
data class BlockConfig(
    val blockedApps: Set<String>,
    val blockedSites: Set<String>,
    val dailyBudgetMin: Int,
    /** When true, the Settings pages for this app (uninstall, accessibility, admin) are sealed. */
    val tamperLock: Boolean,
    val version: Int
)

object BlockDefaults {
    /** Package name to display name. */
    val apps = linkedMapOf(
        "com.instagram.android" to "Instagram",
        "com.instagram.barcelona" to "Threads",
        "com.facebook.katana" to "Facebook",
        "com.facebook.lite" to "Facebook Lite",
        "com.snapchat.android" to "Snapchat",
        "com.twitter.android" to "X (Twitter)",
        "com.reddit.frontpage" to "Reddit",
        "com.pinterest" to "Pinterest",
        "com.zhiliaoapp.musically" to "TikTok",
        "in.mohalla.sharechat" to "ShareChat",
        "in.mohalla.video" to "Moj"
    )

    /** Used by website blocking in Step 5. */
    val sites = setOf(
        "instagram.com", "facebook.com", "fb.com", "twitter.com", "x.com", "snapchat.com",
        "reddit.com", "pinterest.com", "tiktok.com", "sharechat.com", "threads.net"
    )

    const val DAILY_BUDGET_MIN = 20
}

object BlockStore {
    private const val PREF = "block_cfg"

    fun load(ctx: Context): BlockConfig {
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return BlockConfig(
            blockedApps = (p.getStringSet("apps", null) ?: BlockDefaults.apps.keys).toSet(),
            blockedSites = (p.getStringSet("sites", null) ?: BlockDefaults.sites).toSet(),
            dailyBudgetMin = p.getInt("budgetMin", BlockDefaults.DAILY_BUDGET_MIN),
            tamperLock = p.getBoolean("tamperLock", false),
            version = p.getInt("version", 0)
        )
    }

    /** Only the (future) desktop sync should call this. There is no phone screen that does. */
    fun save(ctx: Context, cfg: BlockConfig) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putStringSet("apps", cfg.blockedApps)
            .putStringSet("sites", cfg.blockedSites)
            .putInt("budgetMin", cfg.dailyBudgetMin)
            .putBoolean("tamperLock", cfg.tamperLock)
            .putInt("version", cfg.version)
            .apply()
    }

    fun usedMs(ctx: Context): Long {
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        if (p.getString("usedDate", "") != LocalDate.now().toString()) return 0L
        return p.getLong("usedMs", 0L)
    }

    @Synchronized
    fun addUsed(ctx: Context, ms: Long) {
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val today = LocalDate.now().toString()
        val base = if (p.getString("usedDate", "") == today) p.getLong("usedMs", 0L) else 0L
        p.edit().putString("usedDate", today).putLong("usedMs", base + ms).apply()
    }
}
