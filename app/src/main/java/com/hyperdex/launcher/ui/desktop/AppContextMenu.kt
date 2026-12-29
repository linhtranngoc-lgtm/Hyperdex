package com.hyperdex.launcher.ui.desktop

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import com.hyperdex.launcher.model.AppEntry
import com.hyperdex.launcher.model.WindowPreset

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.desktopClickable(
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit
): Modifier = this
    .pointerInput(onSecondaryClick) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                    event.changes.forEach { it.consume() }
                    onSecondaryClick()
                }
            }
        }
    }
    .combinedClickable(
        onClick = onPrimaryClick,
        onLongClick = onSecondaryClick
    )

@Composable
fun AppContextMenu(
    expanded: Boolean,
    app: AppEntry,
    isPinnedToTaskbar: Boolean,
    isPinnedToDesktop: Boolean,
    onDismiss: () -> Unit,
    onLaunch: (AppEntry, WindowPreset) -> Unit,
    onToggleTaskbarPin: (String) -> Unit,
    onToggleDesktopPin: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        DropdownMenuItem(
            text = { Text("Mở cửa sổ chuẩn") },
            leadingIcon = { Icon(Icons.Default.CropFree, contentDescription = null) },
            onClick = {
                onDismiss()
                onLaunch(app, WindowPreset.CENTER)
            }
        )
        DropdownMenuItem(
            text = { Text("Mở nửa trái") },
            leadingIcon = { Icon(Icons.Default.VerticalSplit, contentDescription = null) },
            onClick = {
                onDismiss()
                onLaunch(app, WindowPreset.LEFT_HALF)
            }
        )
        DropdownMenuItem(
            text = { Text("Mở nửa phải") },
            leadingIcon = { Icon(Icons.Default.VerticalSplit, contentDescription = null) },
            onClick = {
                onDismiss()
                onLaunch(app, WindowPreset.RIGHT_HALF)
            }
        )
        DropdownMenuItem(
            text = { Text("Phóng to") },
            leadingIcon = { Icon(Icons.Default.OpenInFull, contentDescription = null) },
            onClick = {
                onDismiss()
                onLaunch(app, WindowPreset.MAXIMIZED)
            }
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(if (isPinnedToTaskbar) "Bỏ ghim Taskbar" else "Ghim vào Taskbar") },
            leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
            onClick = {
                onDismiss()
                onToggleTaskbarPin(app.packageName)
            }
        )
        DropdownMenuItem(
            text = { Text(if (isPinnedToDesktop) "Xóa khỏi Desktop" else "Đưa ra Desktop") },
            leadingIcon = { Icon(Icons.Default.DesktopWindows, contentDescription = null) },
            onClick = {
                onDismiss()
                onToggleDesktopPin(app.packageName)
            }
        )
        DropdownMenuItem(
            text = { Text("Thông tin ứng dụng") },
            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
            onClick = {
                onDismiss()
                onOpenAppInfo(app.packageName)
            }
        )
    }
}
