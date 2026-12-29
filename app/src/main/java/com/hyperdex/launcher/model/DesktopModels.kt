package com.hyperdex.launcher.model

enum class WindowPreset {
    CENTER,
    LEFT_HALF,
    RIGHT_HALF,
    MAXIMIZED
}

data class DisplayBounds(
    val widthPx: Int,
    val heightPx: Int,
    val taskbarHeightPx: Int,
    val bottomInsetPx: Int = 0
)

data class WindowRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

enum class AppCategory {
    OFFICE_AND_WEB,
    OTHER
}

enum class AppTab {
    OFFICE_AND_WEB,
    ALL,
    RECENT
}

data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val category: AppCategory
)
