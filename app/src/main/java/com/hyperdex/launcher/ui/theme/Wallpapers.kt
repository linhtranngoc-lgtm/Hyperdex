package com.hyperdex.launcher.ui.theme

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.hyperdex.launcher.data.BuiltinWallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WallpaperSampleCalculator {
    const val DEFAULT_MAX_DIMENSION = 2560

    fun calculateInSampleSize(
        width: Int,
        height: Int,
        maxDimension: Int = DEFAULT_MAX_DIMENSION
    ): Int {
        if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
        var sampleSize = 1
        val largest = maxOf(width, height)
        while (largest / sampleSize > maxDimension) {
            sampleSize *= 2
        }
        return sampleSize
    }
}

fun wallpaperBrush(wallpaper: BuiltinWallpaper): Brush = when (wallpaper) {
    BuiltinWallpaper.AURORA -> Brush.linearGradient(
        colors = listOf(Color(0xFF091526), Color(0xFF0E3454), Color(0xFF134E5E), Color(0xFF0A192F))
    )
    BuiltinWallpaper.MIDNIGHT -> Brush.linearGradient(
        colors = listOf(Color(0xFF090D16), Color(0xFF161B33), Color(0xFF231942))
    )
    BuiltinWallpaper.CARBON -> Brush.linearGradient(
        colors = listOf(Color(0xFF121417), Color(0xFF1E2229), Color(0xFF2B313B))
    )
    BuiltinWallpaper.DAYLIGHT -> Brush.linearGradient(
        colors = listOf(Color(0xFF1D4E89), Color(0xFF2B7A9E), Color(0xFF56B4D3))
    )
}

@Composable
fun DesktopWallpaperBackground(
    wallpaperId: String,
    customWallpaperUri: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val customBitmap = produceState<ImageBitmap?>(initialValue = null, customWallpaperUri) {
        value = if (customWallpaperUri.isNullOrBlank()) {
            null
        } else {
            loadCustomWallpaper(context, customWallpaperUri)
        }
    }.value

    val builtin = BuiltinWallpaper.fromId(wallpaperId)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(wallpaperBrush(builtin))
    ) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.16f))
            )
        }
    }
}

private suspend fun loadCustomWallpaper(context: Context, uriString: String): ImageBitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            val sampleSize = WallpaperSampleCalculator.calculateInSampleSize(
                boundsOptions.outWidth,
                boundsOptions.outHeight
            )
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)?.asImageBitmap()
            }
        }.getOrNull()
    }
