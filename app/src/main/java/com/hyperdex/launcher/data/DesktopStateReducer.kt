package com.hyperdex.launcher.data

import com.hyperdex.launcher.apps.AppCatalogFilter
import com.hyperdex.launcher.model.AppCategory
import com.hyperdex.launcher.model.AppEntry

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

enum class BuiltinWallpaper(val id: String, val label: String) {
    AURORA("aurora", "Cực quang xanh"),
    MIDNIGHT("midnight", "Đêm sâu"),
    CARBON("carbon", "Xám Carbon"),
    DAYLIGHT("daylight", "Bình minh sáng");

    companion object {
        fun fromId(id: String?): BuiltinWallpaper =
            entries.firstOrNull { it.id == id } ?: AURORA
    }
}

data class DesktopPreferences(
    val pinnedTaskbar: List<String>,
    val pinnedDesktop: List<String>,
    val recentSession: List<String>,
    val splitLeftPackage: String?,
    val splitRightPackage: String?,
    val themeMode: ThemeMode,
    val wallpaperId: String,
    val customWallpaperUri: String?,
    val autoStartOnConnect: Boolean,
    val autoResetDpiOnDisconnect: Boolean,
    val customDpi: Int?,
    val hasSeededDefaults: Boolean
) {
    companion object {
        fun empty() = DesktopPreferences(
            pinnedTaskbar = emptyList(),
            pinnedDesktop = emptyList(),
            recentSession = emptyList(),
            splitLeftPackage = null,
            splitRightPackage = null,
            themeMode = ThemeMode.DARK,
            wallpaperId = BuiltinWallpaper.AURORA.id,
            customWallpaperUri = null,
            autoStartOnConnect = true,
            autoResetDpiOnDisconnect = true,
            customDpi = null,
            hasSeededDefaults = false
        )
    }
}

object DesktopStateReducer {
    private const val MAX_DEFAULT_PINS = 6

    fun seedDefaultsIfNeeded(
        prefs: DesktopPreferences,
        installedApps: List<AppEntry>
    ): DesktopPreferences {
        if (prefs.hasSeededDefaults || installedApps.isEmpty()) return prefs
        val suggested = installedApps
            .filter { it.category == AppCategory.OFFICE_AND_WEB }
            .map { it.packageName }
            .distinct()
            .take(MAX_DEFAULT_PINS)
            .ifEmpty { installedApps.map { it.packageName }.distinct().take(4) }
        val (defaultLeft, defaultRight) = AppCatalogFilter.defaultSplitPair(installedApps)
        return prefs.copy(
            pinnedTaskbar = prefs.pinnedTaskbar.ifEmpty { suggested },
            pinnedDesktop = prefs.pinnedDesktop.ifEmpty { suggested },
            splitLeftPackage = prefs.splitLeftPackage ?: defaultLeft,
            splitRightPackage = prefs.splitRightPackage ?: defaultRight,
            hasSeededDefaults = true
        )
    }

    fun toggleTaskbarPin(prefs: DesktopPreferences, packageName: String): DesktopPreferences {
        if (packageName.isBlank()) return prefs
        val updated = if (packageName in prefs.pinnedTaskbar) {
            prefs.pinnedTaskbar.filterNot { it == packageName }
        } else {
            (prefs.pinnedTaskbar + packageName).distinct()
        }
        return prefs.copy(pinnedTaskbar = updated)
    }

    fun toggleDesktopPin(prefs: DesktopPreferences, packageName: String): DesktopPreferences {
        if (packageName.isBlank()) return prefs
        val updated = if (packageName in prefs.pinnedDesktop) {
            prefs.pinnedDesktop.filterNot { it == packageName }
        } else {
            (prefs.pinnedDesktop + packageName).distinct()
        }
        return prefs.copy(pinnedDesktop = updated)
    }

    fun recordAppLaunch(
        prefs: DesktopPreferences,
        packageName: String,
        maxRecents: Int = 12
    ): DesktopPreferences {
        if (packageName.isBlank()) return prefs
        val updated = (listOf(packageName) + prefs.recentSession.filterNot { it == packageName })
            .take(maxOf(maxRecents, 1))
        return prefs.copy(recentSession = updated)
    }

    fun resolveSplitPair(
        prefs: DesktopPreferences,
        installedApps: List<AppEntry>
    ): Pair<AppEntry?, AppEntry?> {
        val byPkg = installedApps.associateBy { it.packageName }
        val (fallbackLeft, fallbackRight) = AppCatalogFilter.defaultSplitPair(installedApps)
        val savedLeft = prefs.splitLeftPackage?.let { byPkg[it] }
        val savedRight = prefs.splitRightPackage?.let { byPkg[it] }

        val left = savedLeft
            ?: fallbackLeft?.takeIf { it != savedRight?.packageName }?.let { byPkg[it] }
            ?: fallbackRight?.takeIf { it != savedRight?.packageName }?.let { byPkg[it] }
            ?: installedApps.firstOrNull { it.packageName != savedRight?.packageName }

        val right = savedRight?.takeIf { it.packageName != left?.packageName }
            ?: fallbackRight?.takeIf { it != left?.packageName }?.let { byPkg[it] }
            ?: fallbackLeft?.takeIf { it != left?.packageName }?.let { byPkg[it] }
            ?: installedApps.firstOrNull { it.packageName != left?.packageName }

        return Pair(left, right)
    }
}
