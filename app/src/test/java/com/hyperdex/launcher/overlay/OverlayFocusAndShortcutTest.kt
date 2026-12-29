package com.hyperdex.launcher.overlay

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayFocusAndShortcutTest {
    @Test
    fun taskbarNeverStealsKeyboardFocusAndOnlyStartMenuIsFocusable() {
        assertFalse(OverlayFocusPolicy.taskbarFocusable())
        assertFalse(OverlayFocusPolicy.popupWindowFocusable(ActiveOverlayPopup.NONE))
        assertTrue(OverlayFocusPolicy.popupWindowFocusable(ActiveOverlayPopup.START_MENU))
        assertFalse(OverlayFocusPolicy.popupWindowFocusable(ActiveOverlayPopup.VOLUME))
        assertFalse(OverlayFocusPolicy.popupWindowFocusable(ActiveOverlayPopup.NOTIFICATIONS))
        assertFalse(OverlayFocusPolicy.popupWindowFocusable(ActiveOverlayPopup.CALENDAR))
    }

    @Test
    fun keyboardShortcutMapperHandlesCtrlDigitsEscAndStartToggle() {
        assertEquals(
            DesktopShortcutAction.ClosePopups,
            KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_ESCAPE, false, false, false)
        )
        assertEquals(
            DesktopShortcutAction.ToggleStartMenu,
            KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_SPACE, false, true, false)
        )
        assertEquals(
            DesktopShortcutAction.LaunchPinnedSlot(0),
            KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_1, true, false, false)
        )
        assertEquals(
            DesktopShortcutAction.LaunchPinnedSlot(8),
            KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_9, true, false, false)
        )
        assertNull(
            KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_A, false, false, false)
        )
    }
}
