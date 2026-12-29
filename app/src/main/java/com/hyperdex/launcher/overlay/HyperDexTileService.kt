package com.hyperdex.launcher.overlay

import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class HyperDexTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile(DesktopOverlayService.isRunning.value)
    }

    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this)) {
            syncTile(false)
            return
        }
        val targetRunning = !DesktopOverlayService.isRunning.value
        DesktopOverlayService.toggle(this)
        syncTile(targetRunning)
    }

    private fun syncTile(running: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "HyperDeX"
        tile.subtitle = if (running) "Đang bật" else "Đã tắt"
        tile.updateTile()
    }
}
