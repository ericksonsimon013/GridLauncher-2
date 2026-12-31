package com.teelee.gridlaunch.ui

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.withTimeoutOrNull

fun Modifier.homeIconDragAndMenu(
    lockLayout: Boolean,
    onOpenContextMenu: () -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDrop: () -> Unit
): Modifier = this.pointerInput(lockLayout) {
    detectDragGesturesAfterLongPress(
        onDragStart = { onOpenContextMenu() },
        onDrag = { change, dragAmount ->
            if (!lockLayout) {
                change.consume()
                onDragDelta(dragAmount)
            }
        },
        onDragEnd = { onDrop() },
        onDragCancel = { onDrop() }
    )
}

/**
 * Single-pass zero-lag home screen gesture handler:
 * - Instant swipe-up threshold trigger -> opens App Drawer without waiting for finger lift
 * - Instant swipe-down from top [topZonePercent]% -> opens Split Notification / Control Panel
 * - Long-press blank space -> opens Home Layout sheet
 * - Fast double-tap blank space -> optional Accessibility Lock Screen (zero tap delay)
 */
fun Modifier.homeBlankSpaceGestures(
    topZonePercent: Int,
    splitRatio: Float,
    fallbackToSystemShade: Boolean,
    onOpenHomeMenu: () -> Unit,
    onDoubleTapLock: () -> Unit,
    onSwipeUpOpenDrawer: () -> Unit,
    onSwipeDownSplitPanel: (SplitPanelTarget) -> Unit
): Modifier = this.pointerInput(topZonePercent, splitRatio, fallbackToSystemShade) {
    val touchSlop = viewConfiguration.touchSlop
    val swipeTriggerPx = (touchSlop * 4f).coerceAtLeast(48f)
    val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
    val doubleTapWindowMs = viewConfiguration.doubleTapTimeoutMillis
    var lastBlankTapUpMs = 0L

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val startPos = down.position
        var totalDrag = Offset.Zero
        var movedBeyondSlop = false
        var triggeredGesture = false

        val finishedInTime = withTimeoutOrNull(longPressTimeoutMs) {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) {
                    return@withTimeoutOrNull true
                }
                val delta = change.positionChange()
                totalDrag += delta

                if (!movedBeyondSlop && hypot(totalDrag.x, totalDrag.y) > touchSlop) {
                    movedBeyondSlop = true
                }

                // Trigger swipe-up or swipe-down immediately once threshold is reached!
                if (!triggeredGesture && movedBeyondSlop && abs(totalDrag.y) > abs(totalDrag.x)) {
                    if (totalDrag.y < -swipeTriggerPx) {
                        triggeredGesture = true
                        change.consume()
                        onSwipeUpOpenDrawer()
                        return@withTimeoutOrNull true
                    } else if (totalDrag.y > swipeTriggerPx) {
                        val target = SplitShadeGestures.resolveSwipeDownTarget(
                            startX = startPos.x,
                            startY = startPos.y,
                            containerWidth = size.width.toFloat(),
                            screenHeight = size.height.toFloat(),
                            deltaX = totalDrag.x,
                            deltaY = totalDrag.y,
                            touchSlopPx = touchSlop,
                            topZonePercent = topZonePercent,
                            splitRatio = splitRatio,
                            fallbackToSystemShade = fallbackToSystemShade
                        )
                        if (target != SplitPanelTarget.NONE) {
                            triggeredGesture = true
                            change.consume()
                            onSwipeDownSplitPanel(target)
                            return@withTimeoutOrNull true
                        }
                    }
                }
            }
            @Suppress("UNREACHABLE_CODE")
            true
        }

        if (!triggeredGesture) {
            if (finishedInTime == null && !movedBeyondSlop) {
                onOpenHomeMenu()
                lastBlankTapUpMs = 0L
            } else if (finishedInTime == true && !movedBeyondSlop && !down.isConsumed) {
                val now = SystemClock.uptimeMillis()
                if (now - lastBlankTapUpMs <= doubleTapWindowMs) {
                    lastBlankTapUpMs = 0L
                    onDoubleTapLock()
                } else {
                    lastBlankTapUpMs = now
                }
            }
        }
    }
}
