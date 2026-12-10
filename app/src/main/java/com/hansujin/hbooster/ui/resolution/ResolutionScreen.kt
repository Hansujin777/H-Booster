package com.hansujin.hbooster.ui.resolution

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hansujin.hbooster.R
import com.hansujin.hbooster.domain.PRESET_PERCENTS
import com.hansujin.hbooster.domain.scaled

private val OK_COLOR = Color(0xFF81C784)
private val WARN_COLOR = Color(0xFFFFD54F)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResolutionScreen(
    onBack: () -> Unit,
    viewModel: ResolutionViewModel = viewModel(factory = ResolutionViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshPermissions()
    }
    LifecycleResumeEffect(Unit) {
        viewModel.refreshPermissions()
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.resolution_title)) },
                navigationIcon = { TextButton(onClick = onBack) { Text(stringResource(R.string.debug_back)) } },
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
            // ---- Path ----
            Section(R.string.section_path) {
                ChoiceRow(selected = false, enabled = false, onClick = {}) {
                    Text(stringResource(R.string.path_a))
                    Caption(stringResource(R.string.path_a_disabled))
                }
                ChoiceRow(selected = true, enabled = true, onClick = {}) {
                    Text(stringResource(R.string.path_b))
                    Caption(stringResource(R.string.path_b_desc))
                }
            }

            // ---- Presets ----
            Section(R.string.section_preset) {
                val defaults = state.defaults
                if (defaults == null) {
                    Caption(stringResource(R.string.loading))
                } else {
                    PRESET_PERCENTS.forEach { percent ->
                        val t = defaults.scaled(percent)
                        ChoiceRow(
                            selected = state.presetPercent == percent,
                            enabled = !state.busy,
                            onClick = { viewModel.selectPreset(percent) },
                        ) {
                            Text(
                                if (percent == 100) {
                                    stringResource(R.string.preset_default)
                                } else {
                                    stringResource(R.string.preset_row, percent, t.width, t.height, t.densityDpi)
                                },
                            )
                        }
                    }
                    Caption(stringResource(R.string.defaults_saved, defaults.width, defaults.height, defaults.densityDpi))
                }
            }

            // ---- Permissions ----
            Section(R.string.section_permissions) {
                PermissionRow(R.string.perm_usage, state.usageAccess, R.string.open_settings) {
                    openUsageAccessSettings(context)
                }
                Caption(stringResource(R.string.perm_usage_desc))
                PermissionRow(R.string.perm_notifications, state.notificationsAllowed, R.string.allow) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                Caption(stringResource(R.string.perm_notifications_desc))
                StatusRow(
                    R.string.perm_shizuku,
                    stringResource(if (state.shizukuReady) R.string.shizuku_ready else R.string.shizuku_not_running),
                    if (state.shizukuReady) OK_COLOR else WARN_COLOR,
                )
            }

            // ---- Auto mode ----
            Section(R.string.section_auto) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.resolution_auto_mode), Modifier.weight(1f))
                    Switch(
                        checked = state.autoMode,
                        // Turning off is always allowed; turning on needs permissions.
                        enabled = !state.busy && (state.autoMode || state.canEnableAuto),
                        onCheckedChange = viewModel::setAutoMode,
                    )
                }
                Caption(stringResource(R.string.auto_desc))
                if (!state.canEnableAuto && !state.autoMode) Caption(stringResource(R.string.auto_needs), WARN_COLOR)
                if (state.presetPercent == 100) Caption(stringResource(R.string.auto_preset_100), WARN_COLOR)
                StatusRow(
                    R.string.service_state,
                    stringResource(if (state.serviceRunning) R.string.running else R.string.stopped),
                    if (state.serviceRunning) OK_COLOR else Color.Unspecified,
                )
                StatusRow(
                    R.string.game_front,
                    stringResource(if (state.gameInForeground) R.string.yes else R.string.no),
                )
                val lowered = state.lowered
                StatusRow(
                    R.string.resolution_state,
                    if (lowered == null) {
                        stringResource(R.string.state_normal)
                    } else {
                        stringResource(R.string.state_lowered, lowered.width, lowered.height, lowered.densityDpi)
                    },
                    if (lowered == null) OK_COLOR else WARN_COLOR,
                )
            }

            // ---- Reset ----
            Button(
                onClick = viewModel::resetNow,
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) { Text(stringResource(if (state.busy) R.string.working else R.string.reset_now)) }
            Caption(stringResource(R.string.reset_desc))
            state.messageRes?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun Section(@StringRes title: Int, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ChoiceRow(selected: Boolean, enabled: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Column(Modifier.padding(start = 8.dp)) { content() }
    }
}

@Composable
private fun Caption(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)
}

@Composable
private fun StatusRow(@StringRes label: Int, value: String, color: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(label),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.bodyLarge, color = color)
    }
}

@Composable
private fun PermissionRow(@StringRes label: Int, granted: Boolean, @StringRes action: Int, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(if (granted) R.string.granted else R.string.not_granted),
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) OK_COLOR else WARN_COLOR,
            )
        }
        if (!granted) OutlinedButton(onClick = onAction) { Text(stringResource(action)) }
    }
}

private fun openUsageAccessSettings(context: Context) {
    val withPackage = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${context.packageName}"))
    try {
        context.startActivity(withPackage)
    } catch (e: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }
}
