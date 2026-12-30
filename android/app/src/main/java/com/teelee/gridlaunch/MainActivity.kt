package com.teelee.gridlaunch

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.teelee.gridlaunch.data.AppIndexRepository
import com.teelee.gridlaunch.data.AppRecord
import com.teelee.gridlaunch.os.LauncherPermissionsManager
import com.teelee.gridlaunch.os.WallpaperTarget
import com.teelee.gridlaunch.theme.GridLaunchTheme
import com.teelee.gridlaunch.theme.LocalGridLaunchTokens
import com.teelee.gridlaunch.ui.AboutScreen
import com.teelee.gridlaunch.ui.HiddenVaultScreen
import com.teelee.gridlaunch.ui.LauncherSettingsScreen
import com.teelee.gridlaunch.ui.PermissionExplanationDialog
import com.teelee.gridlaunch.ui.SplitPanelOverlay
import com.teelee.gridlaunch.ui.SplitPanelTarget
import com.teelee.gridlaunch.ui.homeBlankSpaceGestures
import com.teelee.gridlaunch.viewmodel.ActiveOverlay
import com.teelee.gridlaunch.viewmodel.LauncherUiState
import com.teelee.gridlaunch.viewmodel.LauncherViewModel
import com.teelee.gridlaunch.viewmodel.LauncherViewModelFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

class MainActivity : FragmentActivity() {

    private var launcherViewModel: LauncherViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: LauncherViewModel = viewModel(factory = LauncherViewModelFactory(applicationContext))
            launcherViewModel = vm
            val state by vm.uiState.collectAsStateWithLifecycle()

            var pendingWallpaperTarget by remember { mutableStateOf<WallpaperTarget?>(null) }
            val wallpaperPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                val target = pendingWallpaperTarget ?: WallpaperTarget.BOTH
                pendingWallpaperTarget = null
                if (uri != null) {
                    vm.applyWallpaper(uri, target)
                }
            }

            GridLaunchTheme(
                mode = state.themeMode,
                useMaterialYou = state.settings.useMaterialYou,
                lowEndPerformanceMode = state.settings.lowEndPerformanceMode,
                useRealtimeBlur = state.settings.useRealtimeBlur
            ) {
                GridLaunchRoot(
                    state = state,
                    viewModel = vm,
                    onPickWallpaper = { target ->
                        pendingWallpaperTarget = target
                        wallpaperPicker.launch(arrayOf("image/*"))
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        launcherViewModel?.syncSystemStates()
        launcherViewModel?.refreshInstalledAppsAsync()
    }
}

@Composable
private fun GridLaunchRoot(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onPickWallpaper: (WallpaperTarget) -> Unit
) {
    val context = LocalContext.current
    var selectedAppForMenu by remember { mutableStateOf<AppRecord?>(null) }

    BackHandler(enabled = state.activePanel != SplitPanelTarget.NONE || state.activeOverlay != ActiveOverlay.NONE) {
        when {
            state.isEditingControlPanel -> viewModel.setEditingControlPanel(false)
            state.activePanel != SplitPanelTarget.NONE -> viewModel.setActivePanel(SplitPanelTarget.NONE)
            state.activeOverlay != ActiveOverlay.NONE -> viewModel.setOverlay(ActiveOverlay.NONE)
        }
    }

    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            delay(2500)
            viewModel.clearToast()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Flat Home Screen (renders immediately on startup)
        HomeScreenContent(
            state = state,
            viewModel = viewModel,
            onAppLongPress = { selectedAppForMenu = it }
        )

        // 2. Active Overlays
        when (state.activeOverlay) {
            ActiveOverlay.DRAWER -> AppDrawerOverlay(
                state = state,
                viewModel = viewModel,
                onAppLongPress = { selectedAppForMenu = it },
                onClose = { viewModel.setOverlay(ActiveOverlay.NONE) }
            )
            ActiveOverlay.SETTINGS -> LauncherSettingsScreen(
                state = state,
                viewModel = viewModel,
                onPickWallpaper = onPickWallpaper,
                onBack = { viewModel.setOverlay(ActiveOverlay.NONE) }
            )
            ActiveOverlay.VAULT -> HiddenVaultScreen(
                state = state,
                viewModel = viewModel,
                onBack = { viewModel.setOverlay(ActiveOverlay.NONE) }
            )
            ActiveOverlay.ABOUT -> AboutScreen(
                onBack = { viewModel.setOverlay(ActiveOverlay.NONE) }
            )
            ActiveOverlay.HOME_MENU -> HomeActionDialog(
                onDismiss = { viewModel.setOverlay(ActiveOverlay.NONE) },
                onWallpaper = {
                    viewModel.setOverlay(ActiveOverlay.NONE)
                    onPickWallpaper(WallpaperTarget.BOTH)
                },
                onSettings = { viewModel.setOverlay(ActiveOverlay.SETTINGS) },
                onVault = { viewModel.setOverlay(ActiveOverlay.VAULT) },
                onControlPanel = {
                    viewModel.setOverlay(ActiveOverlay.NONE)
                    viewModel.setActivePanel(SplitPanelTarget.CONTROLS)
                }
            )
            ActiveOverlay.NONE -> Unit
        }

        // 3. Split Pull-Down Notification / Control Panel
        if (state.activePanel != SplitPanelTarget.NONE) {
            SplitPanelOverlay(state = state, viewModel = viewModel)
        }

        // 4. App Long-Press Context Menu
        selectedAppForMenu?.let { app ->
            val isHidden = app.packageName in state.settings.hiddenPackages
            AlertDialog(
                onDismissRequest = { selectedAppForMenu = null },
                title = { Text(app.label) },
                text = { Text(app.packageName, style = MaterialTheme.typography.bodySmall) },
                confirmButton = {
                    TextButton(onClick = {
                        selectedAppForMenu = null
                        viewModel.launchApp(app)
                    }) { Text("Open") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            selectedAppForMenu = null
                            viewModel.toggleHiddenApp(app.packageName)
                        }) { Text(if (isHidden) "Unhide" else "Hide") }
                        TextButton(onClick = {
                            selectedAppForMenu = null
                            LauncherPermissionsManager.openAppInfo(context, app.packageName)
                        }) { Text("Info") }
                        if (!app.isSystemApp) {
                            TextButton(onClick = {
                                selectedAppForMenu = null
                                LauncherPermissionsManager.requestUninstallPackage(context, app.packageName)
                            }) { Text("Uninstall") }
                        }
                    }
                }
            )
        }

        // 5. On-Demand Permission Explanation Dialog
        PermissionExplanationDialog(
            prompt = state.pendingPermissionPrompt,
            onDismiss = { viewModel.dismissPermissionPrompt() },
            onConfirm = { viewModel.confirmPermissionPrompt(it) }
        )

        // 6. Lightweight Toast/Snackbar
        state.toastMessage?.let { msg ->
            Snackbar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                Text(msg)
            }
        }
    }
}

