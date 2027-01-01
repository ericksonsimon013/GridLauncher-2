package com.teelee.gridlaunch

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.provider.AlarmClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.teelee.gridlaunch.data.AppIndexRepository
import com.teelee.gridlaunch.data.AppRecord
import com.teelee.gridlaunch.data.DrawerFolder
import com.teelee.gridlaunch.os.GridLockAccessibilityService
import com.teelee.gridlaunch.os.LauncherPermissionsManager
import com.teelee.gridlaunch.os.SearchUtils
import com.teelee.gridlaunch.os.VoiceCommandEngine
import com.teelee.gridlaunch.os.WallpaperCatalog
import com.teelee.gridlaunch.os.WallpaperTarget
import com.teelee.gridlaunch.theme.GridLaunchTheme
import com.teelee.gridlaunch.theme.LocalGridLaunchTokens
import com.teelee.gridlaunch.ui.AboutScreen
import com.teelee.gridlaunch.ui.AppFreezerScreen
import com.teelee.gridlaunch.ui.HiddenVaultScreen
import com.teelee.gridlaunch.ui.LauncherSettingsScreen
import com.teelee.gridlaunch.ui.PermissionExplanationDialog
import com.teelee.gridlaunch.ui.PermissionOnboardingChecklistScreen
import com.teelee.gridlaunch.ui.SplitPanelOverlay
import com.teelee.gridlaunch.ui.SplitPanelTarget
import com.teelee.gridlaunch.ui.VoiceFeedbackPillBanner
import com.teelee.gridlaunch.ui.VoiceLimitsSafeguardsScreen
import com.teelee.gridlaunch.ui.VoiceSetupWizardScreen
import com.teelee.gridlaunch.ui.homeBlankSpaceGestures
import com.teelee.gridlaunch.viewmodel.ActiveOverlay
import com.teelee.gridlaunch.viewmodel.LauncherUiState
import com.teelee.gridlaunch.viewmodel.LauncherViewModel
import com.teelee.gridlaunch.viewmodel.LauncherViewModelFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ALPHABET_INDEX = ('A'..'Z').map { it.toString() }

class MainActivity : FragmentActivity() {

    private var launcherViewModel: LauncherViewModel? = null
    private var packageReceiverRegistered = false

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            launcherViewModel?.refreshInstalledAppsAsync(force = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: LauncherViewModel = viewModel(factory = LauncherViewModelFactory(applicationContext))
            launcherViewModel = vm
            val state by vm.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                handleIncomingIntent(intent, vm)
            }

            LaunchedEffect(state.settings.showStatusBar, state.settings.forceDarkStatusIcons) {
                val controller = WindowInsetsControllerCompat(window, window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (state.settings.showStatusBar) {
                    controller.show(WindowInsetsCompat.Type.statusBars())
                } else {
                    controller.hide(WindowInsetsCompat.Type.statusBars())
                }
                controller.isAppearanceLightStatusBars = state.settings.forceDarkStatusIcons
            }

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

            val roleHomeLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) {
                vm.syncSystemStates()
                if (!LauncherPermissionsManager.isDefaultLauncher(this@MainActivity)) {
                    LauncherPermissionsManager.openDefaultHomeSettings(this@MainActivity)
                }
            }

            val requestDefaultHome: () -> Unit = {
                val roleIntent = LauncherPermissionsManager.buildRequestHomeRoleIntent(this@MainActivity)
                if (roleIntent != null) {
                    runCatching { roleHomeLauncher.launch(roleIntent) }
                        .onFailure { LauncherPermissionsManager.openDefaultHomeSettings(this@MainActivity) }
                } else {
                    LauncherPermissionsManager.openDefaultHomeSettings(this@MainActivity)
                }
            }

