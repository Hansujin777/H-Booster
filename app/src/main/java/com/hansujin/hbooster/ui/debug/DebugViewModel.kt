package com.hansujin.hbooster.ui.debug

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hansujin.hbooster.HBoosterApp
import com.hansujin.hbooster.domain.ShizukuStatus
import com.hansujin.hbooster.shell.ShellResult
import com.hansujin.hbooster.shell.ShizukuManager
import com.hansujin.hbooster.util.EventLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Read-only commands allowed on the debug screen. There is deliberately no free-text input:
 * commands that change device settings must always come with a restore path.
 */
val DEBUG_COMMANDS = listOf(
    "id",
    "wm size",
    "wm density",
    "getprop ro.build.version.sdk",
)

data class DebugUiState(
    val running: String? = null,
    val lastCommand: String? = null,
    val lastResult: ShellResult? = null,
    val lastDurationMs: Long = 0,
)

class DebugViewModel(
    private val shizuku: ShizukuManager,
    private val eventLog: EventLog,
) : ViewModel() {

    val shizukuStatus: StateFlow<ShizukuStatus> = shizuku.status

    /** Newest first. */
    val eventLines: StateFlow<List<String>> = eventLog.version
        .map { eventLog.lines().asReversed() }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(1_000), emptyList())

    fun clearLog() = eventLog.clear()

    private val _state = MutableStateFlow(DebugUiState())
    val state: StateFlow<DebugUiState> = _state.asStateFlow()

    fun run(cmd: String) {
        require(cmd in DEBUG_COMMANDS) { "Command not allowed: $cmd" }
        if (_state.value.running != null) return
        _state.update { it.copy(running = cmd) }
        viewModelScope.launch {
            val start = SystemClock.elapsedRealtime()
            val result = shizuku.exec(cmd)
            val duration = SystemClock.elapsedRealtime() - start
            _state.value = DebugUiState(lastCommand = cmd, lastResult = result, lastDurationMs = duration)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HBoosterApp
                DebugViewModel(app.container.shizukuManager, app.container.eventLog)
            }
        }
    }
}
