package com.teelee.gridlaunch.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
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
 * Dedicated home screen gesture handler:
 * - Long-press blank space -> Home Menu
 * - Double-tap blank space -> Optional Accessibility Lock Screen
 * - Swipe up -> App Drawer
 * - Swipe down starting ONLY inside top [topZonePercent]% -> Split Notification/Control Panel
 */
fun Modifier.homeBlankSpaceGestures(
    topZonePercent: Int,
    splitRatio: Float,
    fallbackToSystemShade: Boolean,
    onOpenHomeMenu: () -> Unit,
    onDoubleTapLock: () -> Unit,
    onSwipeUpOpenDrawer: () -> Unit,
    onSwipeDownSplitPanel: (SplitPanelTarget) -> Unit
): Modifier = this
    .pointerInput(topZonePercent, splitRatio, fallbackToSystemShade) {
        val touchSlop = viewConfiguration.touchSlop
        val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val startPos = down.position
            var totalDrag = Offset.Zero
            var cancelled = false
            val released = withTimeoutOrNull(longPressTimeoutMs) {
                var active = true
                while (active) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed) {
                        active = false
                    } else {
                        totalDrag += change.positionChangeIgnoreConsumed()
                        if (hypot(totalDrag.x, totalDrag.y) > touchSlop) {
                            cancelled = true
                        }
                    }
                }
                true
            }

            if (released == null && !cancelled) {
                onOpenHomeMenu()
            } else if (totalDrag.y < -110f && abs(totalDrag.y) > abs(totalDrag.x)) {
                onSwipeUpOpenDrawer()
            } else {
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
                    onSwipeDownSplitPanel(target)
                }
            }
        }
    }
    .pointerInput(Unit) {
        detectTapGestures(onDoubleTap = { onDoubleTapLock() })
    }
