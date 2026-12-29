package com.hyperdex.launcher.ui.companion

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun OledBlackoutScreen(
    timeText: String,
    onExit: () -> Unit
) {
    val activity = LocalContext.current as? Activity
    var shiftStep by remember { mutableIntStateOf(0) }

    DisposableEffect(activity) {
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val lp = window.attributes
            lp.screenBrightness = 0.01f
            window.attributes = lp
        }
        onDispose {
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = window.attributes
                lp.screenBrightness = originalBrightness
                window.attributes = lp
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            shiftStep = (shiftStep + 1) % 6
        }
    }

    val offsetY = ((shiftStep - 3) * 18).dp
    val offsetX = (((shiftStep % 3) - 1) * 14).dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onExit() })
            }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(x = offsetX, y = offsetY)
        ) {
            Text(
                text = timeText,
                color = Color(0xFF2B2F36),
                fontSize = 36.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "HyperDeX đang giữ màn hình ngoài luôn sáng • Chạm đúp để thoát",
                color = Color(0xFF262A30),
                fontSize = 12.sp
            )
        }
    }
}
