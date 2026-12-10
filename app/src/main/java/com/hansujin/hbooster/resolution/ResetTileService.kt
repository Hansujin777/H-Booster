package com.hansujin.hbooster.resolution

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.hansujin.hbooster.HBoosterApp
import com.hansujin.hbooster.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Quick Settings Tile "Reset Resolusi". Works when the app is closed (starts its process). */
class ResetTileService : TileService() {

    private val uiScope = MainScope()
    private val c get() = (application as HBoosterApp).container

    override fun onStartListening() {
        super.onStartListening()
        uiScope.launch { updateTile() }
    }

    override fun onClick() {
        super.onClick()
        val app = applicationContext
        // App scope: the reset must finish even if the tile is unbound meanwhile.
        c.appScope.launch {
            val ok = ResolutionActions.emergencyReset(app, c, "Quick Settings Tile")
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    app,
                    if (ok) R.string.reset_done else R.string.reset_failed_shizuku,
                    Toast.LENGTH_LONG,
                ).show()
                updateTile()
            }
        }
    }

    override fun onDestroy() {
        uiScope.cancel()
        super.onDestroy()
    }

    private suspend fun updateTile() {
        val tile = qsTile ?: return
        val lowered = c.settings.lowered.first()
        tile.state = if (lowered != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (lowered != null) {
                getString(R.string.tile_subtitle_lowered, lowered.width, lowered.height)
            } else {
                getString(R.string.tile_subtitle_normal)
            }
        }
        tile.updateTile()
    }
}
