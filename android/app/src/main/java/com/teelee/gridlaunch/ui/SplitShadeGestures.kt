package com.teelee.gridlaunch.ui

import kotlin.math.abs

enum class SplitPanelTarget { NONE, NOTIFICATIONS, CONTROLS, SYSTEM_SHADE }

/**
 * Pull-down tracking begins ONLY when ACTION_DOWN starts within the top quarter
 * (y <= screenHeight * topZoneRatio, default 0.25f) and passes a vertical drag threshold.
 */
object SplitShadeGestures {

    fun isInTopPullDownZone(
        downY: Float,
        screenHeight: Float,
        topZonePercent: Int = 25
    ): Boolean {
        val zoneRatio = (topZonePercent.coerceIn(15, 35)) / 100f
        return downY >= 0f && downY <= screenHeight.coerceAtLeast(1f) * zoneRatio
    }

    fun resolveSwipeDownTarget(
        startX: Float,
        startY: Float,
        containerWidth: Float,
        screenHeight: Float,
        deltaX: Float,
        deltaY: Float,
        touchSlopPx: Float,
        topZonePercent: Int = 25,
        splitRatio: Float = 0.50f,
        fallbackToSystemShade: Boolean = false
    ): SplitPanelTarget {
        if (!isInTopPullDownZone(startY, screenHeight, topZonePercent)) {
            return SplitPanelTarget.NONE
        }
        val minVerticalDrag = (touchSlopPx * 1.5f).coerceAtLeast(18f)
        if (deltaY <= minVerticalDrag || abs(deltaX) > abs(deltaY)) {
            return SplitPanelTarget.NONE
        }
        if (fallbackToSystemShade) return SplitPanelTarget.SYSTEM_SHADE

        val clampedRatio = splitRatio.coerceIn(0.25f, 0.75f)
        val relX = (startX / containerWidth.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return if (relX < clampedRatio) SplitPanelTarget.NOTIFICATIONS else SplitPanelTarget.CONTROLS
    }

    fun shouldSpringClosePanel(dragOffsetY: Float, panelHeightPx: Float): Boolean {
        return dragOffsetY < -(panelHeightPx * 0.16f).coerceAtLeast(64f)
    }
}
