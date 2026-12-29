package com.hyperdex.launcher.overlay

import android.view.KeyEvent
import com.hyperdex.launcher.model.AppEntry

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
        isMetaPressed: Boolean,
        repeatCount: Int = 0
    ): DesktopShortcutAction? {
        if (repeatCount > 0) return null
        if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
            return DesktopShortcutAction.ClosePopups
        }
        if ((isAltPressed || isMetaPressed) && keyCode == KeyEvent.KEYCODE_SPACE) {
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

    fun resolveInstalledPinnedSlot(
        pinnedPackages: List<String>,
        installedApps: List<AppEntry>,
        zeroBasedIndex: Int
    ): AppEntry? {
        if (zeroBasedIndex < 0) return null
        val byPkg = installedApps.associateBy { it.packageName }
        val visibleInstalled = pinnedPackages.mapNotNull { byPkg[it] }
        return visibleInstalled.getOrNull(zeroBasedIndex)
    }
}
