package com.hansujin.hbooster

import android.app.Application
import com.hansujin.hbooster.boost.AppKiller
import com.hansujin.hbooster.data.DeviceInfoRepository
import com.hansujin.hbooster.data.RecentAppsRepository
import com.hansujin.hbooster.data.SettingsStore
import com.hansujin.hbooster.domain.DefaultDisplay
import com.hansujin.hbooster.domain.ShizukuStatus
import com.hansujin.hbooster.focus.FocusModeController
import com.hansujin.hbooster.resolution.GameWatcherService
import com.hansujin.hbooster.resolution.Notifications
import com.hansujin.hbooster.resolution.ResolutionController
import com.hansujin.hbooster.shell.ShizukuManager
import com.hansujin.hbooster.util.EventLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Simple manual dependency container. */
class AppContainer(app: Application) {
    /** Lives as long as the process; for work that must outlive a screen, tile or service. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val eventLog = EventLog(app)
    val deviceInfoRepository = DeviceInfoRepository(app)
    val shizukuManager = ShizukuManager(app)
    val settings = SettingsStore(app)
    val resolutionController = ResolutionController(app, shizukuManager, settings, eventLog)
    val focusController = FocusModeController(app, settings, eventLog)
    val recentAppsRepository = RecentAppsRepository(app)
    val appKiller = AppKiller(app, shizukuManager, recentAppsRepository, eventLog)
}

class HBoosterApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannels(this)
        installCrashHandler()
        saveDefaultDisplayOnce()
        watchShizukuForRecovery()
        recoverFocusMode()
    }

    /** A fresh process has no watcher yet: DND left on by a killed process goes back. */
    private fun recoverFocusMode() {
        container.appScope.launch {
            if (!GameWatcherService.running.value) container.focusController.restore("pemulihan saat aplikasi dimulai")
        }
    }

    /** On a crash, restore the display before the process dies (the watchdog is the backup). */
    private fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                container.eventLog.add("CRASH: ${error.javaClass.simpleName}: ${error.message}")
                container.resolutionController.restoreBlocking("aplikasi crash")
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun saveDefaultDisplayOnce() {
        container.appScope.launch {
            val info = container.deviceInfoRepository.currentDisplayInfo() ?: return@launch
            val d = DefaultDisplay(info.defaultWidth, info.defaultHeight, info.defaultDensityDpi)
            if (container.settings.saveDefaultsIfMissing(d)) {
                container.eventLog.add("Nilai bawaan disimpan: ${d.width}x${d.height} ${d.densityDpi}dpi")
            }
        }
    }

    /**
     * When Shizuku becomes ready (app start, Shizuku started after boot, Shizuku restarted):
     * recover a lowered display. When it is lost while lowered: warn the user.
     */
    private fun watchShizukuForRecovery() {
        container.appScope.launch {
            var wasReady = false
            container.shizukuManager.status.collect { status ->
                val ready = status is ShizukuStatus.Ready
                if (ready && !wasReady) {
                    container.resolutionController.recoverIfNeeded(GameWatcherService.running.value)
                }
                if (!ready && wasReady && container.settings.lowered.first() != null) {
                    container.eventLog.add("PERINGATAN: Shizuku hilang saat resolusi diturunkan ($status)")
                    Notifications.showAlert(
                        this@HBoosterApp,
                        getString(R.string.alert_shizuku_lost_title),
                        getString(R.string.alert_shizuku_lost_text),
                    )
                }
                wasReady = ready
            }
        }
    }
}