            val batterySaverSuspending = state.isPowerSaveActive && state.settings.respectBatterySaver
            GridLaunchTheme(
                mode = state.themeMode,
                useMaterialYou = state.settings.useMaterialYou,
                lowEndPerformanceMode = state.settings.lowEndPerformanceMode || batterySaverSuspending,
                useRealtimeBlur = state.settings.useRealtimeBlur && !batterySaverSuspending
            ) {
                GridLaunchRoot(
                    state = state,
                    viewModel = vm,
                    onPickWallpaper = { target ->
                        pendingWallpaperTarget = target
                        wallpaperPicker.launch(arrayOf("image/*"))
                    },
                    onRequestDefaultHome = requestDefaultHome
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launcherViewModel?.let { handleIncomingIntent(intent, it) }
    }

    private fun handleIncomingIntent(intent: Intent?, vm: LauncherViewModel) {
        when (intent?.getStringExtra(GridLockAccessibilityService.EXTRA_VOICE_ROUTE)) {
            "voice_setup" -> {
                intent.removeExtra(GridLockAccessibilityService.EXTRA_VOICE_ROUTE)
                vm.openVoiceSetupWizard()
                return
            }
            "voice_onboarding" -> {
                intent.removeExtra(GridLockAccessibilityService.EXTRA_VOICE_ROUTE)
                vm.openVoiceOnboardingChecklist()
                return
            }
            "voice_limits" -> {
                intent.removeExtra(GridLockAccessibilityService.EXTRA_VOICE_ROUTE)
                vm.openVoiceLimitsScreen()
                return
            }
        }
        val fromIcon = intent?.getBooleanExtra(EXTRA_FROM_LAUNCHER_ICON, false) == true ||
            intent?.hasCategory(Intent.CATEGORY_LAUNCHER) == true
        if (intent?.hasCategory(Intent.CATEGORY_HOME) == true) {
            vm.onHomeIntentReceived()
        } else if (fromIcon &&
            intent?.getBooleanExtra(EXTRA_LAUNCHER_HANDLED, false) != true
        ) {
            intent?.putExtra(EXTRA_LAUNCHER_HANDLED, true)
            vm.onGridLaunchIconTapped(fromExternalLauncherIntent = true)
        }
    }

    companion object {
        const val EXTRA_FROM_LAUNCHER_ICON = "gridlaunch_from_launcher_icon"
        private const val EXTRA_LAUNCHER_HANDLED = "gridlaunch_launcher_intent_handled"
    }

    override fun onStart() {
        super.onStart()
        if (!packageReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addDataScheme("package")
            }
            ContextCompat.registerReceiver(
                this,
                packageChangeReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            packageReceiverRegistered = true
        }
    }

    override fun onStop() {
        super.onStop()
        if (packageReceiverRegistered) {
            runCatching { unregisterReceiver(packageChangeReceiver) }
            packageReceiverRegistered = false
        }
    }

    override fun onResume() {
        super.onResume()
        launcherViewModel?.syncSystemStates()
        launcherViewModel?.refreshInstalledAppsAsync(force = false)
    }
}

@Composable
private fun GridLaunchRoot(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onPickWallpaper: (WallpaperTarget) -> Unit,
    onRequestDefaultHome: () -> Unit
) {
    val context = LocalContext.current
    val appRepo = viewModel.appIndexRepository
    var selectedAppForMenu by remember { mutableStateOf<AppRecord?>(null) }
    var openFolder by remember { mutableStateOf<DrawerFolder?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }

    BackHandler(
        enabled = openFolder != null ||
            state.activePanel != SplitPanelTarget.NONE ||
            state.activeOverlay != ActiveOverlay.NONE
    ) {
        when {
            openFolder != null -> openFolder = null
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

    val scaleSpec = remember(state.settings.animationSpeed, state.settings.lowEndPerformanceMode) {
        when {
            state.settings.animationSpeed == "instant" -> snap<Float>()
            state.settings.lowEndPerformanceMode || state.settings.animationSpeed == "fast" -> tween<Float>(durationMillis = 140)
            state.settings.animationSpeed == "relaxed" -> tween<Float>(durationMillis = 420)
            else -> tween<Float>(durationMillis = 260)
        }
    }

    val homeScale by animateFloatAsState(
        targetValue = if (state.activeOverlay == ActiveOverlay.HOME_MENU) 0.90f else 1f,
        animationSpec = scaleSpec,
        label = "homeScale"
    )

    var wallpaperParallaxFraction by remember { mutableFloatStateOf(0f) }

    val iconShapeSpec = remember(state.settings.iconShape) {
        resolveIconShape(state.settings.iconShape)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (state.wallpaperBackdrop != null) {
                    Modifier.background(Color(0xFF120E0C))
                } else {
                    Modifier
                }
            )
    ) {
        // 1. Curated Preview-Style Home Screen + Built-In Wallpaper Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = homeScale
                    scaleY = homeScale
                }
                .then(
                    if (state.activeOverlay == ActiveOverlay.HOME_MENU) {
                        Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(24.dp))
                    } else {
                        Modifier
                    }
                )
        ) {
            // Built-in GridLaunch wallpaper (defaults to Horizon Dune; hidden when "system" preset selected)
            state.wallpaperBackdrop?.let { backdrop ->
                Image(
                    bitmap = backdrop,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (state.settings.wallpaperParallax) {
                                scaleX = 1.06f
                                scaleY = 1.06f
                                translationX = -wallpaperParallaxFraction * 26.dp.toPx()
                            }
                        }
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.14f))
                )
            }

            HomeScreenContent(
                state = state,
                viewModel = viewModel,
                appIndexRepository = appRepo,
                iconShape = iconShapeSpec,
                onPagerProgress = { wallpaperParallaxFraction = it },
                onRequestDefaultHome = onRequestDefaultHome,
                onOpenFolder = { openFolder = it },
                onAppLongPress = { selectedAppForMenu = it }
            )
        }

        // 2. Active Overlays
        when (state.activeOverlay) {
            ActiveOverlay.HOME_MENU -> HomeLayoutBottomSheet(
                isDefaultLauncher = state.isDefaultLauncher,
                showStackedWidget = state.settings.showStackedWidget,
                frozenCount = state.frozenApps.size,
                onDismiss = { viewModel.setOverlay(ActiveOverlay.NONE) },
                onWallpaper = {
                    viewModel.setOverlay(ActiveOverlay.NONE)
                    showWallpaperDialog = true
                },
                onToggleWidget = {
                    viewModel.toggleStackedWidget()
                    viewModel.setOverlay(ActiveOverlay.NONE)
                },
                onOpenFreezer = { viewModel.setOverlay(ActiveOverlay.FREEZER) },
                onSettings = { viewModel.setOverlay(ActiveOverlay.SETTINGS) },
                onSetDefault = {
                    viewModel.setOverlay(ActiveOverlay.NONE)
                    onRequestDefaultHome()
                }
            )
            ActiveOverlay.DRAWER -> AppDrawerOverlay(
                state = state,
                viewModel = viewModel,
                appIndexRepository = appRepo,
                iconShape = iconShapeSpec,
                onOpenFolder = { openFolder = it },
                onCreateFolder = { showCreateFolderDialog = true },
                onAppLongPress = { selectedAppForMenu = it },
                onClose = { viewModel.setOverlay(ActiveOverlay.NONE) }
            )
            ActiveOverlay.SETTINGS -> LauncherSettingsScreen(
                state = state,
                viewModel = viewModel,
                onPickWallpaper = onPickWallpaper,
                onRequestDefaultHome = onRequestDefaultHome,
                onBack = { viewModel.setOverlay(ActiveOverlay.NONE) }
            )
            ActiveOverlay.VAULT -> HiddenVaultScreen(
                state = state,
                viewModel = viewModel,
                onBack = { viewModel.setOverlay(ActiveOverlay.NONE) }
            )
            ActiveOverlay.FREEZER -> AppFreezerScreen(
                state = state,
                viewModel = viewModel,
                onBack = { viewModel.setOverlay(ActiveOverlay.NONE) }
            )
            ActiveOverlay.ABOUT -> AboutScreen(
                onBack = { viewModel.setOverlay(ActiveOverlay.NONE) }
            )
            ActiveOverlay.VOICE_ONBOARDING -> PermissionOnboardingChecklistScreen(
                state = state,
                viewModel = viewModel,
                onOpenVoiceSetup = { viewModel.openVoiceSetupWizard() },
                onSkip = { viewModel.setOverlay(ActiveOverlay.NONE) }
            )
            ActiveOverlay.VOICE_SETUP -> VoiceSetupWizardScreen(
                state = state,
                viewModel = viewModel,
                onOpenPermissionsChecklist = { viewModel.openVoiceOnboardingChecklist() },
                onOpenLimits = { viewModel.openVoiceLimitsScreen() },
                onBack = { viewModel.setOverlay(ActiveOverlay.SETTINGS) }
            )
            ActiveOverlay.VOICE_LIMITS -> VoiceLimitsSafeguardsScreen(
                state = state,
                viewModel = viewModel,
                onBack = { viewModel.setOverlay(ActiveOverlay.SETTINGS) }
            )
            ActiveOverlay.NONE -> Unit
        }

        // 3. Split Pull-Down Notification / Control Panel
        if (state.activePanel != SplitPanelTarget.NONE) {
            SplitPanelOverlay(state = state, viewModel = viewModel)
        }

        // 4. Folder Popup Dialog
        openFolder?.let { folder ->
            val currentFolder = state.effectiveFolders.find { it.id == folder.id } ?: folder
            val folderApps = remember(currentFolder.packageNames, state.appsByPackage) {
                currentFolder.packageNames.mapNotNull { state.appsByPackage[it] }
            }
            AlertDialog(
                onDismissRequest = { openFolder = null },
                title = { Text(currentFolder.name) },
                text = {
                    if (folderApps.isEmpty()) {
                        Text("Empty folder. Long-press any app to add it here.")
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.height(210.dp)
                        ) {
                            items(
                                items = folderApps,
                                key = { it.stableKey },
                                contentType = { "app_icon" }
                            ) { app ->
                                AppIconTile(
                                    app = app,
                                    appIndexRepository = appRepo,
                                    badgeCount = state.badges[app.packageName]?.count ?: 0,
                                    badgeStyle = state.settings.badgeStyle,
                                    textColor = MaterialTheme.colorScheme.onSurface,
                                    iconSize = 44.dp,
                                    iconPadding = state.settings.iconPaddingPx.dp,
                                    iconShape = iconShapeSpec,
                                    showLabel = true,
                                    onClick = {
                                        openFolder = null
                                        viewModel.launchApp(app)
                                    },
                                    onLongClick = { selectedAppForMenu = app }
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { openFolder = null }) { Text("Close") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        openFolder = null
                        viewModel.deleteFolder(currentFolder.id)
                    }) { Text("Delete folder") }
                }
            )
        }

        // 5. Create Custom Folder Dialog
        if (showCreateFolderDialog) {
            var folderDraft by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showCreateFolderDialog = false },
                title = { Text("New Folder") },
                text = {
                    OutlinedTextField(
                        value = folderDraft,
                        onValueChange = { folderDraft = it },
                        placeholder = { Text("Folder name (e.g. Games)") },
                        singleLine = true
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.createFolder(folderDraft)
                            showCreateFolderDialog = false
                        },
                        enabled = folderDraft.isNotBlank()
                    ) { Text("Create") }
                },
                dismissButton = {
                    TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
                }
            )
        }

        // 6. Built-In Wallpaper Presets + Gallery Picker Dialog
        if (showWallpaperDialog) {
            WallpaperSelectorDialog(
                currentPresetId = state.settings.wallpaperPresetId,
                onSelectBuiltIn = { id, target ->
                    viewModel.selectBuiltInWallpaper(id, target)
                    if (target != null) showWallpaperDialog = false
                },
                onPickCustom = { target ->
                    showWallpaperDialog = false
                    onPickWallpaper(target)
                },
                onDismiss = { showWallpaperDialog = false }
            )
        }

        // 7. App Long-Press Context Menu (NO Hide in Vault option per user request)
        selectedAppForMenu?.let { app ->
            val isPinnedHome = state.homeGridApps.any { it.packageName == app.packageName }
            val isPinnedDock = state.dockApps.any { it.packageName == app.packageName }
            val isFrozen = app.packageName in state.settings.frozenPackages
            AlertDialog(
                onDismissRequest = { selectedAppForMenu = null },
                title = { Text(app.label) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            app.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        TextButton(
                            onClick = {
                                selectedAppForMenu = null
                                viewModel.toggleHomePin(app.packageName)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (isPinnedHome) "Remove from Home" else "Pin to Home") }
                        TextButton(
                            onClick = {
                                selectedAppForMenu = null
                                viewModel.toggleDockPin(app.packageName)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (isPinnedDock) "Remove from Dock" else "Pin to Dock") }
                        if (app.packageName != "com.teelee.gridlaunch") {
                            TextButton(
                                onClick = {
                                    selectedAppForMenu = null
                                    viewModel.toggleFreezeApp(app.packageName)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (isFrozen) "Unfreeze app" else "Freeze app (save RAM)") }
                        }
                        state.effectiveFolders.forEach { folder ->
                            val inFolder = app.packageName in folder.packageNames
                            TextButton(
                                onClick = {
                                    selectedAppForMenu = null
                                    viewModel.toggleAppInFolder(folder.id, app.packageName)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (inFolder) "Remove from ${folder.name}" else "Add to ${folder.name}") }
                        }
                    }
                },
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

        // 8. On-Demand Permission Explanation Dialog
        PermissionExplanationDialog(
            prompt = state.pendingPermissionPrompt,
            onDismiss = { viewModel.dismissPermissionPrompt() },
            onConfirm = { viewModel.confirmPermissionPrompt(it) }
        )

        // 9. Compact Voice Feedback Pill (used when Accessibility Service overlay is disabled)
        val voiceOverlayUi by VoiceCommandEngine.overlayState.collectAsStateWithLifecycle()
        if (!GridLockAccessibilityService.isEnabled()) {
            VoiceFeedbackPillBanner(
                uiState = voiceOverlayUi,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp)
            )
        }

        // 10. Lightweight Toast/Snackbar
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
private fun WallpaperSelectorDialog(
    currentPresetId: String,
    onSelectBuiltIn: (String, WallpaperTarget?) -> Unit,
    onPickCustom: (WallpaperTarget) -> Unit,
    onDismiss: () -> Unit
) {
    val activePreset = WallpaperCatalog.find(currentPresetId)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Wallpapers") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Built-in GridLaunch wallpapers:",
                    style = MaterialTheme.typography.labelMedium
                )
                WallpaperCatalog.PRESETS.forEach { preset ->
                    val selected = preset.id == currentPresetId
                    val rowShape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(rowShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                else Color.Transparent,
                                rowShape
                            )
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                rowShape
                            )
                            .clickable { onSelectBuiltIn(preset.id, null) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(preset.swatchColor)
                            )
                            Column {
                                Text(preset.title, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    preset.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (activePreset.drawableResId != null) {
                    OutlinedButton(
                        onClick = { onSelectBuiltIn(activePreset.id, WallpaperTarget.BOTH) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Also Apply to Phone Lock & Home")
                    }
                }

                Text(
                    "Or choose an image from gallery:",
                    style = MaterialTheme.typography.labelMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onPickCustom(WallpaperTarget.HOME) }, modifier = Modifier.weight(1f)) {
                        Text("Home")
                    }
                    OutlinedButton(onClick = { onPickCustom(WallpaperTarget.LOCK) }, modifier = Modifier.weight(1f)) {
                        Text("Lock")
                    }
                    Button(onClick = { onPickCustom(WallpaperTarget.BOTH) }, modifier = Modifier.weight(1f)) {
                        Text("Both")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeScreenContent(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    appIndexRepository: AppIndexRepository,
    iconShape: Shape,
    onPagerProgress: (Float) -> Unit,
    onRequestDefaultHome: () -> Unit,
    onOpenFolder: (DrawerFolder) -> Unit,
    onAppLongPress: (AppRecord) -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    val context = LocalContext.current
    var clockEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                clockEpochMs = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val timeFormat = remember { SimpleDateFormat("h:mm", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
    val timeText = remember(clockEpochMs) { timeFormat.format(Date(clockEpochMs)) }
    val dateText = remember(clockEpochMs) { dateFormat.format(Date(clockEpochMs)) }
    val pagerState = rememberPagerState(pageCount = { 2 })

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction }
            .collect { progress -> onPagerProgress(progress) }
    }

    val iconSize = state.settings.iconSizeDp.dp
    val iconPaddingDp = state.settings.iconPaddingPx.dp
    val dockColorWithOpacity = tokens.dockColor.copy(
        alpha = (state.settings.dockOpacity / 100f).coerceIn(0.2f, 1f)
    )
    val gridVerticalSpacing = (state.settings.iconPaddingPx + 2).dp
    val gridHorizontalSpacing = state.settings.iconPaddingPx.coerceAtMost(14).dp
    val showLabels = state.settings.showAppLabels

    Column(
        modifier = Modifier
            .fillMaxSize()
            .homeBlankSpaceGestures(
                topZonePercent = state.settings.topSwipeZonePercent,
                splitRatio = state.settings.splitPanelRatio / 100f,
                fallbackToSystemShade = state.settings.fallbackToSystemShade,
                vaultGestureMode = state.settings.vaultGestureMode,
                onOpenHomeMenu = { viewModel.setOverlay(ActiveOverlay.HOME_MENU) },
                onDoubleTapLock = { viewModel.onDoubleTapHomeBlankSpace() },
                onSwipeUpOpenDrawer = { viewModel.setOverlay(ActiveOverlay.DRAWER) },
                onSwipeDownSplitPanel = { viewModel.setActivePanel(it) },
                onOpenHiddenVaultGesture = { viewModel.openVaultByGesture() }
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Clock, Date, Phone Booster Pill & "Set default" pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.clickable {
                    runCatching {
                        context.startActivity(
                            Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            ) {
                Text(
                    timeText,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 42.sp
                    ),
                    color = Color.White
                )
                Text(
                    dateText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.86f)
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (state.settings.showHomeBooster) {
                    val boosterShape = RoundedCornerShape(14.dp)
                    val isFeedback = state.boostStatusBanner != null
                    Row(
                        modifier = Modifier
                            .clip(boosterShape)
                            .background(
                                if (isFeedback) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                else dockColorWithOpacity,
                                boosterShape
                            )
                            .border(
                                1.dp,
                                if (isFeedback) MaterialTheme.colorScheme.primary else tokens.borderColor,
                                boosterShape
                            )
                            .combinedClickable(
                                onClick = { viewModel.boostPhoneNow() },
                                onLongClick = { viewModel.setOverlay(ActiveOverlay.FREEZER) }
                            )
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = "Boost phone",
                            tint = if (isFeedback) Color(0xFF34D399) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = when {
                                state.boostStatusBanner != null -> state.boostStatusBanner
                                state.ramSnapshot.totalMb > 0 -> "Boost · ${state.ramSnapshot.usedPercent}% RAM"
                                else -> "Boost RAM"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.onScrimColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!state.isDefaultLauncher) {
                    val pillShape = RoundedCornerShape(14.dp)
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(tokens.dockColor, pillShape)
                            .border(1.dp, tokens.borderColor, pillShape)
                            .clickable { onRequestDefaultHome() }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            "Set default",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.onScrimColor
                        )
                    }
                }
            }
        }

        // Stacked Widget Card (3 interactive layers matching preview stack)
        if (state.settings.showStackedWidget) {
            val widgetShape = RoundedCornerShape(20.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(widgetShape)
                    .background(dockColorWithOpacity, widgetShape)
                    .border(1.dp, tokens.borderColor, widgetShape)
                    .clickable { viewModel.flipStackLayer() }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                when (state.activeStackLayer) {
                    0 -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                "At a Glance · $dateText",
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.onScrimColor
                            )
                            Text(
                                "Battery ${state.controlPanelState.batteryPercent}% · Swipe top corners for panels",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.secondaryTextColor
                            )
                        }
                    }
                    1 -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.BatteryStd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                if (state.settings.lowEndPerformanceMode) "Battery-Light Mode" else "Rich Effects Mode",
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.onScrimColor
                            )
                            Text(
                                "${state.allApps.size} apps · ${state.hiddenApps.size} hidden in Vault",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.secondaryTextColor
                            )
                        }
                    }
                    else -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                "Private Vault Gesture",
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.onScrimColor
                            )
                            Text(
                                "Pinch out or 2-finger swipe up on Home to open Hidden Vault",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.secondaryTextColor
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(tokens.borderColor)
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = tokens.secondaryTextColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            "Layer ${state.activeStackLayer + 1}/3",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.secondaryTextColor
                        )
                    }
                    Text(
                        "Tap to flip stack",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.secondaryTextColor
                    )
                }
            }
        }

        // Middle Area: Folders + Curated Home Pager (leaving breathing room for wallpaper)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.Center
        ) {
            if (state.isIndexingApps) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth(),
                    beyondViewportPageCount = 1
                ) { pageIdx ->
                    if (pageIdx == 0) {
                        val homeRows = remember(state.homeGridApps, state.settings.columns) {
                            state.homeGridApps.chunked(state.settings.columns)
                        }
                        val shownFolders = remember(state.effectiveFolders, state.settings.columns) {
                            state.effectiveFolders.take(state.settings.columns)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(gridVerticalSpacing)) {
                            if (shownFolders.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(gridHorizontalSpacing)
                                ) {
                                    shownFolders.forEach { folder ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            HomeFolderTile(
                                                folder = folder,
                                                appsByPackage = state.appsByPackage,
                                                tileColor = dockColorWithOpacity,
                                                onClick = { onOpenFolder(folder) }
                                            )
                                        }
                                    }
                                    repeat((state.settings.columns - shownFolders.size).coerceAtLeast(0)) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }

                            homeRows.forEach { rowApps ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(gridHorizontalSpacing)
                                ) {
                                    rowApps.forEach { app ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            AppIconTile(
                                                app = app,
                                                appIndexRepository = appIndexRepository,
                                                badgeCount = state.badges[app.packageName]?.count ?: 0,
                                                badgeStyle = state.settings.badgeStyle,
                                                textColor = Color.White,
                                                iconSize = iconSize,
                                                iconPadding = iconPaddingDp,
                                                iconShape = iconShape,
                                                showLabel = showLabels,
                                                onClick = { viewModel.launchApp(app) },
                                                onLongClick = { onAppLongPress(app) }
                                            )
                                        }
                                    }
                                    repeat((state.settings.columns - rowApps.size).coerceAtLeast(0)) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        val pageTwoRows = remember(state.homePageTwoApps, state.settings.columns) {
                            state.homePageTwoApps.chunked(state.settings.columns)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(gridVerticalSpacing)) {
                            pageTwoRows.forEach { rowApps ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(gridHorizontalSpacing)
                                ) {
                                    rowApps.forEach { app ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            AppIconTile(
                                                app = app,
                                                appIndexRepository = appIndexRepository,
                                                badgeCount = state.badges[app.packageName]?.count ?: 0,
                                                badgeStyle = state.settings.badgeStyle,
                                                textColor = Color.White,
                                                iconSize = iconSize,
                                                iconPadding = iconPaddingDp,
                                                iconShape = iconShape,
                                                showLabel = showLabels,
                                                onClick = { viewModel.launchApp(app) },
                                                onLongClick = { onAppLongPress(app) }
                                            )
                                        }
                                    }
                                    repeat((state.settings.columns - rowApps.size).coerceAtLeast(0)) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Page Dots + Search Pill + Dock + Bottom Hint
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(2) { idx ->
                    val selected = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .height(5.dp)
                            .width(if (selected) 16.dp else 5.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color.White else Color.White.copy(alpha = 0.45f))
                    )
                }
            }

            // Search Pill Bar + Settings Gear
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val searchShape = RoundedCornerShape(18.dp)
                val isVoiceAction = state.settings.homeButtonAction == "voice"
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(searchShape)
                        .background(dockColorWithOpacity, searchShape)
                        .border(1.dp, tokens.borderColor, searchShape)
                        .clickable {
                            if (isVoiceAction) {
                                VoiceCommandEngine.startListening(context)
                            } else {
                                viewModel.updateDrawerSearch("")
                                viewModel.setOverlay(ActiveOverlay.DRAWER)
                            }
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        if (isVoiceAction) Icons.Rounded.Mic else Icons.Rounded.Search,
                        contentDescription = if (isVoiceAction) "Voice AI" else "Search",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        if (isVoiceAction) "Ask Voice AI or speak a command" else "Search apps, math, or settings",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.secondaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val gearShape = RoundedCornerShape(16.dp)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(gearShape)
                        .background(dockColorWithOpacity, gearShape)
                        .border(1.dp, tokens.borderColor, gearShape)
                        .clickable { viewModel.setOverlay(ActiveOverlay.SETTINGS) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = tokens.onScrimColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Translucent 4-Slot Dock
            if (state.settings.dockVisible) {
                val dockShape = RoundedCornerShape(24.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(dockShape)
                        .background(dockColorWithOpacity, dockShape)
                        .border(1.dp, tokens.borderColor, dockShape)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    state.dockApps.forEach { app ->
                        Box(modifier = Modifier.weight(1f)) {
                            AppIconTile(
                                app = app,
                                appIndexRepository = appIndexRepository,
                                badgeCount = state.badges[app.packageName]?.count ?: 0,
                                badgeStyle = state.settings.badgeStyle,
                                showLabel = false,
                                iconSize = iconSize,
                                iconPadding = iconPaddingDp,
                                iconShape = iconShape,
                                textColor = tokens.onScrimColor,
                                onClick = { viewModel.launchApp(app) },
                                onLongClick = { onAppLongPress(app) }
                            )
                        }
                    }
                }
            }

            // Bottom Hint Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Controls",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.clickable { viewModel.setActivePanel(SplitPanelTarget.CONTROLS) }
                    )
                    Text(
                        "Freezer",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.clickable { viewModel.setOverlay(ActiveOverlay.FREEZER) }
                    )
                }
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.75f))
                        .clickable { viewModel.setOverlay(ActiveOverlay.DRAWER) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Drawer",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.clickable { viewModel.setOverlay(ActiveOverlay.DRAWER) }
                    )
                    Text(
                        "Vault",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.clickable { viewModel.setOverlay(ActiveOverlay.VAULT) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeFolderTile(
    folder: DrawerFolder,
    appsByPackage: Map<String, AppRecord>,
    tileColor: Color,
    onClick: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    val miniApps = remember(folder.packageNames, appsByPackage) {
        folder.packageNames.mapNotNull { appsByPackage[it] }.take(4)
    }
    val boxShape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .size(52.dp)
                .clip(boxShape)
                .background(tileColor, boxShape)
                .border(1.dp, tokens.borderColor, boxShape)
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (row in 0..1) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (col in 0..1) {
                        val item = miniApps.getOrNull(row * 2 + col)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(5.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item != null) {
                                Text(
                                    item.firstLetter,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            folder.name,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun HomeLayoutBottomSheet(
    isDefaultLauncher: Boolean,
    showStackedWidget: Boolean,
    frozenCount: Int,
    onDismiss: () -> Unit,
    onWallpaper: () -> Unit,
    onToggleWidget: () -> Unit,
    onOpenFreezer: () -> Unit,
    onSettings: () -> Unit,
    onSetDefault: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(onClick = onDismiss)
    ) {
        Surface(
            color = tokens.drawerBackgroundColor,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .border(1.dp, tokens.borderColor, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(enabled = false) {}
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(tokens.borderColor)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Home layout",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.onScrimColor
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = tokens.secondaryTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeSheetTile(
                        icon = Icons.Rounded.Wallpaper,
                        label = "Wallpaper",
                        highlighted = false,
                        onClick = onWallpaper,
                        modifier = Modifier.weight(1f)
                    )
                    HomeSheetTile(
                        icon = Icons.Rounded.Widgets,
                        label = if (showStackedWidget) "Hide widget" else "Show widget",
                        highlighted = false,
                        onClick = onToggleWidget,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeSheetTile(
                        icon = Icons.Rounded.AcUnit,
                        label = if (frozenCount > 0) "Freezer ($frozenCount)" else "App Freezer",
                        highlighted = false,
                        onClick = onOpenFreezer,
                        modifier = Modifier.weight(1f)
                    )
                    HomeSheetTile(
                        icon = Icons.Rounded.Settings,
                        label = "Launcher settings",
                        highlighted = false,
                        onClick = onSettings,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!isDefaultLauncher) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomeSheetTile(
                            icon = Icons.Rounded.Check,
                            label = "Set as default",
                            highlighted = true,
                            onClick = onSetDefault,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun HomeSheetTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalGridLaunchTokens.current
    val bg = if (highlighted) MaterialTheme.colorScheme.primary else tokens.cardColor
    val fg = if (highlighted) MaterialTheme.colorScheme.onPrimary else tokens.onScrimColor
    val tileShape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .height(74.dp)
            .clip(tileShape)
            .background(bg, tileShape)
            .border(1.dp, tokens.borderColor, tileShape)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AppDrawerOverlay(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    appIndexRepository: AppIndexRepository,
    iconShape: Shape,
    onOpenFolder: (DrawerFolder) -> Unit,
    onCreateFolder: () -> Unit,
    onAppLongPress: (AppRecord) -> Unit,
    onClose: () -> Unit
) {
    val tokens = LocalGridLaunchTokens.current
    val context = LocalContext.current
    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    val apps = state.visibleDrawerApps
    val activeLetters = state.drawerActiveLetters

    val mathResult = remember(state.drawerSearchQuery) {
        SearchUtils.evaluateMath(state.drawerSearchQuery)
    }
    val settingMatches = remember(state.drawerSearchQuery) {
        SearchUtils.matchQuickSettings(state.drawerSearchQuery)
    }

    var dragDownY by remember { mutableFloatStateOf(0f) }
    var overscrollDownY by remember { mutableFloatStateOf(0f) }
    var overscrollUpY by remember { mutableFloatStateOf(0f) }
    var bottomSwipeUpY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(gridState.isScrollInProgress) {
        if (!gridState.isScrollInProgress) {
            overscrollDownY = 0f
            overscrollUpY = 0f
        }
    }

    val swipeDrawerNestedScroll = remember(gridState) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                // Swipe DOWN when already at the top of the app drawer -> dismiss drawer
                if (available.y > 0f && consumed.y == 0f && !gridState.canScrollBackward) {
                    overscrollDownY += available.y
                    if (overscrollDownY > 70f) {
                        overscrollDownY = 0f
                        onClose()
                    }
                } else if (available.y < 0f && consumed.y == 0f && !gridState.canScrollForward) {
                    overscrollUpY += available.y
                    if (overscrollUpY < -110f) {
                        overscrollUpY = 0f
                        onClose()
                    }
                } else if (consumed.y != 0f) {
                    overscrollDownY = 0f
                    overscrollUpY = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (available.y > 420f && consumed.y == 0f && !gridState.canScrollBackward) {
                    onClose()
                }
                overscrollDownY = 0f
                overscrollUpY = 0f
                return Velocity.Zero
            }
        }
    }

    val iconSize = state.settings.iconSizeDp.dp
    val iconPaddingDp = state.settings.iconPaddingPx.dp
    val showLabels = state.settings.showAppLabels
    val drawerBgColor = tokens.drawerBackgroundColor.copy(
        alpha = (state.settings.drawerOpacity / 100f).coerceIn(0.55f, 1f)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(drawerBgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 8.dp, start = 14.dp, end = 6.dp, bottom = 6.dp)
    ) {
        // Header wrapper: swiping down anywhere above the app grid closes the drawer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { _, dragAmount ->
                            if (dragAmount > 0f) {
                                dragDownY += dragAmount
                                if (dragDownY > 65f) {
                                    dragDownY = 0f
                                    onClose()
                                }
                            } else {
                                dragDownY = 0f
                            }
                        },
                        onDragEnd = { dragDownY = 0f },
                        onDragCancel = { dragDownY = 0f }
                    )
                }
        ) {
            // Top Drag Handle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClose)
                    .padding(bottom = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(tokens.borderColor)
                )
            }

            // Fast Lightweight Search Bar + New Folder Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val searchShape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(searchShape)
                    .background(tokens.cardColor, searchShape)
                    .border(1.dp, tokens.borderColor, searchShape)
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
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (state.drawerSearchQuery.isEmpty()) {
                        Text(
                            "Search apps, 24*7, or settings",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.secondaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = state.drawerSearchQuery,
                        onValueChange = { viewModel.updateDrawerSearch(it) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.onScrimColor),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (state.drawerSearchQuery.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = tokens.secondaryTextColor,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { viewModel.updateDrawerSearch("") }
                    )
                }
            }

            val folderBtnShape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(folderBtnShape)
                    .background(tokens.cardColor, folderBtnShape)
                    .border(1.dp, tokens.borderColor, folderBtnShape)
                    .clickable(onClick = onCreateFolder),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.CreateNewFolder,
                    contentDescription = "New folder",
                    tint = tokens.onScrimColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Instant Math & Quick Settings Results when typing
        if (mathResult != null) {
            Spacer(Modifier.height(8.dp))
            val calcShape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp)
                    .clip(calcShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), calcShape)
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), calcShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Rounded.Calculate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    "${state.drawerSearchQuery.trim()} = $mathResult",
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.onScrimColor
                )
            }
        }

        if (settingMatches.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                settingMatches.forEach { shortcut ->
                    val sShape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .clip(sShape)
                            .background(tokens.cardColor, sShape)
                            .border(1.dp, tokens.borderColor, sShape)
                            .clickable { SearchUtils.openQuickSetting(context, shortcut.action) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            shortcut.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.onScrimColor
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Sort & Categories Bar (A-Z | Recent | Usage ... Categories)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val chipShape = RoundedCornerShape(10.dp)
                listOf("az" to "A-Z", "recent" to "Recent", "usage" to "Usage").forEach { (id, label) ->
                    val selected = state.settings.drawerSortMode == id
                    Box(
                        modifier = Modifier
                            .clip(chipShape)
                            .background(if (selected) tokens.cardColor else Color.Transparent, chipShape)
                            .border(
                                1.dp,
                                if (selected) tokens.borderColor else Color.Transparent,
                                chipShape
                            )
                            .clickable { viewModel.setDrawerSortMode(id) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) tokens.onScrimColor else tokens.secondaryTextColor
                        )
                    }
                }
            }

            val catShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .clip(catShape)
                    .background(
                        if (state.settings.drawerShowCategories) MaterialTheme.colorScheme.primary else tokens.cardColor,
                        catShape
                    )
                    .border(1.dp, tokens.borderColor, catShape)
                    .clickable { viewModel.toggleDrawerCategories() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    "Categories",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.settings.drawerShowCategories) MaterialTheme.colorScheme.onPrimary else tokens.onScrimColor
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        } // end header swipe-down wrapper

        // Main Drawer Content + Right-Edge A-Z Fast Scroller
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(state.settings.columns),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .nestedScroll(swipeDrawerNestedScroll),
                verticalArrangement = Arrangement.spacedBy((state.settings.iconPaddingPx + 4).dp),
                horizontalArrangement = Arrangement.spacedBy(state.settings.iconPaddingPx.coerceAtMost(14).dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                if (state.effectiveFolders.isNotEmpty() && state.drawerSearchQuery.isBlank()) {
                    item(
                        span = { GridItemSpan(state.settings.columns) },
                        key = "folders_hdr",
                        contentType = "folder_row"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Custom folders · ${state.effectiveFolders.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.secondaryTextColor
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(items = state.effectiveFolders, key = { it.id }) { folder ->
                                    val folderChipShape = RoundedCornerShape(14.dp)
                                    Row(
                                        modifier = Modifier
                                            .clip(folderChipShape)
                                            .background(tokens.cardColor, folderChipShape)
                                            .border(1.dp, tokens.borderColor, folderChipShape)
                                            .clickable { onOpenFolder(folder) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                folder.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = tokens.onScrimColor
                                            )
                                            Text(
                                                "${folder.packageNames.size} apps",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tokens.secondaryTextColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.settings.drawerShowCategories && state.drawerSearchQuery.isBlank()) {
                    val userApps = state.drawerUserApps
                    val systemApps = state.drawerSystemApps
                    if (userApps.isNotEmpty()) {
                        item(
                            span = { GridItemSpan(state.settings.columns) },
                            key = "cat_user",
                            contentType = "section_header"
                        ) {
                            Text("Installed (${userApps.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        items(
                            items = userApps,
                            key = { "u_${it.stableKey}" },
                            contentType = { "app_icon" }
                        ) { app ->
                            AppIconTile(
                                app = app,
                                appIndexRepository = appIndexRepository,
                                badgeCount = state.badges[app.packageName]?.count ?: 0,
                                badgeStyle = state.settings.badgeStyle,
                                textColor = tokens.onScrimColor,
                                iconSize = iconSize,
                                iconPadding = iconPaddingDp,
                                iconShape = iconShape,
                                showLabel = showLabels,
                                onClick = { viewModel.launchApp(app) },
                                onLongClick = { onAppLongPress(app) }
                            )
                        }
                    }
                    if (systemApps.isNotEmpty()) {
                        item(
                            span = { GridItemSpan(state.settings.columns) },
                            key = "cat_sys",
                            contentType = "section_header"
                        ) {
                            Text("System (${systemApps.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        items(
                            items = systemApps,
                            key = { "s_${it.stableKey}" },
                            contentType = { "app_icon" }
                        ) { app ->
                            AppIconTile(
                                app = app,
                                appIndexRepository = appIndexRepository,
                                badgeCount = state.badges[app.packageName]?.count ?: 0,
                                badgeStyle = state.settings.badgeStyle,
                                textColor = tokens.onScrimColor,
                                iconSize = iconSize,
                                iconPadding = iconPaddingDp,
                                iconShape = iconShape,
                                showLabel = showLabels,
                                onClick = { viewModel.launchApp(app) },
                                onLongClick = { onAppLongPress(app) }
                            )
                        }
                    }
                } else {
                    items(
                        items = apps,
                        key = { it.stableKey },
                        contentType = { "app_icon" }
                    ) { app ->
                        AppIconTile(
                            app = app,
                            appIndexRepository = appIndexRepository,
                            badgeCount = state.badges[app.packageName]?.count ?: 0,
                            badgeStyle = state.settings.badgeStyle,
                            textColor = tokens.onScrimColor,
                            iconSize = iconSize,
                            iconPadding = iconPaddingDp,
                            iconShape = iconShape,
                            showLabel = showLabels,
                            onClick = { viewModel.launchApp(app) },
                            onLongClick = { onAppLongPress(app) }
                        )
                    }
                }
            }

            // Right-Edge A-Z Alphabet Fast Scroller
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(start = 2.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ALPHABET_INDEX.forEach { letter ->
                    val hasApps = letter in activeLetters
                    Text(
                        text = letter,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = if (hasApps) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (hasApps) tokens.onScrimColor else tokens.secondaryTextColor.copy(alpha = 0.35f),
                        modifier = Modifier
                            .clickable(enabled = hasApps) {
                                val targetIdx = state.drawerLetterIndex[letter]
                                if (targetIdx != null) {
                                    val headerOffset = if (state.effectiveFolders.isNotEmpty() && state.drawerSearchQuery.isBlank()) 1 else 0
                                    coroutineScope.launch {
                                        if (state.settings.lowEndPerformanceMode || state.settings.animationSpeed == "instant") {
                                            gridState.scrollToItem(targetIdx + headerOffset)
                                        } else {
                                            gridState.animateScrollToItem(targetIdx + headerOffset)
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 4.dp)
                    )
                }
            }
        }

        // Bottom Swipe-Up-to-Home Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 8.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { _, dragAmount ->
                            bottomSwipeUpY += dragAmount
                            if (bottomSwipeUpY < -60f) {
                                bottomSwipeUpY = 0f
                                onClose()
                            }
                        },
                        onDragEnd = { bottomSwipeUpY = 0f },
                        onDragCancel = { bottomSwipeUpY = 0f }
                    )
                }
                .clickable(onClick = onClose)
                .padding(top = 6.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(tokens.onScrimColor.copy(alpha = 0.55f))
            )
            Text(
                "Swipe down at top to close",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = tokens.secondaryTextColor
            )
        }
    }
}

private fun resolveIconShape(shapeKey: String): Shape = when (shapeKey) {
    "circle" -> CircleShape
    "squircle" -> RoundedCornerShape(18.dp)
    else -> RoundedCornerShape(14.dp)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppIconTile(
    app: AppRecord,
    appIndexRepository: AppIndexRepository,
    badgeCount: Int,
    badgeStyle: String = "numeric",
    textColor: Color,
    iconSize: Dp = 48.dp,
    iconPadding: Dp = 10.dp,
    iconShape: Shape = RoundedCornerShape(14.dp),
    showLabel: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    var iconBitmap by remember(app.stableKey) {
        mutableStateOf<ImageBitmap?>(appIndexRepository.getCachedIcon(app))
    }

    if (iconBitmap == null) {
        LaunchedEffect(app.stableKey) {
            iconBitmap = appIndexRepository.loadIconBitmap(app)
        }
    }

    val verticalPad = (iconPadding * 0.45f).coerceIn(2.dp, 12.dp)
    val horizontalPad = (iconPadding * 0.25f).coerceIn(1.dp, 8.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = verticalPad, horizontal = horizontalPad),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            val bmp = iconBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = app.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(iconSize)
                        .clip(iconShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .clip(iconShape)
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

            if (badgeCount > 0 && badgeStyle != "off") {
                if (badgeStyle == "dot") {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(1.dp, Color.Black.copy(alpha = 0.35f), CircleShape)
                    )
                } else {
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
