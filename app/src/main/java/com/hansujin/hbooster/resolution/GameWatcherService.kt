package com.hansujin.hbooster.resolution

import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.hansujin.hbooster.AppContainer
import com.hansujin.hbooster.HBoosterApp
import com.hansujin.hbooster.R
import com.hansujin.hbooster.domain.PUBG_FLASH_PACKAGE
import com.hansujin.hbooster.domain.ShizukuStatus
import com.hansujin.hbooster.domain.scaled
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val POLL_MS = 1_000L
private const val LEAVE_DEBOUNCE_MS = 2_000L
private const val RETRY_MS = 10_000L

/**
 * Foreground service (Jalur B): polls UsageStatsManager every second. While PUBG Mobile Flash is
 * in front, applies the selected preset; restores once another app has been in front for 2 s.
 * Restores on destroy and on shutdown as well.
 */
class GameWatcherService : Service() {

    companion object {
        const val ACTION_RESET = "com.hansujin.hbooster.action.RESET"

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        private val _gameInForeground = MutableStateFlow(false)
        val gameInForeground: StateFlow<Boolean> = _gameInForeground.asStateFlow()

        /** Until this time (currentTimeMillis) the game counts as "starting": no restore. */
        @Volatile
        var graceUntilMs: Long = 0L

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, GameWatcherService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, GameWatcherService::class.java))
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var c: AppContainer
    private var lastNotificationText: String? = null

    private val shutdownReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            c.eventLog.add("SHUTDOWN terdeteksi")
            c.resolutionController.restoreBlocking("HP dimatikan/restart")
        }
    }

    override fun onCreate() {
        super.onCreate()
        c = (application as HBoosterApp).container
        ServiceCompat.startForeground(
            this,
            Notifications.ID_SERVICE,
            Notifications.serviceNotification(this, getString(R.string.service_text_watching)),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            },
        )
        ContextCompat.registerReceiver(
            this,
            shutdownReceiver,
            IntentFilter(Intent.ACTION_SHUTDOWN),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        _running.value = true
        c.eventLog.add("SERVICE mulai memantau $PUBG_FLASH_PACKAGE")
        scope.launch { watchLoop() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_RESET) {
            c.appScope.launch { ResolutionActions.emergencyReset(applicationContext, c, "notifikasi") }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        _running.value = false
        _gameInForeground.value = false
        try {
            unregisterReceiver(shutdownReceiver)
        } catch (_: Exception) {
        }
        scope.cancel()
        c.eventLog.add("SERVICE berhenti")
        // App scope outlives the service; if the process dies instead, the watchdog restores.
        c.appScope.launch {
            c.focusController.restore("service berhenti")
            c.resolutionController.restore("service berhenti")
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private suspend fun watchLoop() {
        val usm = getSystemService(UsageStatsManager::class.java)
        // Look back far enough to know what is in front right now.
        var lastQuery = System.currentTimeMillis() - 60 * 60 * 1000L
        var foregroundPkg: String? = null
        var lastLoggedPkg: String? = null
        var leftSince: Long? = null
        var nextApplyAt = 0L
        var nextRestoreAt = 0L
        var focusTried = false
        val event = UsageEvents.Event()

        while (currentCoroutineContext().isActive) {
            val now = System.currentTimeMillis()
            try {
                val events = usm.queryEvents(lastQuery, now)
                lastQuery = now
                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) foregroundPkg = event.packageName
                }
            } catch (e: Exception) {
                c.eventLog.add("SERVICE queryEvents gagal: ${e.message}")
            }
            if (foregroundPkg != lastLoggedPkg) {
                c.eventLog.add("Foreground: $foregroundPkg")
                lastLoggedPkg = foregroundPkg
            }

            val gameFront = foregroundPkg == PUBG_FLASH_PACKAGE
            _gameInForeground.value = gameFront
            val lowered = c.settings.lowered.first()

            if (gameFront) {
                leftSince = null
                if (lowered == null && now >= nextApplyAt) {
                    val percent = c.settings.presetPercent.first()
                    val defaults = c.settings.defaults.first()
                    if (percent < 100 && defaults != null) {
                        val ok = c.shizukuManager.status.value is ShizukuStatus.Ready &&
                            c.resolutionController.apply(defaults.scaled(percent))
                        if (!ok) {
                            c.eventLog.add("SERVICE apply belum berhasil, coba lagi dalam ${RETRY_MS / 1000} dtk")
                            nextApplyAt = now + RETRY_MS
                        }
                    }
                }
                // Once per game visit, so a user who turns DND off mid-game is not overridden.
                if (!focusTried && c.settings.focusMode.first()) {
                    focusTried = true
                    c.focusController.enable()
                }
            } else if (now < graceUntilMs) {
                // Boost & Play: the game is still starting.
                leftSince = null
            } else {
                val dndOurs = c.settings.dndPrevious.first() != null
                if ((lowered != null || dndOurs || focusTried) && now >= nextRestoreAt) {
                    val since = leftSince ?: now.also { leftSince = it }
                    if (now - since >= LEAVE_DEBOUNCE_MS) {
                        val reason = "game keluar dari foreground ($foregroundPkg)"
                        focusTried = false
                        c.focusController.restore(reason)
                        val ok = lowered == null || c.resolutionController.restore(reason)
                        leftSince = null
                        if (!ok) nextRestoreAt = now + RETRY_MS
                    }
                }
            }

            updateNotification()
            delay(POLL_MS)
        }
    }

    private suspend fun updateNotification() {
        val lowered = c.settings.lowered.first()
        val base = if (lowered != null) {
            getString(R.string.service_text_lowered, lowered.width, lowered.height, lowered.densityDpi)
        } else {
            getString(R.string.service_text_watching_preset, c.settings.presetPercent.first())
        }
        val text = if (c.settings.dndPrevious.first() != null) base + getString(R.string.service_text_dnd_suffix) else base
        if (text == lastNotificationText) return
        lastNotificationText = text
        getSystemService(NotificationManager::class.java)
            .notify(Notifications.ID_SERVICE, Notifications.serviceNotification(this, text))
    }
}
