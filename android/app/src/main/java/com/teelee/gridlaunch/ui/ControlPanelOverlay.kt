package com.teelee.gridlaunch.ui

import android.media.AudioManager
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.InvertColors
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teelee.gridlaunch.os.ActiveNotificationItem
import com.teelee.gridlaunch.os.ControlTileSpec
import com.teelee.gridlaunch.os.GridNotificationListener
import com.teelee.gridlaunch.theme.LocalGridLaunchTokens
import com.teelee.gridlaunch.theme.ThemeMode
import com.teelee.gridlaunch.viewmodel.LauncherUiState
import com.teelee.gridlaunch.viewmodel.LauncherViewModel
import com.teelee.gridlaunch.viewmodel.PendingPermissionPrompt

@Composable
fun SplitPanelOverlay(
    state: LauncherUiState,
    viewModel: LauncherViewModel
) {
    val tokens = LocalGridLaunchTokens.current
    var dragAccumY by remember { mutableFloatStateOf(0f) }
    var nestedOverscrollUpY by remember { mutableFloatStateOf(0f) }

    val dismissPanel: () -> Unit = {
        dragAccumY = 0f
        nestedOverscrollUpY = 0f
        viewModel.setActivePanel(SplitPanelTarget.NONE)
    }

    val swipeUpCloseNestedScroll = remember(state.activePanel) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (available.y < 0f && consumed.y == 0f) {
                    nestedOverscrollUpY += available.y
                    if (nestedOverscrollUpY < -52f) {
                        dismissPanel()
                    }
                } else if (available.y > 0f || consumed.y != 0f) {
                    nestedOverscrollUpY = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (available.y < -450f && consumed.y == 0f) {
                    dismissPanel()
                }
                nestedOverscrollUpY = 0f
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.scrimColor.copy(alpha = 0.84f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = dismissPanel
            )
            .nestedScroll(swipeUpCloseNestedScroll)
            .pointerInput(state.activePanel) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        dragAccumY += dragAmount
                        if (SplitShadeGestures.shouldSpringClosePanel(dragAccumY, size.height.toFloat())) {
                            dismissPanel()
                        }
                    },
                    onDragEnd = { dragAccumY = 0f },
                    onDragCancel = { dragAccumY = 0f }
                )
            }
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (state.activePanel) {
                    SplitPanelTarget.NOTIFICATIONS -> NotificationPanelContent(
                        state = state,
                        viewModel = viewModel,
                        onDismissPanel = dismissPanel
                    )
                    SplitPanelTarget.CONTROLS -> {
                        if (state.isEditingControlPanel) {
                            ControlPanelEditContent(state = state, viewModel = viewModel)
                        } else {
                            ControlPanelContent(state = state, viewModel = viewModel)
                        }
                    }
                    else -> Unit
                }
            }

            // Bottom drag handle & translucent tap-to-close footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = dismissPanel
                    )
                    .padding(top = 6.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(tokens.onScrimColor.copy(alpha = 0.45f))
                )
                Text(
                    "Swipe up or tap empty area to close",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = tokens.secondaryTextColor
                )
            }
        }
    }
}

