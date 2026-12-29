package com.hyperdex.launcher.overlay

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Rect
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.app.NotificationCompat
import com.hyperdex.launcher.HyperDexApp
import com.hyperdex.launcher.R
import com.hyperdex.launcher.data.DesktopPreferences
import com.hyperdex.launcher.data.DesktopStateReducer
import com.hyperdex.launcher.display.ExternalDisplayInfo
import com.hyperdex.launcher.display.ShizukuStatus
import com.hyperdex.launcher.model.AppEntry
import com.hyperdex.launcher.model.WindowPreset
import com.hyperdex.launcher.notifications.HyperDexNotificationListener
import com.hyperdex.launcher.ui.desktop.DesktopActivity
import com.hyperdex.launcher.ui.desktop.StartMenuOverlay
import com.hyperdex.launcher.ui.desktop.SystemTrayPopupHost
import com.hyperdex.launcher.ui.desktop.TaskbarBar
import com.hyperdex.launcher.ui.theme.HyperDexTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class DesktopOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var overlayHost: OverlayWindowHost? = null
    private var attachedKey: OverlayAttachKey? = null

    private val popupController = PopupToggleController()
    private val activePopup = MutableStateFlow(ActiveOverlayPopup.NONE)
    @Volatile
    private var startMenuDropdownOpen: Boolean = false
    @Volatile
    private var autoResetDpiOnDisconnect: Boolean = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        _isRunning.value = true
        val app = HyperDexApp.instance
        app.displayMonitor.start()
        app.systemStatusMonitor.start()
        serviceScope.launch {
            app.appRepository.refresh()
            app.preferencesRepository.seedDefaultsIfNeeded(app.appRepository.apps.value)
        }
        serviceScope.launch {
            app.preferencesRepository.preferences.collect { prefs ->
                autoResetDpiOnDisconnect = prefs.autoResetDpiOnDisconnect
            }
        }
        startForegroundCompat()
        observeExternalDisplay()
        observePopupChanges()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_START_MENU -> {
                togglePopup(ActiveOverlayPopup.START_MENU)
            }
            ACTION_CLOSE_POPUPS -> {
                closePopups()
            }
            ACTION_LAUNCH_SPLIT -> {
                launchSplitFromService()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        val lastDisplayId = attachedKey?.displayId
        val shouldResetDpi = autoResetDpiOnDisconnect
        detachOverlay()
        if (lastDisplayId != null && shouldResetDpi) {
            scheduleSafeDpiReset(lastDisplayId)
        }
        HyperDexApp.instance.systemStatusMonitor.stop()
        _isRunning.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun scheduleSafeDpiReset(displayId: Int) {
        val app = HyperDexApp.instance
        app.appIoScope.launch {
            val resetOk = app.shizukuBridge.resetDpiIfModified(displayId)
            if (resetOk) {
                runCatching { app.preferencesRepository.setCustomDpi(null) }
            }
        }
    }

    private fun observeExternalDisplay() {
        val app = HyperDexApp.instance
        serviceScope.launch {
            app.displayMonitor.externalDisplay.collect { info ->
                if (info == null) {
                    val oldId = attachedKey?.displayId
                    detachOverlay()
                    if (oldId != null && autoResetDpiOnDisconnect) {
                        scheduleSafeDpiReset(oldId)
                    }
                } else {
                    val currentBottomInset = overlayHost?.bottomInsetPx ?: 0
                    val desiredKey = OverlayAttachKey(info.displayId, info.densityDpi, currentBottomInset)
                    if (attachedKey?.displayId != desiredKey.displayId || attachedKey?.densityDpi != desiredKey.densityDpi) {
                        val shouldLaunchBackdrop = attachedKey?.displayId != info.displayId
                        detachOverlay()
                        attachToExternalDisplay(info, launchBackdrop = shouldLaunchBackdrop)
                    }
                }
            }
        }
    }

    private fun observePopupChanges() {
        serviceScope.launch {
            activePopup.collect { popup ->
                overlayHost?.updatePopupVisibility(popup)
            }
        }
    }

    private fun attachToExternalDisplay(info: ExternalDisplayInfo, launchBackdrop: Boolean) {
        if (!Settings.canDrawOverlays(this)) return
        val app = HyperDexApp.instance
        val display = app.displayMonitor.getDisplayById(info.displayId) ?: return
        val host = OverlayWindowHost.createOrNull(
            baseContext = this,
            display = display,
            onOutsidePopupTouch = {
                activePopup.value = popupController.onOutsideTouch(
                    nowMs = SystemClock.uptimeMillis(),
                    dropdownMenuOpen = startMenuDropdownOpen
                )
            }
        ) ?: return

        val attached = host.attach(
            taskbarContent = {
                val prefs by app.preferencesRepository.preferences.collectAsState(initial = DesktopPreferences.empty())
                val apps by app.appRepository.apps.collectAsState()
                val sysStatus by app.systemStatusMonitor.status.collectAsState()
                val unread by app.notificationStore.unreadCount.collectAsState()
                val popup by activePopup.collectAsState()
                HyperDexTheme(themeMode = prefs.themeMode) {
                    TaskbarBar(
                        apps = apps,
                        prefs = prefs,
                        systemStatus = sysStatus,
                        unreadNotifications = unread,
                        activePopup = popup,
                        cachedIconProvider = { pkg -> app.appRepository.getCachedIcon(pkg) },
                        iconLoader = { pkg -> app.appRepository.loadIcon(pkg) },
                        onToggleStartMenu = { togglePopup(ActiveOverlayPopup.START_MENU) },
                        onLaunchSplitWorkspace = {
                            closePopups()
                            launchSplitFromService()
                        },
                        onLaunchApp = { entry, preset ->
                            closePopups()
                            launchAppOnCurrentDisplay(entry, preset)
                        },
                        onToggleTaskbarPin = { pkg ->
                            serviceScope.launch { app.preferencesRepository.toggleTaskbarPin(pkg) }
                        },
                        onToggleDesktopPin = { pkg ->
                            serviceScope.launch { app.preferencesRepository.toggleDesktopPin(pkg) }
                        },
                        onOpenAppInfo = { pkg ->
                            closePopups()
                            app.displayMonitor.externalDisplay.value?.let { d ->
                                app.windowLauncher.launchAppInfoOnExternal(pkg, d, host.taskbarHeightPx)
                            }
                        },
                        onToggleVolumePopup = { togglePopup(ActiveOverlayPopup.VOLUME) },
                        onOpenNetworkSettings = {
                            closePopups()
                            app.displayMonitor.externalDisplay.value?.let { d ->
                                app.windowLauncher.launchSystemSettingsOnExternal(
                                    Settings.ACTION_WIFI_SETTINGS,
                                    d,
                                    host.taskbarHeightPx
                                )
                            }
                        },
                        onOpenBluetoothSettings = {
                            closePopups()
                            app.displayMonitor.externalDisplay.value?.let { d ->
                                app.windowLauncher.launchSystemSettingsOnExternal(
                                    Settings.ACTION_BLUETOOTH_SETTINGS,
                                    d,
                                    host.taskbarHeightPx
                                )
                            }
                        },
                        onToggleNotificationPopup = { togglePopup(ActiveOverlayPopup.NOTIFICATIONS) },
                        onToggleCalendarPopup = { togglePopup(ActiveOverlayPopup.CALENDAR) }
                    )
                }
            },
            popupContent = {
                val prefs by app.preferencesRepository.preferences.collectAsState(initial = DesktopPreferences.empty())
                val apps by app.appRepository.apps.collectAsState()
                val sysStatus by app.systemStatusMonitor.status.collectAsState()
                val notifications by app.notificationStore.items.collectAsState()
                val popup by activePopup.collectAsState()
                HyperDexTheme(themeMode = prefs.themeMode) {
                    when (popup) {
                        ActiveOverlayPopup.START_MENU -> {
                            StartMenuOverlay(
                                apps = apps,
                                prefs = prefs,
                                cachedIconProvider = { pkg -> app.appRepository.getCachedIcon(pkg) },
                                iconLoader = { pkg -> app.appRepository.loadIcon(pkg) },
                                onDropdownOpenChange = { open -> startMenuDropdownOpen = open },
                                onLaunchApp = { entry, preset ->
                                    closePopups()
                                    launchAppOnCurrentDisplay(entry, preset)
                                },
                                onToggleTaskbarPin = { pkg ->
                                    serviceScope.launch { app.preferencesRepository.toggleTaskbarPin(pkg) }
                                },
                                onToggleDesktopPin = { pkg ->
                                    serviceScope.launch { app.preferencesRepository.toggleDesktopPin(pkg) }
                                },
                                onOpenAppInfo = { pkg ->
                                    closePopups()
                                    app.displayMonitor.externalDisplay.value?.let { d ->
                                        app.windowLauncher.launchAppInfoOnExternal(pkg, d, host.taskbarHeightPx)
                                    }
                                },
                                onDismiss = { closePopups() }
                            )
                        }
                        ActiveOverlayPopup.VOLUME,
                        ActiveOverlayPopup.NOTIFICATIONS,
                        ActiveOverlayPopup.CALENDAR -> {
                            SystemTrayPopupHost(
                                activePopup = popup,
                                systemStatus = sysStatus,
                                notifications = notifications,
                                onVolumeChange = { app.systemStatusMonitor.setMediaVolume(it) },
                                onToggleMute = { app.systemStatusMonitor.toggleMute() },
                                onNotificationClick = { item ->
                                    closePopups()
                                    val displayInfo = app.displayMonitor.externalDisplay.value
                                    if (displayInfo != null) {
                                        serviceScope.launch {
                                            app.windowLauncher.launchPackage(
                                                item.packageName,
                                                displayInfo,
                                                WindowPreset.CENTER,
                                                host.taskbarHeightPx,
                                                host.bottomInsetPx
                                            )
                                            app.preferencesRepository.recordAppLaunch(item.packageName)
                                        }
                                    }
                                },
                                onNotificationDismiss = { key -> HyperDexNotificationListener.dismiss(key) },
                                onClearAllNotifications = { HyperDexNotificationListener.dismissAll() },
                                onOpenNotificationSettings = {
                                    closePopups()
                                    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { startActivity(intent) }
                                },
                                onDismiss = { closePopups() }
                            )
                        }
                        ActiveOverlayPopup.NONE -> Unit
                    }
                }
            }
        )

        if (!attached) return
        overlayHost = host
        attachedKey = OverlayAttachKey(info.displayId, info.densityDpi, host.bottomInsetPx)
        if (launchBackdrop) {
            launchDesktopBackdrop(info)
        }
    }

    private fun launchDesktopBackdrop(info: ExternalDisplayInfo) {
        val app = HyperDexApp.instance
        serviceScope.launch {
            val launchedViaShell = if (app.shizukuBridge.status.value == ShizukuStatus.READY) {
                app.shizukuBridge.startActivityViaShell(
                    displayId = info.displayId,
                    packageName = packageName,
                    activityName = DesktopActivity::class.java.name,
                    fullscreen = true
                )
            } else {
                false
            }
            if (!launchedViaShell) {
                val intent = Intent(this@DesktopOverlayService, DesktopActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                val options = ActivityOptions.makeBasic().apply {
                    launchDisplayId = info.displayId
                    setLaunchBounds(Rect(0, 0, info.widthPx, info.heightPx))
                    runCatching {
                        val method = ActivityOptions::class.java.getMethod(
                            "setLaunchWindowingMode",
                            Int::class.javaPrimitiveType
                        )
                        method.invoke(this, WINDOWING_MODE_FULLSCREEN)
                    }
                }
                runCatching { startActivity(intent, options.toBundle()) }
            }
            if (app.shizukuBridge.status.value == ShizukuStatus.READY) {
                app.shizukuBridge.routeInputToExternalDisplay(info.displayId, info.widthPx, info.heightPx)
            }
        }
    }

    private fun launchAppOnCurrentDisplay(entry: AppEntry, preset: WindowPreset) {
        val app = HyperDexApp.instance
        val info = app.displayMonitor.externalDisplay.value ?: return
        val taskbarHeight = overlayHost?.taskbarHeightPx ?: 84
        val bottomInset = overlayHost?.bottomInsetPx ?: 0
        serviceScope.launch {
            app.windowLauncher.launchApp(entry, info, preset, taskbarHeight, bottomInset)
            app.preferencesRepository.recordAppLaunch(entry.packageName)
        }
    }

    private fun launchSplitFromService() {
        val app = HyperDexApp.instance
        val info = app.displayMonitor.externalDisplay.value ?: return
        val taskbarHeight = overlayHost?.taskbarHeightPx ?: 84
        val bottomInset = overlayHost?.bottomInsetPx ?: 0
        serviceScope.launch {
            val prefs = app.preferencesRepository.preferences.first()
            val (left, right) = DesktopStateReducer.resolveSplitPair(prefs, app.appRepository.apps.value)
            app.windowLauncher.launchSplitWorkspace(left, right, info, taskbarHeight, bottomInset)
            left?.let { app.preferencesRepository.recordAppLaunch(it.packageName) }
            right?.let { app.preferencesRepository.recordAppLaunch(it.packageName) }
        }
    }

    private fun togglePopup(target: ActiveOverlayPopup) {
        startMenuDropdownOpen = false
        activePopup.value = popupController.toggle(target, nowMs = SystemClock.uptimeMillis())
    }

    private fun closePopups() {
        startMenuDropdownOpen = false
        popupController.close()
        activePopup.value = ActiveOverlayPopup.NONE
    }

    private fun detachOverlay() {
        closePopups()
        overlayHost?.detach()
        overlayHost = null
        attachedKey = null
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Chế độ Desktop HyperDeX",
            NotificationManager.IMPORTANCE_LOW
        )
        nm.createNotificationChannel(channel)

        val stopIntent = Intent(this, DesktopOverlayService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("HyperDeX đang hoạt động")
            .setContentText("Thanh Taskbar và Desktop đang chạy trên màn hình ngoài")
            .setOngoing(true)
            .addAction(0, "Dừng Desktop", stopPending)
            .build()

        startForeground(
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
    }

    companion object {
        private const val CHANNEL_ID = "hyperdex_desktop_service"
        private const val NOTIFICATION_ID = 1001
        private const val WINDOWING_MODE_FULLSCREEN = 1
        const val ACTION_STOP = "com.hyperdex.launcher.ACTION_STOP"
        const val ACTION_TOGGLE_START_MENU = "com.hyperdex.launcher.ACTION_TOGGLE_START_MENU"
        const val ACTION_CLOSE_POPUPS = "com.hyperdex.launcher.ACTION_CLOSE_POPUPS"
        const val ACTION_LAUNCH_SPLIT = "com.hyperdex.launcher.ACTION_LAUNCH_SPLIT"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, DesktopOverlayService::class.java)
            runCatching { context.startForegroundService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, DesktopOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }

        fun toggle(context: Context) {
            if (_isRunning.value) stop(context) else start(context)
        }

        fun sendAction(context: Context, action: String) {
            if (!_isRunning.value) return
            val intent = Intent(context, DesktopOverlayService::class.java).apply {
                this.action = action
            }
            runCatching { context.startService(intent) }
        }
    }
}
