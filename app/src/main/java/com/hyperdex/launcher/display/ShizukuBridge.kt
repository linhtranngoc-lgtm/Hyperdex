package com.hyperdex.launcher.display

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    READY
}

class ShizukuBridge(private val context: Context) {
    private val _status = MutableStateFlow(ShizukuStatus.NOT_INSTALLED)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val dpiTracker = DpiModificationTracker()

    private val binderListener = Shizuku.OnBinderReceivedListener { refreshStatus() }
    private val binderDeadListener = Shizuku.OnBinderDeadListener { refreshStatus() }
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, _ -> refreshStatus() }

    init {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionListener)
        }
        refreshStatus()
    }

    fun refreshStatus() {
        val installed = runCatching {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)

        if (!installed) {
            _status.value = ShizukuStatus.NOT_INSTALLED
            return
        }

        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            _status.value = ShizukuStatus.NOT_RUNNING
            return
        }

        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        _status.value = if (granted) ShizukuStatus.READY else ShizukuStatus.PERMISSION_REQUIRED
    }

    fun requestPermission() {
        runCatching {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            } else {
                refreshStatus()
            }
        }
    }

    suspend fun applyDisplayDpi(displayId: Int, dpi: Int): Boolean {
        val ok = runShellCommand(ShizukuCommandBuilder.setDensityCommand(displayId, dpi))
        if (ok) dpiTracker.markModified(displayId)
        return ok
    }

    suspend fun resetDisplayDpi(displayId: Int): Boolean {
        dpiTracker.consumeIfModified(displayId)
        return runShellCommand(ShizukuCommandBuilder.resetDensityCommand(displayId))
    }

    suspend fun resetDpiIfModified(displayId: Int): Boolean {
        if (!dpiTracker.consumeIfModified(displayId)) return false
        return runShellCommand(ShizukuCommandBuilder.resetDensityCommand(displayId))
    }

    suspend fun startActivityViaShell(
        displayId: Int,
        packageName: String,
        activityName: String,
        fullscreen: Boolean = false
    ): Boolean {
        val cmd = if (fullscreen) {
            ShizukuCommandBuilder.launchFullscreenCommand(displayId, packageName, activityName)
        } else {
            ShizukuCommandBuilder.launchFreeformCommand(displayId, packageName, activityName)
        }
        return runShellCommand(cmd)
    }

    suspend fun enableHiddenDesktopFlags(): Boolean {
        val a = runShellCommand(ShizukuCommandBuilder.enableDesktopModeSettingCommand())
        val b = runShellCommand(ShizukuCommandBuilder.enableFreeformSupportCommand())
        return a && b
    }

    private suspend fun runShellCommand(command: Array<String>): Boolean = withContext(Dispatchers.IO) {
        if (_status.value != ShizukuStatus.READY) return@withContext false
        runCatching {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val process = method.invoke(null, command, null, null) as Process
            val exitCode = process.waitFor()
            process.destroy()
            exitCode == 0
        }.getOrDefault(false)
    }

    companion object {
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE_SHIZUKU = 9401
    }
}
