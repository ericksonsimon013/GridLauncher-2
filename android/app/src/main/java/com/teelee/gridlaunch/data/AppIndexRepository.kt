package com.teelee.gridlaunch.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import com.teelee.gridlaunch.GridLaunchApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppRecord(
    val packageName: String,
    val activityName: String,
    val label: String,
    val isSystemApp: Boolean
) {
    val stableKey: String get() = "$packageName/$activityName"
}

/**
 * Offloads PackageManager queries to Dispatchers.IO so the home screen renders
 * its first frame immediately without blocking the UI thread.
 */
class AppIndexRepository(private val context: Context) {

    suspend fun loadInstalledAppsOnIo(): List<AppRecord> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        resolved
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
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

    suspend fun loadIconBitmap(app: AppRecord): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val component = ComponentName(app.packageName, app.activityName)
            val drawable = context.packageManager.getActivityIcon(component)
            val cache = (context.applicationContext as? GridLaunchApp)?.iconCache
            cache?.getOrRender(app.stableKey, drawable)
        }.getOrNull()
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
