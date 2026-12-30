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
    val isVaultUnlocked: Boolean = false
) {
    val visibleDrawerApps: List<AppRecord>
        get() = allApps
            .filter { it.packageName !in settings.hiddenPackages }
            .filter {
                drawerSearchQuery.isBlank() ||
                    it.label.contains(drawerSearchQuery, ignoreCase = true)
            }

    val hiddenApps: List<AppRecord>
        get() = allApps.filter { it.packageName in settings.hiddenPackages }

    val homeGridApps: List<AppRecord>
        get() = allApps
            .filter { it.packageName !in settings.hiddenPackages }
            .take(settings.columns * settings.rows)

    val dockApps: List<AppRecord>
        get() = allApps
            .filter { it.packageName !in settings.hiddenPackages }
            .take(settings.columns.coerceAtMost(5))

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
                hasNotificationListenerAccess = GridNotificationListener.isEnabled(appContext)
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
