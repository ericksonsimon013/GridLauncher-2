package com.teelee.gridlaunch.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.teelee.gridlaunch.data.AppIndexRepository
import com.teelee.gridlaunch.data.AppRecord
import com.teelee.gridlaunch.theme.LocalGridLaunchTokens
import com.teelee.gridlaunch.viewmodel.LauncherUiState
import com.teelee.gridlaunch.viewmodel.LauncherViewModel

@Composable
fun AppFreezerScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onBack: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    val appRepo = viewModel.appIndexRepository
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.refreshRamSnapshot()
    }

    val frozenSet = state.settings.frozenPackages
    val candidateApps = remember(state.nonHiddenApps, query) {
        val q = query.trim()
        state.nonHiddenApps
            .filter {
                it.packageName != "com.teelee.gridlaunch" &&
                    (q.isEmpty() || it.label.contains(q, ignoreCase = true))
            }
            .sortedWith(compareBy<AppRecord> { it.isSystemApp }.thenBy { it.label.lowercase() })
    }

    val frozenList = remember(candidateApps, frozenSet) {
        candidateApps.filter { it.packageName in frozenSet }
    }
    val activeList = remember(candidateApps, frozenSet) {
        candidateApps.filter { it.packageName !in frozenSet }
    }

    val ram = state.ramSnapshot
    val ramProgress = (ram.usedPercent / 100f).coerceIn(0.05f, 0.99f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.scrimColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = tokens.onScrimColor
                    )
                }
                Column {
                    Text(
                        "App & Game Freezer",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.onScrimColor
                    )
                    Text(
                        "${state.frozenApps.size} frozen · Stops background RAM",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.secondaryTextColor
                    )
                }
            }

            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Rounded.AcUnit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        "${ram.availableMb} MB free",
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.onScrimColor
                    )
                }
            }
        }

        // RAM Booster & Freezer Summary Card
        Surface(
            color = tokens.cardColor,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (ram.totalMb > 0) "Memory Usage · ${ram.usedPercent}% (${ram.availableMb}/${ram.totalMb} MB free)"
                        else "Memory Booster",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.onScrimColor
                    )
                    state.boostStatusBanner?.let { banner ->
                        Text(
                            banner,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { ramProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                )

                Text(
                    "Freeze apps or heavy games you are not using. Frozen apps stop running in the background and auto-unfreeze whenever you launch them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.secondaryTextColor
                )

                Button(
                    onClick = { viewModel.freezeAllSelectedOrBoost() },
                    enabled = !state.isBoostingRam,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Rounded.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        when {
                            state.isBoostingRam -> "Freeing RAM..."
                            state.frozenApps.isNotEmpty() -> "Freeze All & Free RAM (${state.frozenApps.size})"
                            else -> "Boost Phone RAM Now"
                        }
                    )
                }
            }
        }

        // Filter Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.cardColor, RoundedCornerShape(14.dp))
                .border(1.dp, tokens.borderColor, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        "Search apps or games to freeze...",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.secondaryTextColor
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.onScrimColor),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = tokens.secondaryTextColor,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { query = "" }
                )
            }
        }

        // Frozen & Active Apps List
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            if (frozenList.isNotEmpty()) {
                item(key = "hdr_frozen") {
                    Text(
                        "Frozen (${frozenList.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
                items(items = frozenList, key = { "frz_${it.stableKey}" }) { app ->
                    FreezerAppRow(
                        app = app,
                        isFrozen = true,
                        appIndexRepository = appRepo,
                        onToggleFreeze = { viewModel.toggleFreezeApp(app.packageName) },
                        onDeepFreeze = { viewModel.deepFreezeApp(app.packageName) }
                    )
                }
            }

            item(key = "hdr_active") {
                Text(
                    "Apps & Games (${activeList.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.secondaryTextColor,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }
            items(items = activeList, key = { "act_${it.stableKey}" }) { app ->
                FreezerAppRow(
                    app = app,
                    isFrozen = false,
                    appIndexRepository = appRepo,
                    onToggleFreeze = { viewModel.toggleFreezeApp(app.packageName) },
                    onDeepFreeze = { viewModel.deepFreezeApp(app.packageName) }
                )
            }
        }
    }
}

@Composable
private fun FreezerAppRow(
    app: AppRecord,
    isFrozen: Boolean,
    appIndexRepository: AppIndexRepository,
    onToggleFreeze: () -> Unit,
    onDeepFreeze: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    var bmp by remember(app.stableKey) {
        mutableStateOf<ImageBitmap?>(appIndexRepository.getCachedIcon(app))
    }
    if (bmp == null) {
        LaunchedEffect(app.stableKey) {
            bmp = appIndexRepository.loadIconBitmap(app)
        }
    }

    Surface(
        color = if (isFrozen) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else tokens.cardColor,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleFreeze)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp!!,
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(app.firstLetter, style = MaterialTheme.typography.titleSmall)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    app.label,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = tokens.onScrimColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    when {
                        isFrozen -> "Frozen · Auto-unfreezes on launch"
                        app.isSystemApp -> "System app"
                        else -> "Active · Tap switch to freeze"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isFrozen) MaterialTheme.colorScheme.primary else tokens.secondaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isFrozen) {
                OutlinedButton(
                    onClick = onDeepFreeze,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Deep", style = MaterialTheme.typography.labelSmall)
                }
            }

            Switch(
                checked = isFrozen,
                onCheckedChange = { onToggleFreeze() }
            )
        }
    }
}
