package com.hyperdex.launcher.window

import com.hyperdex.launcher.model.DisplayBounds
import com.hyperdex.launcher.model.WindowPreset
import com.hyperdex.launcher.model.WindowRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowBoundsCalculatorTest {
    private val fhd = DisplayBounds(widthPx = 1920, heightPx = 1080, taskbarHeightPx = 84, bottomInsetPx = 0)

    @Test
    fun centerPresetUses72PercentWidthAnd82PercentWorkHeight() {
        val r = WindowBoundsCalculator.calculate(fhd, WindowPreset.CENTER)
        assertEquals(WindowRect(left = 269, top = 90, right = 1651, bottom = 906), r)
    }

    @Test
    fun leftAndRightHalvesTileFullWorkAreaWithoutOverlap() {
        val left = WindowBoundsCalculator.calculate(fhd, WindowPreset.LEFT_HALF)
        val right = WindowBoundsCalculator.calculate(fhd, WindowPreset.RIGHT_HALF)
        assertEquals(WindowRect(0, 0, 960, 996), left)
        assertEquals(WindowRect(960, 0, 1920, 996), right)
    }

    @Test
    fun maximizedRespectsTaskbarAndBottomInset() {
        val withInset = fhd.copy(bottomInsetPx = 48)
        assertEquals(
            WindowRect(0, 0, 1920, 948),
            WindowBoundsCalculator.calculate(withInset, WindowPreset.MAXIMIZED)
        )
    }

    @Test
    fun degenerateOrOversizedInsetNeverProducesInvertedRect() {
        val tiny = DisplayBounds(widthPx = 0, heightPx = 40, taskbarHeightPx = 84, bottomInsetPx = 20)
        for (preset in WindowPreset.entries) {
            val r = WindowBoundsCalculator.calculate(tiny, preset)
            assertTrue("Preset $preset produced inverted width: $r", r.right > r.left)
            assertTrue("Preset $preset produced inverted height: $r", r.bottom > r.top)
        }
    }
}
