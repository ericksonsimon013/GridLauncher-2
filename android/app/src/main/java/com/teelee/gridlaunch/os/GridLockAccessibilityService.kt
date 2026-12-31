package com.teelee.gridlaunch.os

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Lightweight AccessibilityService powering:
 * 1. Floating "Hi Translate"-style draggable Voice AI bubble (TYPE_ACCESSIBILITY_OVERLAY)
 * 2. Compact espresso-brown feedback pill over all apps
 * 3. Screen automation (tap visible buttons/text, scroll, type into focused fields, global nav)
 * 4. Optional double-tap lock & screenshot (zero DeviceAdmin, zero keyguard bypass)
 */
class GridLockAccessibilityService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var serviceScope: CoroutineScope? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private var bubbleView: FrameLayout? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var bubbleBgDrawable: GradientDrawable? = null
    private var edgeSnapAnimator: ValueAnimator? = null

    private var quickMenuBackdrop: FrameLayout? = null
    private var feedbackPillView: LinearLayout? = null
    private var feedbackTitleText: TextView? = null
    private var feedbackSubText: TextView? = null

    private var bubblePrefEnabled: Boolean = true
    private var sessionHidden: Boolean = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        serviceScope = scope

        val prefsStore = LauncherPreferencesStore(applicationContext)
        scope.launch {
            prefsStore.settingsFlow
                .map { it.voiceBubbleEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    bubblePrefEnabled = enabled
                    if (enabled) {
                        sessionHidden = false
                        ensureBubbleShown()
                    } else {
                        removeBubbleView()
                    }
                }
        }

        scope.launch {
            VoiceCommandEngine.overlayState.collect { ui ->
                updateBubbleListeningStyle(ui.isListening)
                if (ui.isPillVisible) {
                    showOrUpdateFeedbackPill(ui.heardLine, ui.actionLine)
                } else {
                    removeFeedbackPill()
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // On-demand node inspection runs only when user invokes a voice screen command.
    }

    override fun onInterrupt() {
        VoiceCommandEngine.stopListening()
    }

    override fun onDestroy() {
        edgeSnapAnimator?.cancel()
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
        if (!bubblePrefEnabled || sessionHidden || bubbleView != null) return
        val wm = windowManager ?: return

        val bubbleSize = dp(54f)
        val marginPx = dp(10f)
        val metrics = resources.displayMetrics
        val screenW = metrics.widthPixels
        val screenH = metrics.heightPixels

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xE8211814.toInt())
            setStroke(dp(2f), 0xFFD8B48A.toInt())
        }
        bubbleBgDrawable = bg

        val icon = ImageView(this).apply {
            setImageResource(R.drawable.ic_voice_bubble)
            setColorFilter(0xFFD8B48A.toInt())
            val pad = dp(13f)
            setPadding(pad, pad, pad, pad)
        }

        val container = FrameLayout(this).apply {
            background = bg
            elevation = dp(8f).toFloat()
            contentDescription = "GridLaunch Voice AI Bubble"
            addView(
                icon,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }

        val params = WindowManager.LayoutParams(
            bubbleSize,
            bubbleSize,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenW - bubbleSize - marginPx
            y = (screenH * 0.44f).toInt()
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
            showBubbleQuickMenu(params.x, params.y, bubbleSize)
        }

        container.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    edgeSnapAnimator?.cancel()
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
                        params.x = (startX + dx.toInt()).coerceIn(marginPx / 2, curW - bubbleSize - marginPx / 2)
                        params.y = (startY + dy.toInt()).coerceIn(dp(44f), curH - bubbleSize - dp(72f))
                        runCatching { wm.updateViewLayout(container, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (!longPressed) {
                        if (!isDragging) {
                            onBubbleTapped()
                        } else {
                            snapBubbleToNearestEdge(container, params, bubbleSize, marginPx)
                        }
                    }
                    true
                }
                else -> false
            }
        }

        if (runCatching { wm.addView(container, params) }.isSuccess) {
            bubbleView = container
            bubbleParams = params
        }
    }

    private fun snapBubbleToNearestEdge(
        view: View,
        params: WindowManager.LayoutParams,
        bubbleSize: Int,
        marginPx: Int
    ) {
        val wm = windowManager ?: return
        val screenW = resources.displayMetrics.widthPixels
        val center = params.x + bubbleSize / 2
        val targetX = if (center < screenW / 2) marginPx else screenW - bubbleSize - marginPx
        edgeSnapAnimator?.cancel()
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
        if (listening) {
            bg.setColor(0xF0382419.toInt())
            bg.setStroke(dp(2.5f), 0xFF34D399.toInt())
        } else {
            bg.setColor(0xE8211814.toInt())
            bg.setStroke(dp(2f), 0xFFD8B48A.toInt())
        }
    }

    private fun onBubbleTapped() {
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

    private fun showBubbleQuickMenu(bubbleX: Int, bubbleY: Int, bubbleSize: Int) {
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
                dp(205f),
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
        addMenuItem("Open Voice Setup") {
            launchMainRoute("voice_setup")
        }
        addMenuItem("Open GridLaunch Home") {
            launchMainRoute(null)
        }

        val menuW = dp(233f)
        val onRightHalf = bubbleX + bubbleSize / 2 > screenW / 2
        val targetX = if (onRightHalf) (bubbleX - menuW - dp(8f)).coerceAtLeast(dp(12f)) else (bubbleX + bubbleSize + dp(8f)).coerceAtMost(screenW - menuW - dp(12f))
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
        val view = bubbleView ?: return
        bubbleView = null
        bubbleParams = null
        bubbleBgDrawable = null
        if (view.isAttachedToWindow) {
            runCatching { windowManager?.removeViewImmediate(view) }
        }
    }

    private fun showOrUpdateFeedbackPill(heardLine: String, actionLine: String) {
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
            val pill = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = pillBg
                elevation = dp(8f).toFloat()
                setPadding(dp(16f), dp(10f), dp(16f), dp(10f))
                addView(titleTv)
                addView(subTv)
            }
            val params = WindowManager.LayoutParams(
                (resources.displayMetrics.widthPixels * 0.88f).toInt(),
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
            }
        }
        feedbackTitleText?.text = heardLine
        feedbackSubText?.apply {
            text = actionLine
            visibility = if (actionLine.isBlank()) View.GONE else View.VISIBLE
        }
    }

    private fun removeFeedbackPill() {
        val view = feedbackPillView ?: return
        feedbackPillView = null
        feedbackTitleText = null
        feedbackSubText = null
        if (view.isAttachedToWindow) {
            runCatching { windowManager?.removeViewImmediate(view) }
        }
    }

    private fun launchMainRoute(route: String?) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (route != null) putExtra(EXTRA_VOICE_ROUTE, route)
        }
        runCatching { startActivity(intent) }
    }

    companion object {
        const val EXTRA_VOICE_ROUTE = "gridlaunch_open_route"

        @Volatile
        private var instance: GridLockAccessibilityService? = null

        fun isEnabled(): Boolean = instance != null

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
            while (queue.isNotEmpty() && visited < 220) {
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

        fun typeTextIntoFocusedField(text: String): Boolean {
            val service = instance ?: return false
            val root = service.rootInActiveWindow ?: return false
            var target: AccessibilityNodeInfo? = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (target == null || !target.isEditable) {
                val queue = ArrayDeque<AccessibilityNodeInfo>()
                queue.add(root)
                var visited = 0
                while (queue.isNotEmpty() && visited < 220) {
                    val node = queue.removeFirst()
                    visited++
                    if (node.isVisibleToUser && node.isEditable) {
                        target = node
                        break
                    }
                    for (i in 0 until node.childCount) {
                        node.getChild(i)?.let { queue.addLast(it) }
                    }
                }
            }
            val editableNode = target ?: return false
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            return editableNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }

        fun clickNodeByText(query: String): Boolean {
            val service = instance ?: return false
            val cleanQuery = query.trim().lowercase()
            if (cleanQuery.isBlank()) return false

            val roots = buildList {
                service.rootInActiveWindow?.let { add(it) }
                service.windows.orEmpty().forEach { win ->
                    win.root?.let { r -> if (r !in this) add(r) }
                }
            }
            if (roots.isEmpty()) return false

            var bestContainsMatch: AccessibilityNodeInfo? = null
            for (root in roots) {
                val queue = ArrayDeque<AccessibilityNodeInfo>()
                queue.add(root)
                var visited = 0
                while (queue.isNotEmpty() && visited < 260) {
                    val node = queue.removeFirst()
                    visited++
                    if (node.isVisibleToUser) {
                        val label = (node.text?.toString().orEmpty() + " " + node.contentDescription?.toString().orEmpty())
                            .trim()
                            .lowercase()
                        if (label.isNotBlank()) {
                            if (label == cleanQuery && tryClickSelfOrAncestor(node)) {
                                return true
                            }
                            if (bestContainsMatch == null && label.contains(cleanQuery)) {
                                bestContainsMatch = node
                            }
                        }
                    }
                    for (i in 0 until node.childCount) {
                        node.getChild(i)?.let { queue.addLast(it) }
                    }
                }
            }
            return bestContainsMatch?.let { tryClickSelfOrAncestor(it) } ?: false
        }

        private fun tryClickSelfOrAncestor(node: AccessibilityNodeInfo): Boolean {
            var current: AccessibilityNodeInfo? = node
            var depth = 0
            while (current != null && depth < 5) {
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
