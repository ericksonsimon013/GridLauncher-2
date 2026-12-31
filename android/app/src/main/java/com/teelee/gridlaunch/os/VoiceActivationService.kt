package com.teelee.gridlaunch.os

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.teelee.gridlaunch.MainActivity
import com.teelee.gridlaunch.R
import com.teelee.gridlaunch.data.LauncherPreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Lightweight Hands-Free Voice Activation Foreground Service optimized for 3 GB RAM:
 * - Only runs when user toggles "Hands-Free Voice Activation"
 * - Automatically pauses SpeechRecognizer when screen turns OFF (zero screen-off battery drain)
 * - Resumes when screen turns ON
 */
class VoiceActivationService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var serviceScope: CoroutineScope? = null
    private var recognizer: SpeechRecognizer? = null
    private var powerManager: PowerManager? = null

    @Volatile
    private var wakePhrase: String = "hey grid"

    @Volatile
    private var isPausedForCommand: Boolean = false

    @Volatile
    private var isScreenInteractive: Boolean = true

    @Volatile
    private var handsFreeEnabled: Boolean = false

    private var screenReceiverRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    stopWakeRecognizer()
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenInteractive = true
                    scheduleWakeRestart(delayMs = 500L)
                }
            }
        }
    }

    private val restartRunnable = Runnable {
        startWakeRecognizerIfReady()
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        powerManager = getSystemService(POWER_SERVICE) as PowerManager
        isScreenInteractive = powerManager?.isInteractive != false

        ensureChannel()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NOTIF_ID,
            buildNotification("Listening for \"$wakePhrase\" when screen is on"),
            fgsType
        )

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(screenReceiver, filter)
        }
        screenReceiverRegistered = true

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        serviceScope = scope
        scope.launch {
            LauncherPreferencesStore(applicationContext).settingsFlow.collectLatest { prefs ->
                wakePhrase = VoiceCommandEngine.normalizePhrase(prefs.voiceWakePhrase).ifBlank { "hey grid" }
                val powerSaveSuspended = BatterySaverMonitor.isBatterySaverSuspending(prefs.respectBatterySaver)
                val shouldRun = prefs.voiceActivationMode == "hands_free" &&
                    !powerSaveSuspended &&
                    LauncherPermissionsManager.hasRecordAudioPermission(applicationContext)
                handsFreeEnabled = shouldRun
                if (!shouldRun) {
                    stopWakeRecognizer()
                    stopSelf()
                } else {
                    updateNotificationText("Wake phrase: \"$wakePhrase\" (pauses when screen off or Battery Saver on)")
                    scheduleWakeRestart(delayMs = 250L)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopWakeRecognizer()
            stopSelf()
            return START_NOT_STICKY
        }
        scheduleWakeRestart(delayMs = 250L)
        return START_STICKY
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(restartRunnable)
        stopWakeRecognizer()
        if (screenReceiverRegistered) {
            runCatching { unregisterReceiver(screenReceiver) }
            screenReceiverRegistered = false
        }
        serviceScope?.cancel()
        serviceScope = null
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun scheduleWakeRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        if (handsFreeEnabled && !isPausedForCommand && isScreenInteractive) {
            mainHandler.postDelayed(restartRunnable, delayMs)
        }
    }

    private fun startWakeRecognizerIfReady() {
        if (!handsFreeEnabled || isPausedForCommand || !isScreenInteractive) return
        if (!LauncherPermissionsManager.hasRecordAudioPermission(this)) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        if (recognizer != null) return

        val sr = SpeechRecognizer.createSpeechRecognizer(applicationContext)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?: return
                checkWakeTrigger(partial, fromFinal = false)
            }

            override fun onResults(results: Bundle?) {
                val finalSpeech = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                stopWakeRecognizer()
                if (!checkWakeTrigger(finalSpeech, fromFinal = true)) {
                    scheduleWakeRestart(delayMs = 450L)
                }
            }

            override fun onError(error: Int) {
                stopWakeRecognizer()
                val delay = when (error) {
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_AUDIO -> 1500L
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 500L
                    else -> 1200L
                }
                scheduleWakeRestart(delayMs = delay)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        }
        runCatching { sr.startListening(intent) }.onFailure {
            stopWakeRecognizer()
            scheduleWakeRestart(delayMs = 1500L)
        }
    }

    private fun checkWakeTrigger(rawSpeech: String, fromFinal: Boolean): Boolean {
        val clean = VoiceCommandEngine.normalizePhrase(rawSpeech)
        val phrase = wakePhrase
        val idx = clean.indexOf(phrase)
        if (idx == -1) return false

        val afterWake = clean.substring(idx + phrase.length).trim()
        if (afterWake.isNotBlank() && fromFinal) {
            stopWakeRecognizer()
            VoiceCommandEngine.executeSpokenCommand(applicationContext, afterWake)
            scheduleWakeRestart(delayMs = 800L)
            return true
        }
        if (fromFinal || afterWake.isEmpty()) {
            stopWakeRecognizer()
            VoiceCommandEngine.startListening(applicationContext, "Heard \"$phrase\" — listening...")
            return true
        }
        return false
    }

    private fun stopWakeRecognizer() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.voice_service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.voice_service_channel_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun updateNotificationText(content: String) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(content))
    }

    private fun buildNotification(content: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
                putExtra(GridLockAccessibilityService.EXTRA_VOICE_ROUTE, "voice_setup")
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_voice_bubble)
            .setContentTitle("GridLaunch Voice AI")
            .setContentText(content)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "gridlaunch_voice"
        private const val NOTIF_ID = 4102
        private const val ACTION_STOP = "com.teelee.gridlaunch.ACTION_STOP_VOICE_SERVICE"

        @Volatile
        private var instance: VoiceActivationService? = null

        fun syncServiceState(context: Context, mode: String, respectBatterySaver: Boolean = true) {
            val appCtx = context.applicationContext
            val powerSaveSuspended = BatterySaverMonitor.isBatterySaverSuspending(respectBatterySaver)
            val wantHandsFree = mode == "hands_free" &&
                !powerSaveSuspended &&
                LauncherPermissionsManager.hasRecordAudioPermission(appCtx)
            if (wantHandsFree) {
                val intent = Intent(appCtx, VoiceActivationService::class.java)
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        appCtx.startForegroundService(intent)
                    } else {
                        appCtx.startService(intent)
                    }
                }
            } else {
                instance?.stopSelf()
                appCtx.stopService(Intent(appCtx, VoiceActivationService::class.java))
            }
        }

        fun pauseForCommandSession() {
            val svc = instance ?: return
            svc.isPausedForCommand = true
            svc.mainHandler.post { svc.stopWakeRecognizer() }
        }

        fun resumeAfterCommandSession(context: Context) {
            val svc = instance ?: return
            svc.isPausedForCommand = false
            svc.scheduleWakeRestart(delayMs = 550L)
        }
    }
}
