package com.teelee.gridlaunch.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.teelee.gridlaunch.BuildConfig
import com.teelee.gridlaunch.os.LauncherPermissionsManager
import com.teelee.gridlaunch.os.WallpaperCatalog
import com.teelee.gridlaunch.os.WallpaperTarget
import com.teelee.gridlaunch.theme.LocalGridLaunchTokens
import com.teelee.gridlaunch.theme.ThemeMode
import com.teelee.gridlaunch.viewmodel.ActiveOverlay
import com.teelee.gridlaunch.viewmodel.LauncherUiState
import com.teelee.gridlaunch.viewmodel.LauncherViewModel

private enum class SettingsTab(val label: String) {
    OVERVIEW("Overview"),
    HOME("Home & Icons"),
    VAULT("Drawer & Vault"),
    PANELS("Voice & Panels"),
    SYSTEM("System")
}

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
    val clipboard = LocalClipboardManager.current
    val settings = state.settings

    var activeTab by rememberSaveable { mutableStateOf(SettingsTab.OVERVIEW) }

    var newPinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var pinHintInput by remember(settings.vaultPinHint) { mutableStateOf(settings.vaultPinHint) }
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
    ) {
        // Calm fixed top header + category tabs
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = tokens.onScrimColor)
                    }
                    Text("Launcher Settings", style = MaterialTheme.typography.titleLarge, color = tokens.onScrimColor)
                }
                Text(
                    if (state.ramSnapshot.totalMb > 0) "${state.ramSnapshot.availableMb} MB free" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val pillShape = RoundedCornerShape(14.dp)
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary else tokens.cardColor,
                                pillShape
                            )
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else tokens.borderColor,
                                pillShape
                            )
                            .clickable { activeTab = tab }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else tokens.onScrimColor
                        )
                    }
                }
            }
        }

        // Scrollable category content (focused & uncluttered)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                SettingsTab.OVERVIEW -> {
                    SettingsCard(title = "Speed, RAM & App Freezer") {
                        Text(
                            if (state.ramSnapshot.totalMb > 0) {
                                "Free RAM: ${state.ramSnapshot.availableMb} MB of ${state.ramSnapshot.totalMb} MB (${state.ramSnapshot.usedPercent}% used)"
                            } else {
                                "Freeze unused apps and heavy games to keep your phone snappy."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.secondaryTextColor
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { viewModel.setOverlay(ActiveOverlay.FREEZER) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.AcUnit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("App Freezer (${state.frozenApps.size})")
                            }
                            OutlinedButton(
                                onClick = { viewModel.boostPhoneNow() },
                                enabled = !state.isBoostingRam,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text(if (state.isBoostingRam) "Boosting..." else "Boost RAM")
                            }
                        }

                        SettingsToggleRow(
                            title = "Home Screen Phone Booster",
                            subtitle = "Show quick Boost RAM pill on the Home screen",
                            checked = settings.showHomeBooster,
                            onCheckedChange = { viewModel.setShowHomeBooster(it) }
                        )
                    }

                    SettingsCard(title = "Quick Look & Theme") {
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
                                subtitle = "Match accent palette to your wallpaper",
                                checked = settings.useMaterialYou,
                                onCheckedChange = { viewModel.setMaterialYou(it) }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { onPickWallpaper(WallpaperTarget.BOTH) }, modifier = Modifier.weight(1f)) {
                                Text("Pick Wallpaper")
                            }
                            OutlinedButton(onClick = onRequestDefaultHome, modifier = Modifier.weight(1f)) {
                                Text(if (state.isDefaultLauncher) "Default Active" else "Set as Default")
                            }
                        }
                    }

                    SettingsCard(title = "Visual & Battery Profile") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PerformanceProfileOption(
                                title = "Battery-Light",
                                subtitle = "Fast response · Minimal blur",
                                icon = Icons.Rounded.Bolt,
                                selected = settings.lowEndPerformanceMode,
                                onClick = { viewModel.setPerformanceProfile(lowEnd = true) },
                                modifier = Modifier.weight(1f)
                            )
                            PerformanceProfileOption(
                                title = "Rich Effects",
                                subtitle = "Full glass & smooth motion",
                                icon = Icons.Rounded.Speed,
                                selected = !settings.lowEndPerformanceMode,
                                onClick = { viewModel.setPerformanceProfile(lowEnd = false) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                SettingsTab.HOME -> {
                    ExpandableSettingsCard(
                        title = "Home Screen & Status Bar",
                        summary = "${if (settings.showStackedWidget) "Stacked widget on" else "Minimal clock"} · Badges: ${settings.badgeStyle}",
                        initiallyExpanded = true
                    ) {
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
                        SettingsToggleRow(
                            title = "Home Screen Phone Booster",
                            subtitle = "Show 1-tap RAM Booster pill at top-right of Home",
                            checked = settings.showHomeBooster,
                            onCheckedChange = { viewModel.setShowHomeBooster(it) }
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

                    ExpandableSettingsCard(
                        title = "Icons, Grid & Dock",
                        summary = "${settings.columns}×${settings.rows} grid · ${settings.iconShape} ${settings.iconSizeDp}dp · Dock ${settings.dockOpacity}%",
                        initiallyExpanded = false
                    ) {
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

                        Text("Icon Size: ${settings.iconSizeDp} dp", style = MaterialTheme.typography.bodySmall, color = tokens.onScrimColor)
                        Slider(
                            value = settings.iconSizeDp.toFloat(),
                            onValueChange = { viewModel.setIconAppearance(sizeDp = it.toInt()) },
                            valueRange = 40f..58f
                        )

                        Text("Icon Grid Spacing: ${settings.iconPaddingPx} dp", style = MaterialTheme.typography.bodySmall, color = tokens.onScrimColor)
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

                        Text("Dock & Card Opacity: ${settings.dockOpacity}%", style = MaterialTheme.typography.bodySmall, color = tokens.onScrimColor)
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

                    ExpandableSettingsCard(
                        title = "Wallpapers & Lock Screen",
                        summary = "Preset: ${WallpaperCatalog.find(settings.wallpaperPresetId).title} · Parallax ${if (settings.wallpaperParallax) "On" else "Off"}",
                        initiallyExpanded = false
                    ) {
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
                                    Text(preset.title, style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
                                }
                            }
                        }

                        if (WallpaperCatalog.find(settings.wallpaperPresetId).drawableResId != null) {
                            OutlinedButton(
                                onClick = { viewModel.selectBuiltInWallpaper(settings.wallpaperPresetId, WallpaperTarget.BOTH) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Apply to Phone Home & Lock Screen")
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
                }

                SettingsTab.VAULT -> {
                    ExpandableSettingsCard(
                        title = "App Drawer",
                        summary = "Sort: ${settings.drawerSortMode.uppercase()} · Opacity ${settings.drawerOpacity}%",
                        initiallyExpanded = true
                    ) {
                        Text("Drawer Background Opacity: ${settings.drawerOpacity}%", style = MaterialTheme.typography.bodySmall, color = tokens.onScrimColor)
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

                    ExpandableSettingsCard(
                        title = "Hidden Apps Vault & Forgot PIN Hint",
                        summary = "${state.hiddenApps.size} hidden apps · ${if (settings.vaultPinHint.isNotBlank()) "Hint saved" else "No PIN hint set"}",
                        initiallyExpanded = true
                    ) {
                        Button(
                            onClick = { viewModel.setOverlay(ActiveOverlay.VAULT) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open Hidden Apps Vault (${state.hiddenApps.size})")
                        }

                        Text("Open Vault Gesture", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = pinHintInput,
                                onValueChange = { if (it.length <= 60) pinHintInput = it },
                                label = { Text("PIN Hint (shown on Forgot PIN)") },
                                placeholder = { Text("e.g. Birth year / pet name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { viewModel.updateVaultPinHint(pinHintInput) }
                            ) {
                                Text("Hint")
                            }
                        }

                        Button(
                            onClick = {
                                if (viewModel.updateVaultPin(newPinInput, confirmPinInput, pinHintInput)) {
                                    newPinInput = ""
                                    confirmPinInput = ""
                                }
                            },
                            enabled = canSavePin,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Vault PIN & Hint")
                        }
                    }

                    ExpandableSettingsCard(
                        title = "Vault Lock Appearance",
                        summary = "${settings.lockBgStyle} · ${settings.lockKeypadStyle} keypad · Accent ${settings.lockAccentPreset}",
                        initiallyExpanded = false
                    ) {
                        Text("Background Style", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("scrim" to "Scrim", "solid" to "Solid", "amoled" to "AMOLED").forEach { (id, label) ->
                                FilterChip(
                                    selected = settings.lockBgStyle == id,
                                    onClick = { viewModel.updateLockAppearance(bgStyle = id) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Text("Keypad Style", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("circle" to "Circle", "rounded" to "Rounded", "minimal" to "Minimal").forEach { (id, label) ->
                                FilterChip(
                                    selected = settings.lockKeypadStyle == id,
                                    onClick = { viewModel.updateLockAppearance(keypadStyle = id) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Text("Accent Color", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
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
                    }

                    ExpandableSettingsCard(
                        title = "App & Game Freezer",
                        summary = "${state.frozenApps.size} apps frozen to save RAM",
                        initiallyExpanded = false
                    ) {
                        Button(
                            onClick = { viewModel.setOverlay(ActiveOverlay.FREEZER) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open App & Game Freezer (${state.frozenApps.size})")
                        }
                    }
                }

                SettingsTab.PANELS -> {
                    ExpandableSettingsCard(
                        title = "Split Pull-Down Notification & Control Panels",
                        summary = "Top ${settings.topSwipeZonePercent}% zone · Split ${settings.splitPanelRatio}% / ${100 - settings.splitPanelRatio}%",
                        initiallyExpanded = true
                    ) {
                        Text("Top Swipe Zone Height: ${settings.topSwipeZonePercent}%", style = MaterialTheme.typography.bodyMedium, color = tokens.onScrimColor)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15 to "Top 15%", 25 to "Top 25%", 35 to "Top 35%").forEach { (pct, label) ->
                                FilterChip(
                                    selected = settings.topSwipeZonePercent == pct,
                                    onClick = { viewModel.setTopSwipeZonePercent(pct) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Text("Left / Right Split Ratio: ${settings.splitPanelRatio}%", style = MaterialTheme.typography.bodyMedium, color = tokens.onScrimColor)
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

                    ExpandableSettingsCard(
                        title = "Voice AI & Wake Phrase",
                        summary = "${if (settings.voiceActivationMode == "hands_free") "Hands-Free" else "Bubble Only"} · \"${settings.voiceWakePhrase}\"",
                        initiallyExpanded = false
                    ) {
                        Text(
                            "Checklist: ${state.permissionChecklist.grantedCount}/6 permissions",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.secondaryTextColor
                        )
                        if (state.isPowerSaveActive && settings.respectBatterySaver) {
                            Text(
                                "Battery Saver active — Voice AI paused to save battery",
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
                            subtitle = "Use device speech output when confirming actions",
                            checked = settings.voiceSpeakResponses,
                            onCheckedChange = { viewModel.setVoiceSpeakResponses(it) }
                        )
                        SettingsToggleRow(
                            title = "Confirm Before Sending Messages",
                            subtitle = "Show Cancel / Send Now countdown before sending chats",
                            checked = settings.voiceConfirmBeforeSend,
                            onCheckedChange = { viewModel.setVoiceConfirmBeforeSend(it) }
                        )
                        SettingsToggleRow(
                            title = "Allow On-Demand Voice in Battery Saver",
                            subtitle = "Keep manual bubble taps active when background listening pauses",
                            checked = settings.voiceAllowOnDemandInBatterySaver,
                            onCheckedChange = { viewModel.setVoiceAllowOnDemandInBatterySaver(it) }
                        )

                        val capLabel = if (settings.voiceCommandSessionCap == 0) "Unlimited" else "${settings.voiceCommandSessionCap}/session"
                        val sendLabel = if (settings.voiceAutoSendSeconds > 0) "${settings.voiceAutoSendSeconds}s delay" else if (settings.voiceConfirmBeforeSend) "3s confirm" else "Instant send"
                        Button(
                            onClick = { viewModel.openVoiceLimitsScreen() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Voice AI Limits & Safeguards ($capLabel · $sendLabel)")
                        }

                        OutlinedButton(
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

                    ExpandableSettingsCard(
                        title = "Floating Voice Bubble",
                        summary = "${if (settings.voiceBubbleEnabled) "On" else "Off"} · ${settings.voiceBubbleEdge} edge · ${settings.voiceBubbleOpacity}%",
                        initiallyExpanded = false
                    ) {
                        SettingsToggleRow(
                            title = "Floating Accessibility Bubble",
                            subtitle = "Draggable Voice AI bubble over all apps",
                            checked = settings.voiceBubbleEnabled,
                            onCheckedChange = { viewModel.setVoiceBubbleEnabled(it) }
                        )
                        SettingsToggleRow(
                            title = "Respect Battery Saver",
                            subtitle = "Pause hands-free listening & effects in Battery Saver",
                            checked = settings.respectBatterySaver,
                            onCheckedChange = { viewModel.setRespectBatterySaver(it) }
                        )
                        SettingsToggleRow(
                            title = "Hide Bubble During Battery Saver",
                            subtitle = "Completely hide floating bubble while Battery Saver is active",
                            checked = settings.hideBubbleInBatterySaver,
                            onCheckedChange = { viewModel.setHideBubbleInBatterySaver(it) }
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

                        Text("Bubble Transparency: ${settings.voiceBubbleOpacity}%", style = MaterialTheme.typography.bodySmall, color = tokens.onScrimColor)
                        Slider(
                            value = settings.voiceBubbleOpacity.toFloat(),
                            onValueChange = { viewModel.setVoiceBubbleOpacity(it.toInt()) },
                            valueRange = 15f..100f
                        )

                        Text("Bubble Size: ${settings.voiceBubbleSizeDp} dp", style = MaterialTheme.typography.bodySmall, color = tokens.onScrimColor)
                        Slider(
                            value = settings.voiceBubbleSizeDp.toFloat(),
                            onValueChange = { viewModel.setVoiceBubbleSizeDp(it.toInt()) },
                            valueRange = 24f..64f
                        )

                        SettingsToggleRow(
                            title = "Idle Auto-Fade (3s)",
                            subtitle = "Dim bubble to 15% opacity after 3s idle",
                            checked = settings.voiceBubbleAutoFade,
                            onCheckedChange = { viewModel.setVoiceBubbleAutoFade(it) }
                        )
                    }
                }

                SettingsTab.SYSTEM -> {
                    ExpandableSettingsCard(
                        title = "Performance & Motion",
                        summary = "${if (settings.lowEndPerformanceMode) "Battery-Light" else "Rich Effects"} · Animations: ${settings.animationSpeed}",
                        initiallyExpanded = true
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PerformanceProfileOption(
                                title = "Battery-Light",
                                subtitle = "Zero blur · Rapid response",
                                icon = Icons.Rounded.Bolt,
                                selected = settings.lowEndPerformanceMode,
                                onClick = { viewModel.setPerformanceProfile(lowEnd = true) },
                                modifier = Modifier.weight(1f)
                            )
                            PerformanceProfileOption(
                                title = "Rich Effects",
                                subtitle = "Full glass effects & springs",
                                icon = Icons.Rounded.Speed,
                                selected = !settings.lowEndPerformanceMode,
                                onClick = { viewModel.setPerformanceProfile(lowEnd = false) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            SettingsToggleRow(
                                title = "Realtime Blur / Glass Effects",
                                subtitle = "Android 12+ translucent surfaces (Rich Effects mode)",
                                checked = settings.useRealtimeBlur,
                                onCheckedChange = { viewModel.setRealtimeBlur(it) }
                            )
                        }

                        Text("Animation Speed", style = MaterialTheme.typography.labelMedium, color = tokens.onScrimColor)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("instant" to "Instant", "fast" to "Fast", "normal" to "Normal", "relaxed" to "Smooth").forEach { (id, label) ->
                                FilterChip(
                                    selected = settings.animationSpeed == id,
                                    onClick = { viewModel.setAnimationSpeed(id) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    ExpandableSettingsCard(
                        title = "Backup & Restore Layout",
                        summary = "Export or restore GridLaunch settings JSON locally",
                        initiallyExpanded = false
                    ) {
                        Text(
                            "Export or restore your theme, wallpaper, grid layout, frozen apps, and hidden vault list locally:",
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

                    ExpandableSettingsCard(
                        title = "System Permissions & Disclosures",
                        summary = "${if (state.isDefaultLauncher) "Default Home active" else "Not default Home"} · Strictly opt-in",
                        initiallyExpanded = false
                    ) {
                        Text(
                            "Every sensitive Android permission in GridLaunch is strictly opt-in and runs locally without cloud telemetry:",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.secondaryTextColor
                        )
                        Text(
                            "• AccessibilityService: Floating Voice AI bubble, screen button clicking/scrolling, and optional double-tap lock/screenshot.\n" +
                                "• CALL_PHONE & READ_CONTACTS: Voice dialing and looking up contact numbers/SMS recipients locally.\n" +
                                "• NotificationListenerService: Notification Panel feed, app icon badges, and voice notification readout (with OTP redaction).",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.onScrimColor
                        )
                        OutlinedButton(onClick = onRequestDefaultHome, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (state.isDefaultLauncher) "Default Home App (GridLaunch Active)"
                                else "Set GridLaunch as Default Home App"
                            )
                        }
                        OutlinedButton(onClick = { viewModel.requestNotificationAccessPrompt() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Notification Listener Access")
                        }
                        OutlinedButton(onClick = { LauncherPermissionsManager.openAccessibilitySettings(context) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Accessibility & Voice Bubble Service")
                        }
                    }

                    ExpandableSettingsCard(
                        title = "About & Release Info",
                        summary = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Teelee Interactives",
                        initiallyExpanded = true
                    ) {
                        Text(
                            "GridLaunch v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.onScrimColor
                        )
                        Text(
                            "Published by Teelee Interactives · Local-first, ad-free, zero telemetry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.secondaryTextColor
                        )

                        val sha = BuildConfig.APK_SHA256.trim()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(tokens.drawerBackgroundColor)
                                .border(1.dp, tokens.borderColor, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("APK SHA-256 Checksum", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            if (sha.isNotBlank()) {
                                Text(
                                    sha,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = tokens.onScrimColor
                                )
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(sha))
                                        viewModel.showToast("SHA-256 copied to clipboard")
                                    }
                                ) {
                                    Text("Copy Checksum")
                                }
                            } else {
                                Text(
                                    "Embedded during signed website release builds. Verify against the SHA-256 listed on the download page.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.secondaryTextColor
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    val url = BuildConfig.OFFICIAL_WEBSITE_URL
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }.onFailure {
                                        clipboard.setText(AnnotatedString(url))
                                        viewModel.showToast("No browser found — website link copied")
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Download / Changelog")
                            }
                            OutlinedButton(
                                onClick = { viewModel.setOverlay(ActiveOverlay.ABOUT) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Full About & Privacy")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PerformanceProfileOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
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
private fun ExpandableSettingsCard(
    title: String,
    summary: String,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    var expanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }

    Surface(
        color = tokens.cardColor,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    if (!expanded) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.secondaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = tokens.secondaryTextColor
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    content()
                }
            }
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
