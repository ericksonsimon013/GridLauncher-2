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
 * - Swipe-up -> App Drawer
 * - Swipe-down from top [topZonePercent]% -> Split Notification / Control Panel
 * - 2-finger pinch-out OR 2-finger swipe-up -> Hidden Apps Vault
 * - Long-press blank space -> Home Layout sheet
 * - Fast double-tap blank space -> optional Accessibility Lock Screen
 */
fun Modifier.homeBlankSpaceGestures(
    topZonePercent: Int,
    splitRatio: Float,
    fallbackToSystemShade: Boolean,
    vaultGestureMode: String,
    onOpenHomeMenu: () -> Unit,
    onDoubleTapLock: () -> Unit,
    onSwipeUpOpenDrawer: () -> Unit,
    onSwipeDownSplitPanel: (SplitPanelTarget) -> Unit,
    onOpenHiddenVaultGesture: () -> Unit
): Modifier = this.pointerInput(topZonePercent, splitRatio, fallbackToSystemShade, vaultGestureMode) {
    val touchSlop = viewConfiguration.touchSlop
    val swipeUpTriggerPx = (touchSlop * 4f).coerceAtLeast(48f)
    val swipeDownTriggerPx = (touchSlop * 4f).coerceAtLeast(48f)
    val twoFingerTriggerPx = (touchSlop * 5f).coerceAtLeast(64f)
    val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
    val doubleTapWindowMs = viewConfiguration.doubleTapTimeoutMillis
    var lastBlankTapUpMs = 0L

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val startPos = down.position
        var totalDrag = Offset.Zero
        var movedBeyondSlop = false
        var multiTouchStarted = false
        var triggeredInstantAction = false
        var fingerReleasedEarly = false

        var initialSpan = -1f
        var initialMidY = 0f

        val stillPressingAfterSlopOrTimer = withTimeoutOrNull(longPressTimeoutMs) {
            while (true) {
                val event = awaitPointerEvent()
                val pressedChanges = event.changes.filter { it.pressed }
                if (pressedChanges.isEmpty()) {
                    fingerReleasedEarly = true
                    return@withTimeoutOrNull false
                }

                if (pressedChanges.size >= 2 && vaultGestureMode != "off") {
                    multiTouchStarted = true
                    movedBeyondSlop = true
                    return@withTimeoutOrNull true
                }

                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) {
                    fingerReleasedEarly = true
                    return@withTimeoutOrNull false
                }

                val delta = change.positionChange()
                totalDrag += delta

                if (hypot(totalDrag.x, totalDrag.y) > touchSlop) {
                    movedBeyondSlop = true
                    return@withTimeoutOrNull true
                }
            }
            @Suppress("UNREACHABLE_CODE")
            false
        }

        if (stillPressingAfterSlopOrTimer == null && !movedBeyondSlop && !fingerReleasedEarly) {
            onOpenHomeMenu()
            lastBlankTapUpMs = 0L
            return@awaitEachGesture
        }

        if (fingerReleasedEarly && !movedBeyondSlop && !down.isConsumed) {
            val now = SystemClock.uptimeMillis()
            if (now - lastBlankTapUpMs <= doubleTapWindowMs) {
                lastBlankTapUpMs = 0L
                onDoubleTapLock()
            } else {
                lastBlankTapUpMs = now
            }
            return@awaitEachGesture
        }

        if (movedBeyondSlop) {
            while (true) {
                val event = awaitPointerEvent()
                val pressedChanges = event.changes.filter { it.pressed }
                if (pressedChanges.isEmpty()) break

                if (pressedChanges.size >= 2 && vaultGestureMode != "off") {
                    multiTouchStarted = true
                    val p0 = pressedChanges[0].position
                    val p1 = pressedChanges[1].position
                    val span = hypot(p1.x - p0.x, p1.y - p0.y)
                    val midY = (p0.y + p1.y) / 2f
                    if (initialSpan < 0f) {
                        initialSpan = span
                        initialMidY = midY
                    } else {
                        val pinchSpread = span - initialSpan
                        val twoFingerUp = initialMidY - midY
                        val allowPinch = vaultGestureMode == "pinch_or_two_finger" || vaultGestureMode == "pinch_out"
                        val allowTwoFingerUp = vaultGestureMode == "pinch_or_two_finger" || vaultGestureMode == "two_finger_up"
                        if (!triggeredInstantAction &&
                            ((allowPinch && pinchSpread > twoFingerTriggerPx) ||
                                (allowTwoFingerUp && twoFingerUp > twoFingerTriggerPx))
                        ) {
                            triggeredInstantAction = true
                            pressedChanges.forEach { it.consume() }
                            onOpenHiddenVaultGesture()
                            break
                        }
                    }
                    continue
                }

                if (multiTouchStarted) continue

                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) break

                totalDrag += change.positionChange()

                if (!triggeredInstantAction && abs(totalDrag.y) > abs(totalDrag.x)) {
                    if (totalDrag.y < -swipeUpTriggerPx) {
                        triggeredInstantAction = true
                        change.consume()
                        onSwipeUpOpenDrawer()
                        break
                    } else if (totalDrag.y > swipeDownTriggerPx) {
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
                            triggeredInstantAction = true
                            change.consume()
                            onSwipeDownSplitPanel(target)
                            break
                        }
                    }
                }
            }
        }
    }
}
