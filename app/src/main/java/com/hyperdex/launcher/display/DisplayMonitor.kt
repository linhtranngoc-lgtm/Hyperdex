package com.hyperdex.launcher.display

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Display
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ExternalDisplayInfo(
    val displayId: Int,
    val widthPx: Int,
    val heightPx: Int,
    val refreshRate: Float,
    val densityDpi: Int,
    val name: String
)

class DisplayMonitor(private val context: Context) {
    private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val _externalDisplay = MutableStateFlow<ExternalDisplayInfo?>(null)
    val externalDisplay: StateFlow<ExternalDisplayInfo?> = _externalDisplay.asStateFlow()

    @Volatile
    private var started = false

    private val listener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refresh()
        override fun onDisplayRemoved(displayId: Int) = refresh()
        override fun onDisplayChanged(displayId: Int) = refresh()
    }

    fun start() {
        if (started) {
            refresh()
            return
        }
        started = true
        displayManager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        refresh()
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { displayManager.unregisterDisplayListener(listener) }
    }

    fun refresh() {
        val candidate = displayManager.displays.firstOrNull { display ->
            display.displayId != Display.DEFAULT_DISPLAY && display.state != Display.STATE_OFF
        }
        _externalDisplay.value = candidate?.let { toInfo(it) }
    }

    fun getDisplayById(displayId: Int): Display? = displayManager.getDisplay(displayId)

    private fun toInfo(display: Display): ExternalDisplayInfo {
        val mode = display.mode
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        display.getRealMetrics(metrics)
        val width = if (metrics.widthPixels > 0) metrics.widthPixels else mode.physicalWidth
        val height = if (metrics.heightPixels > 0) metrics.heightPixels else mode.physicalHeight
        return ExternalDisplayInfo(
            displayId = display.displayId,
            widthPx = width,
            heightPx = height,
            refreshRate = display.refreshRate,
            densityDpi = metrics.densityDpi,
            name = display.name ?: "Màn hình ngoài #${display.displayId}"
        )
    }
}
