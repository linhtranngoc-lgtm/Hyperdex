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
import android.os.IBinder
import android.provider.Settings
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.app.NotificationCompat
import com.hyperdex.launcher.HyperDexApp
import com.hyperdex.launcher.R
import com.hyperdex.launcher.data.DesktopPreferences
import com.hyperdex.launcher.data.DesktopStateReducer
import com.hyperdex.launcher.display.ExternalDisplayInfo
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
    private var attachedDisplayId: Int? = null
    private val activePopup = MutableStateFlow(ActiveOverlayPopup.NONE)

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
            ACTION_LAUNCH_SPLIT -> {
                launchSplitFromService()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        val lastId = attachedDisplayId
        detachOverlay()
        if (lastId != null) {
            val app = HyperDexApp.instance
            serviceScope.launch {
                val prefs = runCatching { app.preferencesRepository.preferences.first() }.getOrNull()
                if (prefs?.autoResetDpiOnDisconnect != false) {
                    app.shizukuBridge.resetDpiIfModified(lastId)
                }
            }
        }
        HyperDexApp.instance.systemStatusMonitor.stop()
        _isRunning.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observeExternalDisplay() {
        val app = HyperDexApp.instance
        serviceScope.launch {
            app.displayMonitor.externalDisplay.collect { info ->
                if (info == null) {
                    val oldId = attachedDisplayId
                    detachOverlay()
                    if (oldId != null) {
                        val prefs = runCatching { app.preferencesRepository.preferences.first() }.getOrNull()
                        if (prefs?.autoResetDpiOnDisconnect != false) {
                            app.shizukuBridge.resetDpiIfModified(oldId)
                        }
                    }
                } else if (attachedDisplayId != info.displayId) {
                    detachOverlay()
                    attachToExternalDisplay(info)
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

    private fun attachToExternalDisplay(info: ExternalDisplayInfo) {
        if (!Settings.canDrawOverlays(this)) return
        val app = HyperDexApp.instance
        val display = app.displayMonitor.getDisplayById(info.displayId) ?: return
        val host = OverlayWindowHost(
            baseContext = this,
            display = display,
            onOutsidePopupTouch = { activePopup.value = ActiveOverlayPopup.NONE }
        )
        host.attach(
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
                        iconProvider = { pkg -> app.appRepository.getIcon(pkg) },
                        onToggleStartMenu = { togglePopup(ActiveOverlayPopup.START_MENU) },
                        onLaunchSplitWorkspace = {
                            activePopup.value = ActiveOverlayPopup.NONE
                            launchSplitFromService()
                        },
                        onLaunchApp = { entry, preset ->
                            activePopup.value = ActiveOverlayPopup.NONE
                            launchAppOnCurrentDisplay(entry, preset)
                        },
                        onToggleTaskbarPin = { pkg ->
                            serviceScope.launch { app.preferencesRepository.toggleTaskbarPin(pkg) }
                        },
                        onToggleDesktopPin = { pkg ->
                            serviceScope.launch { app.preferencesRepository.toggleDesktopPin(pkg) }
                        },
                        onOpenAppInfo = { pkg ->
                            activePopup.value = ActiveOverlayPopup.NONE
                            app.displayMonitor.externalDisplay.value?.let { d ->
                                app.windowLauncher.launchAppInfoOnExternal(pkg, d, host.taskbarHeightPx)
                            }
                        },
                        onToggleVolumePopup = { togglePopup(ActiveOverlayPopup.VOLUME) },
                        onOpenNetworkSettings = {
                            activePopup.value = ActiveOverlayPopup.NONE
                            app.displayMonitor.externalDisplay.value?.let { d ->
                                app.windowLauncher.launchSystemSettingsOnExternal(
                                    Settings.ACTION_WIFI_SETTINGS,
                                    d,
                                    host.taskbarHeightPx
                                )
                            }
                        },
                        onOpenBluetoothSettings = {
                            activePopup.value = ActiveOverlayPopup.NONE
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
                                iconProvider = { pkg -> app.appRepository.getIcon(pkg) },
                                onLaunchApp = { entry, preset ->
                                    activePopup.value = ActiveOverlayPopup.NONE
                                    launchAppOnCurrentDisplay(entry, preset)
                                },
                                onToggleTaskbarPin = { pkg ->
                                    serviceScope.launch { app.preferencesRepository.toggleTaskbarPin(pkg) }
                                },
                                onToggleDesktopPin = { pkg ->
                                    serviceScope.launch { app.preferencesRepository.toggleDesktopPin(pkg) }
                                },
                                onOpenAppInfo = { pkg ->
                                    activePopup.value = ActiveOverlayPopup.NONE
                                    app.displayMonitor.externalDisplay.value?.let { d ->
                                        app.windowLauncher.launchAppInfoOnExternal(pkg, d, host.taskbarHeightPx)
                                    }
                                },
                                onDismiss = { activePopup.value = ActiveOverlayPopup.NONE }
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
                                    activePopup.value = ActiveOverlayPopup.NONE
                                    val displayInfo = app.displayMonitor.externalDisplay.value
                                    if (displayInfo != null) {
                                        serviceScope.launch {
                                            app.windowLauncher.launchPackage(
                                                item.packageName,
                                                displayInfo,
                                                WindowPreset.CENTER,
                                                host.taskbarHeightPx
                                            )
                                            app.preferencesRepository.recordAppLaunch(item.packageName)
                                        }
                                    }
                                },
                                onNotificationDismiss = { key -> HyperDexNotificationListener.dismiss(key) },
                                onClearAllNotifications = { HyperDexNotificationListener.dismissAll() },
                                onOpenNotificationSettings = {
                                    activePopup.value = ActiveOverlayPopup.NONE
                                    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { startActivity(intent) }
                                },
                                onDismiss = { activePopup.value = ActiveOverlayPopup.NONE }
                            )
                        }
                        ActiveOverlayPopup.NONE -> Unit
                    }
                }
            }
        )
        overlayHost = host
        attachedDisplayId = info.displayId
        launchDesktopBackdrop(info)
    }

    private fun launchDesktopBackdrop(info: ExternalDisplayInfo) {
        val intent = Intent(this, DesktopActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val options = ActivityOptions.makeBasic().apply {
            launchDisplayId = info.displayId
        }
        runCatching { startActivity(intent, options.toBundle()) }
    }

    private fun launchAppOnCurrentDisplay(entry: AppEntry, preset: WindowPreset) {
        val app = HyperDexApp.instance
        val info = app.displayMonitor.externalDisplay.value ?: return
        val taskbarHeight = overlayHost?.taskbarHeightPx ?: 84
        serviceScope.launch {
            app.windowLauncher.launchApp(entry, info, preset, taskbarHeight)
            app.preferencesRepository.recordAppLaunch(entry.packageName)
        }
    }

    private fun launchSplitFromService() {
        val app = HyperDexApp.instance
        val info = app.displayMonitor.externalDisplay.value ?: return
        val taskbarHeight = overlayHost?.taskbarHeightPx ?: 84
        serviceScope.launch {
            val prefs = app.preferencesRepository.preferences.first()
            val (left, right) = DesktopStateReducer.resolveSplitPair(prefs, app.appRepository.apps.value)
            app.windowLauncher.launchSplitWorkspace(left, right, info, taskbarHeight)
            left?.let { app.preferencesRepository.recordAppLaunch(it.packageName) }
            right?.let { app.preferencesRepository.recordAppLaunch(it.packageName) }
        }
    }

    private fun togglePopup(target: ActiveOverlayPopup) {
        activePopup.value = if (activePopup.value == target) ActiveOverlayPopup.NONE else target
    }

    private fun detachOverlay() {
        activePopup.value = ActiveOverlayPopup.NONE
        overlayHost?.detach()
        overlayHost = null
        attachedDisplayId = null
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
        const val ACTION_STOP = "com.hyperdex.launcher.ACTION_STOP"
        const val ACTION_TOGGLE_START_MENU = "com.hyperdex.launcher.ACTION_TOGGLE_START_MENU"
        const val ACTION_LAUNCH_SPLIT = "com.hyperdex.launcher.ACTION_LAUNCH_SPLIT"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, DesktopOverlayService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, DesktopOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun toggle(context: Context) {
            if (_isRunning.value) stop(context) else start(context)
        }

        fun sendAction(context: Context, action: String) {
            if (!_isRunning.value) return
            val intent = Intent(context, DesktopOverlayService::class.java).apply {
                this.action = action
            }
            context.startService(intent)
        }
    }
}
