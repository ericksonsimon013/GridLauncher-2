package com.teelee.gridlaunch.os

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.Settings
import android.view.KeyEvent

data class ControlPanelState(
    val wifiActive: Boolean = false,
    val mobileDataActive: Boolean = false,
    val airplaneModeOn: Boolean = false,
    val bluetoothOn: Boolean = false,
    val locationOn: Boolean = false,
    val autoRotateOn: Boolean = false,
    val dndOn: Boolean = false,
    val ringerMode: Int = AudioManager.RINGER_MODE_NORMAL,
    val flashlightOn: Boolean = false,
    val batterySaverOn: Boolean = false,
    val batteryPercent: Int = 100,
    val brightnessPercent: Int = 50,
    val autoBrightnessOn: Boolean = false,
    val screenTimeoutMs: Int = 30_000,
    val mediaVolumePercent: Int = 50,
    val ringVolumePercent: Int = 50,
    val isMusicPlaying: Boolean = false
)

/**
 * In-window Control Panel hardware controller scoped cleanly inside GridLaunch.
 * Uses zero DeviceAdmin, zero SYSTEM_ALERT_WINDOW, and zero unsolicited dangerous permissions.
 */
class ControlPanelManager(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    @Volatile
    private var lastTorchOn: Boolean = false

    private val timeoutStepsMs = listOf(15_000, 30_000, 60_000, 120_000, 300_000)

    fun readCurrentState(): ControlPanelState {
        val resolver = context.contentResolver
        val activeNet = connectivityManager.activeNetwork
        val caps = activeNet?.let { connectivityManager.getNetworkCapabilities(it) }
        val wifiActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val mobileActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val airplane = runCatching {
            Settings.Global.getInt(resolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        }.getOrDefault(false)
        val btOn = runCatching { bluetoothManager.adapter?.isEnabled == true }.getOrDefault(false)
        val locOn = runCatching { locationManager.isLocationEnabled }.getOrDefault(false)
        val autoRotate = runCatching {
            Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
        }.getOrDefault(false)
        val dndOn = runCatching {
            notificationManager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        }.getOrDefault(false)
        val brightnessRaw = runCatching {
            Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        }.getOrDefault(128)
        val autoBrightness = runCatching {
            Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) ==
                Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }.getOrDefault(false)
        val timeoutMs = runCatching {
            Settings.System.getInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, 30_000)
        }.getOrDefault(30_000)
        val batteryPct = runCatching {
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        }.getOrDefault(100)

        return ControlPanelState(
            wifiActive = wifiActive,
            mobileDataActive = mobileActive,
            airplaneModeOn = airplane,
            bluetoothOn = btOn,
            locationOn = locOn,
            autoRotateOn = autoRotate,
            dndOn = dndOn,
            ringerMode = runCatching { audioManager.ringerMode }.getOrDefault(AudioManager.RINGER_MODE_NORMAL),
            flashlightOn = lastTorchOn,
            batterySaverOn = runCatching { powerManager.isPowerSaveMode }.getOrDefault(false),
            batteryPercent = batteryPct,
            brightnessPercent = (brightnessRaw * 100) / 255,
            autoBrightnessOn = autoBrightness,
            screenTimeoutMs = timeoutMs,
            mediaVolumePercent = getStreamVolumePercent(AudioManager.STREAM_MUSIC),
            ringVolumePercent = getStreamVolumePercent(AudioManager.STREAM_RING),
            isMusicPlaying = audioManager.isMusicActive
        )
    }

    fun canWriteSettings(): Boolean = Settings.System.canWrite(context)

    fun openWriteSettingsPrompt() {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun hasNotificationPolicyAccess(): Boolean = notificationManager.isNotificationPolicyAccessGranted

    fun openNotificationPolicyPrompt() {
        openSystemSetting(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
    }

    fun openAccessibilitySettings() {
        openSystemSetting(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }

    fun setFlashlightEnabled(enabled: Boolean): Result<Boolean> = runCatching {
        val id = cameraManager.cameraIdList.firstOrNull()
            ?: return Result.failure(IllegalStateException("No camera flash unit found"))
        cameraManager.setTorchMode(id, enabled)
        lastTorchOn = enabled
        enabled
    }.recoverCatching { err ->
        if (err is CameraAccessException) {
            throw IllegalStateException("Camera is currently in use by another app", err)
        }
        throw err
    }

    fun setScreenBrightness(percent: Int): Boolean {
        if (!canWriteSettings()) return false
        val value = (percent.coerceIn(0, 100) * 255) / 100
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
        }.isSuccess
    }

    fun setAutoBrightnessEnabled(enabled: Boolean): Boolean {
        if (!canWriteSettings()) return false
        val mode = if (enabled) {
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        } else {
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        }
        return runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, mode)
        }.isSuccess
    }

    fun setAutoRotateEnabled(enabled: Boolean): Boolean {
        if (!canWriteSettings()) return false
        return runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                if (enabled) 1 else 0
            )
        }.isSuccess
    }

    fun cycleScreenTimeoutMs(): Int? {
        if (!canWriteSettings()) return null
        val current = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 30_000)
        }.getOrDefault(30_000)
        val idx = timeoutStepsMs.indexOfFirst { it >= current }.let {
            if (it == -1) 0 else (it + 1) % timeoutStepsMs.size
        }
        val nextMs = timeoutStepsMs[idx]
        return if (runCatching {
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, nextMs)
            }.isSuccess
        ) nextMs else null
    }

    fun cycleRingerMode(): Int? {
        if (!hasNotificationPolicyAccess()) return null
        val next = when (audioManager.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        return if (runCatching { audioManager.ringerMode = next }.isSuccess) next else null
    }

    fun toggleDnd(): Boolean? {
        if (!hasNotificationPolicyAccess()) return null
        val currentlyOn = notificationManager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        val nextFilter = if (currentlyOn) {
            NotificationManager.INTERRUPTION_FILTER_ALL
        } else {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        }
        return if (runCatching { notificationManager.setInterruptionFilter(nextFilter) }.isSuccess) !currentlyOn else null
    }

    fun getStreamVolumePercent(streamType: Int): Int {
        val max = audioManager.getStreamMaxVolume(streamType).coerceAtLeast(1)
        return (audioManager.getStreamVolume(streamType) * 100) / max
    }

    fun setStreamVolume(streamType: Int, percent: Int) {
        val max = audioManager.getStreamMaxVolume(streamType)
        val next = (percent.coerceIn(0, 100) * max) / 100
        audioManager.setStreamVolume(streamType, next, 0)
    }

    fun dispatchMediaKey(keyCode: Int) {
        runCatching {
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
    }

    fun triggerScreenshot(): Boolean = GridLockAccessibilityService.takeScreenshotNow()

    @SuppressLint("WrongConstant", "PrivateApi")
    fun openNativeSystemShade(): Boolean {
        if (GridLockAccessibilityService.openSystemNotificationShade()) return true
        return runCatching {
            val sbService = context.getSystemService("statusbar") ?: return false
            val clazz = Class.forName("android.app.StatusBarManager")
            val method = clazz.getMethod("expandNotificationsPanel")
            method.invoke(sbService)
            true
        }.getOrDefault(false)
    }

    fun launchAlarmApp(): Boolean = openSystemSetting(AlarmClock.ACTION_SHOW_ALARMS)

    fun launchCalculatorApp(): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_CALCULATOR)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun openInternetPanel(): Boolean {
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Settings.Panel.ACTION_INTERNET_CONNECTIVITY
        } else {
            Settings.ACTION_WIFI_SETTINGS
        }
        return openSystemSetting(action)
    }

    fun openHotspotSettings(): Boolean {
        val tether = Intent().apply {
            component = ComponentName("com.android.settings", "com.android.settings.TetherSettings")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(tether); true }.getOrElse {
            openSystemSetting(Settings.ACTION_WIRELESS_SETTINGS)
        }
    }

    fun openNearbyShareSettings(): Boolean {
        val nearby = Intent("com.google.android.gms.settings.NEARBY_SHARING_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(nearby); true }.getOrElse {
            openSystemSetting(Settings.ACTION_SETTINGS)
        }
    }

    fun openSystemSetting(action: String): Boolean = runCatching {
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun openSafeTileIntent(tileId: String): Boolean = when (tileId) {
        "wifi", "internet_panel" -> openInternetPanel()
        "mobile_data" -> openInternetPanel() || openSystemSetting(Settings.ACTION_DATA_ROAMING_SETTINGS) ||
            openSystemSetting(Settings.ACTION_NETWORK_OPERATOR_SETTINGS)
        "hotspot" -> openHotspotSettings()
        "bluetooth" -> openSystemSetting(Settings.ACTION_BLUETOOTH_SETTINGS)
        "airplane" -> openSystemSetting(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
        "location" -> openSystemSetting(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        "battery_saver" -> openSystemSetting(Settings.ACTION_BATTERY_SAVER_SETTINGS)
        "night_light" -> openSystemSetting("android.settings.NIGHT_DISPLAY_SETTINGS")
        "color_inversion" -> openSystemSetting(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        "nearby_share" -> openNearbyShareSettings()
        "camera_access", "mic_access" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            openSystemSetting(Settings.ACTION_PRIVACY_SETTINGS)
        } else {
            false
        }
        "alarm" -> launchAlarmApp()
        "calculator" -> launchCalculatorApp()
        else -> false
    }
}
