package com.hyperdex.launcher.window

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.provider.Settings
import com.hyperdex.launcher.display.ExternalDisplayInfo
import com.hyperdex.launcher.display.ShizukuBridge
import com.hyperdex.launcher.display.ShizukuCommandBuilder
import com.hyperdex.launcher.display.ShizukuStatus
import com.hyperdex.launcher.model.AppEntry
import com.hyperdex.launcher.model.DisplayBounds
import com.hyperdex.launcher.model.WindowPreset
import kotlinx.coroutines.delay

class WindowLauncher(
    private val context: Context,
    private val shizukuBridge: ShizukuBridge
) {
    suspend fun launchApp(
        app: AppEntry,
        display: ExternalDisplayInfo,
        preset: WindowPreset,
        taskbarHeightPx: Int,
        bottomInsetPx: Int = 0
    ): Boolean {
        val bounds = WindowBoundsCalculator.calculate(
            DisplayBounds(display.widthPx, display.heightPx, taskbarHeightPx, bottomInsetPx),
            preset
        )
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        }
        val launched = startIntentOnDisplay(intent, display.displayId, bounds, forceFreeform = true)
        if (!launched && shizukuBridge.status.value == ShizukuStatus.READY) {
            return shizukuBridge.startActivityViaShell(
                displayId = display.displayId,
                packageName = app.packageName,
                activityName = app.activityName,
                fullscreen = false
            )
        }
        return launched
    }

    suspend fun launchPackage(
        packageName: String,
        display: ExternalDisplayInfo,
        preset: WindowPreset,
        taskbarHeightPx: Int,
        bottomInsetPx: Int = 0
    ): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        val bounds = WindowBoundsCalculator.calculate(
            DisplayBounds(display.widthPx, display.heightPx, taskbarHeightPx, bottomInsetPx),
            preset
        )
        return startIntentOnDisplay(launchIntent, display.displayId, bounds, forceFreeform = true)
    }

    suspend fun launchSplitWorkspace(
        leftApp: AppEntry?,
        rightApp: AppEntry?,
        display: ExternalDisplayInfo,
        taskbarHeightPx: Int,
        bottomInsetPx: Int = 0
    ) {
        if (leftApp != null) {
            launchApp(leftApp, display, WindowPreset.LEFT_HALF, taskbarHeightPx, bottomInsetPx)
        }
        if (leftApp != null && rightApp != null) {
            delay(ShizukuCommandBuilder.SPLIT_STAGGER_MS)
        }
        if (rightApp != null) {
            launchApp(rightApp, display, WindowPreset.RIGHT_HALF, taskbarHeightPx, bottomInsetPx)
        }
    }

    fun launchSystemSettingsOnExternal(
        action: String,
        display: ExternalDisplayInfo,
        taskbarHeightPx: Int
    ) {
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val bounds = WindowBoundsCalculator.calculate(
            DisplayBounds(display.widthPx, display.heightPx, taskbarHeightPx, 0),
            WindowPreset.CENTER
        )
        startIntentOnDisplay(intent, display.displayId, bounds, forceFreeform = true)
    }

    fun launchAppInfoOnExternal(
        packageName: String,
        display: ExternalDisplayInfo,
        taskbarHeightPx: Int
    ) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val bounds = WindowBoundsCalculator.calculate(
            DisplayBounds(display.widthPx, display.heightPx, taskbarHeightPx, 0),
            WindowPreset.CENTER
        )
        startIntentOnDisplay(intent, display.displayId, bounds, forceFreeform = true)
    }

    private fun startIntentOnDisplay(
        intent: Intent,
        displayId: Int,
        bounds: com.hyperdex.launcher.model.WindowRect,
        forceFreeform: Boolean
    ): Boolean {
        val options = ActivityOptions.makeBasic().apply {
            launchDisplayId = displayId
            setLaunchBounds(Rect(bounds.left, bounds.top, bounds.right, bounds.bottom))
            if (forceFreeform) {
                runCatching {
                    val method = ActivityOptions::class.java.getMethod(
                        "setLaunchWindowingMode",
                        Int::class.javaPrimitiveType
                    )
                    method.invoke(this, WINDOWING_MODE_FREEFORM)
                }
            }
        }
        return runCatching {
            context.startActivity(intent, options.toBundle())
            true
        }.getOrDefault(false)
    }

    companion object {
        private const val WINDOWING_MODE_FREEFORM = 5
    }
}
