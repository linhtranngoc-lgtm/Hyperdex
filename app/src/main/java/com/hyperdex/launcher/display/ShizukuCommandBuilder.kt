package com.hyperdex.launcher.display

import java.util.Collections

object ShizukuCommandBuilder {
    const val MIN_SAFE_DPI = 120
    const val MAX_SAFE_DPI = 640
    const val SPLIT_STAGGER_MS = 250L

    fun clampDpi(dpi: Int): Int = dpi.coerceIn(MIN_SAFE_DPI, MAX_SAFE_DPI)

    fun setDensityCommand(displayId: Int, dpi: Int): Array<String> =
        arrayOf("wm", "density", clampDpi(dpi).toString(), "-d", displayId.toString())

    fun resetDensityCommand(displayId: Int): Array<String> =
        arrayOf("wm", "density", "reset", "-d", displayId.toString())

    fun launchFreeformCommand(displayId: Int, packageName: String, activityName: String): Array<String> =
        arrayOf("am", "start", "--display", displayId.toString(), "--windowingMode", "5", "-n", "$packageName/$activityName")

    fun launchFullscreenCommand(displayId: Int, packageName: String, activityName: String): Array<String> =
        arrayOf("am", "start", "--display", displayId.toString(), "--windowingMode", "1", "-n", "$packageName/$activityName")

    fun enableDesktopModeSettingCommand(): Array<String> =
        arrayOf("settings", "put", "global", "force_desktop_mode_on_external_displays", "1")

    fun enableFreeformSupportCommand(): Array<String> =
        arrayOf("settings", "put", "global", "enable_freeform_support", "1")
}

class DpiModificationTracker {
    private val modifiedDisplays = Collections.synchronizedSet(HashSet<Int>())

    fun markModified(displayId: Int) {
        modifiedDisplays.add(displayId)
    }

    fun isModified(displayId: Int): Boolean = modifiedDisplays.contains(displayId)

    fun clearModified(displayId: Int): Boolean = modifiedDisplays.remove(displayId)

    fun consumeIfModified(displayId: Int): Boolean = modifiedDisplays.remove(displayId)

    fun clearAll() {
        modifiedDisplays.clear()
    }
}
