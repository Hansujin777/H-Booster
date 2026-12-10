package com.hansujin.hbooster.ui.debug

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hansujin.hbooster.R
import com.hansujin.hbooster.domain.ShizukuStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugScreen(
    onBack: () -> Unit,
    viewModel: DebugViewModel = viewModel(factory = DebugViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val status by viewModel.shizukuStatus.collectAsStateWithLifecycle()
    val eventLines by viewModel.eventLines.collectAsStateWithLifecycle()
    val ready = status is ShizukuStatus.Ready

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.debug_title)) },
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(if (ready) R.string.debug_intro else R.string.debug_shizuku_not_ready),
                style = MaterialTheme.typography.bodySmall,
                color = if (ready) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            )
            DEBUG_COMMANDS.forEach { cmd ->
                OutlinedButton(
                    onClick = { viewModel.run(cmd) },
                    enabled = state.running == null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(cmd, fontFamily = FontFamily.Monospace) }
            }

            state.running?.let {
                Text(stringResource(R.string.debug_running) + " $it", style = MaterialTheme.typography.bodyMedium)
            }

            val result = state.lastResult
            if (result != null && state.running == null) {
                Card(Modifier.fillMaxWidth()) {
                    SelectionContainer {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("$ ${state.lastCommand}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.debug_exit_code, result.exitCode, state.lastDurationMs),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (result.isSuccess) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                            )
                            OutputBlock(stringResource(R.string.debug_stdout), result.stdout)
                            OutputBlock(stringResource(R.string.debug_stderr), result.stderr)
                        }
                    }
                }
            }

            Text(
                stringResource(R.string.debug_event_log),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp),
            )
            TextButton(onClick = viewModel::clearLog) { Text(stringResource(R.string.debug_clear_log)) }
            Card(Modifier.fillMaxWidth()) {
                SelectionContainer {
                    Text(
                        eventLines.joinToString("\n").ifEmpty { stringResource(R.string.debug_empty) },
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun OutputBlock(label: String, text: String) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    Text(
        text.trimEnd().ifEmpty { stringResource(R.string.debug_empty) },
        fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.bodySmall,
    )
}
