package com.teelee.gridlaunch.os

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import com.teelee.gridlaunch.data.LauncherPreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Monitors Android's system Battery Saver state (`PowerManager.ACTION_POWER_SAVE_MODE_CHANGED`
 * + `isPowerSaveMode`) so heavy features pause when active and restore automatically when turned off.
 */
object BatterySaverMonitor {

    private val _isPowerSaveMode = MutableStateFlow(false)
    val isPowerSaveMode: StateFlow<Boolean> = _isPowerSaveMode.asStateFlow()

    private val monitorScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var initialized = false

    @Volatile
    private var appContext: Context? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
                refreshNow()
            }
        }
    }

    fun init(context: Context) {
        if (initialized) {
            refreshNow()
            return
        }
        val appCtx = context.applicationContext
        appContext = appCtx
        initialized = true

        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appCtx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            appCtx.registerReceiver(receiver, filter)
        }
        refreshNow(showNoticeIfNewlyPaused = false)
    }

    fun refreshNow(showNoticeIfNewlyPaused: Boolean = true) {
        val appCtx = appContext ?: return
        val pm = appCtx.getSystemService(Context.POWER_SERVICE) as PowerManager
        val active = pm.isPowerSaveMode
        val changed = active != _isPowerSaveMode.value
        _isPowerSaveMode.value = active
        if (!DirectBootHelper.isUserUnlocked(appCtx)) {
            return
        }

        monitorScope.launch {
            val prefs = runCatching {
                LauncherPreferencesStore(appCtx).settingsFlow.first()
            }.getOrNull() ?: return@launch

            val suspendHeavy = active && prefs.respectBatterySaver
            GridNotificationListener.setPowerSavePaused(suspendHeavy)
            VoiceActivationService.syncServiceState(appCtx, prefs.voiceActivationMode, prefs.respectBatterySaver)

            if (changed && showNoticeIfNewlyPaused) {
                if (suspendHeavy) {
                    val onDemandMsg = if (prefs.voiceAllowOnDemandInBatterySaver) {
                        "Background wake paused — tap bubble anytime for Voice AI"
                    } else {
                        "Voice AI & heavy effects paused to save battery"
                    }
                    VoiceCommandEngine.showTransientPill(
                        heard = "Battery Saver active",
                        action = onDemandMsg,
                        durationMs = 2800L
                    )
                } else if (!active && prefs.respectBatterySaver) {
                    VoiceCommandEngine.showTransientPill(
                        heard = "Battery Saver turned off",
                        action = "Hands-free Voice & effects restored",
                        durationMs = 2200L
                    )
                }
            }
        }
    }

    fun isBatterySaverSuspending(respectBatterySaver: Boolean): Boolean =
        respectBatterySaver && _isPowerSaveMode.value
}
