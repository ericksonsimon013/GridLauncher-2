package com.teelee.gridlaunch.viewmodel

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.view.KeyEvent
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.teelee.gridlaunch.data.AppIndexRepository
import com.teelee.gridlaunch.data.AppRecord
import com.teelee.gridlaunch.data.DrawerFolder
import com.teelee.gridlaunch.data.LauncherPreferencesStore
import com.teelee.gridlaunch.data.PersistedLauncherSettings
import com.teelee.gridlaunch.os.ActiveNotificationItem
import com.teelee.gridlaunch.os.BadgeSnapshot
import com.teelee.gridlaunch.os.ControlPanelManager
import com.teelee.gridlaunch.os.ControlPanelState
import com.teelee.gridlaunch.os.ControlPanelTileLibrary
import com.teelee.gridlaunch.os.ControlTileSpec
import com.teelee.gridlaunch.os.GridLockAccessibilityService
import com.teelee.gridlaunch.os.GridNotificationListener
import com.teelee.gridlaunch.os.LauncherPermissionsManager
import com.teelee.gridlaunch.os.WallpaperSetterManager
import com.teelee.gridlaunch.os.WallpaperTarget
import com.teelee.gridlaunch.security.KeystoreLockManager
import com.teelee.gridlaunch.theme.ThemeMode
import com.teelee.gridlaunch.ui.SplitPanelTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ActiveOverlay { NONE, DRAWER, SETTINGS, VAULT, ABOUT, HOME_MENU }

enum class PendingPermissionPrompt {
    NONE,
    WRITE_SETTINGS,
    NOTIFICATION_POLICY,
    NOTIFICATION_LISTENER,
    ACCESSIBILITY_LOCK_OR_SHOT
}

