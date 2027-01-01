package com.teelee.gridlaunch.os

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import com.teelee.gridlaunch.data.LauncherPreferencesStore
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class VoiceOverlayUiState(
    val isListening: Boolean = false,
    val isPillVisible: Boolean = false,
    val heardLine: String = "",
    val actionLine: String = "",
    val showSendConfirmation: Boolean = false
)

data class VoiceWizardState(
    val isSpeechEngineAvailable: Boolean = true,
    val isTestingMic: Boolean = false,
    val isTestingWake: Boolean = false,
    val rmsLevel: Float = 0f,
    val liveTranscript: String = "",
    val micTestPassed: Boolean = false,
    val wakeTestPassed: Boolean = false,
    val statusMessage: String = ""
)

/**
 * Local-first singleton coordinating Android's built-in SpeechRecognizer, lazy TextToSpeech,
 * compact espresso-brown feedback pill state, configurable command/chain caps,
 * instant or timed send confirmation, and graceful offline/rate-limit fallbacks.
 */
object VoiceCommandEngine {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _overlayState = MutableStateFlow(VoiceOverlayUiState())
    val overlayState: StateFlow<VoiceOverlayUiState> = _overlayState.asStateFlow()

    private val _wizardState = MutableStateFlow(VoiceWizardState())
    val wizardState: StateFlow<VoiceWizardState> = _wizardState.asStateFlow()

    private val _sessionCommandCount = MutableStateFlow(0)
    val sessionCommandCount: StateFlow<Int> = _sessionCommandCount.asStateFlow()

    private var activeRecognizer: SpeechRecognizer? = null
    private var wizardRecognizer: SpeechRecognizer? = null
    private var controlPanelManager: ControlPanelManager? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady: Boolean = false
    private var dismissPillRunnable: Runnable? = null

    private var executionJob: Job? = null
    private var pendingNumberChoice: PendingNumberChoice? = null
    private var pendingSendConfirmation: CompletableDeferred<Boolean>? = null

    fun refreshSpeechAvailability(context: Context) {
        val available = SpeechRecognizer.isRecognitionAvailable(context)
        _wizardState.value = _wizardState.value.copy(isSpeechEngineAvailable = available)
    }

    fun resetSessionCommandCount() {
        _sessionCommandCount.value = 0
    }

    fun showTransientPill(heard: String, action: String, durationMs: Long = 2800L) {
        mainHandler.post {
            cancelPillDismiss()
            _overlayState.value = VoiceOverlayUiState(
                isListening = false,
                isPillVisible = true,
                heardLine = heard,
                actionLine = action,
                showSendConfirmation = false
            )
            schedulePillDismiss(durationMs)
        }
    }

    fun cancelPendingConfirmation() {
        pendingSendConfirmation?.complete(false)
        pendingSendConfirmation = null
    }

    fun confirmPendingSendNow() {
        pendingSendConfirmation?.complete(true)
        pendingSendConfirmation = null
    }

    fun startListening(context: Context, initialPrompt: String = "Listening for command...") {
        val appCtx = context.applicationContext
        mainHandler.post {
            if (!LauncherPermissionsManager.hasRecordAudioPermission(appCtx)) {
                showTransientPill("Microphone permission required", "Enable Microphone in Permission Checklist")
                return@post
            }
            if (!SpeechRecognizer.isRecognitionAvailable(appCtx)) {
                showTransientPill("Speech recognition unavailable", "Offline parser ready — enable Android Speech Services for mic")
                return@post
            }

            VoiceActivationService.pauseForCommandSession()
            destroyActiveRecognizer()
            cancelPillDismiss()

            _overlayState.value = VoiceOverlayUiState(
                isListening = true,
                isPillVisible = true,
                heardLine = initialPrompt,
                actionLine = "Try \"Call Mom\", \"WhatsApp Alex saying hi\", or \"Open YouTube and search cats\"",
                showSendConfirmation = false
            )

            val recognizer = SpeechRecognizer.createSpeechRecognizer(appCtx)
            activeRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    _overlayState.value = _overlayState.value.copy(isListening = false)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!partial.isNullOrBlank()) {
                        _overlayState.value = _overlayState.value.copy(heardLine = "Hearing: \"$partial\"")
                    }
                }

