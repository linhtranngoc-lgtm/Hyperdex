package com.hyperdex.launcher.system

import com.hyperdex.launcher.display.ShizukuStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HyperOsChecklistStateTest {
    @Test
    fun canStartDesktopRequiresOverlayAndExternalDisplayButNotShizukuOrNotifications() {
        assertFalse(HyperOsChecklistState(false, true, true, ShizukuStatus.READY).canStartDesktop)
        assertFalse(HyperOsChecklistState(true, true, false, ShizukuStatus.READY).canStartDesktop)
        assertTrue(HyperOsChecklistState(true, false, true, ShizukuStatus.NOT_INSTALLED).canStartDesktop)
    }

    @Test
    fun dpiPresetsIncludeDefaultAndSpecValues() {
        assertEquals(listOf(null, 160, 200, 240, 320), HyperOsChecklistState.DPI_PRESETS)
    }
}
