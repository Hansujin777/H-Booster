package com.hansujin.hbooster.resolution

import android.content.Context
import com.hansujin.hbooster.AppContainer

object ResolutionActions {
    /**
     * Reset button, Quick Settings Tile and notification action: turn auto mode off, stop the
     * watcher, and restore the default resolution, density and Do Not Disturb.
     */
    suspend fun emergencyReset(context: Context, c: AppContainer, source: String): Boolean {
        c.eventLog.add("RESET diminta dari $source")
        c.settings.setAutoMode(false)
        GameWatcherService.stop(context)
        // DND goes through NotificationManager and does not need Shizuku.
        c.focusController.restore(source)
        if (!c.shizukuManager.awaitReady(timeoutMs = 5_000)) {
            c.eventLog.add("RESET gagal: Shizuku belum siap (${c.shizukuManager.status.value})")
            return false
        }
        return c.resolutionController.restore(source)
    }
}
