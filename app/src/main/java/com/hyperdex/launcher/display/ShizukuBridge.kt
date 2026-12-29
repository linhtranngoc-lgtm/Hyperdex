package com.hyperdex.launcher.display

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
        val ok = runShellCommand(ShizukuCommandBuilder.resetDensityCommand(displayId))
        if (ok) dpiTracker.clearModified(displayId)
        return ok
    }

    suspend fun resetDpiIfModified(displayId: Int): Boolean {
        if (!dpiTracker.isModified(displayId)) return false
        val ok = runShellCommand(ShizukuCommandBuilder.resetDensityCommand(displayId))
        if (ok) dpiTracker.clearModified(displayId)
        return ok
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

    suspend fun routeInputToExternalDisplay(
        displayId: Int,
        widthPx: Int,
        heightPx: Int
    ): Boolean {
        val r1 = runShellCommand(ShizukuCommandBuilder.rotateDisplayCommand(displayId, 1))
        if (!r1) return false
        delay(350L)
        runShellCommand(ShizukuCommandBuilder.rotateDisplayCommand(displayId, 0))
        delay(250L)
        runShellCommand(ShizukuCommandBuilder.freeDisplayRotationCommand(displayId))
        delay(250L)
        val cx = (widthPx / 2).coerceAtLeast(100)
        val cy = (heightPx / 2).coerceAtLeast(100)
        return runShellCommand(ShizukuCommandBuilder.tapDisplayCommand(displayId, cx, cy))
    }

    private suspend fun runShellCommand(command: Array<String>): Boolean = withContext(Dispatchers.IO) {
        val liveReady = _status.value == ShizukuStatus.READY &&
            runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!liveReady) return@withContext false

        withTimeoutOrNull(SHELL_TIMEOUT_MS) {
            var process: Process? = null
            try {
                val method = Shizuku::class.java.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java
                )
                method.isAccessible = true
                process = method.invoke(null, command, null, null) as Process
                runCatching { process.inputStream.bufferedReader().use { it.readText() } }
                runCatching { process.errorStream.bufferedReader().use { it.readText() } }
                process.waitFor() == 0
            } catch (_: Throwable) {
                false
            } finally {
                runCatching { process?.destroy() }
            }
        } ?: false
    }

    companion object {
        private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE_SHIZUKU = 9401
        private const val SHELL_TIMEOUT_MS = 5_000L
    }
}
