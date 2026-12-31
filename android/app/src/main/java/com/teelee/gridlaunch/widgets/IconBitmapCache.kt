package com.teelee.gridlaunch.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

data class CachedAppIcon(
    val bitmap: Bitmap,
    val imageBitmap: ImageBitmap,
    val byteCount: Int
)

/**
 * Bounded LRU bitmap + ImageBitmap cache sized for 720x1600 HD+ (~270 ppi) screens.
 * Pre-wraps ImageBitmap once per icon at 84 px (~28 KB each) so scrolling and opening
 * the App Drawer hit RAM synchronously with zero allocation or coroutine overhead.
 */
class IconBitmapCache(maxBytes: Int = 6 * 1024 * 1024) {

    private val cache = object : LruCache<String, CachedAppIcon>(maxBytes) {
        override fun sizeOf(key: String, value: CachedAppIcon): Int = value.byteCount
    }

    fun getCached(cacheKey: String): ImageBitmap? {
        val entry = cache.get(cacheKey) ?: return null
        return if (!entry.bitmap.isRecycled) entry.imageBitmap else {
            cache.remove(cacheKey)
            null
        }
    }

    fun getOrRender(
        cacheKey: String,
        drawable: Drawable,
        targetSizePx: Int = DEFAULT_ICON_PX_720P
    ): ImageBitmap {
        getCached(cacheKey)?.let { return it }

        val clamped = targetSizePx.coerceIn(72, MAX_ICON_PX_720P)
        val bitmap = Bitmap.createBitmap(clamped, clamped, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, clamped, clamped)
        drawable.draw(canvas)

        val imageBitmap = bitmap.asImageBitmap()
        cache.put(cacheKey, CachedAppIcon(bitmap, imageBitmap, bitmap.byteCount))
        return imageBitmap
    }

    fun trimToFraction(fraction: Float) {
        val target = (cache.maxSize() * fraction.coerceIn(0f, 1f)).toInt()
        cache.trimToSize(target)
    }

    fun clearAll() = cache.evictAll()

    companion object {
        const val DEFAULT_ICON_PX_720P = 84
        const val MAX_ICON_PX_720P = 96
    }
}
