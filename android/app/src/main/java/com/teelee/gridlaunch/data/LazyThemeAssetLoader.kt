package com.teelee.gridlaunch.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Streams large theme/wallpaper/font assets strictly on demand from disk
 * using Dispatchers.IO and inSampleSize decoding tailored to 720x1600 HD+.
 */
class LazyThemeAssetLoader(private val context: Context) {

    suspend fun decodeWallpaperForDisplay(
        assetPath: String,
        targetWidthPx: Int = 720,
        targetHeightPx: Int = 1600
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }

            val options = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds, targetWidthPx, targetHeightPx)
                inPreferredConfig = Bitmap.Config.RGB_565
            }

            context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
        }.getOrNull()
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
