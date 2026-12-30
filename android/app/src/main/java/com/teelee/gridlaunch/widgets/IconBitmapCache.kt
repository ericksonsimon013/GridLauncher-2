package com.teelee.gridlaunch.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.LruCache

/**
 * Bounded LRU bitmap cache sized for 720x1600 HD+ (~270 ppi) screens.
 * Caps decoded icons at 96-112 px (ARGB_8888 ~49 KB each), preventing giant
 * icon-pack bitmaps from pushing GridLaunch above 80 MB PSS.
 */
class IconBitmapCache(maxBytes: Int = 6 * 1024 * 1024) {

    private val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun getOrRender(
        cacheKey: String,
        drawable: Drawable,
        targetSizePx: Int = DEFAULT_ICON_PX_720P
    ): Bitmap {
        cache.get(cacheKey)?.let { if (!it.isRecycled) return it }

        val clamped = targetSizePx.coerceIn(72, MAX_ICON_PX_720P)
        val bitmap = Bitmap.createBitmap(clamped, clamped, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, clamped, clamped)
        drawable.draw(canvas)

        cache.put(cacheKey, bitmap)
        return bitmap
    }

    fun trimToFraction(fraction: Float) {
        val target = (cache.maxSize() * fraction.coerceIn(0f, 1f)).toInt()
        cache.trimToSize(target)
    }

    fun clearAll() = cache.evictAll()

    companion object {
        const val DEFAULT_ICON_PX_720P = 96
        const val MAX_ICON_PX_720P = 112
    }
}
