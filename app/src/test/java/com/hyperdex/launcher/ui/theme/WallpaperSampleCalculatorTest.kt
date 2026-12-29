package com.hyperdex.launcher.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperSampleCalculatorTest {
    @Test
    fun downsamples50MpPhotoToSafePowerOfTwo() {
        assertEquals(4, WallpaperSampleCalculator.calculateInSampleSize(8192, 6144, maxDimension = 2560))
    }

    @Test
    fun keepsFullHdImageAtSampleSizeOne() {
        assertEquals(1, WallpaperSampleCalculator.calculateInSampleSize(1920, 1080, maxDimension = 2560))
    }

    @Test
    fun handlesInvalidZeroDimensionsSafely() {
        assertEquals(1, WallpaperSampleCalculator.calculateInSampleSize(0, -100, maxDimension = 2560))
    }
}
