package com.hyperdex.launcher.ui.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hyperdex.launcher.apps.AppCatalogFilter
import com.hyperdex.launcher.data.DesktopPreferences
import com.hyperdex.launcher.data.ThemeMode
import com.hyperdex.launcher.model.AppEntry
import com.hyperdex.launcher.model.AppTab
import com.hyperdex.launcher.model.WindowPreset
import com.hyperdex.launcher.ui.theme.DexDarkPanelSurface
import com.hyperdex.launcher.ui.theme.DexLightPanelSurface

@Composable
fun StartMenuOverlay(
    apps: List<AppEntry>,
    prefs: DesktopPreferences,
    cachedIconProvider: (String) -> ImageBitmap?,
    iconLoader: suspend (String) -> ImageBitmap?,
    onDropdownOpenChange: (Boolean) -> Unit,
    onLaunchApp: (AppEntry, WindowPreset) -> Unit,
    onToggleTaskbarPin: (String) -> Unit,
    onToggleDesktopPin: (String) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = when (prefs.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(AppTab.OFFICE_AND_WEB) }
    var highlightedIndex by remember { mutableIntStateOf(0) }
    val searchFocusRequester = remember { FocusRequester() }
    val gridState = rememberLazyGridState()

    val filtered = remember(apps, query, selectedTab, prefs.recentSession) {
        AppCatalogFilter.filter(apps, query, selectedTab, prefs.recentSession)
    }

    LaunchedEffect(Unit) {
        runCatching { searchFocusRequester.requestFocus() }
    }

    LaunchedEffect(filtered) {
        highlightedIndex = 0
    }

    LaunchedEffect(highlightedIndex, filtered.size) {
        if (filtered.isNotEmpty() && highlightedIndex in filtered.indices) {
            runCatching { gridState.animateScrollToItem(highlightedIndex) }
        }
    }

    Box(
        contentAlignment = Alignment.BottomStart,
        modifier = Modifier
            .padding(start = 12.dp, bottom = 8.dp)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.Escape -> {
                        onDismiss()
                        true
                    }
                    Key.Enter, Key.NumPadEnter -> {
                        filtered.getOrNull(highlightedIndex)?.let { onLaunchApp(it, WindowPreset.CENTER) }
                        true
                    }
                    Key.DirectionRight -> {
                        if (query.isNotEmpty()) return@onPreviewKeyEvent false
                        if (filtered.isNotEmpty()) highlightedIndex = (highlightedIndex + 1).coerceAtMost(filtered.lastIndex)
                        true
                    }
                    Key.DirectionLeft -> {
                        if (query.isNotEmpty()) return@onPreviewKeyEvent false
                        if (filtered.isNotEmpty()) highlightedIndex = (highlightedIndex - 1).coerceAtLeast(0)
                        true
                    }
                    Key.DirectionDown -> {
                        if (filtered.isNotEmpty()) highlightedIndex = (highlightedIndex + 4).coerceAtMost(filtered.lastIndex)
                        true
                    }
                    Key.DirectionUp -> {
                        if (filtered.isNotEmpty()) highlightedIndex = (highlightedIndex - 4).coerceAtLeast(0)
                        true
                    }
                    else -> false
                }
            }
    ) {
        Surface(
            color = if (isDark) DexDarkPanelSurface else DexLightPanelSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            shadowElevation = 14.dp,
            modifier = Modifier
                .widthIn(min = 360.dp, max = 560.dp)
                .heightIn(min = 240.dp, max = 460.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text("Tìm ứng dụng (hỗ trợ không dấu)...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Xóa")
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(searchFocusRequester)
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Đóng")
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTab == AppTab.OFFICE_AND_WEB,
                        onClick = { selectedTab = AppTab.OFFICE_AND_WEB },
                        label = { Text("Văn phòng & Web") }
                    )
                    FilterChip(
                        selected = selectedTab == AppTab.ALL,
                        onClick = { selectedTab = AppTab.ALL },
                        label = { Text("Tất cả (${apps.size})") }
                    )
                    FilterChip(
                        selected = selectedTab == AppTab.RECENT,
                        onClick = { selectedTab = AppTab.RECENT },
                        label = { Text("Gần đây") }
                    )
                }

                Spacer(Modifier.height(10.dp))

                if (filtered.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    ) {
                        Text(
                            text = if (query.isNotBlank()) "Không tìm thấy ứng dụng phù hợp" else "Chưa có ứng dụng trong mục này",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(4),
                        contentPadding = PaddingValues(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 310.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, item -> item.packageName }) { idx, app ->
                            val icon by produceState(
                                initialValue = cachedIconProvider(app.packageName),
                                app.packageName
                            ) {
                                if (value == null) value = iconLoader(app.packageName)
                            }
                            StartMenuAppTile(
                                app = app,
                                icon = icon,
                                highlighted = idx == highlightedIndex,
                                isPinnedToTaskbar = app.packageName in prefs.pinnedTaskbar,
                                isPinnedToDesktop = app.packageName in prefs.pinnedDesktop,
                                onDropdownOpenChange = onDropdownOpenChange,
                                onLaunch = onLaunchApp,
                                onToggleTaskbarPin = onToggleTaskbarPin,
                                onToggleDesktopPin = onToggleDesktopPin,
                                onOpenAppInfo = onOpenAppInfo
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StartMenuAppTile(
    app: AppEntry,
    icon: ImageBitmap?,
    highlighted: Boolean,
    isPinnedToTaskbar: Boolean,
    isPinnedToDesktop: Boolean,
    onDropdownOpenChange: (Boolean) -> Unit,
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
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent
                )
                .desktopClickable(
                    onPrimaryClick = { onLaunch(app, WindowPreset.CENTER) },
                    onSecondaryClick = {
                        menuExpanded = true
                        onDropdownOpenChange(true)
                    }
                )
                .padding(vertical = 10.dp, horizontal = 6.dp)
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = app.label,
                    modifier = Modifier.size(38.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = app.label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        AppContextMenu(
            expanded = menuExpanded,
            app = app,
            isPinnedToTaskbar = isPinnedToTaskbar,
            isPinnedToDesktop = isPinnedToDesktop,
            onDismiss = {
                menuExpanded = false
                onDropdownOpenChange(false)
            },
            onLaunch = onLaunch,
            onToggleTaskbarPin = onToggleTaskbarPin,
            onToggleDesktopPin = onToggleDesktopPin,
            onOpenAppInfo = onOpenAppInfo
        )
    }
}
