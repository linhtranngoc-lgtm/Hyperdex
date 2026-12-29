package com.hyperdex.launcher.overlay

import android.view.Gravity
import android.view.KeyEvent
import com.hyperdex.launcher.model.AppCategory
import com.hyperdex.launcher.model.AppEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
    fun popupGravityAlignsStartMenuLeftAndTrayPopupsRight() {
        assertEquals(Gravity.BOTTOM or Gravity.START, OverlayFocusPolicy.popupGravity(ActiveOverlayPopup.START_MENU))
        assertEquals(Gravity.BOTTOM or Gravity.END, OverlayFocusPolicy.popupGravity(ActiveOverlayPopup.VOLUME))
        assertEquals(Gravity.BOTTOM or Gravity.END, OverlayFocusPolicy.popupGravity(ActiveOverlayPopup.NOTIFICATIONS))
        assertEquals(Gravity.BOTTOM or Gravity.END, OverlayFocusPolicy.popupGravity(ActiveOverlayPopup.CALENDAR))
    }

    @Test
    fun popupToggleControllerPreventsOutsideDismissReopenRace() {
        val controller = PopupToggleController(debounceMs = 300L)
        assertEquals(ActiveOverlayPopup.START_MENU, controller.toggle(ActiveOverlayPopup.START_MENU, nowMs = 1000L))
        // User clicks Start button again: ACTION_OUTSIDE fires on ACTION_DOWN (1050ms), then onClick fires on ACTION_UP (1120ms)
        assertEquals(ActiveOverlayPopup.NONE, controller.onOutsideTouch(nowMs = 1050L, dropdownMenuOpen = false))
        assertEquals(ActiveOverlayPopup.NONE, controller.toggle(ActiveOverlayPopup.START_MENU, nowMs = 1120L))
        // Toggling a different popup still opens immediately
        assertEquals(ActiveOverlayPopup.VOLUME, controller.toggle(ActiveOverlayPopup.VOLUME, nowMs = 1150L))
        // Dropdown open suppresses outside touch dismissal
        assertEquals(ActiveOverlayPopup.VOLUME, controller.onOutsideTouch(nowMs = 1200L, dropdownMenuOpen = true))
        // After debounce window, same popup can be reopened
        assertEquals(ActiveOverlayPopup.NONE, controller.onOutsideTouch(nowMs = 1300L, dropdownMenuOpen = false))
        assertEquals(ActiveOverlayPopup.VOLUME, controller.toggle(ActiveOverlayPopup.VOLUME, nowMs = 1700L))
    }

    @Test
    fun attachKeyChangesWhenDensityChangesOnSameDisplay() {
        val before = OverlayAttachKey(displayId = 2, densityDpi = 320, bottomInsetPx = 0)
        val afterDpi = OverlayAttachKey(displayId = 2, densityDpi = 200, bottomInsetPx = 0)
        val afterInset = OverlayAttachKey(displayId = 2, densityDpi = 320, bottomInsetPx = 48)
        assertNotEquals(before, afterDpi)
        assertNotEquals(before, afterInset)
    }

    @Test
    fun keyboardShortcutMapperHandlesCtrlDigitsEscRepeatCountAndMetaChord() {
        assertEquals(
            DesktopShortcutAction.ClosePopups,
            KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_ESCAPE, false, false, false)
        )
        assertEquals(
            DesktopShortcutAction.ToggleStartMenu,
            KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_SPACE, false, true, false)
        )
        assertEquals(
            DesktopShortcutAction.ToggleStartMenu,
            KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_SPACE, false, false, true)
        )
        // Bare Meta key down must not trigger ToggleStartMenu (prevents Meta+Space double-toggle)
        assertNull(
            KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_META_LEFT, false, false, true)
        )
        // Repeated key-hold events are ignored
        assertNull(
            KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_1, true, false, false, repeatCount = 1)
        )
        assertEquals(
            DesktopShortcutAction.LaunchPinnedSlot(0),
            KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_1, true, false, false, repeatCount = 0)
        )
        assertEquals(
            DesktopShortcutAction.LaunchPinnedSlot(8),
            KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_9, true, false, false, repeatCount = 0)
        )
        assertNull(
            KeyboardShortcutMapper.mapKeyEvent(KeyEvent.KEYCODE_A, false, false, false)
        )
    }

    @Test
    fun resolveInstalledPinnedSlotSkipsUninstalledPackages() {
        val installed = listOf(
            AppEntry("com.android.chrome", "Main", "Chrome", AppCategory.OFFICE_AND_WEB),
            AppEntry("com.microsoft.office.word", "Main", "Word", AppCategory.OFFICE_AND_WEB)
        )
        val pins = listOf("com.deleted.app", "com.android.chrome", "com.microsoft.office.word")
        assertEquals("com.android.chrome", KeyboardShortcutMapper.resolveInstalledPinnedSlot(pins, installed, 0)?.packageName)
        assertEquals("com.microsoft.office.word", KeyboardShortcutMapper.resolveInstalledPinnedSlot(pins, installed, 1)?.packageName)
        assertNull(KeyboardShortcutMapper.resolveInstalledPinnedSlot(pins, installed, 2))
    }
}
