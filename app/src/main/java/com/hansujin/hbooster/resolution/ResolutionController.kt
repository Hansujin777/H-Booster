package com.hansujin.hbooster.resolution

import android.content.Context
import com.hansujin.hbooster.data.SettingsStore
import com.hansujin.hbooster.domain.TargetResolution
import com.hansujin.hbooster.shell.ShizukuManager
import com.hansujin.hbooster.util.EventLog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Removes both overrides; equals the physical defaults recorded in PROGRESS.md. */
const val RESTORE_CMD = "wm size reset; wm density reset"

/**
 * Applies and restores display overrides (Jalur B). Every apply is preceded by arming the
 * watchdog in the shell process and by saving the "lowered" flag, so there is always a way back.
 */
class ResolutionController(
    context: Context,
    private val shizuku: ShizukuManager,
    private val settings: SettingsStore,
    private val log: EventLog,
) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()

    suspend fun apply(target: TargetResolution): Boolean = mutex.withLock {
        if (!shizuku.armRestore(RESTORE_CMD)) {
            log.add("APPLY dibatalkan: watchdog Shizuku tidak bisa dipasang")
            return false
        }
        settings.setLowered(target)
        val r = shizuku.exec("wm size ${target.width}x${target.height} && wm density ${target.densityDpi}")
        if (!r.isSuccess) {
            log.add("APPLY ${target.percent}% GAGAL (exit ${r.exitCode}): ${r.stderr.trim()}")
            restoreLocked("apply gagal")
            return false
        }
        log.add("APPLY ${target.percent}% -> ${target.width}x${target.height} ${target.densityDpi}dpi | ${readActual()}")
        true
    }

    /** Idempotent: safe to call when nothing is lowered. */
    suspend fun restore(reason: String): Boolean = mutex.withLock { restoreLocked(reason) }

    /**
     * Called when Shizuku becomes ready. If the flag is still set: re-arm the watchdog when the
     * watcher service owns the lowered state, otherwise restore (boot, crash, Shizuku restart).
     */
    suspend fun recoverIfNeeded(serviceRunning: Boolean) = mutex.withLock {
        if (settings.lowered.first() == null) return@withLock
        if (serviceRunning) {
            val armed = shizuku.armRestore(RESTORE_CMD)
            log.add("PEMULIHAN: service berjalan, watchdog dipasang ulang (ok=$armed)")
        } else {
            restoreLocked("pemulihan: flag 'sedang diturunkan' masih tersimpan")
        }
    }

    /** For the crash handler and shutdown: synchronous, uses the existing connection only. */
    fun restoreBlocking(reason: String): Boolean {
        val r = shizuku.execBlocking(RESTORE_CMD, timeoutMs = 2_000)
        log.add("RESTORE ($reason, blocking) ${if (r?.isSuccess == true) "OK" else "GAGAL: ${r?.stderr?.trim() ?: "tidak ada koneksi"}"}")
        return r?.isSuccess == true
    }

    private suspend fun restoreLocked(reason: String): Boolean {
        val r = shizuku.exec(RESTORE_CMD)
        return if (r.isSuccess) {
            settings.clearLowered()
            shizuku.disarmRestore()
            Notifications.cancelAlert(appContext)
            log.add("RESTORE ($reason) OK | ${readActual()}")
            true
        } else {
            log.add("RESTORE ($reason) GAGAL (exit ${r.exitCode}): ${r.stderr.trim()}")
            false
        }
    }

    private suspend fun readActual(): String =
        shizuku.exec("wm size; wm density").stdout.lines().map { it.trim() }.filter { it.isNotEmpty() }
            .joinToString(" / ")
}
