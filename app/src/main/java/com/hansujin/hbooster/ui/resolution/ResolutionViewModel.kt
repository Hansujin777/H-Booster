package com.hansujin.hbooster.ui.resolution

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hansujin.hbooster.HBoosterApp
import com.hansujin.hbooster.R
import com.hansujin.hbooster.domain.DefaultDisplay
import com.hansujin.hbooster.domain.ShizukuStatus
import com.hansujin.hbooster.domain.TargetResolution
import com.hansujin.hbooster.resolution.GameWatcherService
import com.hansujin.hbooster.resolution.ResolutionActions
import com.hansujin.hbooster.util.hasNotificationPermission
import com.hansujin.hbooster.util.hasUsageAccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ResolutionUiState(
    val defaults: DefaultDisplay? = null,
    val presetPercent: Int = 100,
    val autoMode: Boolean = false,
    val lowered: TargetResolution? = null,
    val serviceRunning: Boolean = false,
    val gameInForeground: Boolean = false,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NotRunning,
    val usageAccess: Boolean = false,
    val notificationsAllowed: Boolean = false,
    val busy: Boolean = false,
    val messageRes: Int? = null,
) {
    val shizukuReady: Boolean get() = shizukuStatus is ShizukuStatus.Ready
    val canEnableAuto: Boolean get() = usageAccess && shizukuReady
}

private data class Perms(val usage: Boolean, val notifications: Boolean)
private data class Ui(val busy: Boolean = false, val messageRes: Int? = null)

class ResolutionViewModel(private val app: HBoosterApp) : ViewModel() {

    private val c = app.container
    private val perms = MutableStateFlow(readPerms())
    private val ui = MutableStateFlow(Ui())

    private val settingsPart = combine(
        c.settings.defaults,
        c.settings.presetPercent,
        c.settings.autoMode,
        c.settings.lowered,
    ) { defaults, percent, auto, lowered ->
        ResolutionUiState(defaults = defaults, presetPercent = percent, autoMode = auto, lowered = lowered)
    }

    val state: StateFlow<ResolutionUiState> = combine(
        settingsPart,
        GameWatcherService.running,
        GameWatcherService.gameInForeground,
        c.shizukuManager.status,
        combine(perms, ui) { p, u -> p to u },
    ) { s, running, gameFront, shizuku, (p, u) ->
        s.copy(
            serviceRunning = running,
            gameInForeground = gameFront,
            shizukuStatus = shizuku,
            usageAccess = p.usage,
            notificationsAllowed = p.notifications,
            busy = u.busy,
            messageRes = u.messageRes,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(1_000), ResolutionUiState())

    private fun readPerms() = Perms(hasUsageAccess(app), hasNotificationPermission(app))

    /** Call on resume: permissions are granted in other screens. */
    fun refreshPermissions() {
        perms.value = readPerms()
        c.shizukuManager.refresh()
    }

    fun selectPreset(percent: Int) {
        viewModelScope.launch { c.settings.setPreset(percent) }
    }

    fun setAutoMode(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                if (!state.value.canEnableAuto) return@launch
                c.settings.setAutoMode(true)
                c.eventLog.add("Mode otomatis DINYALAKAN")
                GameWatcherService.start(app)
            } else {
                c.settings.setAutoMode(false)
                c.eventLog.add("Mode otomatis DIMATIKAN")
                GameWatcherService.stop(app)
            }
        }
    }

    fun resetNow() {
        viewModelScope.launch {
            ui.value = Ui(busy = true)
            val ok = ResolutionActions.emergencyReset(app, c, "tombol Reset")
            ui.value = Ui(messageRes = if (ok) R.string.reset_done else R.string.reset_failed_shizuku)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ResolutionViewModel(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HBoosterApp)
            }
        }
    }
}
