package com.hyperdex.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hyperdex.launcher.model.AppEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.hyperDexDataStore: DataStore<Preferences> by preferencesDataStore(name = "hyperdex_prefs")

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val PINNED_TASKBAR = stringPreferencesKey("pinned_taskbar")
        val PINNED_DESKTOP = stringPreferencesKey("pinned_desktop")
        val RECENT_SESSION = stringPreferencesKey("recent_session")
        val SPLIT_LEFT = stringPreferencesKey("split_left")
        val SPLIT_RIGHT = stringPreferencesKey("split_right")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WALLPAPER_ID = stringPreferencesKey("wallpaper_id")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val AUTO_START = booleanPreferencesKey("auto_start_on_connect")
        val AUTO_RESET_DPI = booleanPreferencesKey("auto_reset_dpi_on_disconnect")
        val CUSTOM_DPI = intPreferencesKey("custom_dpi")
        val HAS_SEEDED = booleanPreferencesKey("has_seeded_defaults")
    }

    val preferences: Flow<DesktopPreferences> = context.hyperDexDataStore.data.map { prefs ->
        DesktopPreferences(
            pinnedTaskbar = decodeList(prefs[Keys.PINNED_TASKBAR]),
            pinnedDesktop = decodeList(prefs[Keys.PINNED_DESKTOP]),
            recentSession = decodeList(prefs[Keys.RECENT_SESSION]),
            splitLeftPackage = prefs[Keys.SPLIT_LEFT]?.takeIf { it.isNotBlank() },
            splitRightPackage = prefs[Keys.SPLIT_RIGHT]?.takeIf { it.isNotBlank() },
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            wallpaperId = prefs[Keys.WALLPAPER_ID] ?: BuiltinWallpaper.AURORA.id,
            customWallpaperUri = prefs[Keys.CUSTOM_WALLPAPER_URI]?.takeIf { it.isNotBlank() },
            autoStartOnConnect = prefs[Keys.AUTO_START] ?: true,
            autoResetDpiOnDisconnect = prefs[Keys.AUTO_RESET_DPI] ?: true,
            customDpi = prefs[Keys.CUSTOM_DPI],
            hasSeededDefaults = prefs[Keys.HAS_SEEDED] ?: false
        )
    }

    suspend fun seedDefaultsIfNeeded(installedApps: List<AppEntry>) {
        updateState { current -> DesktopStateReducer.seedDefaultsIfNeeded(current, installedApps) }
    }

    suspend fun toggleTaskbarPin(packageName: String) {
        updateState { current -> DesktopStateReducer.toggleTaskbarPin(current, packageName) }
    }

    suspend fun toggleDesktopPin(packageName: String) {
        updateState { current -> DesktopStateReducer.toggleDesktopPin(current, packageName) }
    }

    suspend fun recordAppLaunch(packageName: String) {
        updateState { current -> DesktopStateReducer.recordAppLaunch(current, packageName) }
    }

    suspend fun setSplitPair(leftPackage: String?, rightPackage: String?) {
        updateState { it.copy(splitLeftPackage = leftPackage, splitRightPackage = rightPackage) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        updateState { it.copy(themeMode = mode) }
    }

    suspend fun setWallpaper(wallpaperId: String, customUri: String? = null) {
        updateState { it.copy(wallpaperId = wallpaperId, customWallpaperUri = customUri) }
    }

    suspend fun setAutoStartOnConnect(enabled: Boolean) {
        updateState { it.copy(autoStartOnConnect = enabled) }
    }

    suspend fun setAutoResetDpiOnDisconnect(enabled: Boolean) {
        updateState { it.copy(autoResetDpiOnDisconnect = enabled) }
    }

    suspend fun setCustomDpi(dpi: Int?) {
        updateState { it.copy(customDpi = dpi) }
    }

    private suspend fun updateState(transform: (DesktopPreferences) -> DesktopPreferences) {
        context.hyperDexDataStore.edit { mutable ->
            val current = DesktopPreferences(
                pinnedTaskbar = decodeList(mutable[Keys.PINNED_TASKBAR]),
                pinnedDesktop = decodeList(mutable[Keys.PINNED_DESKTOP]),
                recentSession = decodeList(mutable[Keys.RECENT_SESSION]),
                splitLeftPackage = mutable[Keys.SPLIT_LEFT]?.takeIf { it.isNotBlank() },
                splitRightPackage = mutable[Keys.SPLIT_RIGHT]?.takeIf { it.isNotBlank() },
                themeMode = runCatching {
                    ThemeMode.valueOf(mutable[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
                }.getOrDefault(ThemeMode.DARK),
                wallpaperId = mutable[Keys.WALLPAPER_ID] ?: BuiltinWallpaper.AURORA.id,
                customWallpaperUri = mutable[Keys.CUSTOM_WALLPAPER_URI]?.takeIf { it.isNotBlank() },
                autoStartOnConnect = mutable[Keys.AUTO_START] ?: true,
                autoResetDpiOnDisconnect = mutable[Keys.AUTO_RESET_DPI] ?: true,
                customDpi = mutable[Keys.CUSTOM_DPI],
                hasSeededDefaults = mutable[Keys.HAS_SEEDED] ?: false
            )
            val next = transform(current)
            mutable[Keys.PINNED_TASKBAR] = encodeList(next.pinnedTaskbar)
            mutable[Keys.PINNED_DESKTOP] = encodeList(next.pinnedDesktop)
            mutable[Keys.RECENT_SESSION] = encodeList(next.recentSession)
            if (next.splitLeftPackage != null) mutable[Keys.SPLIT_LEFT] = next.splitLeftPackage else mutable.remove(Keys.SPLIT_LEFT)
            if (next.splitRightPackage != null) mutable[Keys.SPLIT_RIGHT] = next.splitRightPackage else mutable.remove(Keys.SPLIT_RIGHT)
            mutable[Keys.THEME_MODE] = next.themeMode.name
            mutable[Keys.WALLPAPER_ID] = next.wallpaperId
            if (next.customWallpaperUri != null) mutable[Keys.CUSTOM_WALLPAPER_URI] = next.customWallpaperUri else mutable.remove(Keys.CUSTOM_WALLPAPER_URI)
            mutable[Keys.AUTO_START] = next.autoStartOnConnect
            mutable[Keys.AUTO_RESET_DPI] = next.autoResetDpiOnDisconnect
            if (next.customDpi != null) mutable[Keys.CUSTOM_DPI] = next.customDpi else mutable.remove(Keys.CUSTOM_DPI)
            mutable[Keys.HAS_SEEDED] = next.hasSeededDefaults
        }
    }

    private fun encodeList(items: List<String>): String =
        items.filter { it.isNotBlank() }.distinct().joinToString("\n")

    private fun decodeList(raw: String?): List<String> =
        raw?.split("\n")?.filter { it.isNotBlank() }?.distinct().orEmpty()
}
