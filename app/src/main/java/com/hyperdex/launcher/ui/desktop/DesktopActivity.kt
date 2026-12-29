package com.hyperdex.launcher.ui.desktop

import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.hyperdex.launcher.HyperDexApp
import com.hyperdex.launcher.data.BuiltinWallpaper
import com.hyperdex.launcher.data.DesktopPreferences
import com.hyperdex.launcher.data.DesktopStateReducer
import com.hyperdex.launcher.display.ExternalDisplayInfo
import com.hyperdex.launcher.model.WindowPreset
import com.hyperdex.launcher.overlay.DesktopOverlayService
import com.hyperdex.launcher.overlay.DesktopShortcutAction
import com.hyperdex.launcher.overlay.KeyboardShortcutMapper
import com.hyperdex.launcher.overlay.OverlayWindowHost
import com.hyperdex.launcher.ui.theme.HyperDexTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class DesktopActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = HyperDexApp.instance
        app.displayMonitor.start()

        setContent {
            val prefs by app.preferencesRepository.preferences.collectAsState(initial = DesktopPreferences.empty())
            val apps by app.appRepository.apps.collectAsState()

            LaunchedEffect(Unit) {
                app.appRepository.refresh()
                app.preferencesRepository.seedDefaultsIfNeeded(app.appRepository.apps.value)
                if (!DesktopOverlayService.isRunning.value && Settings.canDrawOverlays(this@DesktopActivity)) {
                    DesktopOverlayService.start(this@DesktopActivity)
                }
            }

            HyperDexTheme(themeMode = prefs.themeMode) {
                DesktopCanvas(
                    apps = apps,
                    prefs = prefs,
                    cachedIconProvider = { pkg -> app.appRepository.getCachedIcon(pkg) },
                    iconLoader = { pkg -> app.appRepository.loadIcon(pkg) },
                    onLaunchApp = { entry, preset ->
                        val info = currentDisplayInfo() ?: return@DesktopCanvas
                        lifecycleScope.launch {
                            app.windowLauncher.launchApp(entry, info, preset, taskbarHeightPx())
                            app.preferencesRepository.recordAppLaunch(entry.packageName)
                        }
                    },
                    onLaunchSplitWorkspace = {
                        val info = currentDisplayInfo() ?: return@DesktopCanvas
                        lifecycleScope.launch {
                            val currentPrefs = app.preferencesRepository.preferences.first()
                            val (left, right) = DesktopStateReducer.resolveSplitPair(currentPrefs, app.appRepository.apps.value)
                            app.windowLauncher.launchSplitWorkspace(left, right, info, taskbarHeightPx())
                            left?.let { app.preferencesRepository.recordAppLaunch(it.packageName) }
                            right?.let { app.preferencesRepository.recordAppLaunch(it.packageName) }
                        }
                    },
                    onToggleTaskbarPin = { pkg ->
                        lifecycleScope.launch { app.preferencesRepository.toggleTaskbarPin(pkg) }
                    },
                    onToggleDesktopPin = { pkg ->
                        lifecycleScope.launch { app.preferencesRepository.toggleDesktopPin(pkg) }
                    },
                    onOpenAppInfo = { pkg ->
                        val info = currentDisplayInfo() ?: return@DesktopCanvas
                        app.windowLauncher.launchAppInfoOnExternal(pkg, info, taskbarHeightPx())
                    },
                    onCycleWallpaper = {
                        lifecycleScope.launch {
                            val entries = BuiltinWallpaper.entries
                            val currentIdx = entries.indexOfFirst { it.id == prefs.wallpaperId }.coerceAtLeast(0)
                            val next = entries[(currentIdx + 1) % entries.size]
                            app.preferencesRepository.setWallpaper(next.id, customUri = null)
                        }
                    },
                    onOpenDisplaySettings = {
                        val info = currentDisplayInfo() ?: return@DesktopCanvas
                        app.windowLauncher.launchSystemSettingsOnExternal(
                            Settings.ACTION_DISPLAY_SETTINGS,
                            info,
                            taskbarHeightPx()
                        )
                    },
                    onRefreshApps = {
                        lifecycleScope.launch { app.appRepository.refresh() }
                    },
                    onShortcutAction = { action ->
                        when (action) {
                            DesktopShortcutAction.ToggleStartMenu -> {
                                DesktopOverlayService.sendAction(this@DesktopActivity, DesktopOverlayService.ACTION_TOGGLE_START_MENU)
                            }
                            DesktopShortcutAction.LaunchSplitWorkspace -> {
                                DesktopOverlayService.sendAction(this@DesktopActivity, DesktopOverlayService.ACTION_LAUNCH_SPLIT)
                            }
                            is DesktopShortcutAction.LaunchPinnedSlot -> {
                                val entry = KeyboardShortcutMapper.resolveInstalledPinnedSlot(
                                    prefs.pinnedTaskbar,
                                    apps,
                                    action.zeroBasedIndex
                                ) ?: return@DesktopCanvas
                                val info = currentDisplayInfo() ?: return@DesktopCanvas
                                lifecycleScope.launch {
                                    app.windowLauncher.launchApp(entry, info, WindowPreset.CENTER, taskbarHeightPx())
                                    app.preferencesRepository.recordAppLaunch(entry.packageName)
                                }
                            }
                            DesktopShortcutAction.ClosePopups -> {
                                DesktopOverlayService.sendAction(this@DesktopActivity, DesktopOverlayService.ACTION_CLOSE_POPUPS)
                            }
                        }
                    }
                )
            }
        }
    }

    private fun currentDisplayInfo(): ExternalDisplayInfo? {
        val app = HyperDexApp.instance
        app.displayMonitor.externalDisplay.value?.let { return it }
        val d = display ?: return null
        val metrics = resources.displayMetrics
        return ExternalDisplayInfo(
            displayId = d.displayId,
            widthPx = metrics.widthPixels,
            heightPx = metrics.heightPixels,
            refreshRate = d.refreshRate,
            densityDpi = metrics.densityDpi,
            name = d.name ?: "Desktop"
        )
    }

    private fun taskbarHeightPx(): Int =
        (OverlayWindowHost.TASKBAR_HEIGHT_DP * resources.displayMetrics.density).roundToInt()
}
