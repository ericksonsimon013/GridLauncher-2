package com.teelee.gridlaunch.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.teelee.gridlaunch.os.LauncherPermissionsManager
import com.teelee.gridlaunch.os.VoiceCommandEngine
import com.teelee.gridlaunch.os.VoiceOverlayUiState
import com.teelee.gridlaunch.viewmodel.LauncherUiState
import com.teelee.gridlaunch.viewmodel.LauncherViewModel

// Warm Espresso-Brown & Bronze Palette
private val EspressoBg = Color(0xFF17110E)
private val EspressoCard = Color(0xFF231A16)
private val EspressoSurface = Color(0xFF2D221C)
private val EspressoBorder = Color(0x40D8B48A)
private val BronzePrimary = Color(0xFFD8B48A)
private val BronzeDeep = Color(0xFF4F3826)
private val CreamText = Color(0xFFF6EFE8)
private val WarmMutedText = Color(0xFFC2B2A3)
private val GrantedGreen = Color(0xFF34D399)

@Composable
fun PermissionOnboardingChecklistScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onOpenVoiceSetup: () -> Unit,
    onSkip: () -> Unit
) {
    val context = LocalContext.current
    val status = state.permissionChecklist

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.syncSystemStates()
        if (!granted) {
            viewModel.showToast("Tap App Info if Android blocked Microphone prompt")
        }
    }

    val contactsPhoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        viewModel.syncSystemStates()
        val allGranted = results.values.all { it }
        if (!allGranted) {
            viewModel.showToast("Tap App Info if Android blocked Contacts/Phone prompt")
        }
    }

    LaunchedEffect(Unit) {
        viewModel.syncSystemStates()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EspressoBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "GridLaunch Voice & Assist Setup",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = CreamText
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Permissions below are strictly opt-in so your local Voice AI & floating bubble work across all apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmMutedText
                )
            }
            TextButton(onClick = onSkip) {
                Text("Skip for now", color = BronzePrimary)
            }
        }

        Surface(
            color = EspressoCard,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, EspressoBorder, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Checklist Progress",
                        style = MaterialTheme.typography.labelLarge,
                        color = BronzePrimary
                    )
                    Text(
                        "${status.grantedCount} / 6 enabled",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (status.allGranted) GrantedGreen else CreamText
                    )
                }
                LinearProgressIndicator(
                    progress = { status.grantedCount / 6f },
                    color = if (status.allGranted) GrantedGreen else BronzePrimary,
                    trackColor = EspressoSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )
            }
        }

        PermissionChecklistRow(
            stepNumber = 1,
            title = "Microphone (RECORD_AUDIO)",
            explanation = "Lets GridLaunch listen locally when you tap the floating bubble or say your wake phrase.",
            icon = Icons.Rounded.Mic,
            granted = status.microphoneGranted,
            onEnable = {
                if (LauncherPermissionsManager.hasRecordAudioPermission(context)) {
                    viewModel.syncSystemStates()
                } else {
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onFallbackSettings = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        )

        PermissionChecklistRow(
            stepNumber = 2,
            title = "Accessibility Service",
            explanation = "Powers the floating espresso Voice bubble, tapping buttons by voice, scrolling, and typing.",
            icon = Icons.Rounded.AccessibilityNew,
            granted = status.accessibilityGranted,
            onEnable = { LauncherPermissionsManager.openAccessibilitySettings(context) }
        )

        PermissionChecklistRow(
            stepNumber = 3,
            title = "Notification Access",
            explanation = "Allows GridLaunch to display badges and read recent notifications aloud on voice request.",
            icon = Icons.Rounded.NotificationsActive,
            granted = status.notificationAccessGranted,
            onEnable = { LauncherPermissionsManager.openNotificationListenerSettings(context) }
        )

        PermissionChecklistRow(
            stepNumber = 4,
            title = "Contacts & Phone (Calling & Messaging)",
            explanation = "Lets voice commands look up contact names and place calls or open SMS/WhatsApp chats.",
            icon = Icons.Rounded.Call,
            granted = status.contactsPhoneGranted,
            onEnable = {
                if (status.contactsPhoneGranted) {
                    viewModel.syncSystemStates()
                } else {
                    contactsPhoneLauncher.launch(
                        arrayOf(
                            Manifest.permission.READ_CONTACTS,
                            Manifest.permission.CALL_PHONE
                        )
                    )
                }
            },
            onFallbackSettings = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        )

        PermissionChecklistRow(
            stepNumber = 5,
            title = "Modify System Settings",
            explanation = "Required for changing screen brightness, auto-brightness, and screen timeout by voice.",
            icon = Icons.Rounded.SettingsApplications,
            granted = status.writeSettingsGranted,
            onEnable = { LauncherPermissionsManager.openWriteSettings(context) }
        )

        PermissionChecklistRow(
            stepNumber = 6,
            title = "Do Not Disturb Access",
            explanation = "Lets voice commands switch between Ring, Vibrate, Silent, and Do Not Disturb.",
            icon = Icons.Rounded.DoNotDisturbOn,
            granted = status.dndPolicyGranted,
            onEnable = { LauncherPermissionsManager.openNotificationPolicySettings(context) }
        )

        Spacer(Modifier.height(4.dp))

        Button(
            onClick = onOpenVoiceSetup,
            colors = ButtonDefaults.buttonColors(
                containerColor = BronzePrimary,
                contentColor = EspressoBg
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Set Up My Voice →", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
        }

        OutlinedButton(
            onClick = onSkip,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Skip for now — go to Home", color = CreamText)
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PermissionChecklistRow(
    stepNumber: Int,
    title: String,
    explanation: String,
    icon: ImageVector,
    granted: Boolean,
    onEnable: () -> Unit,
    onFallbackSettings: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        color = EspressoCard,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (granted) GrantedGreen.copy(alpha = 0.45f) else EspressoBorder, shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (granted) GrantedGreen.copy(alpha = 0.16f) else EspressoSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                    contentDescription = title,
                    tint = if (granted) GrantedGreen else BronzePrimary,
                    modifier = Modifier.size(21.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "$stepNumber. $title",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = CreamText
                )
                Text(
                    explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmMutedText
                )
            }

            if (granted) {
                Text(
                    "Enabled",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = GrantedGreen
                )
            } else {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(
                        onClick = onEnable,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BronzeDeep,
                            contentColor = BronzePrimary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Enable", style = MaterialTheme.typography.labelMedium)
                    }
                    if (onFallbackSettings != null) {
                        Text(
                            "App Info",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmMutedText,
                            modifier = Modifier.clickable(onClick = onFallbackSettings)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceSetupWizardScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onOpenPermissionsChecklist: () -> Unit,
    onOpenLimits: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val settings = state.settings
    val wizardState by VoiceCommandEngine.wizardState.collectAsStateWithLifecycle()

    var phraseDraft by remember(settings.voiceWakePhrase) { mutableStateOf(settings.voiceWakePhrase) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.syncSystemStates()
        if (granted && settings.voiceActivationMode == "hands_free") {
            viewModel.setVoiceActivationMode("hands_free")
        }
    }

    LaunchedEffect(Unit) {
        VoiceCommandEngine.refreshSpeechAvailability(context)
        viewModel.syncSystemStates()
    }

    DisposableEffect(Unit) {
        onDispose {
            // Ensure test recognizer shuts down cleanly when leaving wizard
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EspressoBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = CreamText)
                }
                Text(
                    "Set Up My Voice",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = CreamText
                )
            }
            TextButton(onClick = onOpenPermissionsChecklist) {
                Text("Permissions (${state.permissionChecklist.grantedCount}/6)", color = BronzePrimary)
            }
        }

        if (state.isPowerSaveActive && settings.respectBatterySaver) {
            Surface(
                color = EspressoSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BronzePrimary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            ) {
                Text(
                    if (settings.voiceAllowOnDemandInBatterySaver) {
                        "Battery Saver active — background wake listening paused to save power, while on-demand bubble taps stay active."
                    } else {
                        "Battery Saver active — Voice AI paused to extend battery life (auto-restores when Battery Saver turns off)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = BronzePrimary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Card 1: Mic & Native SpeechRecognizer Engine Test
        WizardCard(title = "1. Verify Microphone & Speech Engine") {
            val micOk = state.permissionChecklist.microphoneGranted
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (micOk) "Microphone access granted" else "Microphone permission needed",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (micOk) GrantedGreen else CreamText
                    )
                    Text(
                        if (wizardState.isSpeechEngineAvailable) {
                            "Android SpeechRecognizer is ready on this phone"
                        } else {
                            "Speech recognition service not detected"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmMutedText
                    )
                }
                if (!micOk) {
                    Button(
                        onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        colors = ButtonDefaults.buttonColors(containerColor = BronzePrimary, contentColor = EspressoBg)
                    ) {
                        Text("Allow Mic")
                    }
                }
            }

            if (wizardState.isTestingMic || wizardState.isTestingWake) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = GrantedGreen)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(EspressoSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(wizardState.rmsLevel.coerceIn(0.08f, 1f))
                                .clip(CircleShape)
                                .background(GrantedGreen)
                        )
                    }
                }
            }

            if (wizardState.statusMessage.isNotBlank()) {
                Text(
                    wizardState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (wizardState.micTestPassed || wizardState.wakeTestPassed) GrantedGreen else BronzePrimary
                )
            }
            if (wizardState.liveTranscript.isNotBlank()) {
                Text(
                    "Live heard: \"${wizardState.liveTranscript}\"",
                    style = MaterialTheme.typography.labelMedium,
                    color = CreamText
                )
            }

            Button(
                onClick = {
                    if (!micOk) {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        VoiceCommandEngine.startWizardMicTest(context)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BronzeDeep, contentColor = BronzePrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(if (wizardState.isTestingMic) "Listening..." else "Test Microphone & Speech Engine")
            }
        }

        // Card 2: Pick or Speak Custom Wake Phrase
        WizardCard(title = "2. Choose or Speak Wake Phrase") {
            Text(
                "Pick a quick phrase or tap Speak Wake Phrase to record your own:",
                style = MaterialTheme.typography.bodySmall,
                color = WarmMutedText
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("hey grid", "ok grid", "hey assist", "hey teelee").forEach { preset ->
                    val selected = phraseDraft.trim().equals(preset, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            phraseDraft = preset
                            viewModel.setVoiceWakePhrase(preset)
                        },
                        label = { Text(preset.replaceFirstChar { it.uppercase() }) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BronzeDeep,
                            selectedLabelColor = BronzePrimary
                        )
                    )
                }
            }

            OutlinedTextField(
                value = phraseDraft,
                onValueChange = { phraseDraft = it },
                label = { Text("Custom wake phrase") },
                placeholder = { Text("hey grid") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BronzePrimary,
                    unfocusedBorderColor = EspressoBorder,
                    focusedTextColor = CreamText,
                    unfocusedTextColor = CreamText,
                    focusedLabelColor = BronzePrimary,
                    unfocusedLabelColor = WarmMutedText
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        if (!state.permissionChecklist.microphoneGranted) {
                            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            VoiceCommandEngine.startWizardCaptureWakePhrase(context) { captured ->
                                phraseDraft = captured
                                viewModel.setVoiceWakePhrase(captured)
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Speak Phrase", color = BronzePrimary)
                }
                Button(
                    onClick = {
                        viewModel.setVoiceWakePhrase(phraseDraft)
                        viewModel.showToast("Wake phrase saved: \"${phraseDraft.trim()}\"")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BronzePrimary, contentColor = EspressoBg),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Phrase")
                }
            }
        }

        // Card 3: Live Wake Phrase Test
        WizardCard(title = "3. Live Wake Phrase Check") {
            val activePhrase = phraseDraft.trim().ifBlank { settings.voiceWakePhrase }
            Text(
                "Tap below and say \"$activePhrase\" so GridLaunch confirms it recognizes your voice clearly:",
                style = MaterialTheme.typography.bodySmall,
                color = WarmMutedText
            )
            Button(
                onClick = {
                    viewModel.setVoiceWakePhrase(activePhrase)
                    if (!state.permissionChecklist.microphoneGranted) {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        VoiceCommandEngine.startWizardWakeTest(context, activePhrase)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (wizardState.wakeTestPassed) GrantedGreen else BronzePrimary,
                    contentColor = EspressoBg
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    if (wizardState.wakeTestPassed) Icons.Rounded.CheckCircle else Icons.Rounded.RecordVoiceOver,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    if (wizardState.wakeTestPassed) "Phrase Verified — Test Again"
                    else if (wizardState.isTestingWake) "Listening for \"$activePhrase\"..."
                    else "Say \"$activePhrase\" Now"
                )
            }
        }

        // Card 4: Activation Mode & Floating Bubble Options
        WizardCard(title = "4. Activation Mode & Response Behavior") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActivationModeCard(
                    title = "Floating Bubble Only",
                    subtitle = "Default · Minimal background overhead",
                    icon = Icons.Rounded.TouchApp,
                    selected = settings.voiceActivationMode != "hands_free",
                    onClick = { viewModel.setVoiceActivationMode("bubble") },
                    modifier = Modifier.weight(1f)
                )
                ActivationModeCard(
                    title = "Hands-Free Voice",
                    subtitle = "Wake phrase service · Pauses when screen off",
                    icon = Icons.Rounded.BatteryChargingFull,
                    selected = settings.voiceActivationMode == "hands_free",
                    onClick = {
                        if (!state.permissionChecklist.microphoneGranted) {
                            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            viewModel.setVoiceActivationMode("hands_free")
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            WizardToggleRow(
                title = "Show Floating Bubble Overlay",
                subtitle = "Draggable espresso-brown bubble over all apps (requires Accessibility)",
                checked = settings.voiceBubbleEnabled,
                onCheckedChange = { viewModel.setVoiceBubbleEnabled(it) }
            )

            WizardToggleRow(
                title = "Speak Voice Replies Aloud",
                subtitle = "Read short confirmations & notifications via Android TextToSpeech",
                checked = settings.voiceSpeakResponses,
                onCheckedChange = { viewModel.setVoiceSpeakResponses(it) }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        if (!state.permissionChecklist.microphoneGranted) {
                            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            VoiceCommandEngine.startListening(context)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Test Command", color = BronzePrimary)
                }
                Button(
                    onClick = {
                        viewModel.markVoiceWizardCompleted()
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BronzePrimary, contentColor = EspressoBg),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Finish Setup")
                }
            }

            if (onOpenLimits != null) {
                OutlinedButton(
                    onClick = onOpenLimits,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp), tint = BronzePrimary)
                    Spacer(Modifier.size(8.dp))
                    Text("Voice AI Limits & Safeguards", color = BronzePrimary)
                }
            }
        }

        // Card 5: Offline Voice Command Cheat Sheet
        WizardCard(title = "Supported Offline Voice Commands") {
            val examples = listOf(
                "Calling & Messaging" to "\"Call Mom\", \"Call Adeola on speaker\", \"Send WhatsApp to John saying hello\", \"Send SMS to Sarah I am outside\", \"Message David on Instagram saying nice photo\"",
                "Multi-Step Chaining" to "\"Open YouTube and search funny cats\", \"Go to the comment section and type nice video\", \"Turn off Wi-Fi and turn on flashlight\"",
                "Apps, Controls & Screen" to "\"Open What'sApp\", \"Flashlight on\", \"Brightness 70\", \"Volume up\", \"Set alarm for 7 30 am\", \"Read my notifications\", \"Tap Send\", \"Scroll down\", \"Go back\""
            )
            examples.forEach { (heading, cmds) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(heading, style = MaterialTheme.typography.labelLarge, color = BronzePrimary)
                    Text(cmds, style = MaterialTheme.typography.bodySmall, color = WarmMutedText)
                }
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun VoiceLimitsSafeguardsScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val settings = state.settings
    val sessionCount by VoiceCommandEngine.sessionCommandCount.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EspressoBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = CreamText)
                }
                Text(
                    "Voice AI Limits & Safeguards",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = CreamText
                )
            }
        }

        // 1. Command & Chain Cap
        WizardCard(title = "Command & Chain Cap") {
            Text(
                "Commands run offline by default with no hidden cloud quotas. Keep Unlimited or set an optional session cap.",
                style = MaterialTheme.typography.bodySmall,
                color = WarmMutedText
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Session Limit: ${if (settings.voiceCommandSessionCap == 0) "Unlimited" else "${settings.voiceCommandSessionCap} commands"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = CreamText
                )
                Text(
                    text = "Used: $sessionCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = BronzePrimary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Unlimited", 25 to "25 / session", 100 to "100 / session").forEach { (cap, label) ->
                    FilterChip(
                        selected = settings.voiceCommandSessionCap == cap,
                        onClick = { viewModel.setVoiceCommandSessionCap(cap) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BronzeDeep,
                            selectedLabelColor = BronzePrimary
                        )
                    )
                }
            }

            Slider(
                value = settings.voiceCommandSessionCap.toFloat(),
                onValueChange = { viewModel.setVoiceCommandSessionCap(it.toInt()) },
                valueRange = 0f..200f,
                colors = SliderDefaults.colors(
                    thumbColor = BronzePrimary,
                    activeTrackColor = BronzePrimary,
                    inactiveTrackColor = EspressoSurface
                )
            )

            if (sessionCount > 0) {
                OutlinedButton(
                    onClick = {
                        VoiceCommandEngine.resetSessionCommandCount()
                        viewModel.showToast("Session command count reset")
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Reset Session Count ($sessionCount)", color = BronzePrimary)
                }
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = "Chained Steps per Command: ${if (settings.voiceChainStepCap == 0) "Unlimited" else "${settings.voiceChainStepCap} steps"}",
                style = MaterialTheme.typography.labelLarge,
                color = CreamText
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Unlimited", 5 to "5 steps", 10 to "10 steps").forEach { (cap, label) ->
                    FilterChip(
                        selected = settings.voiceChainStepCap == cap,
                        onClick = { viewModel.setVoiceChainStepCap(cap) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BronzeDeep,
                            selectedLabelColor = BronzePrimary
                        )
                    )
                }
            }
            Slider(
                value = settings.voiceChainStepCap.toFloat(),
                onValueChange = { viewModel.setVoiceChainStepCap(it.toInt()) },
                valueRange = 0f..20f,
                colors = SliderDefaults.colors(
                    thumbColor = BronzePrimary,
                    activeTrackColor = BronzePrimary,
                    inactiveTrackColor = EspressoSurface
                )
            )
        }

        // 2. Auto-Send Countdown
        WizardCard(title = "Auto-Send Countdown") {
            WizardToggleRow(
                title = "Confirm Before Sending Messages",
                subtitle = "Optional safety check showing Cancel / Send Now before sending SMS or chat replies",
                checked = settings.voiceConfirmBeforeSend,
                onCheckedChange = { enabled ->
                    viewModel.setVoiceConfirmBeforeSend(enabled)
                    if (enabled && settings.voiceAutoSendSeconds == 0) {
                        viewModel.setVoiceAutoSendSeconds(1)
                    } else if (!enabled && settings.voiceAutoSendSeconds > 0) {
                        viewModel.setVoiceAutoSendSeconds(0)
                    }
                }
            )

            val delayLabel = when (settings.voiceAutoSendSeconds) {
                0 -> "Off / Instant"
                else -> "${settings.voiceAutoSendSeconds}s Countdown"
            }
            Text(
                "Send Delay: $delayLabel",
                style = MaterialTheme.typography.labelLarge,
                color = CreamText
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Off / Instant", 1 to "1s Safety", 3 to "3s Delay").forEach { (sec, label) ->
                    FilterChip(
                        selected = settings.voiceAutoSendSeconds == sec,
                        onClick = { viewModel.setVoiceAutoSendSeconds(sec) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BronzeDeep,
                            selectedLabelColor = BronzePrimary
                        )
                    )
                }
            }
            Slider(
                value = settings.voiceAutoSendSeconds.toFloat(),
                onValueChange = { viewModel.setVoiceAutoSendSeconds(it.toInt()) },
                valueRange = 0f..5f,
                steps = 4,
                colors = SliderDefaults.colors(
                    thumbColor = BronzePrimary,
                    activeTrackColor = BronzePrimary,
                    inactiveTrackColor = EspressoSurface
                )
            )
        }

        // 3. Battery Saver Override
        WizardCard(title = "Battery Saver Override") {
            WizardToggleRow(
                title = "Respect Battery Saver",
                subtitle = "Pause continuous hands-free listening and heavy visual effects when Battery Saver is active",
                checked = settings.respectBatterySaver,
                onCheckedChange = { viewModel.setRespectBatterySaver(it) }
            )
            WizardToggleRow(
                title = "Allow On-Demand Voice in Battery Saver",
                subtitle = "Keep manual taps on the floating bubble active even while background wake listening is paused",
                checked = settings.voiceAllowOnDemandInBatterySaver,
                onCheckedChange = { viewModel.setVoiceAllowOnDemandInBatterySaver(it) }
            )
        }

        // 4. Graceful Offline & Rate-Limit Fallbacks
        WizardCard(title = "Offline Engine & Hosted Fallbacks") {
            Text(
                "Native Android SpeechRecognizer, TextToSpeech, and local intent parsing run primary commands offline. If any external AI endpoint hits a rate limit, quota, or offline state, commands fall back automatically to the local engine without blocking you.",
                style = MaterialTheme.typography.bodySmall,
                color = WarmMutedText
            )
            OutlinedButton(
                onClick = {
                    VoiceCommandEngine.testOfflineFallback(context, "turn on flashlight")
                    viewModel.showToast("Tested automatic local fallback")
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Test Offline / Rate-Limit Fallback", color = BronzePrimary)
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun VoiceFeedbackPillBanner(
    uiState: VoiceOverlayUiState,
    modifier: Modifier = Modifier
) {
    if (!uiState.isPillVisible) return
    val shape = RoundedCornerShape(22.dp)
    Surface(
        color = Color(0xF51E1713),
        shape = shape,
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth(0.92f)
            .border(1.5.dp, if (uiState.isListening) GrantedGreen else BronzePrimary, shape)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(if (uiState.isListening) GrantedGreen.copy(alpha = 0.2f) else EspressoSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (uiState.isListening) Icons.Rounded.Mic else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (uiState.isListening) GrantedGreen else BronzePrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        uiState.heardLine,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = CreamText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (uiState.actionLine.isNotBlank()) {
                        Text(
                            uiState.actionLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = BronzePrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (uiState.showSendConfirmation) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    OutlinedButton(
                        onClick = { VoiceCommandEngine.cancelPendingConfirmation() },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel", color = CreamText)
                    }
                    Button(
                        onClick = { VoiceCommandEngine.confirmPendingSendNow() },
                        colors = ButtonDefaults.buttonColors(containerColor = BronzePrimary, contentColor = EspressoBg),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Send Now")
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardCard(
    title: String,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        color = EspressoCard,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, EspressoBorder, shape)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = BronzePrimary
            )
            content()
        }
    }
}

@Composable
private fun ActivationModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) BronzeDeep.copy(alpha = 0.65f) else EspressoSurface, shape)
            .border(1.5.dp, if (selected) BronzePrimary else EspressoBorder, shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            icon,
            contentDescription = title,
            tint = if (selected) BronzePrimary else WarmMutedText,
            modifier = Modifier.size(20.dp)
        )
        Text(
            title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = CreamText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = WarmMutedText
        )
    }
}

@Composable
private fun WizardToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = CreamText)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = WarmMutedText)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = EspressoBg,
                checkedTrackColor = BronzePrimary
            )
        )
    }
}
