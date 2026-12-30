package com.teelee.gridlaunch.os

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent

/**
 * Strictly minimal AccessibilityService used ONLY for double-tap to lock/sleep
 * or screenshot on Android 9+ (API 28+), avoiding legacy DeviceAdmin quirks.
 * Requires explicit in-app disclosure consent before redirecting to system settings.
 */
class GridLockAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no-op: GridLaunch never inspects window text or user input.
    }

    override fun onInterrupt() {
        // No continuous feedback state held.
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instance: GridLockAccessibilityService? = null

        fun lockScreenNow(): Boolean {
            val service = instance ?: return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            } else {
                false
            }
        }

        fun takeScreenshotNow(): Boolean {
            val service = instance ?: return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                service.performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            } else {
                false
            }
        }

        fun openSystemNotificationShade(): Boolean {
            val service = instance ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        }

        fun isEnabled(): Boolean = instance != null
    }
}
