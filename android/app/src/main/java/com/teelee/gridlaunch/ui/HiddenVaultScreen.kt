package com.teelee.gridlaunch.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.teelee.gridlaunch.data.AppIndexRepository
import com.teelee.gridlaunch.data.AppRecord
import com.teelee.gridlaunch.os.LauncherPermissionsManager
import com.teelee.gridlaunch.security.KeystoreLockManager
import com.teelee.gridlaunch.theme.LocalGridLaunchTokens
import com.teelee.gridlaunch.viewmodel.LauncherUiState
import com.teelee.gridlaunch.viewmodel.LauncherViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HiddenVaultScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onBack: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val appRepo = viewModel.appIndexRepository

    var enteredPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var showHideAppsPicker by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showForgotPinDialog by remember { mutableStateOf(false) }
    var selectedHiddenApp by remember { mutableStateOf<AppRecord?>(null) }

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
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = tokens.onScrimColor)
                }
                Column {
                    Text(
                        if (state.isVaultUnlocked) "Hidden Apps Vault" else settings.lockGreetingText,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.onScrimColor
                    )
                    if (state.isVaultUnlocked) {
                        Text(
                            "${state.hiddenApps.size} hidden · Tap to open, hold to unhide",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.secondaryTextColor
                        )
                    }
                }
            }

            if (state.isVaultUnlocked) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = { showChangePinDialog = true }) {
                        Icon(
                            Icons.Rounded.Key,
                            contentDescription = "Change PIN",
                            tint = tokens.onScrimColor
                        )
                    }
                    val addShape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .clip(addShape)
                            .background(MaterialTheme.colorScheme.primary, addShape)
                            .clickable { showHideAppsPicker = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "Hide apps",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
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
                    Spacer(Modifier.height(10.dp))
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

                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { showForgotPinDialog = true }) {
                    Text(
                        "Forgot PIN?",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.secondaryTextColor
                    )
                }
            }
        } else {
            Spacer(Modifier.height(10.dp))

            if (state.hiddenApps.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(tokens.cardColor)
                            .border(1.dp, tokens.borderColor, RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Your hidden vault is empty",
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.onScrimColor
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Tap \"Hide apps\" above to pick apps to hide from your Home Screen and App Drawer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.secondaryTextColor,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { showHideAppsPicker = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Select apps to hide")
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(state.settings.columns.coerceIn(3, 5)),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp)
                ) {
                    items(
                        items = state.hiddenApps,
                        key = { it.stableKey },
                        contentType = { "vault_app" }
                    ) { app ->
                        VaultAppTile(
                            app = app,
                            appIndexRepository = appRepo,
                            textColor = tokens.onScrimColor,
                            onClick = { viewModel.launchHiddenApp(app) },
                            onLongClick = { selectedHiddenApp = app },
                            onUnhideClick = { viewModel.setPackageHidden(app.packageName, false) }
                        )
                    }
                }
            }

            Text(
                "Vault gesture: Pinch-out or 2-finger swipe up on Home blank space",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.secondaryTextColor,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
            )
        }
    }

    // Long-press dialog inside Vault
    selectedHiddenApp?.let { app ->
        AlertDialog(
            onDismissRequest = { selectedHiddenApp = null },
            title = { Text(app.label) },
            text = { Text(app.packageName, style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                Button(onClick = {
                    selectedHiddenApp = null
                    viewModel.launchHiddenApp(app)
                }) { Text("Open") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        selectedHiddenApp = null
                        LauncherPermissionsManager.openAppInfo(context, app.packageName)
                    }) { Text("Info") }
                    TextButton(onClick = {
                        selectedHiddenApp = null
                        viewModel.setPackageHidden(app.packageName, false)
                    }) { Text("Unhide") }
                }
            }
        )
    }

    // Multi-app picker inside unlocked Vault
    if (showHideAppsPicker) {
        HideAppsPickerDialog(
            allApps = state.allApps,
            hiddenPackages = state.settings.hiddenPackages,
            appIndexRepository = appRepo,
            onToggleHidden = { pkg, hide -> viewModel.setPackageHidden(pkg, hide) },
            onDismiss = { showHideAppsPicker = false }
        )
    }

    // Forgot PIN recovery dialog: displays saved hint + lets user reset PIN via device lock / fingerprint
    if (showForgotPinDialog) {
        val hasSavedHint = settings.vaultPinHint.isNotBlank()
        AlertDialog(
            onDismissRequest = { showForgotPinDialog = false },
            title = { Text("Forgot Vault PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = tokens.cardColor,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "Your Saved Hint",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                if (hasSavedHint) settings.vaultPinHint else "No hint saved yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.onScrimColor
                            )
                        }
                    }
                    Text(
                        if (settings.vaultPinHashHex.isBlank()) {
                            "Default PIN is 0000. Verify your phone's fingerprint or screen lock below to set a custom PIN and hint."
                        } else {
                            "Still locked out? Verify your phone's fingerprint or screen lock to reset your Vault PIN."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.secondaryTextColor
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showForgotPinDialog = false
                    if (activity != null && KeystoreLockManager.canUseBiometrics(activity)) {
                        KeystoreLockManager.promptBiometric(
                            activity = activity,
                            title = "Verify Device Lock to Reset PIN",
                            onSuccess = {
                                viewModel.unlockVaultViaBiometric()
                                showChangePinDialog = true
                            },
                            onError = { pinError = it }
                        )
                    } else if (settings.vaultPinHashHex.isBlank()) {
                        viewModel.unlockVaultViaBiometric()
                        showChangePinDialog = true
                    } else {
                        pinError = "Enable a phone screen lock to reset PIN via biometrics"
                    }
                }) {
                    Text("Reset via Device Lock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotPinDialog = false }) { Text("Close") }
            }
        )
    }

    // Change PIN with confirmation & recovery hint inside Vault
    if (showChangePinDialog) {
        ChangeVaultPinDialog(
            initialHint = settings.vaultPinHint,
            onConfirmSave = { newPin, confirmPin, hint ->
                if (viewModel.updateVaultPin(newPin, confirmPin, hint)) {
                    showChangePinDialog = false
                }
            },
            onDismiss = { showChangePinDialog = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultAppTile(
    app: AppRecord,
    appIndexRepository: AppIndexRepository,
    textColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onUnhideClick: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    var iconBitmap by remember(app.stableKey) {
        mutableStateOf<ImageBitmap?>(appIndexRepository.getCachedIcon(app))
    }
    if (iconBitmap == null) {
        LaunchedEffect(app.stableKey) {
            iconBitmap = appIndexRepository.loadIconBitmap(app)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(tokens.cardColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            .border(1.dp, tokens.borderColor, RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            val bmp = iconBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = app.label,
                    modifier = Modifier.size(48.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        app.firstLetter,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(tokens.drawerBackgroundColor)
                    .border(1.dp, tokens.borderColor, CircleShape)
                    .clickable(onClick = onUnhideClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Visibility,
                    contentDescription = "Unhide",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            app.label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun HideAppsPickerDialog(
    allApps: List<AppRecord>,
    hiddenPackages: Set<String>,
    appIndexRepository: AppIndexRepository,
    onToggleHidden: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(allApps, query) {
        val q = query.trim()
        if (q.isEmpty()) allApps else allApps.filter { it.label.contains(q, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hide Apps in Vault") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().height(380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.cardColor, RoundedCornerShape(12.dp))
                        .border(1.dp, tokens.borderColor, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text("Filter installed apps...", style = MaterialTheme.typography.bodySmall, color = tokens.secondaryTextColor)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = tokens.onScrimColor),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear",
                            modifier = Modifier.size(16.dp).clickable { query = "" }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items = filtered, key = { it.stableKey }) { app ->
                        val isHidden = app.packageName in hiddenPackages
                        var bmp by remember(app.stableKey) {
                            mutableStateOf<ImageBitmap?>(appIndexRepository.getCachedIcon(app))
                        }
                        if (bmp == null) {
                            LaunchedEffect(app.stableKey) {
                                bmp = appIndexRepository.loadIconBitmap(app)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onToggleHidden(app.packageName, !isHidden) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (bmp != null) {
                                    Image(bitmap = bmp!!, contentDescription = null, modifier = Modifier.size(34.dp))
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(app.firstLetter, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                Text(
                                    app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = if (isHidden) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isHidden) MaterialTheme.colorScheme.primary else tokens.secondaryTextColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun ChangeVaultPinDialog(
    initialHint: String = "",
    onConfirmSave: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinHint by remember(initialHint) { mutableStateOf(initialHint) }
    val mismatch = confirmPin.isNotEmpty() && newPin != confirmPin
    val canSave = newPin.length == 4 && newPin == confirmPin

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Vault PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("New 4-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPin = it },
                    label = { Text("Confirm 4-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    isError = mismatch,
                    supportingText = if (mismatch) {
                        { Text("PINs do not match") }
                    } else null,
                    singleLine = true
                )
                OutlinedTextField(
                    value = pinHint,
                    onValueChange = { if (it.length <= 60) pinHint = it },
                    label = { Text("PIN Hint (for Forgot PIN)") },
                    placeholder = { Text("e.g. Last 4 of old number") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmSave(newPin, confirmPin, pinHint) },
                enabled = canSave
            ) { Text("Save PIN") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
