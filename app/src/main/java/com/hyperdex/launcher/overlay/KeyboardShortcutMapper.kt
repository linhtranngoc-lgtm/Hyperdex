package com.hyperdex.launcher.overlay

import android.view.KeyEvent

sealed interface DesktopShortcutAction {
    data object ToggleStartMenu : DesktopShortcutAction
    data object ClosePopups : DesktopShortcutAction
    data class LaunchPinnedSlot(val zeroBasedIndex: Int) : DesktopShortcutAction
    data object LaunchSplitWorkspace : DesktopShortcutAction
}

object KeyboardShortcutMapper {
    fun mapKeyEvent(
        keyCode: Int,
        isCtrlPressed: Boolean,
        isAltPressed: Boolean,
        isMetaPressed: Boolean
    ): DesktopShortcutAction? {
        if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
            return DesktopShortcutAction.ClosePopups
        }
        if ((isAltPressed || isMetaPressed) && keyCode == KeyEvent.KEYCODE_SPACE) {
            return DesktopShortcutAction.ToggleStartMenu
        }
        if (keyCode == KeyEvent.KEYCODE_META_LEFT || keyCode == KeyEvent.KEYCODE_META_RIGHT) {
            return DesktopShortcutAction.ToggleStartMenu
        }
        if (isCtrlPressed && isAltPressed && keyCode == KeyEvent.KEYCODE_S) {
            return DesktopShortcutAction.LaunchSplitWorkspace
        }
        if (isCtrlPressed && keyCode in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9) {
            return DesktopShortcutAction.LaunchPinnedSlot(keyCode - KeyEvent.KEYCODE_1)
        }
        return null
    }
}
