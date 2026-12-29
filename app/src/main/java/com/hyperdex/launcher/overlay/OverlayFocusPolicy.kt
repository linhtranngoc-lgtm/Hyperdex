package com.hyperdex.launcher.overlay

enum class ActiveOverlayPopup {
    NONE,
    START_MENU,
    VOLUME,
    NOTIFICATIONS,
    CALENDAR
}

object OverlayFocusPolicy {
    fun taskbarFocusable(): Boolean = false

    fun popupWindowFocusable(popup: ActiveOverlayPopup): Boolean =
        popup == ActiveOverlayPopup.START_MENU
}
