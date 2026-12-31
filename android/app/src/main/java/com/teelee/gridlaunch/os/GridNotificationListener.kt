package com.teelee.gridlaunch.os

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BadgeSnapshot(
    val packageName: String,
    val count: Int,
    val safePreview: String?,
    val isRedactedOtp: Boolean
)

data class ActiveNotificationItem(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val body: String,
    val postTime: Long,
    val isClearable: Boolean,
    val isRedactedOtp: Boolean,
    val contentIntent: PendingIntent?
)

class GridNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!powerSavePaused) refreshNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (!powerSavePaused) refreshNotifications()
    }

    override fun onListenerConnected() {
        instance = this
        refreshNotifications()
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    private fun refreshNotifications() {
        val active = activeNotifications.orEmpty()
        val pm = packageManager

        val nonOngoing = active.filter { !it.isOngoing }
        val grouped = nonOngoing.groupBy { it.packageName }

        _badges.value = grouped.mapValues { (pkg, list) ->
            val latest = list.maxByOrNull { it.postTime }?.notification
            val rawText = latest?.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            val isOtp = looksLikeSensitiveOtp(latest, rawText)
            BadgeSnapshot(
                packageName = pkg,
                count = list.sumOf { it.notification.number.coerceAtLeast(1) },
                safePreview = if (isOtp) null else rawText?.take(80),
                isRedactedOtp = isOtp
            )
        }

        _notifications.value = nonOngoing
            .sortedByDescending { it.postTime }
            .map { sbn ->
                val notif = sbn.notification
                val extras = notif.extras
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val rawBody = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                val isOtp = looksLikeSensitiveOtp(notif, rawBody)
                val appLabel = runCatching {
                    val info = pm.getApplicationInfo(sbn.packageName, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(sbn.packageName)

                ActiveNotificationItem(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    appLabel = appLabel,
                    title = title.ifBlank { appLabel },
                    body = if (isOtp) "Sensitive verification code hidden" else rawBody,
                    postTime = sbn.postTime,
                    isClearable = sbn.isClearable,
                    isRedactedOtp = isOtp,
                    contentIntent = notif.contentIntent
                )
            }
    }

    private fun looksLikeSensitiveOtp(notification: Notification?, text: String?): Boolean {
        if (notification == null) return false
        if (notification.visibility == Notification.VISIBILITY_SECRET) return true
        if (Build.VERSION.SDK_INT >= 35 &&
            notification.extras.getBoolean("android.sensitiveContent", false)
        ) {
            return true
        }
        if (text.isNullOrBlank()) return false
        return OTP_REGEX.containsMatchIn(text)
    }

    companion object {
        @Volatile
        private var instance: GridNotificationListener? = null

        @Volatile
        private var powerSavePaused: Boolean = false

        fun setPowerSavePaused(paused: Boolean) {
            val wasPaused = powerSavePaused
            powerSavePaused = paused
            if (wasPaused && !paused) {
                runCatching { instance?.refreshNotifications() }
            }
        }

        private val OTP_REGEX = Regex(
            "(?i)(verification code|one[- ]time|otp|passcode).{0,24}\\b\\d{4,8}\\b"
        )

        private val _badges = MutableStateFlow<Map<String, BadgeSnapshot>>(emptyMap())
        val badges: StateFlow<Map<String, BadgeSnapshot>> = _badges.asStateFlow()

        private val _notifications = MutableStateFlow<List<ActiveNotificationItem>>(emptyList())
        val notifications: StateFlow<List<ActiveNotificationItem>> = _notifications.asStateFlow()

        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = ComponentName(context, GridNotificationListener::class.java).flattenToString()
            return flat.split(":").any { it.equals(target, ignoreCase = true) }
        }

        fun dismissNotification(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }

        fun clearAllNotifications() {
            runCatching { instance?.cancelAllNotifications() }
        }
    }
}
