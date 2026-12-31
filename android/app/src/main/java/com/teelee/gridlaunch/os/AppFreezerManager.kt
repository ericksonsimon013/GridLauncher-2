package com.teelee.gridlaunch.os

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Immutable
import com.teelee.gridlaunch.GridLaunchApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Immutable
data class RamSnapshot(
    val availableMb: Int = 0,
    val totalMb: Int = 0,
    val usedPercent: Int = 0,
    val lowMemory: Boolean = false
)

@Immutable
data class BoostResult(
    val freedMb: Int,
    val killedProcessesCount: Int,
    val afterSnapshot: RamSnapshot
)

/**
 * Real, Google-Play-compliant RAM booster and App Freezer engine for Nokia 2.4 (3 GB RAM).
 * Reads live `ActivityManager.MemoryInfo`, trims internal bitmap caches, terminates safe
 * background processes via `KILL_BACKGROUND_PROCESSES`, and supports deep-freezing apps
 * via App Info (with optional Accessibility one-tap Force Stop assistance).
 */
object AppFreezerManager {

    fun readRamSnapshot(context: Context): RamSnapshot {
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val totalMb = (mi.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1)
            val availMb = (mi.availMem / (1024L * 1024L)).toInt().coerceIn(0, totalMb)
            val usedPercent = (((totalMb - availMb).toFloat() / totalMb.toFloat()) * 100f)
                .toInt()
                .coerceIn(1, 99)
            RamSnapshot(
                availableMb = availMb,
                totalMb = totalMb,
                usedPercent = usedPercent,
                lowMemory = mi.lowMemory
            )
        }.getOrDefault(RamSnapshot())
    }

    suspend fun boostDeviceMemory(
        context: Context,
        frozenPackages: Set<String>,
        installedPackages: List<String>,
        lowEndMode: Boolean
    ): BoostResult = withContext(Dispatchers.IO) {
        val before = readRamSnapshot(context)
        val selfPkg = context.packageName
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

        // 1. Trim GridLaunch's own bounded icon cache slightly to release immediate heap headroom
        val app = context.applicationContext as? GridLaunchApp
        app?.iconCache?.trimToFraction(if (lowEndMode) 0.25f else 0.45f)

        // 2. Ask Android ActivityManager to kill safe cached background processes (prioritizing frozen apps)
        var killedCount = 0
        if (am != null) {
            val targetPackages = (frozenPackages + installedPackages)
                .asSequence()
                .filter { it.isNotBlank() && it != selfPkg }
                .distinct()
                .toList()
            for (pkg in targetPackages) {
                if (runCatching { am.killBackgroundProcesses(pkg) }.isSuccess) {
                    killedCount++
                }
            }
        }

        runCatching { System.gc() }
        delay(220L)

        val after = readRamSnapshot(context)
        val freedMb = (after.availableMb - before.availableMb).coerceAtLeast(0)
        BoostResult(
            freedMb = freedMb,
            killedProcessesCount = killedCount,
            afterSnapshot = after
        )
    }

    fun killSingleBackgroundPackage(context: Context, packageName: String) {
        if (packageName == context.packageName) return
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        runCatching { am.killBackgroundProcesses(packageName) }
    }

    fun openAppInfoForFreeze(context: Context, packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
