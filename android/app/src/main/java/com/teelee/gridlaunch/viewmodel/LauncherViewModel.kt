package com.teelee.gridlaunch.viewmodel

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.teelee.gridlaunch.data.AppIndexRepository
import com.teelee.gridlaunch.data.AppRecord
import com.teelee.gridlaunch.data.BackupManager
import com.teelee.gridlaunch.data.DrawerFolder
import com.teelee.gridlaunch.data.LauncherPreferencesStore
import com.teelee.gridlaunch.data.PersistedLauncherSettings
import com.teelee.gridlaunch.os.ActiveNotificationItem
import com.teelee.gridlaunch.os.AppFreezerManager
import com.teelee.gridlaunch.os.BadgeSnapshot
import com.teelee.gridlaunch.os.BatterySaverMonitor
import com.teelee.gridlaunch.os.ControlPanelManager
import com.teelee.gridlaunch.os.ControlPanelState
import com.teelee.gridlaunch.os.ControlPanelTileLibrary
import com.teelee.gridlaunch.os.ControlTileSpec
import com.teelee.gridlaunch.os.DirectBootHelper
import com.teelee.gridlaunch.os.GridLockAccessibilityService
import com.teelee.gridlaunch.os.GridNotificationListener
import com.teelee.gridlaunch.os.LauncherPermissionsManager
import com.teelee.gridlaunch.os.PermissionChecklistStatus
import com.teelee.gridlaunch.os.RamSnapshot
import com.teelee.gridlaunch.os.VoiceActivationService
import com.teelee.gridlaunch.os.WallpaperCatalog
import com.teelee.gridlaunch.os.WallpaperSetterManager
import com.teelee.gridlaunch.os.WallpaperTarget
import com.teelee.gridlaunch.security.KeystoreLockManager
import com.teelee.gridlaunch.theme.ThemeMode
import com.teelee.gridlaunch.ui.SplitPanelTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class ActiveOverlay {
    NONE,
    DRAWER,
    SETTINGS,
    VAULT,
    FREEZER,
    ABOUT,
    HOME_MENU,
    VOICE_ONBOARDING,
    VOICE_SETUP,
    VOICE_LIMITS
}

enum class PendingPermissionPrompt {
    NONE,
    WRITE_SETTINGS,
    NOTIFICATION_POLICY,
    NOTIFICATION_LISTENER,
    ACCESSIBILITY_LOCK_OR_SHOT
}

@Immutable
data class LauncherUiState(
    val settings: PersistedLauncherSettings = PersistedLauncherSettings(),
    val themeMode: ThemeMode = ThemeMode.DARK,
    val wallpaperBackdrop: ImageBitmap? = null,
    val isDefaultLauncher: Boolean = false,
    val isPowerSaveActive: Boolean = false,
    val isIndexingApps: Boolean = true,
    val allApps: List<AppRecord> = emptyList(),
    val drawerSearchQuery: String = "",
    val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
    val activePanel: SplitPanelTarget = SplitPanelTarget.NONE,
    val isEditingControlPanel: Boolean = false,
    val controlPanelState: ControlPanelState = ControlPanelState(),
    val notifications: List<ActiveNotificationItem> = emptyList(),
    val badges: Map<String, BadgeSnapshot> = emptyMap(),
    val hasNotificationListenerAccess: Boolean = false,
    val permissionChecklist: PermissionChecklistStatus = PermissionChecklistStatus(),
    val pendingPermissionPrompt: PendingPermissionPrompt = PendingPermissionPrompt.NONE,
    val toastMessage: String? = null,
    val isVaultUnlocked: Boolean = false,
    val activeStackLayer: Int = 0,
    val ramSnapshot: RamSnapshot = RamSnapshot(),
    val isBoostingRam: Boolean = false,
    val boostStatusBanner: String? = null,
    // Precomputed memoized slices so Compose never filters/sorts lists per frame
    val appsByPackage: Map<String, AppRecord> = emptyMap(),
    val nonHiddenApps: List<AppRecord> = emptyList(),
    val visibleDrawerApps: List<AppRecord> = emptyList(),
    val drawerUserApps: List<AppRecord> = emptyList(),
    val drawerSystemApps: List<AppRecord> = emptyList(),
    val drawerActiveLetters: Set<String> = emptySet(),
    val drawerLetterIndex: Map<String, Int> = emptyMap(),
    val hiddenApps: List<AppRecord> = emptyList(),
    val frozenApps: List<AppRecord> = emptyList(),
    val dockApps: List<AppRecord> = emptyList(),
    val homeGridApps: List<AppRecord> = emptyList(),
    val homePageTwoApps: List<AppRecord> = emptyList(),
    val effectiveFolders: List<DrawerFolder> = emptyList(),
    val orderedControlTiles: List<ControlTileSpec> = emptyList(),
    val hiddenControlTileIds: Set<String> = ControlPanelTileLibrary.DEFAULT_HIDDEN,
    val activeControlTiles: List<ControlTileSpec> = emptyList(),
    val hiddenControlTiles: List<ControlTileSpec> = emptyList()
)

private const val SELF_LAUNCHER_PKG = "com.teelee.gridlaunch"

