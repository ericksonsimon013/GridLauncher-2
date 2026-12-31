package com.teelee.gridlaunch.os

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.UserManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates Android Direct Boot (`android:directBootAware="true"`) so GridLaunch can
 * start cleanly right after device restart without crashing on Credential-Encrypted (CE) storage
 * before the user unlocks the lock screen.
 */
object DirectBootHelper {

    private val _isUnlocked = MutableStateFlow(true)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    @Volatile
    private var initialized = false

    fun isUserUnlocked(context: Context): Boolean {
        val um = context.getSystemService(UserManager::class.java)
        return um?.isUserUnlocked != false
    }

    fun init(context: Context) {
        if (initialized) return
        val appCtx = context.applicationContext
        initialized = true

        val unlockedNow = isUserUnlocked(appCtx)
        _isUnlocked.value = unlockedNow
        if (unlockedNow) return

        val filter = IntentFilter(Intent.ACTION_USER_UNLOCKED)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_USER_UNLOCKED || isUserUnlocked(appCtx)) {
                    _isUnlocked.value = true
                    runCatching { appCtx.unregisterReceiver(this) }
                    BatterySaverMonitor.refreshNow(showNoticeIfNewlyPaused = false)
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appCtx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            appCtx.registerReceiver(receiver, filter)
        }
    }
}
