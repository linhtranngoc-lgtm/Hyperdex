package com.hyperdex.launcher.ui.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hyperdex.launcher.data.BuiltinWallpaper
import com.hyperdex.launcher.data.DesktopPreferences
import com.hyperdex.launcher.data.DesktopStateReducer
import com.hyperdex.launcher.data.ThemeMode
import com.hyperdex.launcher.display.ExternalDisplayInfo
import com.hyperdex.launcher.display.ShizukuStatus
import com.hyperdex.launcher.model.AppEntry
import com.hyperdex.launcher.system.HyperOsChecklistState
import kotlin.math.roundToInt

@Composable
fun CompanionDashboard(
    displayInfo: ExternalDisplayInfo?,
    desktopRunning: Boolean,
    checklist: HyperOsChecklistState,
    prefs: DesktopPreferences,
    apps: List<AppEntry>,
    onToggleDesktop: () -> Unit,
    onEnterOledBlackout: () -> Unit,
    onRouteMouseKeyboardToExternal: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenHyperOsPopupPermission: () -> Unit,
    onOpenNotificationPermission: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onSelectSplitPair: (String?, String?) -> Unit,
    onCycleTheme: () -> Unit,
    onSelectBuiltinWallpaper: (String) -> Unit,
    onPickGalleryWallpaper: () -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onApplyDpi: (Int?) -> Unit,
    onResetDpi: () -> Unit,
    onToggleAutoResetDpi: (Boolean) -> Unit,
    onEnableHiddenDesktopFlags: () -> Unit
) {
    var pickingSplitSide by remember { mutableStateOf<String?>(null) }
    val (resolvedLeft, resolvedRight) = remember(prefs, apps) {
        DesktopStateReducer.resolveSplitPair(prefs, apps)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "HyperDeX",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Chế độ Desktop cho Xiaomi 13 Ultra",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onCycleTheme) {
                    Icon(
                        imageVector = if (prefs.themeMode == ThemeMode.LIGHT) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Đổi giao diện Sáng/Tối"
                    )
                }
            }

            // Card 1: External Display & Start/Stop
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (displayInfo != null) Color(0xFF22C55E) else Color(0xFF94A3B8))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (displayInfo != null) "Màn hình ngoài: Đã kết nối" else "Màn hình ngoài: Chưa phát hiện",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (displayInfo != null) {
                        Text(
                            text = "${displayInfo.widthPx}×${displayInfo.heightPx} @ ${displayInfo.refreshRate.roundToInt()}Hz • DPI ${displayInfo.densityDpi} • ID ${displayInfo.displayId}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Cắm cáp USB-C ra màn hình rời (hoặc bật Mô phỏng màn hình phụ trong Tùy chọn nhà phát triển để thử nghiệm).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = onToggleDesktop,
                        enabled = desktopRunning || checklist.canStartDesktop,
                        colors = if (desktopRunning) {
                            ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (desktopRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (desktopRunning) "Dừng chế độ Desktop" else "Bật chế độ Desktop lên màn hình ngoài")
                    }

                    if (desktopRunning) {
                        OutlinedButton(
                            onClick = onRouteMouseKeyboardToExternal,
                            enabled = displayInfo != null && checklist.shizukuStatus == ShizukuStatus.READY,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Mouse, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (checklist.shizukuStatus == ShizukuStatus.READY) {
                                    "Đẩy chuột & bàn phím sang màn hình ngoài"
                                } else {
                                    "Đẩy chuột & phím sang màn hình ngoài (cần Shizuku)"
                                }
                            )
                        }
                        OutlinedButton(
                            onClick = onEnterOledBlackout,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.DesktopWindows, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Chế độ màn hình đen OLED (Giữ màn hình ngoài luôn sáng)")
                        }
                    }
                }
            }

            // Card 2: HyperOS 3.0.4 Setup Checklist
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Checklist thiết lập HyperOS 3.0.4",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    ChecklistRow(
                        title = "Hiển thị trên các ứng dụng khác (Bắt buộc)",
                        granted = checklist.overlayGranted,
                        actionLabel = if (checklist.overlayGranted) "Đã cấp" else "Cấp quyền",
                        onClick = onOpenOverlayPermission
                    )
                    ChecklistRow(
                        title = "Cửa sổ pop-up khi chạy trong nền (HyperOS)",
                        granted = checklist.overlayGranted,
                        actionLabel = "Kiểm tra",
                        onClick = onOpenHyperOsPopupPermission
                    )
                    ChecklistRow(
                        title = "Truy cập thông báo (cho Trung tâm thông báo)",
                        granted = checklist.notificationAccessGranted,
                        actionLabel = if (checklist.notificationAccessGranted) "Đã bật" else "Bật ngay",
                        onClick = onOpenNotificationPermission
                    )
                    HorizontalDivider()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "3 tùy chọn cửa sổ tự do màn hình phụ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenDeveloperOptions) {
                            Text("Mở tùy chọn")
                        }
                    }
                }
            }

            // Card 3: Split Workspace Pair
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Góc làm việc nhanh (Web + Văn phòng)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { pickingSplitSide = "left" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Trái: ${resolvedLeft?.label ?: "Chưa chọn"}", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { pickingSplitSide = "right" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Phải: ${resolvedRight?.label ?: "Chưa chọn"}", maxLines = 1)
                        }
                    }
                }
            }

            // Card 4: Wallpaper
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Hình nền Desktop",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = onPickGalleryWallpaper) {
                            Icon(Icons.Default.Wallpaper, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Chọn từ ảnh")
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        BuiltinWallpaper.entries.forEach { wp ->
                            FilterChip(
                                selected = prefs.customWallpaperUri == null && prefs.wallpaperId == wp.id,
                                onClick = { onSelectBuiltinWallpaper(wp.id) },
                                label = { Text(wp.label) }
                            )
                        }
                    }
                }
            }

            // Card 5: Optional Shizuku & DPI
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nâng cao (Shizuku — Không bắt buộc)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = when (checklist.shizukuStatus) {
                                    ShizukuStatus.READY -> "Trạng thái: Đã sẵn sàng (có thể chỉnh DPI màn hình ngoài)"
                                    ShizukuStatus.PERMISSION_REQUIRED -> "Trạng thái: Cần cấp quyền Shizuku cho HyperDeX"
                                    ShizukuStatus.NOT_RUNNING -> "Trạng thái: Đã cài Shizuku nhưng chưa khởi động dịch vụ"
                                    ShizukuStatus.NOT_INSTALLED -> "Trạng thái: Chưa cài Shizuku (HyperDeX vẫn chạy bình thường)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onRefreshShizuku) {
                            Icon(Icons.Default.Refresh, contentDescription = "Làm mới Shizuku")
                        }
                    }

                    if (checklist.shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED) {
                        Button(onClick = onRequestShizukuPermission) {
                            Text("Cấp quyền Shizuku")
                        }
                    }

                    val shizukuReady = checklist.shizukuStatus == ShizukuStatus.READY
                    Text(
                        text = "DPI màn hình ngoài",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        HyperOsChecklistState.DPI_PRESETS.forEach { dpi ->
                            FilterChip(
                                selected = prefs.customDpi == dpi,
                                enabled = shizukuReady && displayInfo != null,
                                onClick = { onApplyDpi(dpi) },
                                label = { Text(dpi?.toString() ?: "Mặc định") }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tự khôi phục DPI mặc định khi rút cáp",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = prefs.autoResetDpiOnDisconnect,
                            onCheckedChange = onToggleAutoResetDpi
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onResetDpi,
                            enabled = shizukuReady && displayInfo != null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Đặt lại DPI mặc định")
                        }
                        OutlinedButton(
                            onClick = onEnableHiddenDesktopFlags,
                            enabled = shizukuReady,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Bật cờ Desktop ẩn")
                        }
                    }
                }
            }
        }
    }

    if (pickingSplitSide != null) {
        val isLeft = pickingSplitSide == "left"
        AlertDialog(
            onDismissRequest = { pickingSplitSide = null },
            title = { Text(if (isLeft) "Chọn ứng dụng nửa trái" else "Chọn ứng dụng nửa phải") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(apps, key = { it.packageName }) { app ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isLeft) {
                                        onSelectSplitPair(app.packageName, resolvedRight?.packageName)
                                    } else {
                                        onSelectSplitPair(resolvedLeft?.packageName, app.packageName)
                                    }
                                    pickingSplitSide = null
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp)
                        ) {
                            Text(app.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickingSplitSide = null }) {
                    Text("Đóng")
                }
            }
        )
    }
}

@Composable
private fun ChecklistRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = if (granted) Color(0xFF22C55E) else Color(0xFFF59E0B),
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onClick) {
            Text(actionLabel)
        }
    }
}
