package com.hyperdex.launcher.overlay

import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class HyperDexTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this)) {
            syncTile()
            return
        }
        DesktopOverlayService.toggle(this)
        syncTile()
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val running = DesktopOverlayService.isRunning.value
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "HyperDeX"
        tile.subtitle = if (running) "Đang bật" else "Đã tắt"
        tile.updateTile()
    }
}