@Composable
private fun HomeScreenContent(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onAppLongPress: (AppRecord) -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    val timeText = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val dateText = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .homeBlankSpaceGestures(
                topZonePercent = state.settings.topSwipeZonePercent,
                splitRatio = state.settings.splitPanelRatio / 100f,
                fallbackToSystemShade = state.settings.fallbackToSystemShade,
                onOpenHomeMenu = { viewModel.setOverlay(ActiveOverlay.HOME_MENU) },
                onDoubleTapLock = { viewModel.onDoubleTapHomeBlankSpace() },
                onSwipeUpOpenDrawer = { viewModel.setOverlay(ActiveOverlay.DRAWER) },
                onSwipeDownSplitPanel = { viewModel.setActivePanel(it) }
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Minimal At-a-Glance Header
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
            Text(
                timeText,
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Light),
                color = Color.White
            )
            Text(
                dateText,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
        }

        // Home Grid
        if (state.isIndexingApps) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(state.settings.columns),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(items = state.homeGridApps, key = { "home_${it.stableKey}" }) { app ->
                    AppIconTile(
                        app = app,
                        badgeCount = state.badges[app.packageName]?.count ?: 0,
                        textColor = Color.White,
                        onClick = { viewModel.launchApp(app) },
                        onLongClick = { onAppLongPress(app) }
                    )
                }
            }
        }

        // Bottom Dock + Drawer Trigger Pill
        Surface(
            color = tokens.scrimColor.copy(alpha = (state.settings.dockOpacity / 100f).coerceIn(0.4f, 0.92f)),
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                state.dockApps.forEach { app ->
                    Box(modifier = Modifier.weight(1f)) {
                        AppIconTile(
                            app = app,
                            badgeCount = state.badges[app.packageName]?.count ?: 0,
                            showLabel = false,
                            textColor = tokens.onScrimColor,
                            onClick = { viewModel.launchApp(app) },
                            onLongClick = { onAppLongPress(app) }
                        )
                    }
                }
                IconButton(onClick = { viewModel.setOverlay(ActiveOverlay.DRAWER) }) {
                    Icon(
                        Icons.Rounded.Apps,
                        contentDescription = "Open App Drawer",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun AppDrawerOverlay(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onAppLongPress: (AppRecord) -> Unit,
    onClose: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.scrimColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Clean Drawer Search Header (No vault lock icon in top right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.drawerSearchQuery,
                onValueChange = { viewModel.updateDrawerSearch(it) },
                placeholder = { Text("Search apps...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { viewModel.setOverlay(ActiveOverlay.SETTINGS) }) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = tokens.onScrimColor)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close Drawer", tint = tokens.onScrimColor)
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(state.settings.columns),
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(items = state.visibleDrawerApps, key = { it.stableKey }) { app ->
                AppIconTile(
                    app = app,
                    badgeCount = state.badges[app.packageName]?.count ?: 0,
                    textColor = tokens.onScrimColor,
                    onClick = { viewModel.launchApp(app) },
                    onLongClick = { onAppLongPress(app) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppIconTile(
    app: AppRecord,
    badgeCount: Int,
    textColor: Color,
    showLabel: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember(context) { AppIndexRepository(context) }
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = app.stableKey) {
        value = repo.loadIconBitmap(app)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        app.label.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        badgeCount.coerceAtMost(99).toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        if (showLabel) {
            Spacer(Modifier.height(4.dp))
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
}

@Composable
private fun HomeActionDialog(
    onDismiss: () -> Unit,
    onWallpaper: () -> Unit,
    onSettings: () -> Unit,
    onVault: () -> Unit,
    onControlPanel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("GridLaunch Home") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onWallpaper)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Wallpaper, contentDescription = null)
                    Text("Change Wallpaper")
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onControlPanel)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Apps, contentDescription = null)
                    Text("Open Control Panel")
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onVault)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                    Text("Open Hidden Apps Vault")
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onSettings)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null)
                    Text("Launcher Settings")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
