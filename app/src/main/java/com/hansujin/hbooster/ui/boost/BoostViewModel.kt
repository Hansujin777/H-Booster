package com.hansujin.hbooster.ui.boost

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hansujin.hbooster.HBoosterApp
import com.hansujin.hbooster.R
import com.hansujin.hbooster.boost.BoostAndPlay
import com.hansujin.hbooster.boost.BoostOutcome
import com.hansujin.hbooster.domain.ForceStopResult
import com.hansujin.hbooster.domain.RecentApp
import com.hansujin.hbooster.domain.ShizukuStatus
import com.hansujin.hbooster.util.hasDndAccess
import com.hansujin.hbooster.util.hasUsageAccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BoostUiState(
    val loadingApps: Boolean = true,
    val apps: List<RecentApp> = emptyList(),
    /** Checked packages that are in [apps]. */
    val selected: Set<String> = emptySet(),
    val usageAccess: Boolean = false,
    val dndAccess: Boolean = false,
    val focusMode: Boolean = false,
    val dndOn: Boolean = false,
    val shizukuReady: Boolean = false,
    val busy: Boolean = false,
    val lastResult: ForceStopResult? = null,
    val messageRes: Int? = null,
)

private data class Local(
    val loadingApps: Boolean = true,
    val apps: List<RecentApp> = emptyList(),
    val usageAccess: Boolean = false,
    val dndAccess: Boolean = false,
    val busy: Boolean = false,
    val lastResult: ForceStopResult? = null,
    val messageRes: Int? = null,
)

/** Shared by the dashboard card and the Boost screen (same activity-scoped instance). */
class BoostViewModel(private val app: HBoosterApp) : ViewModel() {

    private val c = app.container
    private val local = MutableStateFlow(Local())

    val state: StateFlow<BoostUiState> = combine(
        local,
        c.settings.boostSelected,
        c.settings.focusMode,
        c.settings.dndPrevious,
        c.shizukuManager.status,
    ) { l, selected, focus, dndPrevious, shizuku ->
        BoostUiState(
            loadingApps = l.loadingApps,
            apps = l.apps,
            selected = l.apps.map { it.packageName }.filter { it in selected }.toSet(),
            usageAccess = l.usageAccess,
            dndAccess = l.dndAccess,
            focusMode = focus,
            dndOn = dndPrevious != null,
            shizukuReady = shizuku is ShizukuStatus.Ready,
            busy = l.busy,
            lastResult = l.lastResult,
            messageRes = l.messageRes,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(1_000), BoostUiState())

    /** Call on resume: permissions are granted in Settings, and the recent list goes stale. */
    fun refresh() {
        val usage = hasUsageAccess(app)
        local.update { it.copy(usageAccess = usage, dndAccess = hasDndAccess(app)) }
        c.shizukuManager.refresh()
        if (!usage) {
            local.update { it.copy(loadingApps = false, apps = emptyList()) }
            return
        }
        viewModelScope.launch {
            val apps = try {
                c.recentAppsRepository.recentApps()
            } catch (e: Exception) {
                c.eventLog.add("Daftar aplikasi gagal dibaca: ${e.message}")
                emptyList()
            }
            local.update { it.copy(loadingApps = false, apps = apps) }
        }
    }

    fun toggle(pkg: String, checked: Boolean) {
        viewModelScope.launch {
            val current = c.settings.boostSelected.first()
            c.settings.setBoostSelected(if (checked) current + pkg else current - pkg)
        }
    }

    fun setFocusMode(enabled: Boolean) {
        viewModelScope.launch {
            c.settings.setFocusMode(enabled)
            c.eventLog.add("Mode fokus ${if (enabled) "DINYALAKAN" else "DIMATIKAN"}")
            if (!enabled) c.focusController.restore("mode fokus dimatikan")
        }
    }

    fun forceStopSelected() {
        val targets = state.value.selected
        if (targets.isEmpty() || local.value.busy) return
        viewModelScope.launch {
            local.update { it.copy(busy = true, messageRes = null) }
            val result = c.appKiller.forceStop(targets)
            local.update { it.copy(busy = false, lastResult = result) }
        }
    }

    fun boostAndPlay() {
        if (local.value.busy) return
        viewModelScope.launch {
            local.update { it.copy(busy = true, messageRes = null) }
            when (val outcome = BoostAndPlay.run(app, c)) {
                is BoostOutcome.Blocked -> local.update { it.copy(busy = false, messageRes = outcome.reason) }
                is BoostOutcome.Started -> local.update {
                    it.copy(busy = false, lastResult = outcome.forceStop ?: it.lastResult, messageRes = R.string.bp_started)
                }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                BoostViewModel(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HBoosterApp)
            }
        }
    }
}
