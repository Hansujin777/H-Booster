package com.hansujin.hbooster.focus

import android.app.NotificationManager
import android.content.Context
import com.hansujin.hbooster.data.SettingsStore
import com.hansujin.hbooster.util.EventLog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The level H-Booster uses: alarms and priority contacts still come through. */
private const val FOCUS_FILTER = NotificationManager.INTERRUPTION_FILTER_PRIORITY

/**
 * Do Not Disturb while playing. The previous filter is saved before DND is turned on, so it can
 * be restored after the game, after a crash or after a reboot. If the user changes DND
 * themselves in the meantime, their choice is left alone.
 */
class FocusModeController(
    context: Context,
    private val settings: SettingsStore,
    private val log: EventLog,
) {
    private val nm = context.applicationContext.getSystemService(NotificationManager::class.java)
    private val mutex = Mutex()

    fun hasAccess(): Boolean = nm.isNotificationPolicyAccessGranted

    /** Idempotent. Returns true when DND is on (by us or already by the user). */
    suspend fun enable(): Boolean = mutex.withLock {
        if (settings.dndPrevious.first() != null) return@withLock true
        if (!hasAccess()) {
            log.add("DND tidak dinyalakan: belum ada izin Akses Jangan Ganggu")
            return@withLock false
        }
        val current = nm.currentInterruptionFilter
        if (current != NotificationManager.INTERRUPTION_FILTER_ALL) {
            log.add("DND sudah aktif dari pengguna (filter $current), tidak diubah")
            return@withLock true
        }
        // Save first: if we die right after, the next start still knows what to restore.
        settings.setDndActive(current)
        nm.setInterruptionFilter(FOCUS_FILTER)
        log.add("DND NYALA (Prioritas) | filter sekarang ${nm.currentInterruptionFilter}")
        true
    }

    /** Idempotent: does nothing when H-Booster did not turn DND on. */
    suspend fun restore(reason: String) = mutex.withLock {
        val previous = settings.dndPrevious.first() ?: return@withLock
        when {
            !hasAccess() -> log.add("DND tidak bisa dikembalikan ($reason): izin dicabut")
            nm.currentInterruptionFilter != FOCUS_FILTER ->
                log.add("DND diubah pengguna (filter ${nm.currentInterruptionFilter}), dibiarkan ($reason)")
            else -> {
                nm.setInterruptionFilter(previous)
                log.add("DND DIKEMBALIKAN ($reason) | filter sekarang ${nm.currentInterruptionFilter}")
            }
        }
        settings.clearDnd()
    }
}
