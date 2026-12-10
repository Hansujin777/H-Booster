package com.hansujin.hbooster

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.hansujin.hbooster.ui.dashboard.DashboardScreen
import com.hansujin.hbooster.ui.theme.HBoosterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HBoosterTheme {
                DashboardScreen()
            }
        }
    }
}