private fun LauncherUiState.recomputeAppSlices(): LauncherUiState {
    val hiddenSet = settings.hiddenPackages
    val nonHidden = if (hiddenSet.isEmpty()) allApps else allApps.filter { it.packageName !in hiddenSet }
    val hidden = if (hiddenSet.isEmpty()) emptyList() else allApps.filter { it.packageName in hiddenSet }
    val byPkg = allApps.associateBy { it.packageName }
    val nonHiddenByPkg = if (hiddenSet.isEmpty()) byPkg else nonHidden.associateBy { it.packageName }

    val computedDock = computeDockApps(nonHidden, nonHiddenByPkg, settings.dockPackages)
    val dockSet = computedDock.mapTo(HashSet()) { it.packageName }

    val homeSlotBudget = (settings.columns * (settings.rows - 2).coerceAtLeast(2)).coerceIn(6, 16)
    val computedHome = computeHomeGridApps(nonHidden, nonHiddenByPkg, settings.homePackages, dockSet, homeSlotBudget)
    val homeSet = computedHome.mapTo(HashSet()) { it.packageName }
    val pageTwo = nonHidden
        .filter { it.packageName != SELF_LAUNCHER_PKG && it.packageName !in dockSet && it.packageName !in homeSet }
        .take((settings.columns * 2).coerceAtLeast(4))

    val computedFolders = computeEffectiveFolders(nonHidden, settings)

    val query = drawerSearchQuery.trim()
    val filteredDrawer = if (query.isEmpty()) {
        nonHidden
    } else {
        nonHidden.filter { it.label.contains(query, ignoreCase = true) }
    }
    val sortedDrawer = when (settings.drawerSortMode) {
        "recent" -> filteredDrawer.sortedByDescending { !it.isSystemApp }
        else -> filteredDrawer
    }
    val userApps = sortedDrawer.filter { !it.isSystemApp }
    val sysApps = sortedDrawer.filter { it.isSystemApp }

    val activeLetters = HashSet<String>(26)
    val letterIndex = HashMap<String, Int>(26)
    sortedDrawer.forEachIndexed { idx, app ->
        val letter = app.firstLetter
        activeLetters.add(letter)
        if (letter !in letterIndex) {
            letterIndex[letter] = idx
        }
    }

    val frozenSet = settings.frozenPackages
    val frozenList = if (frozenSet.isEmpty()) emptyList() else nonHidden.filter { it.packageName in frozenSet }

    return copy(
        appsByPackage = byPkg,
        nonHiddenApps = nonHidden,
        visibleDrawerApps = sortedDrawer,
        drawerUserApps = userApps,
        drawerSystemApps = sysApps,
        drawerActiveLetters = activeLetters,
        drawerLetterIndex = letterIndex,
        hiddenApps = hidden,
        frozenApps = frozenList,
        dockApps = computedDock,
        homeGridApps = computedHome,
        homePageTwoApps = pageTwo,
        effectiveFolders = computedFolders
    )
}

private fun LauncherUiState.recomputeControlTiles(): LauncherUiState {
    val compatible = ControlPanelTileLibrary.compatibleTiles(Build.VERSION.SDK_INT)
    val byId = compatible.associateBy { it.id }
    val savedOrder = settings.controlPanelTileOrder
        .split(",")
        .filter { it.isNotBlank() && it in byId }
    val missing = compatible.map { it.id }.filter { it !in savedOrder }
    val ordered = (savedOrder + missing).mapNotNull { byId[it] }
    val hiddenIds = if (settings.controlPanelHiddenTiles.isBlank() && settings.controlPanelTileOrder.isBlank()) {
        ControlPanelTileLibrary.DEFAULT_HIDDEN
    } else {
        settings.controlPanelHiddenTiles.split(",").filter { it.isNotBlank() }.toSet()
    }
    return copy(
        orderedControlTiles = ordered,
        hiddenControlTileIds = hiddenIds,
        activeControlTiles = ordered.filter { it.id !in hiddenIds },
        hiddenControlTiles = ordered.filter { it.id in hiddenIds }
    )
}

private fun computeDockApps(
    available: List<AppRecord>,
    byPkg: Map<String, AppRecord>,
    savedDockPackages: List<String>
): List<AppRecord> {
    if (available.isEmpty()) return emptyList()
    if (savedDockPackages.isNotEmpty()) {
        val pinned = savedDockPackages.mapNotNull { byPkg[it] }
        if (pinned.isNotEmpty()) return pinned.take(4)
    }
    val preferredMatchers = listOf(
        listOf("dialer", "phone", "contacts"),
        listOf("messaging", "messages", "sms"),
        listOf("chrome", "browser", "firefox", "opera"),
        listOf("camera")
    )
    val chosen = ArrayList<AppRecord>(4)
    val autoPool = available.filter { it.packageName != SELF_LAUNCHER_PKG }
    preferredMatchers.forEach { keywords ->
        val match = autoPool.firstOrNull { app ->
            app !in chosen && keywords.any { kw ->
                app.label.contains(kw, ignoreCase = true) ||
                    app.packageName.contains(kw, ignoreCase = true)
            }
        }
        if (match != null) chosen += match
    }
    autoPool.forEach { app ->
        if (chosen.size < 4 && app !in chosen) chosen += app
    }
    return chosen.take(4)
}

private fun computeHomeGridApps(
    available: List<AppRecord>,
    byPkg: Map<String, AppRecord>,
    savedHomePackages: List<String>,
    dockSet: Set<String>,
    maxCount: Int
): List<AppRecord> {
    if (available.isEmpty()) return emptyList()
    if (savedHomePackages.isNotEmpty()) {
        return savedHomePackages.mapNotNull { byPkg[it] }
    }
    val autoPool = available.filter { it.packageName != SELF_LAUNCHER_PKG && it.packageName !in dockSet }
    val keywords = listOf("photos", "gallery", "keep", "notes", "calendar", "files", "clock", "calculator", "play store", "gmail")
    val picked = ArrayList<AppRecord>(maxCount)
    val defaultTarget = maxCount.coerceAtMost(8)
    keywords.forEach { kw ->
        if (picked.size < defaultTarget) {
            val match = autoPool.firstOrNull { app ->
                app !in picked &&
                    (app.label.contains(kw, ignoreCase = true) || app.packageName.contains(kw, ignoreCase = true))
            }
            if (match != null) picked += match
        }
    }
    autoPool.forEach { app ->
        if (picked.size < defaultTarget && app !in picked) picked += app
    }
    return picked
}

private fun computeEffectiveFolders(
    available: List<AppRecord>,
    settings: PersistedLauncherSettings
): List<DrawerFolder> {
    if (settings.foldersInitialized || settings.folders.isNotEmpty()) {
        return settings.folders
    }
    if (available.isEmpty()) return emptyList()
    val workKeywords = listOf("calendar", "keep", "notes", "gmail", "files", "drive", "docs", "contacts")
    val mediaKeywords = listOf("photos", "gallery", "music", "player", "radio", "youtube", "play games", "camera")
    val workPkgs = available
        .filter { app -> workKeywords.any { app.label.contains(it, ignoreCase = true) || app.packageName.contains(it, ignoreCase = true) } }
        .take(4)
        .map { it.packageName }
    val mediaPkgs = available
        .filter { app -> app.packageName !in workPkgs && mediaKeywords.any { app.label.contains(it, ignoreCase = true) || app.packageName.contains(it, ignoreCase = true) } }
        .take(4)
        .map { it.packageName }

    return buildList {
        if (workPkgs.isNotEmpty()) add(DrawerFolder("daily_work", "Daily Work", workPkgs))
        if (mediaPkgs.isNotEmpty()) add(DrawerFolder("offline_media", "Offline Media", mediaPkgs))
    }
}

