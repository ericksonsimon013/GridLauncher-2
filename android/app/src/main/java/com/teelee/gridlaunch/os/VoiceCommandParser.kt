package com.teelee.gridlaunch.os

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.view.KeyEvent

data class VoiceCommandResult(
    val ok: Boolean,
    val summary: String,
    val spokenReply: String? = null
)

/**
 * Ultra-lightweight local voice command parser & executor for Nokia 2.4 (3 GB RAM).
 * Zero cloud calls, zero heavy on-device LLM weights.
 */
object VoiceCommandParser {

    fun parseAndExecute(
        context: Context,
        rawSpeech: String,
        controlPanelManager: ControlPanelManager
    ): VoiceCommandResult {
        val text = rawSpeech.trim()
        val lower = text.lowercase()
        if (lower.isBlank()) {
            return VoiceCommandResult(false, "Didn't catch anything")
        }

        // Security rule: never bypass Android lock screen PIN or invoke DeviceAdmin
        if (lower.contains("bypass lock") ||
            lower.contains("bypass pin") ||
            lower.contains("crack pin") ||
            (lower.contains("unlock") && lower.contains("pin"))
        ) {
            return VoiceCommandResult(
                ok = false,
                summary = "Blocked: cannot bypass Android lock screen",
                spokenReply = "For security, I cannot bypass the lock screen PIN."
            )
        }

        // 1. Read notifications aloud
        if (lower.contains("read") && (lower.contains("notification") || lower.contains("messages"))) {
            return readRecentNotifications(context)
        }

        // 2. Dictate / type text into focused input field (AccessibilityService ACTION_SET_TEXT)
        val typePrefixes = listOf("type ", "write ", "dictate ", "enter text ", "input ")
        for (prefix in typePrefixes) {
            if (lower.startsWith(prefix)) {
                val payload = text.substring(prefix.length).trim()
                if (payload.isBlank()) {
                    return VoiceCommandResult(false, "Say what you want to type")
                }
                if (!GridLockAccessibilityService.isEnabled()) {
                    return VoiceCommandResult(false, "Enable Accessibility Service to type text")
                }
                val typed = GridLockAccessibilityService.typeTextIntoFocusedField(payload)
                return if (typed) {
                    VoiceCommandResult(true, "Typed \"$payload\"")
                } else {
                    VoiceCommandResult(false, "No focused text field found")
                }
            }
        }

        // 3. Click / tap visible button or text by name (AccessibilityService ACTION_CLICK)
        val tapPrefixes = listOf("tap ", "click ", "press ", "hit ", "select ")
        for (prefix in tapPrefixes) {
            if (lower.startsWith(prefix)) {
                val target = text.substring(prefix.length)
                    .removePrefix("on ")
                    .removePrefix("the ")
                    .removeSuffix(" button")
                    .trim()
                if (target.isBlank()) {
                    return VoiceCommandResult(false, "Say the button name to tap")
                }
                if (!GridLockAccessibilityService.isEnabled()) {
                    return VoiceCommandResult(false, "Enable Accessibility Service to tap \"$target\"")
                }
                val clicked = GridLockAccessibilityService.clickNodeByText(target)
                return if (clicked) {
                    VoiceCommandResult(true, "Tapped \"$target\"")
                } else {
                    VoiceCommandResult(false, "Could not find \"$target\" on screen")
                }
            }
        }

        // 4. Accessibility Scrolling & Global Navigation
        when {
            lower == "scroll down" || lower == "scroll forward" || lower == "next page" -> {
                return runAccessibilityAction("Scrolled down") {
                    GridLockAccessibilityService.scrollScreen(forward = true)
                }
            }
            lower == "scroll up" || lower == "scroll back" || lower == "scroll backward" || lower == "previous page" -> {
                return runAccessibilityAction("Scrolled up") {
                    GridLockAccessibilityService.scrollScreen(forward = false)
                }
            }
            lower == "back" || lower == "go back" || lower == "navigate back" -> {
                return runAccessibilityAction("Went Back") {
                    GridLockAccessibilityService.performBack()
                }
            }
            lower == "home" || lower == "go home" || lower == "home screen" || lower == "take me home" -> {
                return runAccessibilityAction("Returned Home") {
                    GridLockAccessibilityService.performHome()
                }
            }
            lower == "recents" || lower == "recent apps" || lower == "show recents" || lower == "app switcher" -> {
                return runAccessibilityAction("Opened Recents") {
                    GridLockAccessibilityService.performRecents()
                }
            }
            lower.contains("open notification") || lower.contains("show notification") || lower.contains("pull down notification") -> {
                return runAccessibilityAction("Opened Notifications") {
                    GridLockAccessibilityService.openSystemNotificationShade()
                }
            }
            lower.contains("quick settings") -> {
                return runAccessibilityAction("Opened Quick Settings") {
                    GridLockAccessibilityService.openQuickSettings()
                }
            }
            lower.contains("screenshot") -> {
                return runAccessibilityAction("Took screenshot") {
                    GridLockAccessibilityService.takeScreenshotNow()
                }
            }
        }

        // 5. Alarms & Timers
        if (lower.contains("timer")) {
            return handleTimerCommand(context, lower)
        }
        if (lower.contains("alarm") || lower.startsWith("wake me")) {
            return handleAlarmCommand(context, lower)
        }

        // 6. Flashlight
        if (lower.contains("flashlight") || lower.contains("torch")) {
            val enable = when {
                lower.contains("off") -> false
                lower.contains("on") -> true
                else -> !controlPanelManager.readCurrentState().flashlightOn
            }
            val result = controlPanelManager.setFlashlightEnabled(enable)
            return result.fold(
                onSuccess = {
                    val stateLabel = if (enable) "on" else "off"
                    VoiceCommandResult(true, "Flashlight turned $stateLabel", "Flashlight $stateLabel")
                },
                onFailure = { err ->
                    VoiceCommandResult(false, err.message ?: "Flashlight unavailable")
                }
            )
        }

        // 7. Brightness
        if (lower.contains("brightness") || lower == "brighter" || lower == "dimmer" || lower == "dim screen") {
            return handleBrightnessCommand(lower, controlPanelManager)
        }

        // 8. Volume
        if (lower.contains("volume") || lower == "louder" || lower == "quieter" || lower == "mute" || lower == "mute media") {
            return handleVolumeCommand(lower, controlPanelManager)
        }

        // 9. Sound / Vibrate / Silent / DND
        if (lower.contains("do not disturb") || lower.contains("dnd")) {
            if (!controlPanelManager.hasNotificationPolicyAccess()) {
                return VoiceCommandResult(false, "Grant Do Not Disturb access in Checklist")
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val enable = when {
                lower.contains("off") || lower.contains("disable") -> false
                lower.contains("on") || lower.contains("enable") -> true
                else -> nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL
            }
            val filter = if (enable) {
                NotificationManager.INTERRUPTION_FILTER_PRIORITY
            } else {
                NotificationManager.INTERRUPTION_FILTER_ALL
            }
            nm.setInterruptionFilter(filter)
            val label = if (enable) "Do Not Disturb on" else "Do Not Disturb off"
            return VoiceCommandResult(true, label, label)
        }

        if (lower.contains("silent mode") || lower == "silent" || lower.contains("vibrate mode") || lower == "vibrate" || lower.contains("ring mode") || lower.contains("normal mode") || lower == "sound on") {
            if (!controlPanelManager.hasNotificationPolicyAccess()) {
                return VoiceCommandResult(false, "Grant Do Not Disturb access to switch sound mode")
            }
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val targetMode = when {
                lower.contains("silent") -> AudioManager.RINGER_MODE_SILENT
                lower.contains("vibrate") -> AudioManager.RINGER_MODE_VIBRATE
                else -> AudioManager.RINGER_MODE_NORMAL
            }
            val label = when (targetMode) {
                AudioManager.RINGER_MODE_SILENT -> "Silent mode"
                AudioManager.RINGER_MODE_VIBRATE -> "Vibrate mode"
                else -> "Ring mode"
            }
            return runCatching {
                audio.ringerMode = targetMode
                VoiceCommandResult(true, "Switched to $label", label)
            }.getOrElse {
                VoiceCommandResult(false, "Could not change sound mode")
            }
        }

        // 10. Media controls
        when {
            lower == "play" || lower == "pause" || lower == "play music" || lower == "pause music" -> {
                controlPanelManager.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                return VoiceCommandResult(true, "Toggled media playback")
            }
            lower == "next song" || lower == "next track" || lower == "skip song" || lower == "skip track" -> {
                controlPanelManager.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                return VoiceCommandResult(true, "Skipped to next track")
            }
            lower == "previous song" || lower == "previous track" -> {
                controlPanelManager.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                return VoiceCommandResult(true, "Previous track")
            }
        }

        // 11. Connectivity quick settings shortcuts
        when {
            lower.contains("wifi settings") || lower == "open wifi" || lower == "wifi" -> {
                controlPanelManager.openInternetPanel()
                return VoiceCommandResult(true, "Opened Internet panel")
            }
            lower.contains("bluetooth settings") || lower == "open bluetooth" -> {
                controlPanelManager.openSystemSetting(Settings.ACTION_BLUETOOTH_SETTINGS)
                return VoiceCommandResult(true, "Opened Bluetooth settings")
            }
        }

        // 12. Open any installed app ("open WhatsApp", "launch Camera", or direct app name)
        val appQuery = when {
            lower.startsWith("open ") -> text.substring(5).trim()
            lower.startsWith("launch ") -> text.substring(7).trim()
            lower.startsWith("start ") -> text.substring(6).trim()
            else -> ""
        }
        if (appQuery.isNotBlank()) {
            return launchAppByVoiceQuery(context, appQuery)
        }

        // Fallback: try direct app name match if user simply said e.g. "Calculator"
        val directApp = findBestInstalledApp(context, text)
        if (directApp != null) {
            return launchMatchedComponent(context, directApp.first, directApp.second)
        }

        return VoiceCommandResult(false, "Unknown command: \"$text\"")
    }

    private fun runAccessibilityAction(successMsg: String, block: () -> Boolean): VoiceCommandResult {
        if (!GridLockAccessibilityService.isEnabled()) {
            return VoiceCommandResult(false, "Enable Accessibility Service first")
        }
        return if (block()) {
            VoiceCommandResult(true, successMsg)
        } else {
            VoiceCommandResult(false, "Action unavailable on current screen")
        }
    }

    private fun handleBrightnessCommand(lower: String, controlPanelManager: ControlPanelManager): VoiceCommandResult {
        if (!controlPanelManager.canWriteSettings()) {
            return VoiceCommandResult(false, "Grant Modify System Settings first")
        }
        if (lower.contains("auto")) {
            val enable = !lower.contains("off") && !lower.contains("disable")
            controlPanelManager.setAutoBrightnessEnabled(enable)
            return VoiceCommandResult(true, "Auto brightness ${if (enable) "on" else "off"}")
        }
        val numMatch = NUMBER_REGEX.find(lower)?.value?.toIntOrNull()
        val current = controlPanelManager.readCurrentState().brightnessPercent
        val target = when {
            numMatch != null -> numMatch.coerceIn(5, 100)
            lower.contains("up") || lower.contains("increase") || lower.contains("brighter") || lower.contains("higher") ->
                (current + 20).coerceAtMost(100)
            lower.contains("down") || lower.contains("decrease") || lower.contains("dim") || lower.contains("lower") ->
                (current - 20).coerceAtLeast(5)
            else -> return VoiceCommandResult(false, "Say e.g. Brightness 70 or Brightness up")
        }
        controlPanelManager.setScreenBrightness(target)
        return VoiceCommandResult(true, "Brightness set to $target%", "Brightness $target percent")
    }

    private fun handleVolumeCommand(lower: String, controlPanelManager: ControlPanelManager): VoiceCommandResult {
        val numMatch = NUMBER_REGEX.find(lower)?.value?.toIntOrNull()
        val current = controlPanelManager.readCurrentState().mediaVolumePercent
        val target = when {
            lower.contains("mute") -> 0
            lower.contains("max") || lower.contains("full") -> 100
            numMatch != null -> numMatch.coerceIn(0, 100)
            lower.contains("up") || lower.contains("increase") || lower.contains("louder") -> (current + 15).coerceAtMost(100)
            lower.contains("down") || lower.contains("decrease") || lower.contains("quieter") || lower.contains("lower") ->
                (current - 15).coerceAtLeast(0)
            else -> return VoiceCommandResult(false, "Say e.g. Volume 50 or Volume up")
        }
        controlPanelManager.setStreamVolume(AudioManager.STREAM_MUSIC, target)
        return VoiceCommandResult(true, "Media volume set to $target%", "Volume $target percent")
    }

    private fun handleAlarmCommand(context: Context, lower: String): VoiceCommandResult {
        val timeMatch = TIME_REGEX.find(lower)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            if (timeMatch != null) {
                var hour = timeMatch.groupValues[1].toIntOrNull() ?: 7
                val minute = timeMatch.groupValues[2].toIntOrNull() ?: 0
                val meridiem = timeMatch.groupValues[3].lowercase()
                if (meridiem.startsWith("p") && hour in 1..11) hour += 12
                if (meridiem.startsWith("a") && hour == 12) hour = 0
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            }
        }
        return runCatching {
            context.startActivity(intent)
            VoiceCommandResult(true, "Opened Alarm setup", "Opening alarm")
        }.getOrElse {
            VoiceCommandResult(false, "No Clock app available to set alarm")
        }
    }

