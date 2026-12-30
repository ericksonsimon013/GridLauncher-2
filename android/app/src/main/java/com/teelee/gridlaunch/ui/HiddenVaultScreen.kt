package com.teelee.gridlaunch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.teelee.gridlaunch.security.KeystoreLockManager
import com.teelee.gridlaunch.theme.LocalGridLaunchTokens
import com.teelee.gridlaunch.viewmodel.LauncherUiState
import com.teelee.gridlaunch.viewmodel.LauncherViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HiddenVaultScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onBack: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    val activity = LocalContext.current as? FragmentActivity
    var enteredPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    val settings = state.settings
    val accent = when (settings.lockAccentPreset) {
        "emerald" -> Color(0xFF34D399)
        "crimson" -> Color(0xFFF87171)
        "amber" -> Color(0xFFFBBF24)
        else -> MaterialTheme.colorScheme.primary
    }
    val bgColor = when (settings.lockBgStyle) {
        "amoled" -> Color.Black
        "solid" -> tokens.cardColor
        else -> tokens.scrimColor
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = tokens.onScrimColor)
            }
            Text(
                if (state.isVaultUnlocked) "Hidden Apps Vault" else settings.lockGreetingText,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.onScrimColor
            )
            Spacer(Modifier.size(48.dp))
        }

        if (!state.isVaultUnlocked) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (settings.lockShowClock) {
                    val timeText = remember {
                        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    }
                    Text(
                        timeText,
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Light),
                        color = tokens.onScrimColor
                    )
                    Spacer(Modifier.height(6.dp))
                }

                Text(
                    if (settings.vaultPinHashHex.isBlank()) "Default PIN: 0000 (change in Settings)" else "Enter Vault PIN",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.secondaryTextColor
                )

                Spacer(Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(4) { idx ->
                        val filled = idx < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (filled) accent else tokens.borderColor)
                        )
                    }
                }

                if (pinError != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(pinError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Spacer(Modifier.height(24.dp))

                val keyShape = when (settings.lockKeypadStyle) {
                    "rounded" -> RoundedCornerShape(16.dp)
                    "minimal" -> RoundedCornerShape(8.dp)
                    else -> CircleShape
                }

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("BIO", "0", "DEL")
                )

                rows.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(vertical = 6.dp)
                    ) {
                        row.forEach { key ->
                            Surface(
                                color = if (key == "BIO" && settings.lockBiometricLayout == "bottom") Color.Transparent else tokens.cardColor,
                                shape = keyShape,
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(keyShape)
                                    .clickable {
                                        pinError = null
                                        when (key) {
                                            "DEL" -> if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                                            "BIO" -> {
                                                if (activity != null && KeystoreLockManager.canUseBiometrics(activity)) {
                                                    KeystoreLockManager.promptBiometric(
                                                        activity = activity,
                                                        title = "Unlock ${settings.lockGreetingText}",
                                                        onSuccess = { viewModel.unlockVaultViaBiometric() },
                                                        onError = { pinError = it }
                                                    )
                                                } else {
                                                    pinError = "Biometrics unavailable on this device"
                                                }
                                            }
                                            else -> {
                                                if (enteredPin.length < 4) {
                                                    enteredPin += key
                                                    if (enteredPin.length == 4) {
                                                        if (!viewModel.verifyVaultPin(enteredPin)) {
                                                            pinError = "Incorrect PIN"
                                                            enteredPin = ""
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when (key) {
                                        "DEL" -> Icon(Icons.Rounded.Backspace, contentDescription = "Delete", tint = tokens.onScrimColor)
                                        "BIO" -> Icon(Icons.Rounded.Fingerprint, contentDescription = "Biometric", tint = accent)
                                        else -> Text(key, style = MaterialTheme.typography.titleLarge, color = tokens.onScrimColor)
                                    }
                                }
                            }
                        }
                    }
                }

                if (settings.lockBiometricLayout == "bottom") {
                    Spacer(Modifier.height(14.dp))
                    TextButton(onClick = {
                        if (activity != null && KeystoreLockManager.canUseBiometrics(activity)) {
                            KeystoreLockManager.promptBiometric(
                                activity = activity,
                                title = "Unlock ${settings.lockGreetingText}",
                                onSuccess = { viewModel.unlockVaultViaBiometric() },
                                onError = { pinError = it }
                            )
                        }
                    }) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = accent)
                        Text(" Use Fingerprint / Device Lock", color = accent)
                    }
                }
            }
        } else {
            if (state.hiddenApps.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "No hidden apps yet. Long-press any app in the App Drawer to hide it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.secondaryTextColor
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    items(items = state.hiddenApps, key = { it.stableKey }) { app ->
                        Surface(
                            color = tokens.cardColor,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.launchHiddenApp(app) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.titleSmall, color = tokens.onScrimColor)
                                    Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = tokens.secondaryTextColor)
                                }
                                Button(onClick = { viewModel.toggleHiddenApp(app.packageName) }) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Unhide")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
