package com.hansujin.hbooster.boost

import android.app.ActivityManager
import android.content.Context
import com.hansujin.hbooster.data.RecentAppsRepository
import com.hansujin.hbooster.domain.ForceStopResult
import com.hansujin.hbooster.shell.ShizukuManager
import com.hansujin.hbooster.util.EventLog
import com.hansujin.hbooster.util.formatBytes
import com.hansujin.hbooster.util.formatSignedBytes
import kotlinx.coroutines.delay

/** Strict package-name shape; anything else never reaches the shell. */
private val PACKAGE_NAME = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

private const val SETTLE_MS = 2_000L

/** Force-stops user apps with `am force-stop` via Shizuku and measures available RAM as-is. */
class AppKiller(
    context: Context,
    private val shizuku: ShizukuManager,
    private val recentApps: RecentAppsRepository,
    private val log: EventLog,
) {
    private val am = context.applicationContext.getSystemService(ActivityManager::class.java)

    suspend fun forceStop(packages: Collection<String>): ForceStopResult {
        val excluded = recentApps.excludedPackages()
        val before = availableRam()
        val stopped = mutableListOf<String>()
        val failed = mutableListOf<String>()
        val skipped = mutableListOf<String>()
        for (pkg in packages) {
            if (!PACKAGE_NAME.matches(pkg) || !recentApps.isStoppableUserApp(pkg, excluded)) {
                skipped += pkg
                continue
            }
            val r = shizuku.exec("am force-stop $pkg")
            if (r.isSuccess) stopped += pkg else failed += pkg
        }
        if (stopped.isNotEmpty()) delay(SETTLE_MS)
        val after = availableRam()
        val result = ForceStopResult(stopped, failed, skipped, before, after)
        log.add(
            "FORCE-STOP ${stopped.size} ok, ${failed.size} gagal, ${skipped.size} dilewati" +
                " | RAM tersedia ${formatBytes(before)} -> ${formatBytes(after)} (${formatSignedBytes(result.deltaBytes)})" +
                if (failed.isNotEmpty()) " | gagal: ${failed.joinToString()}" else "",
        )
        return result
    }

    private fun availableRam(): Long = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
}
