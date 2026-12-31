package com.teelee.gridlaunch

import android.app.Application
import android.content.ComponentCallbacks2
import com.teelee.gridlaunch.os.BatterySaverMonitor
import com.teelee.gridlaunch.os.DirectBootHelper
import com.teelee.gridlaunch.widgets.IconBitmapCache

/**
 * Responds cooperatively to Android's Low Memory Killer signals on 3 GB RAM
 * devices (such as Nokia 2.4) by trimming bounded icon caches when backgrounded.
 */
class GridLaunchApp : Application() {

    lateinit var iconCache: IconBitmapCache
        private set

    override fun onCreate() {
        super.onCreate()
        // Sized specifically for 720x1600 (270 ppi): ~6 MB cap max
        iconCache = IconBitmapCache(maxBytes = 6 * 1024 * 1024)
        DirectBootHelper.init(this)
        BatterySaverMonitor.init(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE -> iconCache.clearAll()
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> iconCache.trimToFraction(0.25f)
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> iconCache.trimToFraction(0.50f)
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        iconCache.clearAll()
    }
}
