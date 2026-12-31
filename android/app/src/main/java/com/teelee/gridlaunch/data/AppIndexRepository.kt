package com.teelee.gridlaunch.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.teelee.gridlaunch.GridLaunchApp
import com.teelee.gridlaunch.widgets.IconBitmapCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

@Immutable
data class AppRecord(
    val packageName: String,
    val activityName: String,
    val label: String,
    val isSystemApp: Boolean
) {
    val stableKey: String = "$packageName/$activityName"
    val firstLetter: String = label.firstOrNull()?.uppercaseChar()?.toString() ?: "#"
}

/**
 * Offloads PackageManager queries & icon rasterization to Dispatchers.IO while exposing
 * synchronous RAM cache reads so App Drawer / Home screens render in 0ms on cache hits.
 */
class AppIndexRepository(private val context: Context) {

    val iconCache: IconBitmapCache? =
        (context.applicationContext as? GridLaunchApp)?.iconCache

    suspend fun loadInstalledAppsOnIo(): List<AppRecord> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())

        resolved
            .asSequence()
            .map { info ->
                val ai = info.activityInfo
                val isSys = (ai.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                AppRecord(
                    packageName = ai.packageName,
                    activityName = ai.name,
                    label = info.loadLabel(pm).toString(),
                    isSystemApp = isSys
                )
            }
            .distinctBy { it.stableKey }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun getCachedIcon(app: AppRecord): ImageBitmap? =
        iconCache?.getCached(app.stableKey)

    suspend fun loadIconBitmap(app: AppRecord): ImageBitmap? {
        iconCache?.getCached(app.stableKey)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val component = ComponentName(app.packageName, app.activityName)
                val drawable = context.packageManager.getActivityIcon(component)
                iconCache?.getOrRender(app.stableKey, drawable)
            }.getOrNull()
        }
    }

    suspend fun prewarmIcons(apps: List<AppRecord>, limit: Int = 56) = withContext(Dispatchers.IO) {
        val cache = iconCache ?: return@withContext
        val pm = context.packageManager
        val targetApps = apps.take(limit)
        for ((index, app) in targetApps.withIndex()) {
            if (cache.getCached(app.stableKey) == null) {
                runCatching {
                    val component = ComponentName(app.packageName, app.activityName)
                    val drawable = pm.getActivityIcon(component)
                    cache.getOrRender(app.stableKey, drawable)
                }
            }
            if (index % 4 == 3) yield()
        }
    }

    fun launchApp(app: AppRecord): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.packageName, app.activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
