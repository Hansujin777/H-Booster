package com.hansujin.hbooster.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.view.inputmethod.InputMethodManager
import com.hansujin.hbooster.domain.PUBG_FLASH_PACKAGE
import com.hansujin.hbooster.domain.RecentApp
import com.hansujin.hbooster.domain.SHIZUKU_PACKAGE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * User apps that were in front recently (UsageStatsManager). Only apps with a launcher icon are
 * visible to us (manifest <queries>), which is exactly the set worth listing.
 */
class RecentAppsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val pm = appContext.packageManager

    suspend fun recentApps(windowMs: Long = 60 * 60 * 1000L): List<RecentApp> = withContext(Dispatchers.IO) {
        val usm = appContext.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val lastUsed = HashMap<String, Long>()
        val events = usm.queryEvents(now - windowMs, now)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                event.eventType == UsageEvents.Event.ACTIVITY_PAUSED
            ) {
                lastUsed[event.packageName] = event.timeStamp
            }
        }
        val excluded = excludedPackages()
        lastUsed.mapNotNull { (pkg, time) ->
            if (!isStoppableUserApp(pkg, excluded)) return@mapNotNull null
            val info = pm.getApplicationInfo(pkg, 0)
            RecentApp(pkg, pm.getApplicationLabel(info).toString(), time)
        }.sortedByDescending { it.lastUsedMs }
    }

    /**
     * Never listed and never force-stopped: this app, the game, Shizuku, launchers and keyboards.
     * System apps are excluded separately in [isStoppableUserApp].
     */
    fun excludedPackages(): Set<String> {
        val set = mutableSetOf(appContext.packageName, PUBG_FLASH_PACKAGE, SHIZUKU_PACKAGE)
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        pm.queryIntentActivities(home, PackageManager.MATCH_ALL).forEach { set += it.activityInfo.packageName }
        appContext.getSystemService(InputMethodManager::class.java)?.inputMethodList?.forEach { set += it.packageName }
        return set
    }

    /** Visible, launchable, non-system and not excluded. */
    fun isStoppableUserApp(pkg: String, excluded: Set<String> = excludedPackages()): Boolean {
        if (pkg in excluded) return false
        val info = try {
            pm.getApplicationInfo(pkg, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return false
        }
        if (info.flags and ApplicationInfo.FLAG_SYSTEM != 0) return false
        return pm.getLaunchIntentForPackage(pkg) != null
    }
}
