package com.hyperdex.launcher.overlay

import android.view.Gravity

enum class ActiveOverlayPopup {
    NONE,
    START_MENU,
    VOLUME,
    NOTIFICATIONS,
    CALENDAR
}

data class OverlayAttachKey(
    val displayId: Int,
    val densityDpi: Int,
    val bottomInsetPx: Int
)

object OverlayFocusPolicy {
    fun taskbarFocusable(): Boolean = false

    fun popupWindowFocusable(popup: ActiveOverlayPopup): Boolean =
        popup == ActiveOverlayPopup.START_MENU

    fun popupGravity(popup: ActiveOverlayPopup): Int = when (popup) {
        ActiveOverlayPopup.START_MENU -> Gravity.BOTTOM or Gravity.START
        else -> Gravity.BOTTOM or Gravity.END
    }
}

class PopupToggleController(
    private val debounceMs: Long = 300L
) {
    var current: ActiveOverlayPopup = ActiveOverlayPopup.NONE
        private set

    private var lastOutsideDismissed: ActiveOverlayPopup = ActiveOverlayPopup.NONE
    private var lastOutsideDismissTimeMs: Long = -1L

    fun toggle(target: ActiveOverlayPopup, nowMs: Long): ActiveOverlayPopup {
        if (current == target) {
            current = ActiveOverlayPopup.NONE
            return current
        }
        val recentlyDismissedSame =
            current == ActiveOverlayPopup.NONE &&
                target == lastOutsideDismissed &&
                lastOutsideDismissTimeMs >= 0L &&
                (nowMs - lastOutsideDismissTimeMs) in 0L..debounceMs
        if (recentlyDismissedSame) {
            lastOutsideDismissed = ActiveOverlayPopup.NONE
            lastOutsideDismissTimeMs = -1L
            return ActiveOverlayPopup.NONE
        }
        current = target
        return current
    }

    fun onOutsideTouch(nowMs: Long, dropdownMenuOpen: Boolean): ActiveOverlayPopup {
        if (dropdownMenuOpen || current == ActiveOverlayPopup.NONE) return current
        lastOutsideDismissed = current
        lastOutsideDismissTimeMs = nowMs
        current = ActiveOverlayPopup.NONE
        return current
    }

    fun close() {
        current = ActiveOverlayPopup.NONE
        lastOutsideDismissed = ActiveOverlayPopup.NONE
        lastOutsideDismissTimeMs = -1L
    }
}
