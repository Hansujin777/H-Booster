package com.hansujin.hbooster.resolution

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hansujin.hbooster.HBoosterApp
import com.hansujin.hbooster.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * After boot: if the "lowered" flag is still saved (e.g. the phone lost power), try to restore.
 * Shizuku via Wireless debugging is normally not running yet, so we also show a notification;
 * HBoosterApp restores automatically as soon as Shizuku becomes ready.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val c = (context.applicationContext as HBoosterApp).container
        val pending = goAsync()
        c.appScope.launch {
            try {
                // DND survives a reboot; restoring it does not need Shizuku.
                c.focusController.restore("setelah boot")
                val lowered = c.settings.lowered.first()
                c.eventLog.add("BOOT selesai, flag sedang diturunkan=${lowered != null}")
                if (lowered != null) {
                    val restored = c.shizukuManager.awaitReady(timeoutMs = 5_000) &&
                        c.resolutionController.restore("setelah boot")
                    if (!restored) {
                        Notifications.showAlert(
                            context,
                            context.getString(R.string.alert_boot_title),
                            context.getString(R.string.alert_boot_text),
                        )
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
