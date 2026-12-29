package com.hyperdex.launcher.window

import com.hyperdex.launcher.model.DisplayBounds
import com.hyperdex.launcher.model.WindowPreset
import com.hyperdex.launcher.model.WindowRect
import kotlin.math.roundToInt

object WindowBoundsCalculator {
    private const val MIN_WORK_DIMENSION_PX = 200
    private const val CENTER_WIDTH_RATIO = 0.72f
    private const val CENTER_HEIGHT_RATIO = 0.82f

    fun calculate(bounds: DisplayBounds, preset: WindowPreset): WindowRect {
        val safeWidth = maxOf(bounds.widthPx, MIN_WORK_DIMENSION_PX)
        val rawWorkHeight = bounds.heightPx - maxOf(bounds.taskbarHeightPx, 0) - maxOf(bounds.bottomInsetPx, 0)
        val workHeight = maxOf(rawWorkHeight, MIN_WORK_DIMENSION_PX)

        return when (preset) {
            WindowPreset.CENTER -> {
                val marginX = ((safeWidth * (1f - CENTER_WIDTH_RATIO)) / 2f).roundToInt()
                val marginY = ((workHeight * (1f - CENTER_HEIGHT_RATIO)) / 2f).roundToInt()
                WindowRect(
                    left = marginX,
                    top = marginY,
                    right = maxOf(safeWidth - marginX, marginX + 1),
                    bottom = maxOf(workHeight - marginY, marginY + 1)
                )
            }
            WindowPreset.LEFT_HALF -> {
                val halfWidth = maxOf(safeWidth / 2, 1)
                WindowRect(
                    left = 0,
                    top = 0,
                    right = halfWidth,
                    bottom = workHeight
                )
            }
            WindowPreset.RIGHT_HALF -> {
                val halfWidth = maxOf(safeWidth / 2, 1)
                WindowRect(
                    left = halfWidth,
                    top = 0,
                    right = maxOf(safeWidth, halfWidth + 1),
                    bottom = workHeight
                )
            }
            WindowPreset.MAXIMIZED -> {
                WindowRect(
                    left = 0,
                    top = 0,
                    right = safeWidth,
                    bottom = workHeight
                )
            }
        }
    }
}
