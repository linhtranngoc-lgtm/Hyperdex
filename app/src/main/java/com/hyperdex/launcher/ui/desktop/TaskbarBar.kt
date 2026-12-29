package com.hyperdex.launcher.ui.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyperdex.launcher.data.DesktopPreferences
import com.hyperdex.launcher.data.ThemeMode
import com.hyperdex.launcher.model.AppEntry
import com.hyperdex.launcher.model.WindowPreset
import com.hyperdex.launcher.overlay.ActiveOverlayPopup
import com.hyperdex.launcher.overlay.OverlayWindowHost
import com.hyperdex.launcher.system.SystemStatus
import com.hyperdex.launcher.ui.theme.DexDarkTaskbarSurface
import com.hyperdex.launcher.ui.theme.DexLightTaskbarSurface

@Composable
fun TaskbarBar(
    apps: List<AppEntry>,
    prefs: DesktopPreferences,
    systemStatus: SystemStatus,
    unreadNotifications: Int,
    activePopup: ActiveOverlayPopup,
    cachedIconProvider: (String) -> ImageBitmap?,
    iconLoader: suspend (String) -> ImageBitmap?,
    onToggleStartMenu: () -> Unit,
    onLaunchSplitWorkspace: () -> Unit,
    onLaunchApp: (AppEntry, WindowPreset) -> Unit,
    onToggleTaskbarPin: (String) -> Unit,
    onToggleDesktopPin: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onToggleVolumePopup: () -> Unit,
    onOpenNetworkSettings: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onToggleNotificationPopup: () -> Unit,
    onToggleCalendarPopup: () -> Unit
) {
    val isDark = when (prefs.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val barBg = if (isDark) DexDarkTaskbarSurface else DexLightTaskbarSurface
    val byPkg = remember(apps) { apps.associateBy { it.packageName } }
    val pinnedEntries = remember(prefs.pinnedTaskbar, byPkg) {
        prefs.pinnedTaskbar.mapNotNull { byPkg[it] }
    }
    val recentOnlyEntries = remember(prefs.recentSession, prefs.pinnedTaskbar, byPkg) {
        prefs.recentSession
            .filterNot { it in prefs.pinnedTaskbar }
            .take(5)
            .mapNotNull { byPkg[it] }
    }

    Surface(
        color = barBg,
        tonalElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(OverlayWindowHost.TASKBAR_HEIGHT_DP.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            TaskbarActionPill(
                highlighted = activePopup == ActiveOverlayPopup.START_MENU,
                onClick = onToggleStartMenu
            ) {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = "Start",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Start",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(Modifier.width(8.dp))

            TaskbarActionPill(
                highlighted = false,
                onClick = onLaunchSplitWorkspace
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ViewSidebar,
                    contentDescription = "Góc làm việc nhanh",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Web + VP",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(26.dp)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            )
            Spacer(Modifier.width(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
            ) {
                pinnedEntries.forEach { entry ->
                    val icon by produceState(
                        initialValue = cachedIconProvider(entry.packageName),
                        entry.packageName
                    ) {
                        if (value == null) value = iconLoader(entry.packageName)
                    }
                    TaskbarAppButton(
                        app = entry,
                        icon = icon,
                        isActiveRecent = entry.packageName in prefs.recentSession,
                        isPinnedToTaskbar = true,
                        isPinnedToDesktop = entry.packageName in prefs.pinnedDesktop,
                        onLaunch = onLaunchApp,
                        onToggleTaskbarPin = onToggleTaskbarPin,
                        onToggleDesktopPin = onToggleDesktopPin,
                        onOpenAppInfo = onOpenAppInfo
                    )
                }

                if (recentOnlyEntries.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .width(1.dp)
                            .height(22.dp)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    )
                    recentOnlyEntries.forEach { entry ->
                        val icon by produceState(
                            initialValue = cachedIconProvider(entry.packageName),
                            entry.packageName
                        ) {
                            if (value == null) value = iconLoader(entry.packageName)
                        }
                        TaskbarAppButton(
                            app = entry,
                            icon = icon,
                            isActiveRecent = true,
                            isPinnedToTaskbar = false,
                            isPinnedToDesktop = entry.packageName in prefs.pinnedDesktop,
                            onLaunch = onLaunchApp,
                            onToggleTaskbarPin = onToggleTaskbarPin,
                            onToggleDesktopPin = onToggleDesktopPin,
                            onOpenAppInfo = onOpenAppInfo
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TrayIconButton(
                    highlighted = activePopup == ActiveOverlayPopup.VOLUME,
                    onClick = onToggleVolumePopup
                ) {
                    Icon(
                        imageVector = if (systemStatus.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Âm lượng",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }

                TrayIconButton(highlighted = false, onClick = onOpenNetworkSettings) {
                    Icon(
                        imageVector = if (systemStatus.wifiConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                        contentDescription = "Wi-Fi",
                        tint = if (systemStatus.wifiConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }

                TrayIconButton(highlighted = false, onClick = onOpenBluetoothSettings) {
                    Icon(
                        imageVector = Icons.Default.Bluetooth,
                        contentDescription = "Bluetooth",
                        tint = if (systemStatus.bluetoothEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = if (systemStatus.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        contentDescription = "Pin",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${systemStatus.batteryPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                TrayIconButton(
                    highlighted = activePopup == ActiveOverlayPopup.NOTIFICATIONS,
                    onClick = onToggleNotificationPopup
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Thông báo",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                        if (unreadNotifications > 0) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444))
                            ) {
                                Text(
                                    text = if (unreadNotifications > 9) "9+" else unreadNotifications.toString(),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (activePopup == ActiveOverlayPopup.CALENDAR) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .clickable(onClick = onToggleCalendarPopup)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = systemStatus.timeText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = systemStatus.dateText,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskbarActionPill(
    highlighted: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (highlighted) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        content()
    }
}

@Composable
private fun TrayIconButton(
    highlighted: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent
            )
            .clickable(onClick = onClick)
    ) {
        content()
    }
}

@Composable
private fun TaskbarAppButton(
    app: AppEntry,
    icon: ImageBitmap?,
    isActiveRecent: Boolean,
    isPinnedToTaskbar: Boolean,
    isPinnedToDesktop: Boolean,
    onLaunch: (AppEntry, WindowPreset) -> Unit,
    onToggleTaskbarPin: (String) -> Unit,
    onToggleDesktopPin: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxHeight()
            .padding(vertical = 6.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .desktopClickable(
                    onPrimaryClick = { onLaunch(app, WindowPreset.CENTER) },
                    onSecondaryClick = { menuExpanded = true }
                )
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = app.label,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = app.label,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = app.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(68.dp)
                )
            }
            if (isActiveRecent) {
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }

        AppContextMenu(
            expanded = menuExpanded,
            app = app,
            isPinnedToTaskbar = isPinnedToTaskbar,
            isPinnedToDesktop = isPinnedToDesktop,
            onDismiss = { menuExpanded = false },
            onLaunch = onLaunch,
            onToggleTaskbarPin = onToggleTaskbarPin,
            onToggleDesktopPin = onToggleDesktopPin,
            onOpenAppInfo = onOpenAppInfo
        )
    }
}
