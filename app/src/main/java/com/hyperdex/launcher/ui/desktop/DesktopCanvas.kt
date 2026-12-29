package com.hyperdex.launcher.ui.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hyperdex.launcher.data.DesktopPreferences
import com.hyperdex.launcher.model.AppEntry
import com.hyperdex.launcher.model.WindowPreset
import com.hyperdex.launcher.overlay.DesktopShortcutAction
import com.hyperdex.launcher.overlay.KeyboardShortcutMapper
import com.hyperdex.launcher.overlay.OverlayWindowHost
import com.hyperdex.launcher.ui.theme.DesktopWallpaperBackground

@Composable
fun DesktopCanvas(
    apps: List<AppEntry>,
    prefs: DesktopPreferences,
    cachedIconProvider: (String) -> ImageBitmap?,
    iconLoader: suspend (String) -> ImageBitmap?,
    onLaunchApp: (AppEntry, WindowPreset) -> Unit,
    onLaunchSplitWorkspace: () -> Unit,
    onToggleTaskbarPin: (String) -> Unit,
    onToggleDesktopPin: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onCycleWallpaper: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onRefreshApps: () -> Unit,
    onShortcutAction: (DesktopShortcutAction) -> Unit
) {
    val byPkg = remember(apps) { apps.associateBy { it.packageName } }
    val desktopApps = remember(prefs.pinnedDesktop, byPkg) {
        prefs.pinnedDesktop.mapNotNull { byPkg[it] }
    }
    var desktopMenuExpanded by remember { mutableStateOf(false) }
    val rootFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { rootFocusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val action = KeyboardShortcutMapper.mapKeyEvent(
                    keyCode = keyEvent.nativeKeyEvent.keyCode,
                    isCtrlPressed = keyEvent.isCtrlPressed,
                    isAltPressed = keyEvent.isAltPressed,
                    isMetaPressed = keyEvent.isMetaPressed,
                    repeatCount = keyEvent.nativeKeyEvent.repeatCount
                )
                if (action != null) {
                    if (action == DesktopShortcutAction.ClosePopups) {
                        desktopMenuExpanded = false
                    }
                    onShortcutAction(action)
                    true
                } else {
                    false
                }
            }
            .desktopClickable(
                onPrimaryClick = { desktopMenuExpanded = false },
                onSecondaryClick = { desktopMenuExpanded = true }
            )
    ) {
        DesktopWallpaperBackground(
            wallpaperId = prefs.wallpaperId,
            customWallpaperUri = prefs.customWallpaperUri
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 104.dp),
            contentPadding = PaddingValues(
                start = 24.dp,
                top = 24.dp,
                end = 24.dp,
                bottom = (OverlayWindowHost.TASKBAR_HEIGHT_DP + 24).dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "__split_workspace__") {
                DesktopSplitTile(onClick = onLaunchSplitWorkspace)
            }

            items(desktopApps, key = { it.packageName }) { app ->
                val icon by produceState(
                    initialValue = cachedIconProvider(app.packageName),
                    app.packageName
                ) {
                    if (value == null) value = iconLoader(app.packageName)
                }
                DesktopShortcutTile(
                    app = app,
                    icon = icon,
                    isPinnedToTaskbar = app.packageName in prefs.pinnedTaskbar,
                    onLaunch = onLaunchApp,
                    onToggleTaskbarPin = onToggleTaskbarPin,
                    onToggleDesktopPin = onToggleDesktopPin,
                    onOpenAppInfo = onOpenAppInfo
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(1.dp)
        ) {
            DropdownMenu(
                expanded = desktopMenuExpanded,
                onDismissRequest = { desktopMenuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Mở Góc làm việc nhanh (Web + Văn phòng)") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.ViewSidebar, contentDescription = null) },
                    onClick = {
                        desktopMenuExpanded = false
                        onLaunchSplitWorkspace()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Đổi hình nền") },
                    leadingIcon = { Icon(Icons.Default.Wallpaper, contentDescription = null) },
                    onClick = {
                        desktopMenuExpanded = false
                        onCycleWallpaper()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Cài đặt hiển thị / DPI") },
                    leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    onClick = {
                        desktopMenuExpanded = false
                        onOpenDisplaySettings()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Làm mới danh sách ứng dụng") },
                    leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                    onClick = {
                        desktopMenuExpanded = false
                        onRefreshApps()
                    }
                )
            }
        }
    }
}

@Composable
private fun DesktopSplitTile(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.25f))
            .desktopClickable(onPrimaryClick = onClick, onSecondaryClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ViewSidebar,
                contentDescription = "Góc làm việc nhanh",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Web + Văn phòng",
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White
        )
    }
}

@Composable
private fun DesktopShortcutTile(
    app: AppEntry,
    icon: ImageBitmap?,
    isPinnedToTaskbar: Boolean,
    onLaunch: (AppEntry, WindowPreset) -> Unit,
    onToggleTaskbarPin: (String) -> Unit,
    onToggleDesktopPin: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(96.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.18f))
                .desktopClickable(
                    onPrimaryClick = { onLaunch(app, WindowPreset.CENTER) },
                    onSecondaryClick = { menuExpanded = true }
                )
                .padding(vertical = 12.dp, horizontal = 8.dp)
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = app.label,
                    tint = Color.White,
                    modifier = Modifier.size(44.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = app.label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White
            )
        }

        AppContextMenu(
            expanded = menuExpanded,
            app = app,
            isPinnedToTaskbar = isPinnedToTaskbar,
            isPinnedToDesktop = true,
            onDismiss = { menuExpanded = false },
            onLaunch = onLaunch,
            onToggleTaskbarPin = onToggleTaskbarPin,
            onToggleDesktopPin = onToggleDesktopPin,
            onOpenAppInfo = onOpenAppInfo
        )
    }
}