    private fun handleTimerCommand(context: Context, lower: String): VoiceCommandResult {
        val match = TIMER_REGEX.find(lower)
        val amount = match?.groupValues?.getOrNull(1)?.toIntOrNull()
        val unit = match?.groupValues?.getOrNull(2)?.lowercase().orEmpty()
        val seconds = when {
            amount == null -> 300
            unit.startsWith("hour") || unit.startsWith("hr") -> amount * 3600
            unit.startsWith("sec") -> amount
            else -> amount * 60
        }
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        return runCatching {
            context.startActivity(intent)
            val label = if (amount != null) "$amount ${unit.ifBlank { "minute" }} timer" else "timer"
            VoiceCommandResult(true, "Opened $label", "Setting timer")
        }.getOrElse {
            VoiceCommandResult(false, "No Clock app available to set timer")
        }
    }

    private fun readRecentNotifications(context: Context): VoiceCommandResult {
        if (!GridNotificationListener.isEnabled(context)) {
            return VoiceCommandResult(false, "Enable Notification Access in Checklist")
        }
        val items = GridNotificationListener.notifications.value.take(3)
        if (items.isEmpty()) {
            return VoiceCommandResult(true, "No active notifications", "You have no new notifications.")
        }
        val spokenParts = items.map { item ->
            if (item.isRedactedOtp) {
                "${item.appLabel}: verification message with hidden code"
            } else {
                val msg = item.body.take(80)
                if (msg.isNotBlank()) "${item.appLabel}, ${item.title}: $msg" else "${item.appLabel}, ${item.title}"
            }
        }
        val digest = spokenParts.joinToString(". ")
        return VoiceCommandResult(
            ok = true,
            summary = "Reading ${items.size} notification(s)",
            spokenReply = digest
        )
    }