class LauncherViewModel(
    private val appContext: Context,
    private val savedState: SavedStateHandle,
    val appIndexRepository: AppIndexRepository,
    private val preferencesStore: LauncherPreferencesStore,
    private val controlPanelManager: ControlPanelManager,
    private val wallpaperSetterManager: WallpaperSetterManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(LauncherUiState().recomputeControlTiles())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private var lastIndexedUptimeMs: Long = 0L
    private var prewarmJob: Job? = null
    private var lastDecodedPresetKey: String? = null
    private var wallpaperDecodeJob: Job? = null

    init {
        val defaultSettings = PersistedLauncherSettings()
        refreshBuiltInBackdrop(defaultSettings.wallpaperPresetId, defaultSettings.lowEndPerformanceMode)

        viewModelScope.launch {
            if (!DirectBootHelper.isUnlocked.value) {
                DirectBootHelper.isUnlocked.filter { it }.first()
                refreshInstalledAppsAsync(force = true)
                syncSystemStates()
            }
            preferencesStore.settingsFlow.collect { prefs ->
                _uiState.update { current ->
                    current.copy(
                        settings = prefs,
                        themeMode = ThemeMode.fromString(prefs.themeMode)
                    ).recomputeAppSlices().recomputeControlTiles()
                }
                refreshBuiltInBackdrop(prefs.wallpaperPresetId, prefs.lowEndPerformanceMode)
                syncBuiltInWallpaperToSystemHomeIfNeeded(
                    presetId = prefs.wallpaperPresetId,
                    lastSyncedPreset = prefs.lastSyncedSystemWallpaperPreset
                )
            }
        }
        viewModelScope.launch {
            GridNotificationListener.notifications.collect { list ->
                _uiState.update { it.copy(notifications = list) }
            }
        }
        viewModelScope.launch {
            GridNotificationListener.badges.collect { map ->
                _uiState.update { it.copy(badges = map) }
            }
        }
        viewModelScope.launch {
            BatterySaverMonitor.isPowerSaveMode.collect { active ->
                _uiState.update { it.copy(isPowerSaveActive = active) }
            }
        }
        refreshInstalledAppsAsync(force = true)
        syncSystemStates()
    }

    private var syncWallpaperAttemptedForPreset: String? = null

    private fun syncBuiltInWallpaperToSystemHomeIfNeeded(presetId: String, lastSyncedPreset: String) {
        if (presetId == "system" || presetId == lastSyncedPreset || presetId == syncWallpaperAttemptedForPreset) return
        val resId = WallpaperCatalog.find(presetId).drawableResId ?: return
        syncWallpaperAttemptedForPreset = presetId
        viewModelScope.launch {
            wallpaperSetterManager.applyBuiltInToSystem(resId, WallpaperTarget.HOME)
                .onSuccess { preferencesStore.setLastSyncedSystemWallpaperPreset(presetId) }
        }
    }

    private fun refreshBuiltInBackdrop(presetId: String, lowEndMode: Boolean) {
        val cacheKey = "$presetId|$lowEndMode"
        if (cacheKey == lastDecodedPresetKey) return
        lastDecodedPresetKey = cacheKey
        wallpaperDecodeJob?.cancel()

        val preset = WallpaperCatalog.find(presetId)
        val resId = preset.drawableResId
        if (resId == null) {
            _uiState.update { it.copy(wallpaperBackdrop = null) }
            return
        }
        wallpaperDecodeJob = viewModelScope.launch {
            val bmp = wallpaperSetterManager.decodeBuiltInBackdrop(resId, lowEndMode)
            _uiState.update { it.copy(wallpaperBackdrop = bmp) }
        }
    }

    fun refreshInstalledAppsAsync(force: Boolean = false) {
        val now = SystemClock.uptimeMillis()
        if (!force && lastIndexedUptimeMs > 0L && (now - lastIndexedUptimeMs) < 60_000L) {
            return
        }
        lastIndexedUptimeMs = now
        viewModelScope.launch {
            val apps = appIndexRepository.loadInstalledAppsOnIo()
            _uiState.update { current ->
                current.copy(allApps = apps, isIndexingApps = false).recomputeAppSlices()
            }
            prewarmJob?.cancel()
            prewarmJob = viewModelScope.launch {
                val warmLimit = if (_uiState.value.settings.lowEndPerformanceMode) 48 else 96
                appIndexRepository.prewarmIcons(apps, limit = warmLimit)
            }
        }
    }

    fun syncSystemStates() {
        viewModelScope.launch {
            val (panelState, checklist, defaultHome) = withContext(Dispatchers.Default) {
                Triple(
                    controlPanelManager.readCurrentState(),
                    runCatching { LauncherPermissionsManager.readChecklistStatus(appContext) }
                        .getOrDefault(PermissionChecklistStatus()),
                    runCatching { LauncherPermissionsManager.isDefaultLauncher(appContext) }
                        .getOrDefault(true)
                )
            }
            if (!DirectBootHelper.isUserUnlocked(appContext)) {
                _uiState.update { current ->
                    current.copy(
                        controlPanelState = panelState,
                        isDefaultLauncher = defaultHome
                    )
                }
                return@launch
            }
            val currentSettings = preferencesStore.settingsFlow.first()
            val shouldAutoOpenOnboarding = defaultHome &&
                !currentSettings.voiceOnboardingShown &&
                _uiState.value.activeOverlay == ActiveOverlay.NONE

            if (shouldAutoOpenOnboarding) {
                preferencesStore.markVoiceOnboardingShown(true)
            }

            BatterySaverMonitor.refreshNow(showNoticeIfNewlyPaused = false)
            VoiceActivationService.syncServiceState(
                appContext,
                currentSettings.voiceActivationMode,
                currentSettings.respectBatterySaver
            )

            val ramSnap = withContext(Dispatchers.Default) {
                AppFreezerManager.readRamSnapshot(appContext)
            }

            _uiState.update { current ->
                current.copy(
                    controlPanelState = panelState,
                    hasNotificationListenerAccess = checklist.notificationAccessGranted,
                    permissionChecklist = checklist,
                    isDefaultLauncher = defaultHome,
                    ramSnapshot = ramSnap,
                    activeOverlay = if (shouldAutoOpenOnboarding) ActiveOverlay.VOICE_ONBOARDING else current.activeOverlay
                )
            }
        }
    }

    fun launchApp(app: AppRecord) {
        if (app.packageName == appContext.packageName) {
            onGridLaunchIconTapped(fromExternalLauncherIntent = false)
            return
        }
        if (app.packageName in _uiState.value.settings.frozenPackages) {
            viewModelScope.launch { preferencesStore.setPackageFrozen(app.packageName, false) }
            showToast("Unfroze & opening ${app.label}")
        }
        if (!appIndexRepository.launchApp(app)) {
            showToast("Unable to open ${app.label}")
        }
    }

    fun onGridLaunchIconTapped(fromExternalLauncherIntent: Boolean) {
        viewModelScope.launch {
            if (!DirectBootHelper.isUserUnlocked(appContext)) return@launch
            if (!fromExternalLauncherIntent) {
                preferencesStore.markFirstIconLaunchCompleted(true)
                setOverlay(ActiveOverlay.SETTINGS)
                return@launch
            }
            val prefs = preferencesStore.settingsFlow.first()
            if (!prefs.hasCompletedFirstIconLaunch) {
                preferencesStore.markFirstIconLaunchCompleted(true)
                // First open after fresh install: leave Home screen as it is now
            } else {
                setOverlay(ActiveOverlay.SETTINGS)
            }
        }
    }

    fun onHomeIntentReceived() {
        _uiState.update { current ->
            current.copy(
                activeOverlay = ActiveOverlay.NONE,
                activePanel = SplitPanelTarget.NONE,
                isEditingControlPanel = false,
                isVaultUnlocked = false
            )
        }
    }

    fun launchHiddenApp(app: AppRecord) {
        if (!LauncherPermissionsManager.launchHiddenAppFromVault(appContext, app.packageName)) {
            showToast("Unable to open ${app.label}")
        }
    }

    fun setOverlay(overlay: ActiveOverlay) {
        _uiState.update {
            it.copy(
                activeOverlay = overlay,
                isVaultUnlocked = if (overlay == ActiveOverlay.VAULT) it.isVaultUnlocked else false
            )
        }
    }

    fun openVaultByGesture() {
        if (_uiState.value.settings.vaultGestureMode == "off") return
        setOverlay(ActiveOverlay.VAULT)
    }

    fun setActivePanel(target: SplitPanelTarget) {
        if (target == SplitPanelTarget.SYSTEM_SHADE) {
            if (!controlPanelManager.openNativeSystemShade()) {
                showToast("Enable Accessibility or swipe from status bar for system shade")
            }
            return
        }
        if (target != SplitPanelTarget.NONE) {
            syncSystemStates()
        }
        _uiState.update {
            it.copy(
                activePanel = target,
                isEditingControlPanel = if (target == SplitPanelTarget.NONE) false else it.isEditingControlPanel
            )
        }
    }

    fun setEditingControlPanel(editing: Boolean) {
        _uiState.update { it.copy(isEditingControlPanel = editing) }
    }

    fun flipStackLayer() {
        _uiState.update { it.copy(activeStackLayer = (it.activeStackLayer + 1) % 3) }
    }

    fun toggleStackedWidget() {
        val next = !_uiState.value.settings.showStackedWidget
        viewModelScope.launch { preferencesStore.setShowStackedWidget(next) }
    }

    fun toggleHomePin(packageName: String) {
        val current = _uiState.value.homeGridApps.map { it.packageName }.toMutableList()
        if (packageName in current) {
            current.remove(packageName)
            showToast("Removed from Home")
        } else {
            current.add(packageName)
            showToast("Pinned to Home")
        }
        viewModelScope.launch { preferencesStore.setHomePackages(current) }
    }

    fun toggleDockPin(packageName: String) {
        val current = _uiState.value.dockApps.map { it.packageName }.toMutableList()
        if (packageName in current) {
            current.remove(packageName)
            showToast("Removed from Dock")
        } else {
            if (current.size >= 4) current.removeAt(current.lastIndex)
            current.add(packageName)
            showToast("Pinned to Dock")
        }
        viewModelScope.launch { preferencesStore.setDockPackages(current) }
    }

    fun createFolder(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val existing = _uiState.value.effectiveFolders.toMutableList()
        existing += DrawerFolder(
            id = "folder_${System.currentTimeMillis()}",
            name = trimmed,
            packageNames = emptyList()
        )
        viewModelScope.launch {
            preferencesStore.saveFolders(existing)
            showToast("Created folder $trimmed")
        }
    }

    fun toggleAppInFolder(folderId: String, packageName: String) {
        val updated = _uiState.value.effectiveFolders.map { folder ->
            if (folder.id != folderId) {
                folder
            } else {
                val next = if (packageName in folder.packageNames) {
                    folder.packageNames - packageName
                } else {
                    folder.packageNames + packageName
                }
                folder.copy(packageNames = next)
            }
        }
        viewModelScope.launch { preferencesStore.saveFolders(updated) }
    }

    fun deleteFolder(folderId: String) {
        val updated = _uiState.value.effectiveFolders.filterNot { it.id == folderId }
        viewModelScope.launch {
            preferencesStore.saveFolders(updated)
            showToast("Folder removed")
        }
    }

    fun setDrawerSortMode(mode: String) {
        viewModelScope.launch { preferencesStore.setDrawerSortMode(mode) }
    }

    fun toggleDrawerCategories() {
        val next = !_uiState.value.settings.drawerShowCategories
        viewModelScope.launch { preferencesStore.setDrawerShowCategories(next) }
    }

    fun updateDrawerSearch(query: String) {
        _uiState.update { current ->
            if (current.drawerSearchQuery == query) current
            else current.copy(drawerSearchQuery = query).recomputeAppSlices()
        }
    }

    fun dismissPermissionPrompt() {
        _uiState.update { it.copy(pendingPermissionPrompt = PendingPermissionPrompt.NONE) }
    }

    fun confirmPermissionPrompt(prompt: PendingPermissionPrompt) {
        _uiState.update { it.copy(pendingPermissionPrompt = PendingPermissionPrompt.NONE) }
        when (prompt) {
            PendingPermissionPrompt.WRITE_SETTINGS -> controlPanelManager.openWriteSettingsPrompt()
            PendingPermissionPrompt.NOTIFICATION_POLICY -> controlPanelManager.openNotificationPolicyPrompt()
            PendingPermissionPrompt.NOTIFICATION_LISTENER -> LauncherPermissionsManager.openNotificationListenerSettings(appContext)
            PendingPermissionPrompt.ACCESSIBILITY_LOCK_OR_SHOT -> LauncherPermissionsManager.openAccessibilitySettings(appContext)
            PendingPermissionPrompt.NONE -> Unit
        }
    }

    fun requestNotificationAccessPrompt() {
        _uiState.update { it.copy(pendingPermissionPrompt = PendingPermissionPrompt.NOTIFICATION_LISTENER) }
    }

    fun onDoubleTapHomeBlankSpace() {
        if (GridLockAccessibilityService.isEnabled()) {
            GridLockAccessibilityService.lockScreenNow()
        } else {
            _uiState.update { it.copy(pendingPermissionPrompt = PendingPermissionPrompt.ACCESSIBILITY_LOCK_OR_SHOT) }
        }
    }

    fun onControlTileClicked(tileId: String) {
        when (tileId) {
            "flashlight" -> {
                val next = !_uiState.value.controlPanelState.flashlightOn
                controlPanelManager.setFlashlightEnabled(next)
                    .onSuccess { syncSystemStates() }
                    .onFailure { showToast(it.message ?: "Flashlight unavailable") }
            }
            "auto_rotate" -> {
                if (!controlPanelManager.canWriteSettings()) {
                    _uiState.update { it.copy(pendingPermissionPrompt = PendingPermissionPrompt.WRITE_SETTINGS) }
                } else {
                    controlPanelManager.setAutoRotateEnabled(!_uiState.value.controlPanelState.autoRotateOn)
                    syncSystemStates()
                }
            }
            "adaptive_brightness" -> {
                if (!controlPanelManager.canWriteSettings()) {
                    _uiState.update { it.copy(pendingPermissionPrompt = PendingPermissionPrompt.WRITE_SETTINGS) }
                } else {
                    controlPanelManager.setAutoBrightnessEnabled(!_uiState.value.controlPanelState.autoBrightnessOn)
                    syncSystemStates()
                }
            }
            "screen_timeout" -> {
                if (!controlPanelManager.canWriteSettings()) {
                    _uiState.update { it.copy(pendingPermissionPrompt = PendingPermissionPrompt.WRITE_SETTINGS) }
                } else {
                    val nextMs = controlPanelManager.cycleScreenTimeoutMs()
                    syncSystemStates()
                    if (nextMs != null) showToast("Screen timeout: ${nextMs / 1000}s")
                }
            }
            "sound_mode" -> {
                if (!controlPanelManager.hasNotificationPolicyAccess()) {
                    _uiState.update { it.copy(pendingPermissionPrompt = PendingPermissionPrompt.NOTIFICATION_POLICY) }
                } else {
                    val nextMode = controlPanelManager.cycleRingerMode()
                    syncSystemStates()
                    val label = when (nextMode) {
                        AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
                        AudioManager.RINGER_MODE_SILENT -> "Silent"
                        else -> "Ring"
                    }
                    showToast("Sound mode: $label")
                }
            }
            "dnd" -> {
                if (!controlPanelManager.hasNotificationPolicyAccess()) {
                    _uiState.update { it.copy(pendingPermissionPrompt = PendingPermissionPrompt.NOTIFICATION_POLICY) }
                } else {
                    controlPanelManager.toggleDnd()
                    syncSystemStates()
                }
            }
            "dark_theme" -> {
                val nextMode = if (_uiState.value.themeMode == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
                setThemeMode(nextMode)
            }
            "screen_record" -> {
                if (GridLockAccessibilityService.isEnabled()) {
                    _uiState.update { it.copy(activePanel = SplitPanelTarget.NONE) }
                    controlPanelManager.triggerScreenshot()
                } else {
                    _uiState.update { it.copy(pendingPermissionPrompt = PendingPermissionPrompt.ACCESSIBILITY_LOCK_OR_SHOT) }
                }
            }
            "launcher_settings" -> {
                _uiState.update {
                    it.copy(
                        activePanel = SplitPanelTarget.NONE,
                        activeOverlay = ActiveOverlay.SETTINGS
                    )
                }
            }
            else -> {
                if (!controlPanelManager.openSafeTileIntent(tileId)) {
                    showToast("Setting not available on this device")
                }
            }
        }
    }

    fun setBrightnessPercent(percent: Int) {
        if (!controlPanelManager.canWriteSettings()) {
            _uiState.update { it.copy(pendingPermissionPrompt = PendingPermissionPrompt.WRITE_SETTINGS) }
            return
        }
        controlPanelManager.setScreenBrightness(percent)
        _uiState.update {
            it.copy(controlPanelState = it.controlPanelState.copy(brightnessPercent = percent))
        }
    }

    fun setMediaVolumePercent(percent: Int) {
        controlPanelManager.setStreamVolume(AudioManager.STREAM_MUSIC, percent)
        _uiState.update {
            it.copy(controlPanelState = it.controlPanelState.copy(mediaVolumePercent = percent))
        }
    }

    fun setRingVolumePercent(percent: Int) {
        controlPanelManager.setStreamVolume(AudioManager.STREAM_RING, percent)
        _uiState.update {
            it.copy(controlPanelState = it.controlPanelState.copy(ringVolumePercent = percent))
        }
    }

    fun dispatchMediaAction(keyCode: Int) {
        controlPanelManager.dispatchMediaKey(keyCode)
        syncSystemStates()
    }

    fun moveActiveTile(tileId: String, direction: Int) {
        val currentOrder = _uiState.value.orderedControlTiles.map { it.id }.toMutableList()
        val hidden = _uiState.value.hiddenControlTileIds
        val activeIds = currentOrder.filter { it !in hidden }.toMutableList()
        val idx = activeIds.indexOf(tileId)
        val targetIdx = idx + direction
        if (idx == -1 || targetIdx !in activeIds.indices) return
        val swapped = activeIds.removeAt(idx)
        activeIds.add(targetIdx, swapped)
        val newOrder = activeIds + currentOrder.filter { it in hidden }
        viewModelScope.launch {
            preferencesStore.saveControlPanelLayout(newOrder, hidden.toList())
        }
    }

    fun hideTile(tileId: String) {
        val order = _uiState.value.orderedControlTiles.map { it.id }
        val hidden = _uiState.value.hiddenControlTileIds + tileId
        viewModelScope.launch {
            preferencesStore.saveControlPanelLayout(order, hidden.toList())
        }
    }

    fun showTile(tileId: String) {
        val order = _uiState.value.orderedControlTiles.map { it.id }
        val hidden = _uiState.value.hiddenControlTileIds - tileId
        viewModelScope.launch {
            preferencesStore.saveControlPanelLayout(order, hidden.toList())
        }
    }

    fun resetControlTilesToDefault() {
        viewModelScope.launch {
            preferencesStore.saveControlPanelLayout(
                ControlPanelTileLibrary.DEFAULT_ORDER,
                ControlPanelTileLibrary.DEFAULT_HIDDEN.toList()
            )
            showToast("Control Panel reset to default")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesStore.updateThemeMode(mode.name) }
    }

    fun setMaterialYou(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setMaterialYou(enabled) }
    }

    fun setPerformanceProfile(lowEnd: Boolean) {
        viewModelScope.launch {
            preferencesStore.setPerformanceProfile(lowEnd)
            showToast(
                if (lowEnd) "Fast & Battery-Light mode active"
                else "Rich Visual Effects mode active"
            )
        }
    }

    fun setRealtimeBlur(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setRealtimeBlur(enabled) }
    }

    fun setIconAppearance(shape: String? = null, sizeDp: Int? = null, showLabels: Boolean? = null) {
        viewModelScope.launch { preferencesStore.setIconAppearance(shape, sizeDp, showLabels) }
    }

    fun setDockVisible(visible: Boolean) {
        viewModelScope.launch { preferencesStore.setDockVisible(visible) }
    }

    fun setVaultGestureMode(mode: String) {
        viewModelScope.launch { preferencesStore.setVaultGestureMode(mode) }
    }

    fun setTopSwipeZonePercent(percent: Int) {
        viewModelScope.launch { preferencesStore.setTopSwipeZonePercent(percent) }
    }

    fun setSplitPanelRatio(ratio: Int) {
        viewModelScope.launch { preferencesStore.setSplitPanelRatio(ratio) }
    }

    fun setFallbackToSystemShade(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setFallbackToSystemShade(enabled) }
    }

    fun setGridDimensions(columns: Int, rows: Int) {
        viewModelScope.launch { preferencesStore.setGridDimensions(columns, rows) }
    }

    fun setLockLayout(locked: Boolean) {
        viewModelScope.launch { preferencesStore.setLockLayout(locked) }
    }

    fun setPackageHidden(packageName: String, hidden: Boolean) {
        viewModelScope.launch { preferencesStore.setPackageHidden(packageName, hidden) }
    }

    fun toggleHiddenApp(packageName: String) {
        viewModelScope.launch { preferencesStore.toggleHiddenPackage(packageName) }
    }

    fun setIconPaddingPx(paddingPx: Int) {
        viewModelScope.launch { preferencesStore.setIconPaddingPx(paddingPx) }
    }

    fun setDockOpacity(opacityPercent: Int) {
        viewModelScope.launch { preferencesStore.setDockOpacity(opacityPercent) }
    }

    fun setDrawerOpacity(opacityPercent: Int) {
        viewModelScope.launch { preferencesStore.setDrawerOpacity(opacityPercent) }
    }

    fun setBadgeStyle(style: String) {
        viewModelScope.launch { preferencesStore.setBadgeStyle(style) }
    }

    fun setAnimationSpeed(speed: String) {
        viewModelScope.launch { preferencesStore.setAnimationSpeed(speed) }
    }

    fun setShowStatusBar(show: Boolean) {
        viewModelScope.launch { preferencesStore.setShowStatusBar(show) }
    }

    fun setForceDarkStatusIcons(darkIcons: Boolean) {
        viewModelScope.launch { preferencesStore.setForceDarkStatusIcons(darkIcons) }
    }

    fun setHomeButtonAction(action: String) {
        viewModelScope.launch { preferencesStore.setHomeButtonAction(action) }
    }

    fun setWallpaperParallax(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setWallpaperParallax(enabled) }
    }

    fun setVoiceBubbleEdge(edge: String) {
        viewModelScope.launch { preferencesStore.setVoiceBubbleEdge(edge) }
    }

    fun selectBuiltInWallpaper(presetId: String, applyToSystemTarget: WallpaperTarget? = null) {
        viewModelScope.launch {
            preferencesStore.setWallpaperPresetId(presetId)
            val preset = WallpaperCatalog.find(presetId)
            val effectiveTarget = applyToSystemTarget ?: if (preset.drawableResId != null) WallpaperTarget.HOME else null
            if (effectiveTarget != null && preset.drawableResId != null) {
                syncWallpaperAttemptedForPreset = presetId
                wallpaperSetterManager.applyBuiltInToSystem(preset.drawableResId, effectiveTarget)
                    .onSuccess {
                        preferencesStore.setLastSyncedSystemWallpaperPreset(presetId)
                        if (applyToSystemTarget != null) {
                            showToast("${preset.title} applied (${applyToSystemTarget.name.lowercase()})")
                        } else {
                            showToast("Wallpaper set to ${preset.title}")
                        }
                    }
                    .onFailure { showToast("Wallpaper preview updated") }
            } else {
                showToast("Wallpaper set to ${preset.title}")
            }
        }
    }

    fun applyWallpaper(uri: Uri, target: WallpaperTarget) {
        viewModelScope.launch {
            wallpaperSetterManager.applyFromUri(uri, target)
                .onSuccess {
                    preferencesStore.setWallpaperPresetId("system")
                    preferencesStore.setLastSyncedSystemWallpaperPreset("system")
                    showToast("Custom wallpaper applied (${target.name.lowercase()})")
                }
                .onFailure { showToast("Could not set wallpaper") }
        }
    }

    fun exportBackupJson(): String {
        val s = _uiState.value.settings
        val config = JSONObject().apply {
            put("themeMode", s.themeMode)
            put("useMaterialYou", s.useMaterialYou)
            put("wallpaperPresetId", s.wallpaperPresetId)
            put("columns", s.columns)
            put("rows", s.rows)
            put("iconPaddingPx", s.iconPaddingPx)
            put("iconShape", s.iconShape)
            put("iconSizeDp", s.iconSizeDp)
            put("showAppLabels", s.showAppLabels)
            put("dockVisible", s.dockVisible)
            put("dockOpacity", s.dockOpacity)
            put("drawerOpacity", s.drawerOpacity)
            put("drawerSortMode", s.drawerSortMode)
            put("drawerShowCategories", s.drawerShowCategories)
            put("showStackedWidget", s.showStackedWidget)
            put("badgeStyle", s.badgeStyle)
            put("homeButtonAction", s.homeButtonAction)
            put("animationSpeed", s.animationSpeed)
            put("showStatusBar", s.showStatusBar)
            put("forceDarkStatusIcons", s.forceDarkStatusIcons)
            put("wallpaperParallax", s.wallpaperParallax)
            put("lowEndPerformanceMode", s.lowEndPerformanceMode)
            put("vaultGestureMode", s.vaultGestureMode)
            put("lockBgStyle", s.lockBgStyle)
            put("lockAccentPreset", s.lockAccentPreset)
            put("lockKeypadStyle", s.lockKeypadStyle)
            put("lockShowClock", s.lockShowClock)
            put("lockGreetingText", s.lockGreetingText)
            put("lockBiometricLayout", s.lockBiometricLayout)
            put("vaultPinHint", s.vaultPinHint)
            put("showHomeBooster", s.showHomeBooster)
            put("frozenPackages", JSONArray(s.frozenPackages.toList()))
            put("homePackages", s.homePackages.joinToString(","))
            put("dockPackages", s.dockPackages.joinToString(","))
            put("hiddenPackages", JSONArray(s.hiddenPackages.toList()))
            put("foldersJson", preferencesStore.encodeFoldersJson(s.folders))
            put("voiceActivationMode", s.voiceActivationMode)
            put("voiceWakePhrase", s.voiceWakePhrase)
            put("voiceBubbleEnabled", s.voiceBubbleEnabled)
            put("voiceSpeakResponses", s.voiceSpeakResponses)
            put("respectBatterySaver", s.respectBatterySaver)
            put("hideBubbleInBatterySaver", s.hideBubbleInBatterySaver)
            put("voiceBubbleOpacity", s.voiceBubbleOpacity)
            put("voiceBubbleSizeDp", s.voiceBubbleSizeDp)
            put("voiceBubbleAutoFade", s.voiceBubbleAutoFade)
            put("voiceConfirmBeforeSend", s.voiceConfirmBeforeSend)
            put("voiceCommandSessionCap", s.voiceCommandSessionCap)
            put("voiceChainStepCap", s.voiceChainStepCap)
            put("voiceAutoSendSeconds", s.voiceAutoSendSeconds)
            put("voiceAllowOnDemandInBatterySaver", s.voiceAllowOnDemandInBatterySaver)
        }
        return BackupManager.buildHeader(config)
    }

    fun refreshRamSnapshot() {
        viewModelScope.launch {
            val snap = withContext(Dispatchers.Default) { AppFreezerManager.readRamSnapshot(appContext) }
            _uiState.update { it.copy(ramSnapshot = snap) }
        }
    }

    fun toggleFreezeApp(packageName: String) {
        if (packageName == appContext.packageName) return
        val currentlyFrozen = packageName in _uiState.value.settings.frozenPackages
        val nextFrozen = !currentlyFrozen
        viewModelScope.launch {
            preferencesStore.setPackageFrozen(packageName, nextFrozen)
            if (nextFrozen) {
                withContext(Dispatchers.IO) {
                    AppFreezerManager.killSingleBackgroundPackage(appContext, packageName)
                }
                refreshRamSnapshot()
                showToast("App frozen · Background RAM stopped")
            } else {
                showToast("App unfrozen")
            }
        }
    }

    fun deepFreezeApp(packageName: String) {
        if (packageName == appContext.packageName) return
        viewModelScope.launch {
            preferencesStore.setPackageFrozen(packageName, true)
            withContext(Dispatchers.IO) {
                AppFreezerManager.killSingleBackgroundPackage(appContext, packageName)
            }
            val startedAuto = GridLockAccessibilityService.triggerDeepFreeze(appContext, packageName)
            if (!startedAuto) {
                AppFreezerManager.openAppInfoForFreeze(appContext, packageName)
                showToast("Tap 'Force stop' to deep-freeze this app")
            } else {
                showToast("Deep freezing app...")
            }
        }
    }

    fun freezeAllSelectedOrBoost() {
        val frozen = _uiState.value.settings.frozenPackages
        if (frozen.isEmpty()) {
            boostPhoneNow()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBoostingRam = true) }
            val result = AppFreezerManager.boostDeviceMemory(
                context = appContext,
                frozenPackages = frozen,
                installedPackages = emptyList(),
                lowEndMode = _uiState.value.settings.lowEndPerformanceMode
            )
            val banner = if (result.freedMb > 0) {
                "Froze ${frozen.size} · +${result.freedMb} MB freed"
            } else {
                "Froze ${frozen.size} · ${result.afterSnapshot.availableMb} MB free"
            }
            _uiState.update {
                it.copy(
                    isBoostingRam = false,
                    ramSnapshot = result.afterSnapshot,
                    boostStatusBanner = banner
                )
            }
            showToast(banner)
            delay(2800L)
            _uiState.update { if (it.boostStatusBanner == banner) it.copy(boostStatusBanner = null) else it }
        }
    }

    fun boostPhoneNow() {
        if (_uiState.value.isBoostingRam) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBoostingRam = true, boostStatusBanner = "Boosting RAM...") }
            val snapState = _uiState.value
            val result = AppFreezerManager.boostDeviceMemory(
                context = appContext,
                frozenPackages = snapState.settings.frozenPackages,
                installedPackages = snapState.allApps.map { it.packageName },
                lowEndMode = snapState.settings.lowEndPerformanceMode
            )
            val banner = if (result.freedMb > 0) {
                "+${result.freedMb} MB freed · ${result.afterSnapshot.availableMb} MB free"
            } else {
                "Boosted · ${result.afterSnapshot.availableMb} MB free"
            }
            _uiState.update {
                it.copy(
                    isBoostingRam = false,
                    ramSnapshot = result.afterSnapshot,
                    boostStatusBanner = banner
                )
            }
            showToast("Phone boosted: ${result.afterSnapshot.availableMb} MB free RAM")
            delay(2800L)
            _uiState.update { if (it.boostStatusBanner == banner) it.copy(boostStatusBanner = null) else it }
        }
    }

    fun setShowHomeBooster(show: Boolean) {
        viewModelScope.launch { preferencesStore.setShowHomeBooster(show) }
    }

    fun openVoiceOnboardingChecklist() {
        syncSystemStates()
        setOverlay(ActiveOverlay.VOICE_ONBOARDING)
    }

    fun openVoiceSetupWizard() {
        syncSystemStates()
        setOverlay(ActiveOverlay.VOICE_SETUP)
    }

    fun openVoiceLimitsScreen() {
        syncSystemStates()
        setOverlay(ActiveOverlay.VOICE_LIMITS)
    }

    fun setVoiceActivationMode(mode: String) {
        viewModelScope.launch {
            preferencesStore.setVoiceActivationMode(mode)
            val respectSaver = _uiState.value.settings.respectBatterySaver
            VoiceActivationService.syncServiceState(appContext, mode, respectSaver)
            showToast(
                if (mode == "hands_free") "Hands-Free Voice Activation enabled (pauses when screen off)"
                else "Floating Bubble Only mode active (lowest battery & RAM)"
            )
        }
    }

    fun setVoiceWakePhrase(phrase: String) {
        viewModelScope.launch {
            preferencesStore.setVoiceWakePhrase(phrase)
        }
    }

    fun setVoiceBubbleEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setVoiceBubbleEnabled(enabled)
            if (enabled) GridLockAccessibilityService.showBubbleIfAllowed()
        }
    }

    fun setVoiceSpeakResponses(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setVoiceSpeakResponses(enabled)
        }
    }

    fun setRespectBatterySaver(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setRespectBatterySaver(enabled)
            BatterySaverMonitor.refreshNow(showNoticeIfNewlyPaused = false)
        }
    }

    fun setHideBubbleInBatterySaver(hide: Boolean) {
        viewModelScope.launch {
            preferencesStore.setHideBubbleInBatterySaver(hide)
        }
    }

    fun setVoiceBubbleOpacity(opacityPercent: Int) {
        viewModelScope.launch {
            preferencesStore.setVoiceBubbleOpacity(opacityPercent)
        }
    }

    fun setVoiceBubbleSizeDp(sizeDp: Int) {
        viewModelScope.launch {
            preferencesStore.setVoiceBubbleSizeDp(sizeDp)
        }
    }

    fun setVoiceBubbleAutoFade(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setVoiceBubbleAutoFade(enabled)
        }
    }

    fun setVoiceConfirmBeforeSend(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setVoiceConfirmBeforeSend(enabled)
        }
    }

    fun setVoiceCommandSessionCap(cap: Int) {
        viewModelScope.launch {
            preferencesStore.setVoiceCommandSessionCap(cap)
        }
    }

    fun setVoiceChainStepCap(cap: Int) {
        viewModelScope.launch {
            preferencesStore.setVoiceChainStepCap(cap)
        }
    }

    fun setVoiceAutoSendSeconds(seconds: Int) {
        viewModelScope.launch {
            preferencesStore.setVoiceAutoSendSeconds(seconds)
            if (seconds > 0 && !_uiState.value.settings.voiceConfirmBeforeSend) {
                preferencesStore.setVoiceConfirmBeforeSend(true)
            } else if (seconds == 0 && _uiState.value.settings.voiceConfirmBeforeSend) {
                preferencesStore.setVoiceConfirmBeforeSend(false)
            }
        }
    }

    fun setVoiceAllowOnDemandInBatterySaver(allow: Boolean) {
        viewModelScope.launch {
            preferencesStore.setVoiceAllowOnDemandInBatterySaver(allow)
        }
    }

    fun markVoiceWizardCompleted() {
        viewModelScope.launch {
            preferencesStore.setVoiceWizardCompleted(true)
            showToast("Voice AI setup saved")
        }
    }

    fun importBackupJson(raw: String) {
        viewModelScope.launch {
            val result = runCatching {
                val root = JSONObject(raw)
                val config = root.optJSONObject("config") ?: root
                preferencesStore.restoreFromBackupJson(config)
            }
            if (result.isSuccess) {
                showToast("Backup restored cleanly")
            } else {
                showToast("Invalid GridLaunch backup JSON")
            }
        }
    }

    fun verifyVaultPin(pin: String): Boolean {
        val prefs = _uiState.value.settings
        val ok = KeystoreLockManager.verifyPin(pin, prefs.vaultPinSaltHex, prefs.vaultPinHashHex)
        if (ok) {
            _uiState.update { it.copy(isVaultUnlocked = true) }
        }
        return ok
    }

    fun unlockVaultViaBiometric() {
        _uiState.update { it.copy(isVaultUnlocked = true) }
    }

    fun updateVaultPin(newPin: String, confirmPin: String, hint: String? = null): Boolean {
        if (newPin.length != 4 || newPin != confirmPin) {
            showToast("PINs must be 4 matching digits")
            return false
        }
        val (saltHex, hashHex) = KeystoreLockManager.hashPinToHex(newPin)
        viewModelScope.launch {
            preferencesStore.saveVaultPin(saltHex, hashHex, hint)
            showToast("Vault PIN updated")
        }
        return true
    }

    fun updateVaultPinHint(hint: String) {
        viewModelScope.launch {
            preferencesStore.setVaultPinHint(hint)
            showToast("PIN hint saved")
        }
    }

    fun updateLockAppearance(
        bgStyle: String? = null,
        accentPreset: String? = null,
        keypadStyle: String? = null,
        showClock: Boolean? = null,
        greetingText: String? = null,
        biometricLayout: String? = null
    ) {
        viewModelScope.launch {
            preferencesStore.updateLockAppearance(
                bgStyle = bgStyle,
                accentPreset = accentPreset,
                keypadStyle = keypadStyle,
                showClock = showClock,
                greetingText = greetingText,
                biometricLayout = biometricLayout
            )
        }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun handleMediaPrev() = dispatchMediaAction(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    fun handleMediaPlayPause() = dispatchMediaAction(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    fun handleMediaNext() = dispatchMediaAction(KeyEvent.KEYCODE_MEDIA_NEXT)
}

class LauncherViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        val appCtx = context.applicationContext
        val savedStateHandle = extras.createSavedStateHandle()
        return LauncherViewModel(
            appContext = appCtx,
            savedState = savedStateHandle,
            appIndexRepository = AppIndexRepository(appCtx),
            preferencesStore = LauncherPreferencesStore(appCtx),
            controlPanelManager = ControlPanelManager(appCtx),
            wallpaperSetterManager = WallpaperSetterManager(appCtx)
        ) as T
    }
}