data class LauncherUiState(
    val settings: PersistedLauncherSettings = PersistedLauncherSettings(),
    val themeMode: ThemeMode = ThemeMode.DARK,
    val isDefaultLauncher: Boolean = false,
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
    val pendingPermissionPrompt: PendingPermissionPrompt = PendingPermissionPrompt.NONE,
    val toastMessage: String? = null,
    val isVaultUnlocked: Boolean = false,
    val activeStackLayer: Int = 0
) {
    private val nonHiddenApps: List<AppRecord>
        get() = allApps.filter { it.packageName !in settings.hiddenPackages }

    val visibleDrawerApps: List<AppRecord>
        get() {
            val filtered = nonHiddenApps.filter {
                drawerSearchQuery.isBlank() ||
                    it.label.contains(drawerSearchQuery, ignoreCase = true)
            }
            return when (settings.drawerSortMode) {
                "recent" -> filtered.sortedByDescending { it.isSystemApp.not() }
                "usage" -> filtered.sortedBy { it.label.lowercase() }
                else -> filtered.sortedBy { it.label.lowercase() }
            }
        }

    val hiddenApps: List<AppRecord>
        get() = allApps.filter { it.packageName in settings.hiddenPackages }

    val dockApps: List<AppRecord>
        get() {
            val available = nonHiddenApps
            if (available.isEmpty()) return emptyList()
            val byPkg = available.associateBy { it.packageName }
            if (settings.dockPackages.isNotEmpty()) {
                val pinned = settings.dockPackages.mapNotNull { byPkg[it] }
                if (pinned.isNotEmpty()) return pinned.take(4)
            }
            // Curated default dock matching Phone, Messages, Chrome/Browser, Camera
            val preferredMatchers = listOf(
                listOf("dialer", "phone", "contacts"),
                listOf("messaging", "messages", "sms"),
                listOf("chrome", "browser", "firefox", "opera"),
                listOf("camera")
            )
            val chosen = mutableListOf<AppRecord>()
            preferredMatchers.forEach { keywords ->
                val match = available.firstOrNull { app ->
                    app !in chosen && keywords.any { kw ->
                        app.label.contains(kw, ignoreCase = true) ||
                            app.packageName.contains(kw, ignoreCase = true)
                    }
                }
                if (match != null) chosen += match
            }
            available.forEach { app ->
                if (chosen.size < 4 && app !in chosen) chosen += app
            }
            return chosen.take(4)
        }

    val homeGridApps: List<AppRecord>
        get() {
            val available = nonHiddenApps
            if (available.isEmpty()) return emptyList()
            val byPkg = available.associateBy { it.packageName }
            if (settings.homePackages.isNotEmpty()) {
                return settings.homePackages.mapNotNull { byPkg[it] }
            }
            // Clean curated Page 0 icons (Photos, Keep/Notes, Calendar, Files, Clock, Calculator/Play Store)
            val dockSet = dockApps.map { it.packageName }.toSet()
            val keywords = listOf("photos", "gallery", "keep", "notes", "calendar", "files", "clock", "calculator", "play store", "gmail")
            val picked = mutableListOf<AppRecord>()
            keywords.forEach { kw ->
                if (picked.size < 6) {
                    val match = available.firstOrNull { app ->
                        app.packageName !in dockSet &&
                            app !in picked &&
                            (app.label.contains(kw, ignoreCase = true) || app.packageName.contains(kw, ignoreCase = true))
                    }
                    if (match != null) picked += match
                }
            }
            available.forEach { app ->
                if (picked.size < 6 && app.packageName !in dockSet && app !in picked) picked += app
            }
            return picked
        }

    val effectiveFolders: List<DrawerFolder>
        get() {
            if (settings.foldersInitialized || settings.folders.isNotEmpty()) {
                return settings.folders
            }
            val available = nonHiddenApps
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

    val orderedControlTiles: List<ControlTileSpec>
        get() {
            val compatible = ControlPanelTileLibrary.compatibleTiles(Build.VERSION.SDK_INT)
            val byId = compatible.associateBy { it.id }
            val savedOrder = settings.controlPanelTileOrder
                .split(",")
                .filter { it.isNotBlank() && it in byId }
            val missing = compatible.map { it.id }.filter { it !in savedOrder }
            return (savedOrder + missing).mapNotNull { byId[it] }
        }

    val hiddenControlTileIds: Set<String>
        get() = if (settings.controlPanelHiddenTiles.isBlank() && settings.controlPanelTileOrder.isBlank()) {
            ControlPanelTileLibrary.DEFAULT_HIDDEN
        } else {
            settings.controlPanelHiddenTiles.split(",").filter { it.isNotBlank() }.toSet()
        }

    val activeControlTiles: List<ControlTileSpec>
        get() = orderedControlTiles.filter { it.id !in hiddenControlTileIds }

    val hiddenControlTiles: List<ControlTileSpec>
        get() = orderedControlTiles.filter { it.id in hiddenControlTileIds }
}

class LauncherViewModel(
    private val appContext: Context,
    private val savedState: SavedStateHandle,
    private val appIndexRepository: AppIndexRepository,
    private val preferencesStore: LauncherPreferencesStore,
    private val controlPanelManager: ControlPanelManager,
    private val wallpaperSetterManager: WallpaperSetterManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesStore.settingsFlow.collect { prefs ->
                _uiState.update {
                    it.copy(
                        settings = prefs,
                        themeMode = ThemeMode.fromString(prefs.themeMode)
                    )
                }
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
        refreshInstalledAppsAsync()
        syncSystemStates()
    }

    fun refreshInstalledAppsAsync() {
        viewModelScope.launch {
            val apps = appIndexRepository.loadInstalledAppsOnIo()
            _uiState.update { it.copy(allApps = apps, isIndexingApps = false) }
        }
    }

    fun syncSystemStates() {
        _uiState.update {
            it.copy(
                controlPanelState = controlPanelManager.readCurrentState(),
                hasNotificationListenerAccess = GridNotificationListener.isEnabled(appContext),
                isDefaultLauncher = LauncherPermissionsManager.isDefaultLauncher(appContext)
            )
        }
    }

    fun launchApp(app: AppRecord) {
        if (!appIndexRepository.launchApp(app)) {
            showToast("Unable to open ${app.label}")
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
        _uiState.update { it.copy(activeStackLayer = (it.activeStackLayer + 1) % 2) }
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
        _uiState.update { it.copy(drawerSearchQuery = query) }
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

    fun setLowEndPerformanceMode(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setLowEndPerformanceMode(enabled) }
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

    fun toggleHiddenApp(packageName: String) {
        viewModelScope.launch { preferencesStore.toggleHiddenPackage(packageName) }
    }

    fun applyWallpaper(uri: Uri, target: WallpaperTarget) {
        viewModelScope.launch {
            wallpaperSetterManager.applyFromUri(uri, target)
                .onSuccess { showToast("Wallpaper applied (${target.name.lowercase()})") }
                .onFailure { showToast("Could not set wallpaper") }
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

    fun updateVaultPin(newPin: String) {
        if (newPin.length < 4) return
        val (saltHex, hashHex) = KeystoreLockManager.hashPinToHex(newPin)
        viewModelScope.launch {
            preferencesStore.saveVaultPin(saltHex, hashHex)
            showToast("Vault PIN updated")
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
