package com.hyperdex.launcher

import android.app.Application
import com.hyperdex.launcher.apps.AppRepository
import com.hyperdex.launcher.data.PreferencesRepository
import com.hyperdex.launcher.display.DisplayMonitor
import com.hyperdex.launcher.display.ShizukuBridge
import com.hyperdex.launcher.notifications.NotificationStore
import com.hyperdex.launcher.system.SystemStatusMonitor
import com.hyperdex.launcher.window.WindowLauncher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class HyperDexApp : Application() {
    val appIoScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var appRepository: AppRepository
        private set
    lateinit var preferencesRepository: PreferencesRepository
        private set
    lateinit var displayMonitor: DisplayMonitor
        private set
    lateinit var shizukuBridge: ShizukuBridge
        private set
    lateinit var windowLauncher: WindowLauncher
        private set
    lateinit var notificationStore: NotificationStore
        private set
    lateinit var systemStatusMonitor: SystemStatusMonitor
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        appRepository = AppRepository(this)
        preferencesRepository = PreferencesRepository(this)
        displayMonitor = DisplayMonitor(this)
        shizukuBridge = ShizukuBridge(this)
        windowLauncher = WindowLauncher(this, shizukuBridge)
        notificationStore = NotificationStore(selfPackageName = packageName)
        systemStatusMonitor = SystemStatusMonitor(this)
    }

    companion object {
        @Volatile
        lateinit var instance: HyperDexApp
            private set
    }
}
