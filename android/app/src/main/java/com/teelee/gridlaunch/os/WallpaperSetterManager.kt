package com.teelee.gridlaunch.os

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class WallpaperTarget(val flags: Int) {
    HOME(WallpaperManager.FLAG_SYSTEM),
    LOCK(WallpaperManager.FLAG_LOCK),
    BOTH(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
}

/**
 * Android-compliant wallpaper setter supporting Home, Lock Screen, or Both
 * via WallpaperManager.FLAG_SYSTEM and FLAG_LOCK.
 */
class WallpaperSetterManager(private val context: Context) {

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