@Composable
private fun NotificationPanelContent(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onDismissPanel: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    val grouped = remember(state.notifications) {
        state.notifications.groupBy { it.packageName }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    "Notifications",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.onScrimColor
                )
                Text(
                    "${state.notifications.size} active",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.secondaryTextColor
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.notifications.isNotEmpty()) {
                    IconButton(onClick = { GridNotificationListener.clearAllNotifications() }) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear All",
                            tint = tokens.onScrimColor
                        )
                    }
                }
                IconButton(onClick = { viewModel.setActivePanel(SplitPanelTarget.CONTROLS) }) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = "Switch to Controls",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDismissPanel) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = tokens.onScrimColor)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (!state.hasNotificationListenerAccess) {
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            Icons.Rounded.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Enable Notification Access",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.onScrimColor
                        )
                    }
                    Text(
                        "Grant GridLaunch optional Notification Access to display grouped alerts, previews, and swipe-to-dismiss right from the top-left pull-down.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.secondaryTextColor
                    )
                    Button(onClick = { viewModel.requestNotificationAccessPrompt() }) {
                        Text("Review & Enable")
                    }
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissPanel
                    )
            )
        } else if (grouped.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissPanel
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No active notifications",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.secondaryTextColor
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                grouped.forEach { (pkg, items) ->
                    item(key = "hdr_$pkg") {
                        Text(
                            items.firstOrNull()?.appLabel ?: pkg,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    items(items = items, key = { it.key }) { item ->
                        NotificationCard(
                            item = item,
                            onClick = {
                                runCatching { item.contentIntent?.send() }
                                viewModel.setActivePanel(SplitPanelTarget.NONE)
                            },
                            onDismiss = { GridNotificationListener.dismissNotification(item.key) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(
    item: ActiveNotificationItem,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    Surface(
        color = tokens.cardColor,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.onScrimColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        DateUtils.getRelativeTimeSpanString(item.postTime).toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.secondaryTextColor
                    )
                }
                if (item.body.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        item.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.secondaryTextColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (item.isClearable) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Dismiss notification",
                        tint = tokens.secondaryTextColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ControlPanelContent(
    state: LauncherUiState,
    viewModel: LauncherViewModel
) {
    val tokens = LocalGridLaunchTokens.current
    val panel = state.controlPanelState

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Control Panel",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.onScrimColor
                )
                Surface(
                    color = tokens.cardColor,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.BatteryStd,
                            contentDescription = "Battery",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "${panel.batteryPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.onScrimColor
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.setEditingControlPanel(true) }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit tiles", tint = tokens.onScrimColor)
                }
                IconButton(onClick = { viewModel.setActivePanel(SplitPanelTarget.NONE) }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = tokens.onScrimColor)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Sliders card: Brightness, Media Volume, Ring Volume
        Surface(
            color = tokens.cardColor,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                SliderRow(
                    icon = Icons.Rounded.Brightness6,
                    label = "Brightness",
                    valuePercent = panel.brightnessPercent,
                    onValueChange = { viewModel.setBrightnessPercent(it) }
                )
                SliderRow(
                    icon = Icons.Rounded.VolumeUp,
                    label = "Media",
                    valuePercent = panel.mediaVolumePercent,
                    onValueChange = { viewModel.setMediaVolumePercent(it) }
                )
                SliderRow(
                    icon = Icons.Rounded.Notifications,
                    label = "Ring",
                    valuePercent = panel.ringVolumePercent,
                    onValueChange = { viewModel.setRingVolumePercent(it) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Compact Media Card
        Surface(
            color = tokens.cardColor,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (panel.isMusicPlaying) "Media Playing" else "Media Controls",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.onScrimColor
                    )
                    Text(
                        "Tap play, pause, or skip",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.secondaryTextColor
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.handleMediaPrev() }) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = tokens.onScrimColor)
                    }
                    IconButton(onClick = { viewModel.handleMediaPlayPause() }) {
                        Icon(
                            if (panel.isMusicPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { viewModel.handleMediaNext() }) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = tokens.onScrimColor)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(items = state.activeControlTiles, key = { it.id }) { tile ->
                val isActive = isTileActive(tile.id, state)
                val subtitle = tileSubtitle(tile.id, state)
                ControlTileCard(
                    tile = tile,
                    subtitle = subtitle,
                    isActive = isActive,
                    onClick = { viewModel.onControlTileClicked(tile.id) }
                )
            }
        }
    }
}

@Composable
private fun SliderRow(
    icon: ImageVector,
    label: String,
    valuePercent: Int,
    onValueChange: (Int) -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.secondaryTextColor, modifier = Modifier.width(64.dp))
        Slider(
            value = valuePercent.toFloat(),
            onValueChange = { onValueChange(it.toInt()) },
            valueRange = 0f..100f,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ControlTileCard(
    tile: ControlTileSpec,
    subtitle: String?,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    val bgColor = if (isActive) MaterialTheme.colorScheme.primary else tokens.cardColor
    val fgColor = if (isActive) MaterialTheme.colorScheme.onPrimary else tokens.onScrimColor

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(82.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = tileIcon(tile.id, isActive),
                contentDescription = tile.label,
                tint = fgColor,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    tile.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = fgColor.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ControlPanelEditContent(
    state: LauncherUiState,
    viewModel: LauncherViewModel
) {
    val tokens = LocalGridLaunchTokens.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Edit Control Panel",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.onScrimColor
            )
            Row {
                IconButton(onClick = { viewModel.resetControlTilesToDefault() }) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset to Default", tint = tokens.onScrimColor)
                }
                IconButton(onClick = { viewModel.setEditingControlPanel(false) }) {
                    Icon(Icons.Rounded.Check, contentDescription = "Done", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Text("Active Tiles (${state.activeControlTiles.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        state.activeControlTiles.forEachIndexed { idx, tile ->
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(tileIcon(tile.id, false), contentDescription = null, tint = tokens.onScrimColor, modifier = Modifier.size(18.dp))
                        Text(tile.label, style = MaterialTheme.typography.bodyMedium, color = tokens.onScrimColor)
                    }
                    Row {
                        IconButton(onClick = { viewModel.moveActiveTile(tile.id, -1) }, enabled = idx > 0) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = tokens.onScrimColor)
                        }
                        IconButton(onClick = { viewModel.moveActiveTile(tile.id, 1) }, enabled = idx < state.activeControlTiles.lastIndex) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = tokens.onScrimColor)
                        }
                        IconButton(onClick = { viewModel.hideTile(tile.id) }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Hide tile", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Text("Hidden / Available Tiles (${state.hiddenControlTiles.size})", style = MaterialTheme.typography.titleSmall, color = tokens.secondaryTextColor)
        state.hiddenControlTiles.forEach { tile ->
            Surface(
                color = tokens.cardColor,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(tileIcon(tile.id, false), contentDescription = null, tint = tokens.secondaryTextColor, modifier = Modifier.size(18.dp))
                        Text(tile.label, style = MaterialTheme.typography.bodyMedium, color = tokens.onScrimColor)
                    }
                    IconButton(onClick = { viewModel.showTile(tile.id) }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add tile", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionExplanationDialog(
    prompt: PendingPermissionPrompt,
    onDismiss: () -> Unit,
    onConfirm: (PendingPermissionPrompt) -> Unit
) {
    if (prompt == PendingPermissionPrompt.NONE) return

    val (title, body, cta) = when (prompt) {
        PendingPermissionPrompt.WRITE_SETTINGS -> Triple(
            "Allow Modify System Settings",
            "GridLaunch needs Android's Modify System Settings permission so the Brightness slider, Auto-Brightness, Auto-Rotate, and Screen Timeout tiles work directly in one tap.",
            "Open Settings"
        )
        PendingPermissionPrompt.NOTIFICATION_POLICY -> Triple(
            "Allow Do Not Disturb Access",
            "GridLaunch needs Notification Policy access so you can toggle Do Not Disturb and cycle Sound / Vibrate / Silent modes directly from the Control Panel.",
            "Open Settings"
        )
        PendingPermissionPrompt.NOTIFICATION_LISTENER -> Triple(
            "Allow Notification Access",
            "Used only to display your active alerts in GridLaunch's pull-down Notification Panel and show app unread badges locally on your phone.",
            "Open Notification Access"
        )
        PendingPermissionPrompt.ACCESSIBILITY_LOCK_OR_SHOT -> Triple(
            "Optional Accessibility Service",
            "GridLaunch uses this minimal Accessibility service strictly to perform Double-Tap to Lock Screen or Screenshot. It never reads screen text or keystrokes.",
            "Open Accessibility"
        )
        PendingPermissionPrompt.NONE -> Triple("", "", "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            Button(onClick = { onConfirm(prompt) }) {
                Text(cta)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Not now")
            }
        }
    )
}

private fun isTileActive(id: String, state: LauncherUiState): Boolean {
    val p = state.controlPanelState
    return when (id) {
        "wifi" -> p.wifiActive
        "mobile_data" -> p.mobileDataActive
        "bluetooth" -> p.bluetoothOn
        "airplane" -> p.airplaneModeOn
        "location" -> p.locationOn
        "flashlight" -> p.flashlightOn
        "auto_rotate" -> p.autoRotateOn
        "sound_mode" -> p.ringerMode == AudioManager.RINGER_MODE_NORMAL
        "dnd" -> p.dndOn
        "battery_saver" -> p.batterySaverOn
        "adaptive_brightness" -> p.autoBrightnessOn
        "dark_theme" -> state.themeMode != ThemeMode.LIGHT
        else -> false
    }
}

private fun tileSubtitle(id: String, state: LauncherUiState): String? {
    val p = state.controlPanelState
    return when (id) {
        "sound_mode" -> when (p.ringerMode) {
            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
            AudioManager.RINGER_MODE_SILENT -> "Silent"
            else -> "Ring"
        }
        "screen_timeout" -> "${p.screenTimeoutMs / 1000}s"
        "flashlight" -> if (p.flashlightOn) "On" else "Off"
        "auto_rotate" -> if (p.autoRotateOn) "On" else "Locked"
        "dnd" -> if (p.dndOn) "On" else "Off"
        else -> null
    }
}

private fun tileIcon(id: String, active: Boolean): ImageVector = when (id) {
    "wifi" -> Icons.Rounded.Wifi
    "mobile_data" -> Icons.Rounded.SignalCellularAlt
    "hotspot" -> Icons.Rounded.WifiTethering
    "bluetooth" -> Icons.Rounded.Bluetooth
    "airplane" -> Icons.Rounded.AirplanemodeActive
    "nearby_share" -> Icons.Rounded.Share
    "internet_panel" -> Icons.Rounded.Public
    "flashlight" -> Icons.Rounded.FlashlightOn
    "auto_rotate" -> Icons.Rounded.ScreenRotation
    "sound_mode" -> if (active) Icons.Rounded.VolumeUp else Icons.Rounded.Vibration
    "dnd" -> Icons.Rounded.DoNotDisturbOn
    "location" -> Icons.Rounded.LocationOn
    "battery_saver" -> Icons.Rounded.BatterySaver
    "adaptive_brightness" -> Icons.Rounded.BrightnessAuto
    "dark_theme" -> Icons.Rounded.DarkMode
    "night_light" -> Icons.Rounded.Nightlight
    "screen_timeout" -> Icons.Rounded.Timer
    "color_inversion" -> Icons.Rounded.InvertColors
    "camera_access" -> Icons.Rounded.Videocam
    "mic_access" -> Icons.Rounded.Mic
    "screen_record" -> Icons.Rounded.Screenshot
    "alarm" -> Icons.Rounded.Alarm
    "calculator" -> Icons.Rounded.Calculate
    "launcher_settings" -> Icons.Rounded.Settings
    else -> Icons.Rounded.VolumeOff
}
