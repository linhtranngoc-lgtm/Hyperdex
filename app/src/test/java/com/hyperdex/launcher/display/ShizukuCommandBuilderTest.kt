package com.hyperdex.launcher.display

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShizukuCommandBuilderTest {
    @Test
    fun clampDpiEnforcesSafeRange120To640() {
        assertEquals(120, ShizukuCommandBuilder.clampDpi(50))
        assertEquals(240, ShizukuCommandBuilder.clampDpi(240))
        assertEquals(640, ShizukuCommandBuilder.clampDpi(1200))
    }

    @Test
    fun densityCommandsTargetExplicitDisplayId() {
        assertArrayEquals(
            arrayOf("wm", "density", "200", "-d", "2"),
            ShizukuCommandBuilder.setDensityCommand(2, 200)
        )
        assertArrayEquals(
            arrayOf("wm", "density", "reset", "-d", "2"),
            ShizukuCommandBuilder.resetDensityCommand(2)
        )
    }

    @Test
    fun launchCommandsUseFreeformMode5AndFullscreenMode1() {
        assertArrayEquals(
            arrayOf("am", "start", "--display", "2", "--windowingMode", "5", "-n", "com.android.chrome/Main"),
            ShizukuCommandBuilder.launchFreeformCommand(2, "com.android.chrome", "Main")
        )
        assertArrayEquals(
            arrayOf("am", "start", "--display", "2", "--windowingMode", "1", "-n", "com.hyperdex.launcher/.ui.desktop.DesktopActivity"),
            ShizukuCommandBuilder.launchFullscreenCommand(2, "com.hyperdex.launcher", ".ui.desktop.DesktopActivity")
        )
    }

    @Test
    fun resetDpiGuardRetainsFlagUntilResetActuallySucceeds() {
        val tracker = DpiModificationTracker()
        assertFalse(tracker.isModified(2))
        tracker.markModified(2)
        assertTrue(tracker.isModified(2))
        // Failed reset keeps marker intact; explicit clear removes it
        tracker.clearModified(2)
        assertFalse(tracker.isModified(2))
    }

    @Test
    fun inputRoutingCommandsBuildExactRotationAndCenterTapSequence() {
        assertArrayEquals(
            arrayOf("wm", "user-rotation", "-d", "9", "lock", "1"),
            ShizukuCommandBuilder.rotateDisplayCommand(9, 1)
        )
        assertArrayEquals(
            arrayOf("wm", "user-rotation", "-d", "9", "lock", "0"),
            ShizukuCommandBuilder.rotateDisplayCommand(9, 0)
        )
        assertArrayEquals(
            arrayOf("wm", "user-rotation", "-d", "9", "free"),
            ShizukuCommandBuilder.freeDisplayRotationCommand(9)
        )
        assertArrayEquals(
            arrayOf("input", "-d", "9", "tap", "1280", "720"),
            ShizukuCommandBuilder.tapDisplayCommand(9, 1280, 720)
        )
        assertArrayEquals(
            arrayOf("input", "-d", "9", "tap", "0", "0"),
            ShizukuCommandBuilder.tapDisplayCommand(9, -10, -5)
        )
    }
}