    private fun launchAppByVoiceQuery(context: Context, query: String): VoiceCommandResult {
        val match = findBestInstalledApp(context, query)
            ?: return VoiceCommandResult(false, "No app matching \"$query\"")
        return launchMatchedComponent(context, match.first, match.second)
    }

    private fun launchMatchedComponent(context: Context, label: String, component: ComponentName): VoiceCommandResult {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            this.component = component
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        return runCatching {
            context.startActivity(intent)
            VoiceCommandResult(true, "Opened $label", "Opening $label")
        }.getOrElse {
            VoiceCommandResult(false, "Unable to open $label")
        }
    }

    private fun findBestInstalledApp(context: Context, query: String): Pair<String, ComponentName>? {
        val q = query.trim().lowercase()
        if (q.isBlank()) return null

        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val candidates = resolved.map {
            val label = it.loadLabel(pm).toString()
            val comp = ComponentName(it.activityInfo.packageName, it.activityInfo.name)
            label to comp
        }

        return candidates.firstOrNull { it.first.equals(q, ignoreCase = true) }
            ?: candidates.firstOrNull { it.first.lowercase().startsWith(q) }
            ?: candidates.firstOrNull { it.first.lowercase().split(" ").any { word -> word == q } }
            ?: candidates.firstOrNull { it.first.contains(q, ignoreCase = true) }
    }

    private val NUMBER_REGEX = Regex("\\b(\\d{1,3})\\b")
    private val TIME_REGEX = Regex("\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)?\\b", RegexOption.IGNORE_CASE)
    private val TIMER_REGEX = Regex("\\b(\\d+)\\s*(seconds?|secs?|minutes?|mins?|hours?|hrs?)\\b", RegexOption.IGNORE_CASE)
}
