package com.teelee.gridlaunch.widgets

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.content.res.ResourcesCompat

data class InstalledIconPack(
    val packageName: String,
    val label: String
)

class IconPackManager(private val context: Context) {

    fun queryInstalledPacks(): List<InstalledIconPack> {
        val pm = context.packageManager
        val intent = Intent("org.adw.launcher.THEMES")
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.GET_META_DATA)
        }
        return resolved
            .map { info ->
                InstalledIconPack(
                    packageName = info.activityInfo.packageName,
                    label = info.loadLabel(pm).toString()
                )
            }
            .distinctBy { it.packageName }
    }

    fun loadDrawableByName(packPackage: String, drawableName: String): Drawable? {
        return runCatching {
            val res: Resources = context.packageManager.getResourcesForApplication(packPackage)
            @Suppress("DiscouragedApi")
            val id = res.getIdentifier(drawableName, "drawable", packPackage)
            if (id != 0) ResourcesCompat.getDrawable(res, id, null) else null
        }.getOrNull()
    }
}
