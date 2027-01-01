package com.teelee.gridlaunch.os

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.teelee.gridlaunch.MainActivity
import com.teelee.gridlaunch.R
import com.teelee.gridlaunch.data.LauncherPreferencesStore
import kotlin.math.hypot
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Lightweight AccessibilityService powering:
 * 1. Floating "Hi Translate"-style draggable Voice AI bubble (TYPE_ACCESSIBILITY_OVERLAY)
 *    with live Opacity (15-100%), live Size (24-64dp + comfortable touch padding),
 *    3s Idle Auto-Fade, Battery Saver respect, & persisted screen-edge placement.
 * 2. Compact espresso-brown feedback pill over all apps (with optional Cancel/Send countdown).
 * 3. Screen automation via text, contentDescription, viewIdResourceName, & clickable parents.
 */
class GridLockAccessibilityService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var serviceScope: CoroutineScope? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var prefsStore: LauncherPreferencesStore? = null

    private var bubbleTouchContainer: FrameLayout? = null
    private var bubbleVisibleCircle: FrameLayout? = null
    private var bubbleIconView: ImageView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var bubbleBgDrawable: GradientDrawable? = null
    private var edgeSnapAnimator: ValueAnimator? = null
    private var fadeAnimator: ValueAnimator? = null

    private var quickMenuBackdrop: FrameLayout? = null
    private var feedbackPillView: LinearLayout? = null
    private var feedbackTitleText: TextView? = null
    private var feedbackSubText: TextView? = null
    private var feedbackActionRow: LinearLayout? = null
    private var feedbackCancelBtn: TextView? = null
    private var feedbackConfirmBtn: TextView? = null

    private var bubblePrefEnabled: Boolean = true
    private var sessionHidden: Boolean = false
    private var bubbleOpacityPercent: Int = 92
    private var bubbleSizeDp: Int = 34
    private var bubbleAutoFade: Boolean = true
    private var bubbleEdge: String = "right"
    private var bubbleYFraction: Float = 0.44f
    private var batterySaverPaused: Boolean = false
    private var hideDuringBatterySaver: Boolean = false
    private var allowOnDemandInBatterySaver: Boolean = true
    private var isListeningNow: Boolean = false
    private var isIdleFaded: Boolean = false

    private val idleFadeRunnable = Runnable {
        if (bubbleAutoFade && !batterySaverPaused && !isListeningNow) {
            isIdleFaded = true
            animateBubbleAlpha(0.15f)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        serviceScope = scope
        val store = LauncherPreferencesStore(applicationContext)
        prefsStore = store

        scope.launch {
            combine(
                store.settingsFlow,
                BatterySaverMonitor.isPowerSaveMode
            ) { prefs, powerSaveOn ->
                prefs to powerSaveOn
            }.collect { (prefs, powerSaveOn) ->
                bubblePrefEnabled = prefs.voiceBubbleEnabled
                bubbleOpacityPercent = prefs.voiceBubbleOpacity.coerceIn(15, 100)
                bubbleSizeDp = prefs.voiceBubbleSizeDp.coerceIn(24, 64)
                bubbleAutoFade = prefs.voiceBubbleAutoFade
                bubbleEdge = prefs.voiceBubbleEdge
                bubbleYFraction = prefs.voiceBubbleYFraction
                hideDuringBatterySaver = prefs.hideBubbleInBatterySaver
                allowOnDemandInBatterySaver = prefs.voiceAllowOnDemandInBatterySaver
                batterySaverPaused = powerSaveOn && prefs.respectBatterySaver

                val shouldShow = bubblePrefEnabled && !sessionHidden && !(batterySaverPaused && hideDuringBatterySaver)
                if (shouldShow) {
                    if (bubbleTouchContainer == null) {
                        ensureBubbleShown()
                    } else {
                        applyLiveBubbleAppearance()
                    }
                } else {
                    removeBubbleView()
                }
            }
        }

        scope.launch {
            VoiceCommandEngine.overlayState.collect { ui ->
                isListeningNow = ui.isListening
                updateBubbleListeningStyle(ui.isListening)
                if (ui.isListening) {
                    wakeBubbleFromIdle()
                } else {
                    scheduleIdleFade()
                }
                if (ui.isPillVisible) {
                    showOrUpdateFeedbackPill(ui)
                } else {
                    removeFeedbackPill()
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        handlePendingDeepFreezeEvent(event)
    }

    private fun handlePendingDeepFreezeEvent(event: AccessibilityEvent?) {
        val deadline = pendingFreezeDeadlineMs
        if (deadline == 0L || SystemClock.uptimeMillis() > deadline) {
            pendingFreezeStep = 0
            pendingFreezeDeadlineMs = 0L
            return
        }
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg != "com.android.settings") return

        when (pendingFreezeStep) {
            1 -> {
                if (clickNodeByQueries(listOf("force stop", "stop"))) {
                    pendingFreezeStep = 2
                }
            }
            2 -> {
                if (clickNodeByQueries(listOf("ok", "force stop"))) {
                    pendingFreezeStep = 0
                    pendingFreezeDeadlineMs = 0L
                    mainHandler.postDelayed({ performGlobalAction(GLOBAL_ACTION_BACK) }, 240L)
                }
            }
        }
    }

    override fun onInterrupt() {
        VoiceCommandEngine.stopListening()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(idleFadeRunnable)
        edgeSnapAnimator?.cancel()
        fadeAnimator?.cancel()
        removeQuickMenu()
        removeFeedbackPill()
        removeBubbleView()
        serviceScope?.cancel()
        serviceScope = null
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun dp(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics
    ).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureBubbleShown() {
        if (!bubblePrefEnabled || sessionHidden || (batterySaverPaused && hideDuringBatterySaver)) return
        if (bubbleTouchContainer != null) return
        val wm = windowManager ?: return

        val visiblePx = dp(bubbleSizeDp.toFloat())
        val touchBoxPx = max(visiblePx, dp(48f))
        val iconPadPx = (visiblePx * 0.25f).toInt().coerceAtLeast(dp(5f))
        val marginPx = dp(10f)
        val metrics = resources.displayMetrics
        val screenW = metrics.widthPixels
        val screenH = metrics.heightPixels

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xE8211814.toInt())
            setStroke(dp(1.8f).coerceAtLeast(2), 0xFFD8B48A.toInt())
        }
        bubbleBgDrawable = bg

        val icon = ImageView(this).apply {
            setImageResource(R.drawable.ic_voice_bubble)
            setColorFilter(0xFFD8B48A.toInt())
            setPadding(iconPadPx, iconPadPx, iconPadPx, iconPadPx)
        }
        bubbleIconView = icon

        val circleView = FrameLayout(this).apply {
            background = bg
            elevation = dp(6f).toFloat()
            addView(
                icon,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
        bubbleVisibleCircle = circleView

        val touchContainer = FrameLayout(this).apply {
            contentDescription = "GridLaunch Voice AI Bubble"
            addView(
                circleView,
                FrameLayout.LayoutParams(visiblePx, visiblePx, Gravity.CENTER)
            )
        }

        val initialAlpha = computeTargetAlpha()
        val params = WindowManager.LayoutParams(
            touchBoxPx,
            touchBoxPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (bubbleEdge == "left") marginPx else screenW - touchBoxPx - marginPx
            y = (screenH * bubbleYFraction).toInt().coerceIn(dp(44f), (screenH - touchBoxPx - dp(72f)).coerceAtLeast(dp(44f)))
            alpha = initialAlpha
        }

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var startX = 0
        var startY = 0
        var downRawX = 0f
        var downRawY = 0f
        var isDragging = false
        var longPressed = false
        val longPressRunnable = Runnable {
            longPressed = true
            showBubbleQuickMenu(params.x, params.y, touchBoxPx)
        }

        touchContainer.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    edgeSnapAnimator?.cancel()
                    wakeBubbleFromIdle()
                    startX = params.x
                    startY = params.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    isDragging = false
                    longPressed = false
                    mainHandler.postDelayed(longPressRunnable, 480L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!isDragging && hypot(dx.toDouble(), dy.toDouble()) > touchSlop) {
                        isDragging = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    if (isDragging && !longPressed) {
                        val curW = resources.displayMetrics.widthPixels
                        val curH = resources.displayMetrics.heightPixels
                        val curBox = params.width
                        params.x = (startX + dx.toInt()).coerceIn(marginPx / 2, curW - curBox - marginPx / 2)
                        params.y = (startY + dy.toInt()).coerceIn(dp(44f), (curH - curBox - dp(72f)).coerceAtLeast(dp(44f)))
                        runCatching { wm.updateViewLayout(touchContainer, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (!longPressed) {
                        if (!isDragging) {
                            onBubbleTapped()
                        } else {
                            snapBubbleToNearestEdge(touchContainer, params, marginPx)
                        }
                    }
                    scheduleIdleFade()
                    true
                }
                else -> false
            }
        }

        if (runCatching { wm.addView(touchContainer, params) }.isSuccess) {
            bubbleTouchContainer = touchContainer
            bubbleParams = params
            touchContainer.alpha = initialAlpha
            scheduleIdleFade()
        }
    }

    private fun applyLiveBubbleAppearance() {
        val container = bubbleTouchContainer ?: return
        val circle = bubbleVisibleCircle ?: return
        val icon = bubbleIconView ?: return
        val params = bubbleParams ?: return
        val wm = windowManager ?: return

        val visiblePx = dp(bubbleSizeDp.toFloat())
        val touchBoxPx = max(visiblePx, dp(48f))
        val iconPadPx = (visiblePx * 0.25f).toInt().coerceAtLeast(dp(5f))

        (circle.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
            lp.width = visiblePx
            lp.height = visiblePx
            lp.gravity = Gravity.CENTER
            circle.layoutParams = lp
        }
        icon.setPadding(iconPadPx, iconPadPx, iconPadPx, iconPadPx)

        val screenW = resources.displayMetrics.widthPixels
        val marginPx = dp(10f)
        val targetAlpha = computeTargetAlpha()

        params.width = touchBoxPx
        params.height = touchBoxPx
        params.x = if (bubbleEdge == "left") marginPx else screenW - touchBoxPx - marginPx
        params.alpha = targetAlpha

        container.alpha = targetAlpha
        if (container.isAttachedToWindow) {
            runCatching { wm.updateViewLayout(container, params) }
        }
        if (batterySaverPaused) {
            mainHandler.removeCallbacks(idleFadeRunnable)
        } else {
            scheduleIdleFade()
        }
    }

    private fun computeTargetAlpha(): Float {
        if (batterySaverPaused) {
            return (bubbleOpacityPercent / 100f).coerceAtMost(0.42f)
        }
        if (isIdleFaded && bubbleAutoFade && !isListeningNow) {
            return 0.15f
        }
        return (bubbleOpacityPercent / 100f).coerceIn(0.15f, 1.0f)
    }

    private fun wakeBubbleFromIdle() {
        mainHandler.removeCallbacks(idleFadeRunnable)
        isIdleFaded = false
        animateBubbleAlpha(computeTargetAlpha())
    }

    private fun scheduleIdleFade() {
        mainHandler.removeCallbacks(idleFadeRunnable)
        if (!batterySaverPaused && bubbleAutoFade && !isListeningNow && bubbleTouchContainer != null) {
            mainHandler.postDelayed(idleFadeRunnable, 3000L)
        }
    }

    private fun animateBubbleAlpha(targetAlpha: Float) {
        val container = bubbleTouchContainer ?: return
        val params = bubbleParams ?: return
        val wm = windowManager ?: return
        fadeAnimator?.cancel()
        if (batterySaverPaused) {
            container.alpha = targetAlpha
            params.alpha = targetAlpha
            if (container.isAttachedToWindow) runCatching { wm.updateViewLayout(container, params) }
            return
        }
        fadeAnimator = ValueAnimator.ofFloat(params.alpha, targetAlpha).apply {
            duration = 220L
            addUpdateListener { anim ->
                val v = anim.animatedValue as Float
                container.alpha = v
                params.alpha = v
                if (container.isAttachedToWindow) {
                    runCatching { wm.updateViewLayout(container, params) }
                }
            }
            start()
        }
    }

    private fun snapBubbleToNearestEdge(
        view: View,
        params: WindowManager.LayoutParams,
        marginPx: Int
    ) {
        val wm = windowManager ?: return
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels.coerceAtLeast(1)
        val boxW = params.width
        val center = params.x + boxW / 2
        val snapLeft = center < screenW / 2
        val targetX = if (snapLeft) marginPx else screenW - boxW - marginPx
        val newEdge = if (snapLeft) "left" else "right"
        val newYFraction = (params.y.toFloat() / screenH.toFloat()).coerceIn(0.08f, 0.85f)

        serviceScope?.launch {
            prefsStore?.setVoiceBubblePosition(newEdge, newYFraction)
        }

        edgeSnapAnimator?.cancel()
        if (batterySaverPaused) {
            params.x = targetX
            if (view.isAttachedToWindow) runCatching { wm.updateViewLayout(view, params) }
            return
        }
        edgeSnapAnimator = ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 180L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                if (view.isAttachedToWindow) {
                    runCatching { wm.updateViewLayout(view, params) }
                }
            }
            start()
        }
    }

    private fun updateBubbleListeningStyle(listening: Boolean) {
        val bg = bubbleBgDrawable ?: return
        if (listening && (!batterySaverPaused || allowOnDemandInBatterySaver)) {
            bg.setColor(0xF0382419.toInt())
            bg.setStroke(dp(2.2f).coerceAtLeast(2), 0xFF34D399.toInt())
        } else {
            bg.setColor(0xE8211814.toInt())
            bg.setStroke(dp(1.8f).coerceAtLeast(2), 0xFFD8B48A.toInt())
        }
    }

    private fun onBubbleTapped() {
        if (batterySaverPaused && !allowOnDemandInBatterySaver) {
            VoiceCommandEngine.showTransientPill(
                heard = "Battery Saver active",
                action = "Enable \"Allow On-Demand Voice in Battery Saver\" in Voice AI Limits"
            )
            return
        }
        if (!LauncherPermissionsManager.hasRecordAudioPermission(this)) {
            VoiceCommandEngine.showTransientPill(
                heard = "Microphone permission needed",
                action = "Opening Permission Setup Checklist"
            )
            launchMainRoute("voice_onboarding")
            return
        }
        VoiceCommandEngine.startListening(applicationContext)
    }

    private fun showBubbleQuickMenu(bubbleX: Int, bubbleY: Int, boxSize: Int) {
        removeQuickMenu()
        val wm = windowManager ?: return

        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels

        val backdrop = FrameLayout(this).apply {
            setBackgroundColor(0x55000000)
            setOnClickListener { removeQuickMenu() }
        }

        val cardBg = GradientDrawable().apply {
            cornerRadius = dp(18f).toFloat()
            setColor(0xF5221915.toInt())
            setStroke(dp(1.5f), 0xFFD8B48A.toInt())
        }

        val menuColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            elevation = dp(10f).toFloat()
            setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
        }

        val header = TextView(this).apply {
            text = "GridLaunch Voice Bubble"
            setTextColor(0xFFD8B48A.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(6f), dp(2f), dp(6f), dp(8f))
        }
        menuColumn.addView(header)

        fun addMenuItem(label: String, onClick: () -> Unit) {
            val itemBg = GradientDrawable().apply {
                cornerRadius = dp(12f).toFloat()
                setColor(0xFF2E221D.toInt())
                setStroke(dp(1f), 0x44D8B48A)
            }
            val itemView = TextView(this).apply {
                text = label
                setTextColor(0xFFF6EFE8.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                background = itemBg
                setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
                setOnClickListener {
                    removeQuickMenu()
                    onClick()
                }
            }
            val lp = LinearLayout.LayoutParams(
                dp(215f),
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6f)
            }
            menuColumn.addView(itemView, lp)
        }

        addMenuItem("Hide Bubble for now") {
            sessionHidden = true
            removeBubbleView()
        }
        addMenuItem("Voice Setup & Appearance") {
            launchMainRoute("voice_setup")
        }
        addMenuItem("Open GridLaunch Home") {
            launchMainRoute(null)
        }

        val menuW = dp(243f)
        val onRightHalf = bubbleX + boxSize / 2 > screenW / 2
        val targetX = if (onRightHalf) (bubbleX - menuW - dp(8f)).coerceAtLeast(dp(12f)) else (bubbleX + boxSize + dp(8f)).coerceAtMost(screenW - menuW - dp(12f))
        val targetY = bubbleY.coerceIn(dp(60f), (screenH - dp(240f)).coerceAtLeast(dp(60f)))

        val menuLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            leftMargin = targetX
            topMargin = targetY
        }
        backdrop.addView(menuColumn, menuLp)

        val wmParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        if (runCatching { wm.addView(backdrop, wmParams) }.isSuccess) {
            quickMenuBackdrop = backdrop
        }
    }

    private fun removeQuickMenu() {
        val view = quickMenuBackdrop ?: return
        quickMenuBackdrop = null
        if (view.isAttachedToWindow) {
            runCatching { windowManager?.removeViewImmediate(view) }
        }
    }

    private fun removeBubbleView() {
        mainHandler.removeCallbacks(idleFadeRunnable)
        edgeSnapAnimator?.cancel()
        fadeAnimator?.cancel()
        val view = bubbleTouchContainer ?: return
        bubbleTouchContainer = null
        bubbleVisibleCircle = null
        bubbleIconView = null
        bubbleParams = null
        bubbleBgDrawable = null
        if (view.isAttachedToWindow) {
            runCatching { windowManager?.removeViewImmediate(view) }
        }
    }

    private fun showOrUpdateFeedbackPill(ui: VoiceOverlayUiState) {
        val wm = windowManager ?: return
        if (feedbackPillView == null) {
            val pillBg = GradientDrawable().apply {
                cornerRadius = dp(22f).toFloat()
                setColor(0xF21E1713.toInt())
                setStroke(dp(1.5f), 0xFFD8B48A.toInt())
            }
            val titleTv = TextView(this).apply {
                setTextColor(0xFFF6EFE8.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            }
            val subTv = TextView(this).apply {
                setTextColor(0xFFD8B48A.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            }

            fun makePillBtn(label: String, bgHex: Int, fgHex: Int, onTap: () -> Unit): TextView {
                val btnBg = GradientDrawable().apply {
                    cornerRadius = dp(12f).toFloat()
                    setColor(bgHex)
                }
                return TextView(this).apply {
                    text = label
                    setTextColor(fgHex)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    background = btnBg
                    setPadding(dp(12f), dp(6f), dp(12f), dp(6f))
                    setOnClickListener { onTap() }
                }
            }

            val cancelBtn = makePillBtn("Cancel", 0xFF3A2821.toInt(), 0xFFF6EFE8.toInt()) {
                VoiceCommandEngine.cancelPendingConfirmation()
            }
            val confirmBtn = makePillBtn("Send Now", 0xFFD8B48A.toInt(), 0xFF17110E.toInt()) {
                VoiceCommandEngine.confirmPendingSendNow()
            }
            val actionRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(8f), 0, 0)
                addView(cancelBtn)
                addView(
                    confirmBtn,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { leftMargin = dp(8f) }
                )
            }

            val pill = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = pillBg
                elevation = dp(8f).toFloat()
                setPadding(dp(16f), dp(10f), dp(16f), dp(10f))
                addView(titleTv)
                addView(subTv)
                addView(actionRow)
            }
            val params = WindowManager.LayoutParams(
                (resources.displayMetrics.widthPixels * 0.90f).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = dp(42f)
            }
            if (runCatching { wm.addView(pill, params) }.isSuccess) {
                feedbackPillView = pill
                feedbackTitleText = titleTv
                feedbackSubText = subTv
                feedbackActionRow = actionRow
                feedbackCancelBtn = cancelBtn
                feedbackConfirmBtn = confirmBtn
            }
        }
        feedbackTitleText?.text = ui.heardLine
        feedbackSubText?.apply {
            text = ui.actionLine
            visibility = if (ui.actionLine.isBlank()) View.GONE else View.VISIBLE
        }
        feedbackActionRow?.visibility = if (ui.showSendConfirmation) View.VISIBLE else View.GONE
    }

    private fun removeFeedbackPill() {
        val view = feedbackPillView ?: return
        feedbackPillView = null
        feedbackTitleText = null
        feedbackSubText = null
        feedbackActionRow = null
        feedbackCancelBtn = null
        feedbackConfirmBtn = null
        if (view.isAttachedToWindow) {
            runCatching { windowManager?.removeViewImmediate(view) }
        }
    }

    private fun launchMainRoute(route: String?) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            if (route != null) putExtra(EXTRA_VOICE_ROUTE, route)
        }
        runCatching { startActivity(intent) }
    }

    companion object {
        const val EXTRA_VOICE_ROUTE = "gridlaunch_open_route"

        @Volatile
        private var instance: GridLockAccessibilityService? = null

        @Volatile
        private var pendingFreezeDeadlineMs: Long = 0L

        @Volatile
        private var pendingFreezeStep: Int = 0

        fun isEnabled(): Boolean = instance != null

        fun triggerDeepFreeze(context: Context, packageName: String): Boolean {
            if (instance == null) return false
            pendingFreezeStep = 1
            pendingFreezeDeadlineMs = SystemClock.uptimeMillis() + 5_500L
            val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", packageName, null)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrElse {
                pendingFreezeStep = 0
                pendingFreezeDeadlineMs = 0L
                false
            }
        }

        fun showBubbleIfAllowed() {
            val svc = instance ?: return
            svc.mainHandler.post {
                svc.sessionHidden = false
                svc.ensureBubbleShown()
            }
        }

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

        fun openQuickSettings(): Boolean {
            val service = instance ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
        }

        fun performBack(): Boolean {
            val service = instance ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_BACK)
        }

        fun performHome(): Boolean {
            val service = instance ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_HOME)
        }

        fun performRecents(): Boolean {
            val service = instance ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_RECENTS)
        }

        fun scrollScreen(forward: Boolean): Boolean {
            val service = instance ?: return false
            val root = service.rootInActiveWindow ?: return false
            val action = if (forward) {
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            } else {
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            }
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            var visited = 0
            while (queue.isNotEmpty() && visited < 2500) {
                val node = queue.removeFirst()
                visited++
                if (node.isVisibleToUser && node.isScrollable) {
                    if (node.performAction(action)) return true
                }
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.addLast(it) }
                }
            }
            return false
        }

        fun hasFocusedOrVisibleEditableField(): Boolean {
            val service = instance ?: return false
            val root = service.rootInActiveWindow ?: return false
            val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (focused != null && focused.isEditable) return true
            return findFirstVisibleEditable(root) != null
        }

        fun typeTextIntoFocusedField(text: String): Boolean {
            val service = instance ?: return false
            val root = service.rootInActiveWindow ?: return false
            val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            val editableNode = if (focused != null && focused.isEditable) {
                focused
            } else {
                findFirstVisibleEditable(root)
            } ?: return false

            editableNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            editableNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            return editableNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }

        private fun findFirstVisibleEditable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(root)
            var visited = 0
            while (queue.isNotEmpty() && visited < 2500) {
                val node = queue.removeFirst()
                visited++
                if (node.isVisibleToUser && node.isEditable) {
                    return node
                }
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let { queue.addLast(it) }
                }
            }
            return null
        }

        /**
         * Matches screen UI elements across text, contentDescription, AND viewIdResourceName,
         * walking up parent nodes to locate the nearest clickable container if needed.
         */
        fun clickNodeByQueries(queries: List<String>): Boolean {
            val service = instance ?: return false
            val normalizedQueries = queries
                .map { FuzzyStringMatcher.stripLeadingArticles(FuzzyStringMatcher.normalizeSpeech(it)) }
                .filter { it.isNotBlank() }
            if (normalizedQueries.isEmpty()) return false

            val roots = buildList {
                service.rootInActiveWindow?.let { add(it) }
                service.windows.orEmpty().forEach { win ->
                    win.root?.let { r -> if (r !in this) add(r) }
                }
            }
            if (roots.isEmpty()) return false

            var bestNode: AccessibilityNodeInfo? = null
            var bestScore = Int.MAX_VALUE

            for (root in roots) {
                val queue = ArrayDeque<AccessibilityNodeInfo>()
                queue.add(root)
                var visited = 0
                while (queue.isNotEmpty() && visited < 2500) {
                    val node = queue.removeFirst()
                    visited++
                    if (node.isVisibleToUser) {
                        val candidates = extractNodeSearchLabels(node)
                        for (q in normalizedQueries) {
                            for (cand in candidates) {
                                val score = FuzzyStringMatcher.scoreCandidate(q, cand) ?: continue
                                if (score == 0 && tryClickSelfOrAncestor(node)) {
                                    return true
                                }
                                if (score < bestScore) {
                                    bestScore = score
                                    bestNode = node
                                }
                            }
                        }
                    }
                    for (i in 0 until node.childCount) {
                        node.getChild(i)?.let { queue.addLast(it) }
                    }
                }
            }
            return bestNode?.let { tryClickSelfOrAncestor(it) } ?: false
        }

        fun clickNodeByText(query: String): Boolean = clickNodeByQueries(listOf(query))

        private fun extractNodeSearchLabels(node: AccessibilityNodeInfo): List<String> {
            val list = ArrayList<String>(3)
            node.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { list += it }
            node.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { list += it }
            node.viewIdResourceName?.substringAfter("id/", "")
                ?.replace('_', ' ')
                ?.replace('-', ' ')
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.let { list += it }
            return list
        }

        private fun tryClickSelfOrAncestor(node: AccessibilityNodeInfo): Boolean {
            var current: AccessibilityNodeInfo? = node
            var depth = 0
            while (current != null && depth < 6) {
                if (current.isClickable && current.isEnabled) {
                    if (current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                }
                current = current.parent
                depth++
            }
            return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
    }
}
