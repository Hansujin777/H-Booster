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
import com.hansujin.hbooster.ui.dashboard.DashboardScreen
import com.hansujin.hbooster.ui.debug.DebugScreen
import com.hansujin.hbooster.ui.theme.HBoosterTheme

private enum class Screen { DASHBOARD, DEBUG }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HBoosterTheme {
                var screen by rememberSaveable { mutableStateOf(Screen.DASHBOARD) }
                when (screen) {
                    Screen.DASHBOARD -> DashboardScreen(onOpenDebug = { screen = Screen.DEBUG })
                    Screen.DEBUG -> {
                        BackHandler { screen = Screen.DASHBOARD }
                        DebugScreen(onBack = { screen = Screen.DASHBOARD })
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Shizuku may have been installed, started, or stopped while we were in the background.
        (application as HBoosterApp).container.shizukuManager.refresh()
    }
}
