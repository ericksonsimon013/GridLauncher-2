package com.teelee.gridlaunch.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.teelee.gridlaunch.os.LauncherPermissionsManager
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
    onBack: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    val context = LocalContext.current
    val settings = state.settings
    var newPinInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.scrimColor)
            .statusBarsPadding()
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

        // Section 1: Appearance & Low-RAM Performance
        SettingsCard(title = "Theme & Low-RAM Performance") {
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
            } else {
                Text(
                    "Android 10/11 fallback palette active (Material You requires Android 12+).",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.secondaryTextColor
                )
            }

            SettingsToggleRow(
                title = "Low-End / Performance Mode",
                subtitle = "Disable heavy shadows and transitions for Helio P22 / 3 GB RAM",
                checked = settings.lowEndPerformanceMode,
                onCheckedChange = { viewModel.setLowEndPerformanceMode(it) }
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
        }

        // Section 2: Gestures & Split Pull-Down Panels
        SettingsCard(title = "Gestures & Shortcuts") {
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

        // Section 3: Wallpaper & Lock-Screen Customization
        SettingsCard(title = "Wallpaper & Lock Screen") {
            Text(
                "Choose a wallpaper image and target (uses standard WallpaperManager flags):",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.secondaryTextColor
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { onPickWallpaper(WallpaperTarget.HOME) }, modifier = Modifier.weight(1f)) {
                    Text("Home")
                }
                OutlinedButton(onClick = { onPickWallpaper(WallpaperTarget.LOCK) }, modifier = Modifier.weight(1f)) {
                    Text("Lock")
                }
                Button(onClick = { onPickWallpaper(WallpaperTarget.BOTH) }, modifier = Modifier.weight(1f)) {
                    Text("Both")
                }
            }

            OutlinedButton(
                onClick = { LauncherPermissionsManager.openSystemLockScreenSettings(context) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Android System Lock Screen Settings")
            }
        }

        // Section 4: Custom Internal Vault PIN Styling
        SettingsCard(title = "Hidden Apps Vault & PIN Style") {
            Button(
                onClick = { viewModel.setOverlay(ActiveOverlay.VAULT) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open Hidden Apps Vault (${state.hiddenApps.size})")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("scrim" to "Scrim", "solid" to "Solid", "amoled" to "AMOLED").forEach { (id, label) ->
                    FilterChip(
                        selected = settings.lockBgStyle == id,
                        onClick = { viewModel.updateLockAppearance(bgStyle = id) },
                        label = { Text(label) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("circle" to "Circle", "rounded" to "Rounded", "minimal" to "Minimal").forEach { (id, label) ->
                    FilterChip(
                        selected = settings.lockKeypadStyle == id,
                        onClick = { viewModel.updateLockAppearance(keypadStyle = id) },
                        label = { Text(label) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("auto" to "Auto", "emerald" to "Emerald", "amber" to "Amber", "crimson" to "Crimson").forEach { (id, label) ->
                    FilterChip(
                        selected = settings.lockAccentPreset == id,
                        onClick = { viewModel.updateLockAppearance(accentPreset = id) },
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = newPinInput,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPinInput = it },
                    label = { Text("New 4-digit PIN") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        viewModel.updateVaultPin(newPinInput)
                        newPinInput = ""
                    },
                    enabled = newPinInput.length == 4
                ) {
                    Text("Save")
                }
            }
        }

        // Section 5: System Integration & About
        SettingsCard(title = "System Permissions & About") {
            OutlinedButton(
                onClick = { LauncherPermissionsManager.openDefaultHomeSettings(context) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Set GridLaunch as Default Home App")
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