                override fun onResults(results: Bundle?) {
                    val heard = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    destroyActiveRecognizer()
                    if (heard.isNotBlank()) {
                        executeSpokenCommand(appCtx, heard)
                    } else {
                        showTransientPill("Didn't catch anything", "Tap the bubble to try again")
                    }
                    VoiceActivationService.resumeAfterCommandSession(appCtx)
                }

                override fun onError(error: Int) {
                    destroyActiveRecognizer()
                    val (title, reason) = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Voice stopped" to "No speech heard — tap bubble to retry"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permission needed" to "Microphone permission needed"
                        SpeechRecognizer.ERROR_AUDIO -> "Microphone busy" to "Another app may be using the mic"
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                        SpeechRecognizer.ERROR_SERVER ->
                            "Speech service offline" to "Local offline command engine stays ready"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                        11, // ERROR_SERVER_DISCONNECTED
                        13  // ERROR_TOO_MANY_REQUESTS
                        -> "Speech engine busy or rate-limited" to "Fell back cleanly — tap bubble to retry"
                        else -> "Voice stopped" to "Tap the bubble to try again"
                    }
                    showTransientPill(title, reason, durationMs = 3000L)
                    VoiceActivationService.resumeAfterCommandSession(appCtx)
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appCtx.packageName)
            }
            runCatching {
                recognizer.startListening(intent)
            }.onFailure {
                destroyActiveRecognizer()
                showTransientPill("Could not start microphone", it.message ?: "Speech service error")
                VoiceActivationService.resumeAfterCommandSession(appCtx)
            }
        }
    }

    /**
     * Runs an optional external/hosted AI call and gracefully falls back to the local offline
     * VoiceCommandParser whenever the hosted service fails, times out, or hits a rate limit/quota.
     */
    fun executeWithHostedFallback(
        context: Context,
        heard: String,
        hostedCall: (suspend (String) -> VoiceCommandResult?)? = null
    ) {
        val appCtx = context.applicationContext
        if (hostedCall == null) {
            executeSpokenCommand(
                context = appCtx,
                heard = heard,
                statusPrefix = "Hosted AI unavailable — ran on local parser: "
            )
            return
        }
        executionJob?.cancel()
        cancelPendingConfirmation()
        executionJob = engineScope.launch {
            cancelPillDismiss()
            _overlayState.value = VoiceOverlayUiState(
                isListening = false,
                isPillVisible = true,
                heardLine = "Processing: \"$heard\"",
                actionLine = "Checking response...",
                showSendConfirmation = false
            )
            val hostedResult = runCatching {
                withTimeoutOrNull(6500L) { hostedCall(heard) }
            }.getOrNull()

            if (hostedResult != null) {
                _sessionCommandCount.value = _sessionCommandCount.value + 1
                _overlayState.value = VoiceOverlayUiState(
                    isListening = false,
                    isPillVisible = true,
                    heardLine = "Heard: \"$heard\"",
                    actionLine = hostedResult.summary,
                    showSendConfirmation = false
                )
                schedulePillDismiss(3200L)
                val prefs = runCatching { LauncherPreferencesStore(appCtx).settingsFlow.first() }.getOrNull()
                if (!hostedResult.spokenReply.isNullOrBlank() && (prefs?.voiceSpeakResponses != false)) {
                    speakShort(appCtx, hostedResult.spokenReply)
                }
            } else {
                executeSpokenCommandInternal(
                    appCtx = appCtx,
                    heard = heard,
                    statusPrefix = "Rate limit/offline — ran locally: "
                )
            }
        }
    }

    fun testOfflineFallback(context: Context, sampleCommand: String = "turn on flashlight") {
        executeWithHostedFallback(
            context = context,
            heard = sampleCommand,
            hostedCall = { throw IllegalStateException("HTTP 429 rate limit / offline") }
        )
    }

    fun executeSpokenCommand(context: Context, heard: String, statusPrefix: String = "") {
        val appCtx = context.applicationContext
        executionJob?.cancel()
        cancelPendingConfirmation()
        executionJob = engineScope.launch {
            executeSpokenCommandInternal(appCtx, heard, statusPrefix)
        }
    }

    private suspend fun executeSpokenCommandInternal(
        appCtx: Context,
        heard: String,
        statusPrefix: String = ""
    ) {
        val mgr = controlPanelManager ?: ControlPanelManager(appCtx).also { controlPanelManager = it }
        val prefs = runCatching {
            LauncherPreferencesStore(appCtx).settingsFlow.first()
        }.getOrNull()

        val commandCap = (prefs?.voiceCommandSessionCap ?: 0).coerceAtLeast(0)
        if (commandCap > 0 && _sessionCommandCount.value >= commandCap) {
            showTransientPill(
                heard = "Session command limit ($commandCap) reached",
                action = "Increase limit or pick Unlimited in Settings → Voice AI Limits",
                durationMs = 3600L
            )
            return
        }

        val speakEnabled = prefs?.voiceSpeakResponses ?: true
        val confirmBeforeSend = prefs?.voiceConfirmBeforeSend ?: false
        val autoSendSeconds = (prefs?.voiceAutoSendSeconds ?: 0).coerceIn(0, 5)
        val effectiveConfirmSeconds = when {
            autoSendSeconds > 0 -> autoSendSeconds
            confirmBeforeSend -> 3
            else -> 0
        }
        val chainCap = (prefs?.voiceChainStepCap ?: 0).coerceAtLeast(0)

        val allSteps = VoiceCommandParser.splitChainedCommands(heard)
        if (allSteps.isEmpty()) {
            showTransientPill("Didn't catch anything", "Tap the bubble to try again")
            return
        }

        _sessionCommandCount.value = _sessionCommandCount.value + 1
        val steps = if (chainCap > 0 && allSteps.size > chainCap) allSteps.take(chainCap) else allSteps
        val trimmedNotice = if (chainCap > 0 && allSteps.size > chainCap) " (capped to $chainCap steps)" else ""

        var finalResult = VoiceCommandResult(false, "Nothing executed")
        val multiStep = steps.size > 1

        for ((idx, step) in steps.withIndex()) {
            val prefix = if (multiStep) "Step ${idx + 1}/${steps.size}: " else ""
            cancelPillDismiss()
            _overlayState.value = VoiceOverlayUiState(
                isListening = false,
                isPillVisible = true,
                heardLine = "Heard: \"$heard\"",
                actionLine = statusPrefix + if (multiStep) "Step ${idx + 1}/${steps.size}: Running \"$step\"..." else "Running \"$step\"...",
                showSendConfirmation = false
            )

            finalResult = VoiceCommandParser.executeSingleStep(
                context = appCtx,
                rawStep = step,
                controlPanelManager = mgr,
                stepLabelPrefix = prefix,
                pendingNumberChoice = pendingNumberChoice,
                onSetPendingNumberChoice = { pendingNumberChoice = it },
                awaitSendConfirmation = { title, detail ->
                    awaitSendConfirmationCountdown(
                        delaySeconds = effectiveConfirmSeconds,
                        title = title,
                        detail = detail
                    )
                }
            )

            _overlayState.value = VoiceOverlayUiState(
                isListening = false,
                isPillVisible = true,
                heardLine = "Heard: \"$heard\"",
                actionLine = "$statusPrefix${finalResult.summary}$trimmedNotice",
                showSendConfirmation = false
            )

            if (!finalResult.ok) break
            if (idx < steps.lastIndex) {
                delay(650L)
            }
        }

        schedulePillDismiss(if (pendingNumberChoice != null) 6000L else 3200L)

        val reply = finalResult.spokenReply
        if (!reply.isNullOrBlank() && (speakEnabled || heard.lowercase().contains("notification") || pendingNumberChoice != null)) {
            speakShort(appCtx, reply)
        }

        // If waiting for multi-number choice ("Home or Work?"), re-open listening briefly
        if (pendingNumberChoice != null) {
            delay(1800L)
            startListening(appCtx, "Say 1, 2, Home, Work, or Mobile...")
        }
    }

    private suspend fun awaitSendConfirmationCountdown(
        delaySeconds: Int,
        title: String,
        detail: String
    ): Boolean {
        if (delaySeconds <= 0) return true
        val deferred = CompletableDeferred<Boolean>()
        pendingSendConfirmation = deferred
        cancelPillDismiss()
        _overlayState.value = VoiceOverlayUiState(
            isListening = false,
            isPillVisible = true,
            heardLine = title,
            actionLine = "$detail · Sending in ${delaySeconds}s...",
            showSendConfirmation = true
        )
        val userDecision = withTimeoutOrNull(delaySeconds * 1000L) {
            deferred.await()
        }
        pendingSendConfirmation = null
        return userDecision ?: true
    }

    fun stopListening() {
        mainHandler.post {
            executionJob?.cancel()
            cancelPendingConfirmation()
            pendingNumberChoice = null
            destroyActiveRecognizer()
            destroyWizardRecognizer()
            _overlayState.value = VoiceOverlayUiState()
        }
    }

    fun startWizardMicTest(context: Context) {
        val appCtx = context.applicationContext
        mainHandler.post {
            if (!prepareWizardListener(appCtx)) return@post
            _wizardState.value = _wizardState.value.copy(
                isTestingMic = true,
                isTestingWake = false,
                liveTranscript = "",
                statusMessage = "Speak any sentence to test microphone & speech engine..."
            )
            runWizardRecognition(appCtx) { heard ->
                _wizardState.value = _wizardState.value.copy(
                    isTestingMic = false,
                    rmsLevel = 0f,
                    liveTranscript = heard,
                    micTestPassed = heard.isNotBlank(),
                    statusMessage = if (heard.isNotBlank()) {
                        "Verified! Speech engine heard: \"$heard\""
                    } else {
                        "Didn't catch speech — tap to retry"
                    }
                )
            }
        }
    }

    fun startWizardCaptureWakePhrase(context: Context, onCaptured: (String) -> Unit) {
        val appCtx = context.applicationContext
        mainHandler.post {
            if (!prepareWizardListener(appCtx)) return@post
            _wizardState.value = _wizardState.value.copy(
                isTestingMic = true,
                isTestingWake = false,
                liveTranscript = "",
                statusMessage = "Say your custom wake phrase now (e.g. Hey Grid)..."
            )
            runWizardRecognition(appCtx) { heard ->
                val cleaned = heard.trim().lowercase().replace(Regex("[^a-z0-9 ]"), "").trim()
                if (cleaned.isNotBlank()) {
                    onCaptured(cleaned)
                }
                _wizardState.value = _wizardState.value.copy(
                    isTestingMic = false,
                    rmsLevel = 0f,
                    liveTranscript = cleaned,
                    statusMessage = if (cleaned.isNotBlank()) {
                        "Saved custom wake phrase: \"$cleaned\""
                    } else {
                        "Could not capture phrase — try again"
                    }
                )
            }
        }
    }

    fun startWizardWakeTest(context: Context, expectedPhrase: String) {
        val appCtx = context.applicationContext
        mainHandler.post {
            if (!prepareWizardListener(appCtx)) return@post
            _wizardState.value = _wizardState.value.copy(
                isTestingMic = false,
                isTestingWake = true,
                liveTranscript = "",
                wakeTestPassed = false,
                statusMessage = "Say \"$expectedPhrase\" clearly..."
            )
            runWizardRecognition(appCtx) { heard ->
                val cleanHeard = normalizePhrase(heard)
                val cleanExpected = normalizePhrase(expectedPhrase)
                val matched = cleanExpected.isNotBlank() && cleanHeard.contains(cleanExpected)
                _wizardState.value = _wizardState.value.copy(
                    isTestingWake = false,
                    rmsLevel = 0f,
                    liveTranscript = heard,
                    wakeTestPassed = matched,
                    statusMessage = if (matched) {
                        "Clear match! Heard \"$heard\""
                    } else {
                        "Heard \"$heard\" — say \"$expectedPhrase\" to confirm"
                    }
                )
            }
        }
    }

    private fun prepareWizardListener(appCtx: Context): Boolean {
        if (!LauncherPermissionsManager.hasRecordAudioPermission(appCtx)) {
            _wizardState.value = _wizardState.value.copy(statusMessage = "Microphone permission required first")
            return false
        }
        val available = SpeechRecognizer.isRecognitionAvailable(appCtx)
        if (!available) {
            _wizardState.value = _wizardState.value.copy(
                isSpeechEngineAvailable = false,
                statusMessage = "No Android SpeechRecognizer service found on device"
            )
            return false
        }
        VoiceActivationService.pauseForCommandSession()
        destroyActiveRecognizer()
        destroyWizardRecognizer()
        return true
    }

    private fun runWizardRecognition(appCtx: Context, onComplete: (String) -> Unit) {
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appCtx)
        wizardRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _wizardState.value = _wizardState.value.copy(rmsLevel = normalized)
            }
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _wizardState.value = _wizardState.value.copy(liveTranscript = partial)
                }
            }

            override fun onResults(results: Bundle?) {
                val heard = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                destroyWizardRecognizer()
                onComplete(heard)
                VoiceActivationService.resumeAfterCommandSession(appCtx)
            }

            override fun onError(error: Int) {
                destroyWizardRecognizer()
                _wizardState.value = _wizardState.value.copy(
                    isTestingMic = false,
                    isTestingWake = false,
                    rmsLevel = 0f,
                    statusMessage = "No speech detected — tap test to retry"
                )
                VoiceActivationService.resumeAfterCommandSession(appCtx)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appCtx.packageName)
        }
        runCatching { recognizer.startListening(intent) }.onFailure {
            destroyWizardRecognizer()
            _wizardState.value = _wizardState.value.copy(
                isTestingMic = false,
                isTestingWake = false,
                statusMessage = "Could not start SpeechRecognizer"
            )
            VoiceActivationService.resumeAfterCommandSession(appCtx)
        }
    }

    fun speakShort(context: Context, text: String) {
        val appCtx = context.applicationContext
        mainHandler.post {
            val existing = textToSpeech
            if (existing != null && ttsReady) {
                existing.speak(text, TextToSpeech.QUEUE_FLUSH, null, "gridlaunch_tts")
            } else if (existing == null) {
                textToSpeech = TextToSpeech(appCtx) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        ttsReady = true
                        textToSpeech?.language = Locale.getDefault()
                        textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "gridlaunch_tts")
                    }
                }
            }
        }
    }

    fun normalizePhrase(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun cancelPillDismiss() {
        dismissPillRunnable?.let { mainHandler.removeCallbacks(it) }
        dismissPillRunnable = null
    }

    private fun schedulePillDismiss(durationMs: Long) {
        cancelPillDismiss()
        val runnable = Runnable {
            _overlayState.value = _overlayState.value.copy(isPillVisible = false, showSendConfirmation = false)
        }
        dismissPillRunnable = runnable
        mainHandler.postDelayed(runnable, durationMs)
    }

    private fun destroyActiveRecognizer() {
        runCatching {
            activeRecognizer?.cancel()
            activeRecognizer?.destroy()
        }
        activeRecognizer = null
    }

    private fun destroyWizardRecognizer() {
        runCatching {
            wizardRecognizer?.cancel()
            wizardRecognizer?.destroy()
        }
        wizardRecognizer = null
    }
}
