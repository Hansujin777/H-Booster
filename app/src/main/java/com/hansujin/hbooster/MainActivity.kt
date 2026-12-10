package com.hansujin.hbooster

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.hansujin.hbooster.resolution.GameWatcherService
import com.hansujin.hbooster.ui.boost.BoostScreen
import com.hansujin.hbooster.ui.dashboard.DashboardScreen
import com.hansujin.hbooster.ui.debug.DebugScreen
import com.hansujin.hbooster.ui.resolution.ResolutionScreen
import com.hansujin.hbooster.ui.theme.HBoosterTheme
import com.hansujin.hbooster.util.hasUsageAccess
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private enum class Screen { DASHBOARD, RESOLUTION, BOOST, DEBUG }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HBoosterTheme {
                var screen by rememberSaveable { mutableStateOf(Screen.DASHBOARD) }
                if (screen != Screen.DASHBOARD) BackHandler { screen = Screen.DASHBOARD }
                when (screen) {
                    Screen.DASHBOARD -> DashboardScreen(
                        onOpenDebug = { screen = Screen.DEBUG },
                        onOpenResolution = { screen = Screen.RESOLUTION },
                        onOpenBoost = { screen = Screen.BOOST },
                    )
                    Screen.RESOLUTION -> ResolutionScreen(onBack = { screen = Screen.DASHBOARD })
                    Screen.BOOST -> BoostScreen(onBack = { screen = Screen.DASHBOARD })
                    Screen.DEBUG -> DebugScreen(onBack = { screen = Screen.DASHBOARD })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val c = (application as HBoosterApp).container
        // Shizuku may have been installed, started, or stopped while we were in the background.
        c.shizukuManager.refresh()
        // Auto mode survives app restarts: bring the watcher back if it is not running.
        lifecycleScope.launch {
            if (c.settings.autoMode.first() && !GameWatcherService.running.value && hasUsageAccess(this@MainActivity)) {
                GameWatcherService.start(this@MainActivity)
            }
        }
    }
}
