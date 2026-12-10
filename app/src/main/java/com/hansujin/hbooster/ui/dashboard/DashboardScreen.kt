package com.hansujin.hbooster.ui.dashboard

import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hansujin.hbooster.R
import com.hansujin.hbooster.domain.BatteryInfo
import com.hansujin.hbooster.domain.DisplayInfo
import com.hansujin.hbooster.domain.GameAppInfo
import com.hansujin.hbooster.domain.RamInfo
import com.hansujin.hbooster.domain.ThermalInfo
import com.hansujin.hbooster.domain.ThermalLevel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.hansujin.hbooster.ui.boost.BoostAndPlayButton
import com.hansujin.hbooster.ui.boost.BoostUiState
import com.hansujin.hbooster.ui.boost.BoostViewModel
import com.hansujin.hbooster.ui.boost.ResultBlock
import com.hansujin.hbooster.util.ID_LOCALE
import com.hansujin.hbooster.util.formatBytes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onOpenDebug: () -> Unit,
    onOpenResolution: () -> Unit,
    onOpenBoost: () -> Unit,
    onOpenGuide: () -> Unit,
    viewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory),
    boostViewModel: BoostViewModel = viewModel(factory = BoostViewModel.Factory),
) {
    val boost by boostViewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        boostViewModel.refresh()
        onPauseOrDispose { }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()
    val resolution by viewModel.resolutionSummary.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.app_name),
                        // Hidden debug screen: tap the title 5 times within 3 seconds.
                        modifier = Modifier.pointerInput(Unit) {
                            var count = 0
                            var firstTapAt = 0L
                            detectTapGestures {
                                val now = SystemClock.elapsedRealtime()
                                if (now - firstTapAt > 3_000) {
                                    firstTapAt = now
                                    count = 0
                                }
                                count++
                                if (count >= 5) {
                                    count = 0
                                    onOpenDebug()
                                }
                            }
                        },
                    )
                },
                actions = { TextButton(onClick = onOpenGuide) { Text(stringResource(R.string.open_guide)) } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShizukuCard(shizukuStatus, viewModel::requestShizukuPermission)
            BoostCard(boost, boostViewModel::boostAndPlay, onOpenBoost)
            ResolutionSummaryCard(resolution, onOpenResolution)
            DisplayCard(state.display)
            RamCard(state.ram)
            ThermalCard(state.battery, state.thermal)
            GameCard(state.game)
        }
    }
}

@Composable
private fun InfoCard(@StringRes title: Int, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun InfoRow(@StringRes label: Int, value: String, valueColor: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(label),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.bodyLarge, color = valueColor)
    }
}

@Composable
private fun Note(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)
}

@Composable
private fun Loading() = Note(stringResource(R.string.loading))

@Composable
private fun DisplayCard(info: DisplayInfo?) = InfoCard(R.string.card_display) {
    if (info == null) return@InfoCard Loading()
    InfoRow(
        R.string.display_default_resolution,
        stringResource(R.string.resolution_value, info.defaultWidth, info.defaultHeight),
    )
    InfoRow(R.string.display_default_density, stringResource(R.string.density_value, info.defaultDensityDpi))
    InfoRow(
        R.string.display_current_resolution,
        stringResource(R.string.resolution_value, info.currentWidth, info.currentHeight),
    )
    InfoRow(R.string.display_current_density, stringResource(R.string.density_value, info.currentDensityDpi))
    if (info.isOverridden) {
        Note(stringResource(R.string.display_override_warning), MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun RamCard(info: RamInfo?) = InfoCard(R.string.card_ram) {
    if (info == null) return@InfoCard Loading()
    LinearProgressIndicator(progress = { info.usedFraction }, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(4.dp))
    InfoRow(R.string.ram_total, formatBytes(info.totalBytes))
    InfoRow(R.string.ram_used, "${formatBytes(info.usedBytes)} (${(info.usedFraction * 100).toInt()}%)")
    InfoRow(R.string.ram_available, formatBytes(info.availableBytes))
    if (info.lowMemory) Note(stringResource(R.string.ram_low_memory), MaterialTheme.colorScheme.error)
    Note(stringResource(R.string.ram_note))
}

@Composable
private fun ThermalCard(battery: BatteryInfo?, thermal: ThermalInfo?) = InfoCard(R.string.card_thermal) {
    val temp = when {
        battery == null -> stringResource(R.string.loading)
        battery.temperatureCelsius == null -> stringResource(R.string.not_available)
        else -> stringResource(
            R.string.temperature_value,
            String.format(ID_LOCALE, "%.1f", battery.temperatureCelsius),
        )
    }
    InfoRow(R.string.battery_temperature, temp)
    if (thermal == null) {
        InfoRow(R.string.thermal_status, stringResource(R.string.loading))
    } else {
        val (label, color) = when (thermal.level) {
            ThermalLevel.NORMAL -> R.string.thermal_normal to Color(0xFF81C784)
            ThermalLevel.WARM -> R.string.thermal_warm to Color(0xFFFFD54F)
            ThermalLevel.HOT -> R.string.thermal_hot to Color(0xFFFF8A65)
            ThermalLevel.CRITICAL -> R.string.thermal_critical to Color(0xFFE57373)
        }
        InfoRow(R.string.thermal_status, stringResource(label), color)
        Note(stringResource(R.string.thermal_raw, thermal.rawName))
    }
}

@Composable
private fun GameCard(info: GameAppInfo?) = InfoCard(R.string.card_game) {
    when (info) {
        null -> Loading()
        GameAppInfo.NotInstalled ->
            InfoRow(R.string.game_status, stringResource(R.string.game_not_installed), MaterialTheme.colorScheme.error)
        is GameAppInfo.Installed -> {
            InfoRow(R.string.game_status, stringResource(R.string.game_installed))
            InfoRow(
                R.string.game_version,
                stringResource(R.string.game_version_value, info.versionName ?: "?", info.versionCode),
            )
        }
    }
}


@Composable
private fun ResolutionSummaryCard(summary: ResolutionSummary, onOpen: () -> Unit) = InfoCard(R.string.card_resolution) {
    InfoRow(R.string.resolution_preset, stringResource(R.string.percent_value, summary.presetPercent))
    InfoRow(
        R.string.resolution_auto_mode,
        stringResource(if (summary.autoMode) R.string.on else R.string.off),
    )
    val lowered = summary.lowered
    InfoRow(
        R.string.resolution_state,
        if (lowered == null) {
            stringResource(R.string.state_normal)
        } else {
            stringResource(R.string.state_lowered, lowered.width, lowered.height, lowered.densityDpi)
        },
        if (lowered == null) Color(0xFF81C784) else Color(0xFFFFD54F),
    )
    Button(onClick = onOpen) { Text(stringResource(R.string.open_resolution)) }
}

@Composable
private fun BoostCard(state: BoostUiState, onBoostAndPlay: () -> Unit, onOpen: () -> Unit) = InfoCard(R.string.card_boost) {
    InfoRow(R.string.boost_selected_count, state.selected.size.toString())
    InfoRow(R.string.focus_mode, stringResource(if (state.focusMode) R.string.on else R.string.off))
    BoostAndPlayButton(state, onBoostAndPlay)
    state.lastResult?.let { ResultBlock(it) }
    OutlinedButton(onClick = onOpen) { Text(stringResource(R.string.open_boost)) }
}
