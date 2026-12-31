package com.teelee.gridlaunch.os

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.teelee.gridlaunch.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class WallpaperTarget(val flags: Int) {
    HOME(WallpaperManager.FLAG_SYSTEM),
    LOCK(WallpaperManager.FLAG_LOCK),
    BOTH(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
}

data class BuiltInWallpaperPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    @DrawableRes val drawableResId: Int?,
    val swatchColor: Color
)

object WallpaperCatalog {
    val PRESETS = listOf(
        BuiltInWallpaperPreset(
            id = "horizon_dune",
            title = "Horizon Dune",
            subtitle = "Sandstone & slate dusk",
            drawableResId = R.drawable.wallpaper_horizon_dune,
            swatchColor = Color(0xFFD8B48A)
        ),
        BuiltInWallpaperPreset(
            id = "alpine_mist",
            title = "Alpine Mist",
            subtitle = "Eucalyptus & cool ridge",
            drawableResId = R.drawable.wallpaper_alpine_mist,
            swatchColor = Color(0xFF8AB8AC)
        ),
        BuiltInWallpaperPreset(
            id = "indigo_prism",
            title = "Indigo Prism",
            subtitle = "Frosted cobalt folds",
            drawableResId = R.drawable.wallpaper_indigo_prism,
            swatchColor = Color(0xFF89A7CF)
        ),
        BuiltInWallpaperPreset(
            id = "clay_arch",
            title = "Clay Arch",
            subtitle = "Muted plaster geometry",
            drawableResId = R.drawable.wallpaper_clay_arch,
            swatchColor = Color(0xFFCFA58C)
        ),
        BuiltInWallpaperPreset(
            id = "system",
            title = "Phone Wallpaper",
            subtitle = "Use Android system wallpaper",
            drawableResId = null,
            swatchColor = Color(0xFF3F4750)
        )
    )

    fun find(id: String): BuiltInWallpaperPreset =
        PRESETS.firstOrNull { it.id == id } ?: PRESETS.first()
}

/**
 * Android-compliant wallpaper setter & low-RAM backdrop decoder supporting Home,
 * Lock Screen, Both, and GridLaunch's 4 bundled high-res wallpapers.
 */
class WallpaperSetterManager(private val context: Context) {

    suspend fun decodeBuiltInBackdrop(
        @DrawableRes resId: Int,
        lowEndMode: Boolean
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val targetW = if (lowEndMode) 720 else 1080
            val targetH = if (lowEndMode) 1600 else 2400
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)

            val options = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds, targetW, targetH)
                inPreferredConfig = if (lowEndMode) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(context.resources, resId, options)?.asImageBitmap()
        }.getOrNull()
    }

    suspend fun applyBuiltInToSystem(
        @DrawableRes resId: Int,
        target: WallpaperTarget
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)

            val options = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds, 1080, 2400)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = BitmapFactory.decodeResource(context.resources, resId, options)
                ?: error("Failed to decode built-in wallpaper")

            try {
                val wm = WallpaperManager.getInstance(context)
                wm.setBitmap(bitmap, null, true, target.flags)
            } finally {
                bitmap.recycle()
            }
            Unit
        }
    }

    suspend fun applyFromUri(
        uri: Uri,
        target: WallpaperTarget,
        targetWidthPx: Int = 720,
        targetHeightPx: Int = 1600
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: error("Unable to open wallpaper stream")

            val options = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds, targetWidthPx, targetHeightPx)
                inPreferredConfig = Bitmap.Config.RGB_565
            }

            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: error("Failed to decode wallpaper bitmap")

            try {
                val wm = WallpaperManager.getInstance(context)
                wm.setBitmap(bitmap, null, true, target.flags)
            } finally {
                bitmap.recycle()
            }
            Unit
        }
    }

    private fun computeInSampleSize(
        options: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        val (height, width) = options.outHeight to options.outWidth
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
