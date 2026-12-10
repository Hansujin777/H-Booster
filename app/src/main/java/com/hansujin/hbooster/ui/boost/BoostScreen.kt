package com.hansujin.hbooster.ui.boost

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.hansujin.hbooster.domain.ForceStopResult
import com.hansujin.hbooster.domain.RecentApp
import com.hansujin.hbooster.util.formatBytes
import com.hansujin.hbooster.util.formatSignedBytes

private val OK_COLOR = Color(0xFF81C784)
private val WARN_COLOR = Color(0xFFFFD54F)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoostScreen(
    onBack: () -> Unit,
    viewModel: BoostViewModel = viewModel(factory = BoostViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.boost_title)) },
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
            // ---- Background apps ----
            Section(R.string.section_recent_apps) {
                Caption(stringResource(R.string.recent_apps_desc))
                Caption(stringResource(R.string.force_stop_warning), WARN_COLOR)
                when {
                    !state.usageAccess -> {
                        Caption(stringResource(R.string.recent_apps_need_usage), WARN_COLOR)
                        OutlinedButton(onClick = { openSettings(context, Settings.ACTION_USAGE_ACCESS_SETTINGS) }) {
                            Text(stringResource(R.string.open_settings))
                        }
                    }
                    state.loadingApps -> Caption(stringResource(R.string.loading))
                    state.apps.isEmpty() -> Caption(stringResource(R.string.recent_apps_empty))
                    else -> state.apps.forEach { app ->
                        AppRow(app, app.packageName in state.selected) { viewModel.toggle(app.packageName, it) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = viewModel::forceStopSelected,
                        enabled = !state.busy && state.shizukuReady && state.selected.isNotEmpty(),
                    ) { Text(stringResource(R.string.force_stop_selected, state.selected.size)) }
                    TextButton(onClick = viewModel::refresh, enabled = !state.busy) {
                        Text(stringResource(R.string.refresh))
                    }
                }
                if (!state.shizukuReady) Caption(stringResource(R.string.bp_need_shizuku), WARN_COLOR)
                state.lastResult?.let { ResultBlock(it) }
            }

            // ---- Focus mode ----
            Section(R.string.section_focus) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.focus_mode), Modifier.weight(1f))
                    Switch(
                        checked = state.focusMode,
                        enabled = state.focusMode || state.dndAccess,
                        onCheckedChange = viewModel::setFocusMode,
                    )
                }
                Caption(stringResource(R.string.focus_desc))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.perm_dnd), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            stringResource(if (state.dndAccess) R.string.granted else R.string.not_granted),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.dndAccess) OK_COLOR else WARN_COLOR,
                        )
                    }
                    if (!state.dndAccess) {
                        OutlinedButton(onClick = { openSettings(context, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) }) {
                            Text(stringResource(R.string.open_settings))
                        }
                    }
                }
                StatusRow(
                    R.string.dnd_state,
                    stringResource(if (state.dndOn) R.string.dnd_on_by_us else R.string.dnd_off_by_us),
                    if (state.dndOn) WARN_COLOR else Color.Unspecified,
                )
            }

            // ---- Boost & Play ----
            BoostAndPlayButton(state, viewModel::boostAndPlay)
            Caption(stringResource(R.string.bp_desc))
        }
    }
}

/** Also used by the dashboard card. */
@Composable
fun BoostAndPlayButton(state: BoostUiState, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(if (state.busy) R.string.working else R.string.boost_and_play))
    }
    state.messageRes?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun AppRow(app: RecentApp, checked: Boolean, onChange: (Boolean) -> Unit) {
    val minutes = ((System.currentTimeMillis() - app.lastUsedMs) / 60_000).coerceAtLeast(0)
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(Modifier.padding(start = 8.dp)) {
            Text(app.label, style = MaterialTheme.typography.bodyLarge)
            Caption(
                if (minutes < 1) {
                    stringResource(R.string.used_just_now)
                } else {
                    stringResource(R.string.used_minutes_ago, minutes)
                },
            )
        }
    }
}

@Composable
fun ResultBlock(r: ForceStopResult) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.force_stop_result, r.stopped.size, r.failed.size, r.skipped.size),
                style = MaterialTheme.typography.bodyMedium,
            )
            StatusRow(R.string.ram_before, formatBytes(r.availBeforeBytes))
            StatusRow(R.string.ram_after, formatBytes(r.availAfterBytes))
            StatusRow(R.string.ram_delta, formatSignedBytes(r.deltaBytes))
            Caption(stringResource(R.string.ram_delta_note))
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

private fun openSettings(context: Context, action: String) {
    try {
        context.startActivity(Intent(action, Uri.parse("package:${context.packageName}")))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(action))
    }
}
