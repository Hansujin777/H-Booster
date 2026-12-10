package com.hansujin.hbooster.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hansujin.hbooster.HBoosterApp
import com.hansujin.hbooster.data.DeviceInfoRepository
import com.hansujin.hbooster.data.SettingsStore
import com.hansujin.hbooster.domain.BatteryInfo
import com.hansujin.hbooster.domain.DisplayInfo
import com.hansujin.hbooster.domain.GameAppInfo
import com.hansujin.hbooster.domain.RamInfo
import com.hansujin.hbooster.domain.ShizukuStatus
import com.hansujin.hbooster.domain.TargetResolution
import com.hansujin.hbooster.domain.ThermalInfo
import com.hansujin.hbooster.shell.ShizukuManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** Null means "not loaded yet". */
data class DashboardUiState(
    val display: DisplayInfo? = null,
    val ram: RamInfo? = null,
    val battery: BatteryInfo? = null,
    val thermal: ThermalInfo? = null,
    val game: GameAppInfo? = null,
)

data class ResolutionSummary(
    val presetPercent: Int = 100,
    val autoMode: Boolean = false,
    val lowered: TargetResolution? = null,
)

class DashboardViewModel(
    repo: DeviceInfoRepository,
    private val shizuku: ShizukuManager,
    settings: SettingsStore,
) : ViewModel() {

    val shizukuStatus: StateFlow<ShizukuStatus> = shizuku.status

    val resolutionSummary: StateFlow<ResolutionSummary> = combine(
        settings.presetPercent,
        settings.autoMode,
        settings.lowered,
    ) { percent, auto, lowered -> ResolutionSummary(percent, auto, lowered) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(1_000), ResolutionSummary())

    fun requestShizukuPermission() = shizuku.requestPermission()

    val uiState: StateFlow<DashboardUiState> = combine(
        repo.displayInfo().nullable(),
        repo.ramInfo().nullable(),
        repo.batteryInfo().nullable(),
        repo.thermalInfo().nullable(),
        repo.gameAppInfo().nullable(),
    ) { display, ram, battery, thermal, game ->
        DashboardUiState(display, ram, battery, thermal, game)
    }.stateIn(
        scope = viewModelScope,
        // Stop polling shortly after the screen is no longer visible.
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 1_000),
        initialValue = DashboardUiState(),
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HBoosterApp
                DashboardViewModel(app.container.deviceInfoRepository, app.container.shizukuManager, app.container.settings)
            }
        }
    }
}

private fun <T : Any> Flow<T>.nullable(): Flow<T?> = onStart<T?> { emit(null) }
