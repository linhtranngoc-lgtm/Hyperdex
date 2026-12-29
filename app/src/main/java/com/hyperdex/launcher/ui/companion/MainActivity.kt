package com.hyperdex.launcher.ui.companion

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.hyperdex.launcher.HyperDexApp
import com.hyperdex.launcher.data.DesktopPreferences
import com.hyperdex.launcher.data.ThemeMode
import com.hyperdex.launcher.overlay.DesktopOverlayService
import com.hyperdex.launcher.system.HyperOsChecklistState
import com.hyperdex.launcher.system.HyperOsPermissionChecker
import com.hyperdex.launcher.ui.theme.HyperDexTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var overlayGranted by mutableStateOf(false)
    private var notificationAccessGranted by mutableStateOf(false)
    private var oledBlackoutActive by mutableStateOf(false)

    private val wallpaperPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            lifecycleScope.launch {
                HyperDexApp.instance.preferencesRepository.setWallpaper("custom", uri.toString())
            }
        }
    }

    private val postNotificationsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = HyperDexApp.instance
        app.displayMonitor.start()
        app.systemStatusMonitor.start()
        requestPostNotificationsIfNeeded()

        lifecycleScope.launch {
            app.appRepository.refresh()
            app.preferencesRepository.seedDefaultsIfNeeded(app.appRepository.apps.value)
        }

        setContent {
            val prefs by app.preferencesRepository.preferences.collectAsState(initial = DesktopPreferences.empty())
            val apps by app.appRepository.apps.collectAsState()
            val displayInfo by app.displayMonitor.externalDisplay.collectAsState()
            val desktopRunning by DesktopOverlayService.isRunning.collectAsState()
            val shizukuStatus by app.shizukuBridge.status.collectAsState()
            val sysStatus by app.systemStatusMonitor.status.collectAsState()

            val checklist = HyperOsChecklistState(
                overlayGranted = overlayGranted,
                notificationAccessGranted = notificationAccessGranted,
                externalDisplayConnected = displayInfo != null,
                shizukuStatus = shizukuStatus
            )

            HyperDexTheme(themeMode = prefs.themeMode) {
                if (oledBlackoutActive) {
                    OledBlackoutScreen(
                        timeText = sysStatus.timeText,
                        onExit = { oledBlackoutActive = false }
                    )
                } else {
                    CompanionDashboard(
                        displayInfo = displayInfo,
                        desktopRunning = desktopRunning,
                        checklist = checklist,
                        prefs = prefs,
                        apps = apps,
                        onToggleDesktop = {
                            if (desktopRunning) {
                                DesktopOverlayService.stop(this@MainActivity)
                            } else if (checklist.canStartDesktop) {
                                DesktopOverlayService.start(this@MainActivity)
                            }
                        },
                        onEnterOledBlackout = { oledBlackoutActive = true },
                        onRouteMouseKeyboardToExternal = {
                            val d = displayInfo ?: return@CompanionDashboard
                            lifecycleScope.launch {
                                val ok = app.shizukuBridge.routeInputToExternalDisplay(d.displayId, d.widthPx, d.heightPx)
                                Toast.makeText(
                                    this@MainActivity,
                                    if (ok) "Đã đẩy chuột & bàn phím sang màn hình ngoài" else "Cần bật Shizuku để đẩy chuột & phím tự động",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onOpenOverlayPermission = { HyperOsPermissionChecker.openOverlaySettings(this@MainActivity) },
                        onOpenHyperOsPopupPermission = { HyperOsPermissionChecker.openHyperOsPopupPermission(this@MainActivity) },
                        onOpenNotificationPermission = { HyperOsPermissionChecker.openNotificationAccessSettings(this@MainActivity) },
                        onOpenDeveloperOptions = { HyperOsPermissionChecker.openDeveloperOptions(this@MainActivity) },
                        onSelectSplitPair = { left, right ->
                            lifecycleScope.launch {
                                app.preferencesRepository.setSplitPair(left, right)
                            }
                        },
                        onCycleTheme = {
                            val next = when (prefs.themeMode) {
                                ThemeMode.DARK -> ThemeMode.LIGHT
                                ThemeMode.LIGHT -> ThemeMode.SYSTEM
                                ThemeMode.SYSTEM -> ThemeMode.DARK
                            }
                            lifecycleScope.launch { app.preferencesRepository.setThemeMode(next) }
                        },
                        onSelectBuiltinWallpaper = { wpId ->
                            lifecycleScope.launch { app.preferencesRepository.setWallpaper(wpId, customUri = null) }
                        },
                        onPickGalleryWallpaper = {
                            wallpaperPicker.launch(arrayOf("image/*"))
                        },
                        onRequestShizukuPermission = { app.shizukuBridge.requestPermission() },
                        onRefreshShizuku = { app.shizukuBridge.refreshStatus() },
                        onApplyDpi = { dpi ->
                            val d = displayInfo ?: return@CompanionDashboard
                            lifecycleScope.launch {
                                val ok = if (dpi == null) {
                                    app.shizukuBridge.resetDisplayDpi(d.displayId)
                                } else {
                                    app.shizukuBridge.applyDisplayDpi(d.displayId, dpi)
                                }
                                if (ok) {
                                    app.preferencesRepository.setCustomDpi(dpi)
                                }
                                Toast.makeText(
                                    this@MainActivity,
                                    if (ok) "Đã cập nhật DPI màn hình ngoài" else "Không thể áp dụng DPI qua Shizuku",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onResetDpi = {
                            val d = displayInfo ?: return@CompanionDashboard
                            lifecycleScope.launch {
                                val ok = app.shizukuBridge.resetDisplayDpi(d.displayId)
                                if (ok) {
                                    app.preferencesRepository.setCustomDpi(null)
                                }
                                Toast.makeText(
                                    this@MainActivity,
                                    if (ok) "Đã đặt lại DPI mặc định" else "Không thể đặt lại DPI qua Shizuku",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onToggleAutoResetDpi = { enabled ->
                            lifecycleScope.launch { app.preferencesRepository.setAutoResetDpiOnDisconnect(enabled) }
                        },
                        onEnableHiddenDesktopFlags = {
                            lifecycleScope.launch {
                                val ok = app.shizukuBridge.enableHiddenDesktopFlags()
                                Toast.makeText(
                                    this@MainActivity,
                                    if (ok) "Đã bật cờ Desktop ẩn (hãy khởi động lại máy nếu cần)" else "Không thực thi được qua Shizuku",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        overlayGranted = HyperOsPermissionChecker.isOverlayGranted(this)
        notificationAccessGranted = HyperOsPermissionChecker.isNotificationAccessGranted(this)
        HyperDexApp.instance.displayMonitor.refresh()
        HyperDexApp.instance.shizukuBridge.refreshStatus()
    }

    private fun requestPostNotificationsIfNeeded() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            postNotificationsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
