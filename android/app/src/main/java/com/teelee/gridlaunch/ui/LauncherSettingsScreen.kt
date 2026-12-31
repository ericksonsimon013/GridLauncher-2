package com.teelee.gridlaunch.ui

import android.Manifest
import android.os.Build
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.teelee.gridlaunch.os.LauncherPermissionsManager
import com.teelee.gridlaunch.os.WallpaperCatalog
import com.teelee.gridlaunch.os.WallpaperTarget
import com.teelee.gridlaunch.theme.LocalGridLaunchTokens
import com.teelee.gridlaunch.theme.ThemeMode
import com.teelee.gridlaunch.viewmodel.ActiveOverlay
import com.teelee.gridlaunch.viewmodel.LauncherUiState
import com.teelee.gridlaunch.viewmodel.LauncherViewModel

@Composable
fun LauncherSettingsScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onPickWallpaper: (WallpaperTarget) -> Unit,
    onRequestDefaultHome: () -> Unit,
    onBack: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    val context = LocalContext.current
    val settings = state.settings

    var newPinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var wakePhraseInput by remember(settings.voiceWakePhrase) { mutableStateOf(settings.voiceWakePhrase) }
    var lockGreetingInput by remember(settings.lockGreetingText) { mutableStateOf(settings.lockGreetingText) }
    val pinMismatch = confirmPinInput.isNotEmpty() && newPinInput != confirmPinInput
    val canSavePin = newPinInput.length == 4 && newPinInput == confirmPinInput

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(viewModel.exportBackupJson().toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                viewModel.showToast("Backup JSON exported")
            }.onFailure {
                viewModel.showToast("Could not export backup")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) viewModel.importBackupJson(text)
            }.onFailure {
                viewModel.showToast("Could not read backup file")
            }
        }
    }

    val micForHandsFreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.syncSystemStates()
        if (granted) {
            viewModel.setVoiceActivationMode("hands_free")
        } else {
            viewModel.showToast("Microphone permission required for Hands-Free mode")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.scrimColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = tokens.onScrimColor)
            }
            Text("Launcher Settings", style = MaterialTheme.typography.titleLarge, color = tokens.onScrimColor)
        }

        // Section 1: Device Performance & Motion
        SettingsCard(title = "Performance & Motion") {
            Text(
                "Tune GridLaunch for your phone's CPU & RAM:",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.secondaryTextColor
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PerformanceProfileOption(
                    title = "Low-End Device",
                    subtitle = "Nokia 2.4 / 3 GB RAM · Zero blur, fast jumps",
                    icon = Icons.Rounded.Bolt,
                    selected = settings.lowEndPerformanceMode,
                    onClick = { viewModel.setPerformanceProfile(lowEnd = true) },
                    modifier = Modifier.weight(1f)
                )
                PerformanceProfileOption(
                    title = "High-End Device",
                    subtitle = "Full glass effects, smooth spring motion",
                    icon = Icons.Rounded.Speed,
                    selected = !settings.lowEndPerformanceMode,
                    onClick = { viewModel.setPerformanceProfile(lowEnd = false) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SettingsToggleRow(
                    title = "Realtime Blur / Glass Effects",
                    subtitle = "Android 12+ translucent surfaces (recommended for High-End only)",
                    checked = settings.useRealtimeBlur,
                    onCheckedChange = { viewModel.setRealtimeBlur(it) }
                )
            }

            Text("Animation Speed", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "instant" to "Instant",
                    "fast" to "Fast",
                    "normal" to "Normal",
                    "relaxed" to "Smooth"
                ).forEach { (id, label) ->
                    FilterChip(
                        selected = settings.animationSpeed == id,
                        onClick = { viewModel.setAnimationSpeed(id) },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Section 1b: Voice AI & Screen Automation
        SettingsCard(title = "Voice AI & Screen Automation") {
            Text(
                "Checklist: ${state.permissionChecklist.grantedCount}/6 permissions · Wake phrase: \"${settings.voiceWakePhrase}\"",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.secondaryTextColor
            )
            if (state.isPowerSaveActive && settings.respectBatterySaver) {
                Text(
                    "Battery Saver active — Voice AI & heavy effects paused (auto-restores when Battery Saver turns OFF)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text("Activation Mode", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.voiceActivationMode != "hands_free",
                    onClick = { viewModel.setVoiceActivationMode("bubble") },
                    label = { Text("Floating Bubble Only") }
                )
                FilterChip(
                    selected = settings.voiceActivationMode == "hands_free",
                    onClick = {
                        if (LauncherPermissionsManager.hasRecordAudioPermission(context)) {
                            viewModel.setVoiceActivationMode("hands_free")
                        } else {
                            micForHandsFreeLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    label = { Text("Hands-Free Voice") }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = wakePhraseInput,
                    onValueChange = { wakePhraseInput = it },
                    label = { Text("Custom Wake Phrase") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        viewModel.setVoiceWakePhrase(wakePhraseInput)
                        viewModel.showToast("Wake phrase saved")
                    },
                    enabled = wakePhraseInput.isNotBlank()
                ) {
                    Text("Save")
                }
            }

            SettingsToggleRow(
                title = "Speak Voice Replies Aloud",
                subtitle = "Use device speech output when confirming actions or reading notifications",
                checked = settings.voiceSpeakResponses,
                onCheckedChange = { viewModel.setVoiceSpeakResponses(it) }
            )

            SettingsToggleRow(
                title = "Respect Battery Saver",
                subtitle = "Pause hands-free listening, bubble idle fade & blur when Battery Saver turns ON",
                checked = settings.respectBatterySaver,
                onCheckedChange = { viewModel.setRespectBatterySaver(it) }
            )

            SettingsToggleRow(
                title = "Hide Bubble During Battery Saver",
                subtitle = "Completely hide floating bubble while Battery Saver is active",
                checked = settings.hideBubbleInBatterySaver,
                onCheckedChange = { viewModel.setHideBubbleInBatterySaver(it) }
            )

            SettingsToggleRow(
                title = "Confirm Before Sending Messages",
                subtitle = "Show a 3s Cancel / Send Now pill before pressing Send in chats",
                checked = settings.voiceConfirmBeforeSend,
                onCheckedChange = { viewModel.setVoiceConfirmBeforeSend(it) }
            )

            Text("Bubble Appearance", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)

            SettingsToggleRow(
                title = "Floating Accessibility Bubble",
                subtitle = "Draggable espresso-brown Voice AI bubble over all apps",
                checked = settings.voiceBubbleEnabled,
                onCheckedChange = { viewModel.setVoiceBubbleEnabled(it) }
            )

            Text("Bubble Resting Edge", style = MaterialTheme.typography.bodySmall, color = tokens.onScrimColor)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("left" to "Left Edge", "right" to "Right Edge").forEach { (id, label) ->
                    FilterChip(
                        selected = settings.voiceBubbleEdge == id,
                        onClick = { viewModel.setVoiceBubbleEdge(id) },
                        label = { Text(label) }
                    )
                }
            }

            Text(
                "Bubble Transparency: ${settings.voiceBubbleOpacity}%",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.onScrimColor
            )
            Slider(
                value = settings.voiceBubbleOpacity.toFloat(),
                onValueChange = { viewModel.setVoiceBubbleOpacity(it.toInt()) },
                valueRange = 15f..100f
            )

            Text(
                "Bubble Size: ${settings.voiceBubbleSizeDp} dp (comfortable 48 dp touch zone)",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.onScrimColor
            )
            Slider(
                value = settings.voiceBubbleSizeDp.toFloat(),
                onValueChange = { viewModel.setVoiceBubbleSizeDp(it.toInt()) },
                valueRange = 24f..64f
            )

            SettingsToggleRow(
                title = "Idle Auto-Fade (3s)",
                subtitle = "Dim bubble to 15% opacity after 3s idle so it stays out of the way",
                checked = settings.voiceBubbleAutoFade,
                onCheckedChange = { viewModel.setVoiceBubbleAutoFade(it) }
            )

            Button(
                onClick = { viewModel.openVoiceSetupWizard() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Set Up My Voice Wizard")
            }

            OutlinedButton(
                onClick = { viewModel.openVoiceOnboardingChecklist() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Permission Setup Checklist (${state.permissionChecklist.grantedCount}/6)")
            }
        }

        // Section 2: Theme, Status Bar & Home Screen
        SettingsCard(title = "Theme, Status Bar & Home Screen") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SettingsToggleRow(
                    title = "Material You Dynamic Color",
                    subtitle = "Sync accent palette with system wallpaper (Android 12+)",
                    checked = settings.useMaterialYou,
                    onCheckedChange = { viewModel.setMaterialYou(it) }
                )
            }

            SettingsToggleRow(
                title = "Show System Status Bar",
                subtitle = "Display battery, time, and signal bar at the top edge",
                checked = settings.showStatusBar,
                onCheckedChange = { viewModel.setShowStatusBar(it) }
            )

            if (settings.showStatusBar) {
                SettingsToggleRow(
                    title = "Dark Status Bar Icons",
                    subtitle = "Use dark status bar icons for light wallpapers",
                    checked = settings.forceDarkStatusIcons,
                    onCheckedChange = { viewModel.setForceDarkStatusIcons(it) }
                )
            }

            SettingsToggleRow(
                title = "Show Stacked Home Widget",
                subtitle = "Interactive 3-layer At-a-Glance, Device & Vault card on Home",
                checked = settings.showStackedWidget,
                onCheckedChange = {
                    if (it != settings.showStackedWidget) viewModel.toggleStackedWidget()
                }
            )

            Text("Home Search Pill Action", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("search" to "Drawer Search", "voice" to "Voice AI").forEach { (id, label) ->
                    FilterChip(
                        selected = settings.homeButtonAction == id,
                        onClick = { viewModel.setHomeButtonAction(id) },
                        label = { Text(label) }
                    )
                }
            }

            Text("Notification Badges", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("numeric" to "Numeric", "dot" to "Dot", "off" to "Off").forEach { (id, label) ->
                    FilterChip(
                        selected = settings.badgeStyle == id,
                        onClick = { viewModel.setBadgeStyle(id) },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Section 2b: Icons, Dock & Home Grid
        SettingsCard(title = "Icons, Dock & Home Grid") {
            Text("Icon Shape", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("rounded" to "Rounded", "circle" to "Circle", "squircle" to "Squircle").forEach { (id, label) ->
                    FilterChip(
                        selected = settings.iconShape == id,
                        onClick = { viewModel.setIconAppearance(shape = id) },
                        label = { Text(label) }
                    )
                }
            }

            Text(
                "Icon Size: ${settings.iconSizeDp} dp",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.onScrimColor
            )
            Slider(
                value = settings.iconSizeDp.toFloat(),
                onValueChange = { viewModel.setIconAppearance(sizeDp = it.toInt()) },
                valueRange = 40f..58f
            )

            Text(
                "Icon Grid Spacing: ${settings.iconPaddingPx} dp",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.onScrimColor
            )
            Slider(
                value = settings.iconPaddingPx.toFloat(),
                onValueChange = { viewModel.setIconPaddingPx(it.toInt()) },
                valueRange = 2f..20f
            )

            SettingsToggleRow(
                title = "Show App Labels",
                subtitle = "Display app names underneath icons",
                checked = settings.showAppLabels,
                onCheckedChange = { viewModel.setIconAppearance(showLabels = it) }
            )

            SettingsToggleRow(
                title = "Show Bottom Dock",
                subtitle = "Display 4-slot smart dock above gesture bar",
                checked = settings.dockVisible,
                onCheckedChange = { viewModel.setDockVisible(it) }
            )

            Text(
                "Dock & Card Opacity: ${settings.dockOpacity}%",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.onScrimColor
            )
            Slider(
                value = settings.dockOpacity.toFloat(),
                onValueChange = { viewModel.setDockOpacity(it.toInt()) },
                valueRange = 20f..100f
            )

            SettingsToggleRow(
                title = "Lock Home Layout",
                subtitle = "Prevent accidental icon moves",
                checked = settings.lockLayout,
                onCheckedChange = { viewModel.setLockLayout(it) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Grid Columns: ${settings.columns}", style = MaterialTheme.typography.bodyMedium, color = tokens.onScrimColor)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.setGridDimensions(settings.columns - 1, settings.rows) }) { Text("-") }
                    OutlinedButton(onClick = { viewModel.setGridDimensions(settings.columns + 1, settings.rows) }) { Text("+") }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Grid Rows: ${settings.rows}", style = MaterialTheme.typography.bodyMedium, color = tokens.onScrimColor)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.setGridDimensions(settings.columns, settings.rows - 1) }) { Text("-") }
                    OutlinedButton(onClick = { viewModel.setGridDimensions(settings.columns, settings.rows + 1) }) { Text("+") }
                }
            }
        }

        // Section 2c: App Drawer Customization
        SettingsCard(title = "App Drawer") {
            Text(
                "Drawer Background Opacity: ${settings.drawerOpacity}%",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.onScrimColor
            )
            Slider(
                value = settings.drawerOpacity.toFloat(),
                onValueChange = { viewModel.setDrawerOpacity(it.toInt()) },
                valueRange = 55f..100f
            )

            Text("Default Sort Order", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("az" to "A-Z", "recent" to "Recent", "usage" to "Usage").forEach { (id, label) ->
                    FilterChip(
                        selected = settings.drawerSortMode == id,
                        onClick = { viewModel.setDrawerSortMode(id) },
                        label = { Text(label) }
                    )
                }
            }

            SettingsToggleRow(
                title = "Group Installed & System Apps",
                subtitle = "Separate downloaded apps from system tools inside the App Drawer",
                checked = settings.drawerShowCategories,
                onCheckedChange = {
                    if (it != settings.drawerShowCategories) viewModel.toggleDrawerCategories()
                }
            )
        }

        // Section 3: Built-in Wallpapers & Gallery Setter
        SettingsCard(title = "Wallpapers & Lock Screen") {
            Text(
                "Choose a built-in GridLaunch wallpaper or use your phone's system wallpaper:",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.secondaryTextColor
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WallpaperCatalog.PRESETS.forEach { preset ->
                    val selected = settings.wallpaperPresetId == preset.id
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .clip(shape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                else tokens.drawerBackgroundColor,
                                shape
                            )
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else tokens.borderColor,
                                shape
                            )
                            .clickable { viewModel.selectBuiltInWallpaper(preset.id) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(preset.swatchColor)
                        )
                        Text(
                            preset.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.onScrimColor
                        )
                    }
                }
            }

            if (WallpaperCatalog.find(settings.wallpaperPresetId).drawableResId != null) {
                OutlinedButton(
                    onClick = { viewModel.selectBuiltInWallpaper(settings.wallpaperPresetId, WallpaperTarget.BOTH) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Set Current Wallpaper on Phone Home & Lock Screen")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { onPickWallpaper(WallpaperTarget.HOME) }, modifier = Modifier.weight(1f)) {
                    Text("Pick Home")
                }
                OutlinedButton(onClick = { onPickWallpaper(WallpaperTarget.LOCK) }, modifier = Modifier.weight(1f)) {
                    Text("Pick Lock")
                }
                Button(onClick = { onPickWallpaper(WallpaperTarget.BOTH) }, modifier = Modifier.weight(1f)) {
                    Text("Pick Both")
                }
            }

            SettingsToggleRow(
                title = "Wallpaper Parallax Shift",
                subtitle = "Subtle wallpaper motion when swiping between Home pages",
                checked = settings.wallpaperParallax,
                onCheckedChange = { viewModel.setWallpaperParallax(it) }
            )

            OutlinedButton(
                onClick = { LauncherPermissionsManager.openSystemLockScreenSettings(context) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Android System Lock Screen Settings")
            }
        }

        // Section 4: Gestures & Hide-Apps Vault Gesture
        SettingsCard(title = "Gestures & Split Pull-Down Panels") {
            Text(
                "Hide Apps / Open Vault Gesture",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.onScrimColor
            )
            Text(
                "Perform this 2-finger gesture on Home blank space to open Hidden Apps Vault:",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.secondaryTextColor
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "pinch_or_two_finger" to "Pinch Out + 2-Finger Up",
                    "pinch_out" to "Pinch Out Only",
                    "two_finger_up" to "2-Finger Swipe Up",
                    "off" to "Off"
                ).forEach { (id, label) ->
                    FilterChip(
                        selected = settings.vaultGestureMode == id,
                        onClick = { viewModel.setVaultGestureMode(id) },
                        label = { Text(label) }
                    )
                }
            }

            Text(
                "Top Swipe Zone Height: ${settings.topSwipeZonePercent}%",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.onScrimColor
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15 to "Top 15%", 25 to "Top 25%", 35 to "Top 35%").forEach { (pct, label) ->
                    FilterChip(
                        selected = settings.topSwipeZonePercent == pct,
                        onClick = { viewModel.setTopSwipeZonePercent(pct) },
                        label = { Text(label) }
                    )
                }
            }

            Text(
                "Left / Right Split Ratio: ${settings.splitPanelRatio}%",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.onScrimColor
            )
            Slider(
                value = settings.splitPanelRatio.toFloat(),
                onValueChange = { viewModel.setSplitPanelRatio(it.toInt()) },
                valueRange = 25f..75f
            )

            SettingsToggleRow(
                title = "Fallback to System Shade",
                subtitle = "Pull down native Android shade instead of split panels",
                checked = settings.fallbackToSystemShade,
                onCheckedChange = { viewModel.setFallbackToSystemShade(it) }
            )

            Button(
                onClick = {
                    viewModel.setOverlay(ActiveOverlay.NONE)
                    viewModel.setActivePanel(SplitPanelTarget.CONTROLS)
                    viewModel.setEditingControlPanel(true)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Edit Control Panel Tiles")
            }
        }

        // Section 5: Hidden Apps Vault & Confirmed PIN Update
        SettingsCard(title = "Hidden Apps Vault & PIN") {
            Button(
                onClick = { viewModel.setOverlay(ActiveOverlay.VAULT) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open Hidden Apps Vault (${state.hiddenApps.size})")
            }

            Text("Vault Background Style", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("scrim" to "Scrim", "solid" to "Solid", "amoled" to "AMOLED").forEach { (id, label) ->
                    FilterChip(
                        selected = settings.lockBgStyle == id,
                        onClick = { viewModel.updateLockAppearance(bgStyle = id) },
                        label = { Text(label) }
                    )
                }
            }

            Text("Vault Keypad Style", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("circle" to "Circle", "rounded" to "Rounded", "minimal" to "Minimal").forEach { (id, label) ->
                    FilterChip(
                        selected = settings.lockKeypadStyle == id,
                        onClick = { viewModel.updateLockAppearance(keypadStyle = id) },
                        label = { Text(label) }
                    )
                }
            }

            Text("Vault Accent Color", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("auto" to "Auto", "emerald" to "Emerald", "amber" to "Amber", "crimson" to "Crimson").forEach { (id, label) ->
                    FilterChip(
                        selected = settings.lockAccentPreset == id,
                        onClick = { viewModel.updateLockAppearance(accentPreset = id) },
                        label = { Text(label) }
                    )
                }
            }

            Text("Fingerprint Button Placement", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("inline" to "Keypad Slot", "bottom" to "Bottom Bar").forEach { (id, label) ->
                    FilterChip(
                        selected = settings.lockBiometricLayout == id,
                        onClick = { viewModel.updateLockAppearance(biometricLayout = id) },
                        label = { Text(label) }
                    )
                }
            }

            SettingsToggleRow(
                title = "Show Clock on Vault Screen",
                subtitle = "Display minimalist header clock above PIN dots",
                checked = settings.lockShowClock,
                onCheckedChange = { viewModel.updateLockAppearance(showClock = it) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = lockGreetingInput,
                    onValueChange = { lockGreetingInput = it },
                    label = { Text("Vault Lock Greeting") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val cleaned = lockGreetingInput.trim().ifBlank { "Private Vault" }
                        lockGreetingInput = cleaned
                        viewModel.updateLockAppearance(greetingText = cleaned)
                        viewModel.showToast("Vault greeting updated")
                    }
                ) {
                    Text("Save")
                }
            }

            OutlinedTextField(
                value = newPinInput,
                onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPinInput = it },
                label = { Text("New 4-digit PIN") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = confirmPinInput,
                onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPinInput = it },
                label = { Text("Confirm 4-digit PIN") },
                visualTransformation = PasswordVisualTransformation(),
                isError = pinMismatch,
                supportingText = when {
                    pinMismatch -> { { Text("PINs do not match") } }
                    canSavePin -> { { Text("PINs match") } }
                    else -> null
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    if (viewModel.updateVaultPin(newPinInput, confirmPinInput)) {
                        newPinInput = ""
                        confirmPinInput = ""
                    }
                },
                enabled = canSavePin,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Vault PIN")
            }
        }

        // Section 6: Local Backup & Restore JSON
        SettingsCard(title = "Backup & Restore Layout") {
            Text(
                "Export or restore your GridLaunch theme, wallpaper, grid layout, folders, and hidden vault list locally:",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.secondaryTextColor
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { exportBackupLauncher.launch("gridlaunch-backup.json") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Export JSON")
                }
                Button(
                    onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Restore JSON")
                }
            }
        }

        // Section 7: System Integration & About
        SettingsCard(title = "System Permissions & About") {
            OutlinedButton(
                onClick = onRequestDefaultHome,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (state.isDefaultLauncher) "Default Home App (GridLaunch Active)"
                    else "Set GridLaunch as Default Home App"
                )
            }
            OutlinedButton(
                onClick = { viewModel.requestNotificationAccessPrompt() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Notification Listener Access")
            }
            OutlinedButton(
                onClick = { LauncherPermissionsManager.openAccessibilitySettings(context) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Accessibility Double-Tap Lock Service")
            }
            OutlinedButton(
                onClick = { viewModel.setOverlay(ActiveOverlay.ABOUT) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("About GridLaunch · Teelee Interactives")
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PerformanceProfileOption(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGridLaunchTokens.current
    val shape = RoundedCornerShape(16.dp)
    val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else tokens.drawerBackgroundColor
    val border = if (selected) MaterialTheme.colorScheme.primary else tokens.borderColor

    Column(
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .border(1.5.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            icon,
            contentDescription = title,
            tint = if (selected) MaterialTheme.colorScheme.primary else tokens.secondaryTextColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = tokens.onScrimColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = tokens.secondaryTextColor
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    Surface(
        color = tokens.cardColor,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = tokens.onScrimColor)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.secondaryTextColor)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
