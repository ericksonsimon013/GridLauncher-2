package com.teelee.gridlaunch.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.gridLaunchStore by preferencesDataStore(name = "gridlaunch_settings")

data class DrawerFolder(
    val id: String,
    val name: String,
    val packageNames: List<String>
)

data class PersistedLauncherSettings(
    val themeMode: String = "DARK",
    val useMaterialYou: Boolean = true,
    val wallpaperPresetId: String = "horizon_dune",
    val columns: Int = 4,
    val rows: Int = 5,
    val iconPaddingPx: Int = 10,
    val iconShape: String = "rounded",
    val iconSizeDp: Int = 48,
    val showAppLabels: Boolean = true,
    val subgridEnabled: Boolean = false,
    val dockVisible: Boolean = true,
    val dockOpacity: Int = 78,
    val wallpaperParallax: Boolean = true,
    val lockLayout: Boolean = false,
    val showStatusBar: Boolean = true,
    val forceDarkStatusIcons: Boolean = false,
    val drawerStyle: String = "vertical",
    val drawerOpacity: Int = 96,
    val drawerSortMode: String = "az",
    val drawerShowCategories: Boolean = false,
    val showStackedWidget: Boolean = true,
    val badgeStyle: String = "numeric",
    val homeButtonAction: String = "search",
    val animationSpeed: String = "fast",
    val lowEndPerformanceMode: Boolean = true,
    val useRealtimeBlur: Boolean = false,
    val vaultGestureMode: String = "pinch_or_two_finger",
    val lockBgStyle: String = "scrim",
    val lockAccentPreset: String = "auto",
    val lockKeypadStyle: String = "circle",
    val lockShowClock: Boolean = true,
    val lockGreetingText: String = "Private Vault",
    val lockBiometricLayout: String = "inline",
    val splitPanelRatio: Int = 50,
    val topSwipeZonePercent: Int = 25,
    val fallbackToSystemShade: Boolean = false,
    val controlPanelTileOrder: String = "",
    val controlPanelHiddenTiles: String = "",
    val hiddenPackages: Set<String> = emptySet(),
    val homePackages: List<String> = emptyList(),
    val dockPackages: List<String> = emptyList(),
    val folders: List<DrawerFolder> = emptyList(),
    val foldersInitialized: Boolean = false,
    val vaultPinSaltHex: String = "",
    val vaultPinHashHex: String = "",
    val voiceOnboardingShown: Boolean = false,
    val voiceActivationMode: String = "bubble",
    val voiceWakePhrase: String = "hey grid",
    val voiceBubbleEnabled: Boolean = true,
    val voiceSpeakResponses: Boolean = true,
    val voiceWizardCompleted: Boolean = false,
    val respectBatterySaver: Boolean = true,
    val hideBubbleInBatterySaver: Boolean = false,
    val voiceBubbleOpacity: Int = 92,
    val voiceBubbleSizeDp: Int = 34,
    val voiceBubbleAutoFade: Boolean = true,
    val voiceBubbleEdge: String = "right",
    val voiceBubbleYFraction: Float = 0.44f,
    val voiceConfirmBeforeSend: Boolean = false,
    val voiceCommandSessionCap: Int = 0, // 0 = Unlimited
    val voiceChainStepCap: Int = 0, // 0 = Unlimited
    val voiceAutoSendSeconds: Int = 0, // 0 = Instant, 1 = 1s, 3 = 3s
    val voiceAllowOnDemandInBatterySaver: Boolean = true,
    val hasCompletedFirstIconLaunch: Boolean = false,
    val lastSyncedSystemWallpaperPreset: String = "",
    val frozenPackages: Set<String> = emptySet(),
    val vaultPinHint: String = "",
    val showHomeBooster: Boolean = true
)

class LauncherPreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val MATERIAL_YOU = booleanPreferencesKey("use_material_you")
        val WALLPAPER_PRESET_ID = stringPreferencesKey("wallpaper_preset_id")
        val COLUMNS = intPreferencesKey("grid_columns")
        val ROWS = intPreferencesKey("grid_rows")
        val ICON_PADDING = intPreferencesKey("icon_padding_px")
        val ICON_SHAPE = stringPreferencesKey("icon_shape")
        val ICON_SIZE_DP = intPreferencesKey("icon_size_dp")
        val SHOW_APP_LABELS = booleanPreferencesKey("show_app_labels")
        val SUBGRID = booleanPreferencesKey("subgrid_enabled")
        val DOCK_VISIBLE = booleanPreferencesKey("dock_visible")
        val DOCK_OPACITY = intPreferencesKey("dock_opacity")
        val PARALLAX = booleanPreferencesKey("wallpaper_parallax")
        val LOCK_LAYOUT = booleanPreferencesKey("lock_layout")
        val SHOW_STATUS_BAR = booleanPreferencesKey("show_status_bar")
        val FORCE_DARK_ICONS = booleanPreferencesKey("force_dark_status_icons")
        val DRAWER_STYLE = stringPreferencesKey("drawer_style")
        val DRAWER_OPACITY = intPreferencesKey("drawer_opacity")
        val DRAWER_SORT_MODE = stringPreferencesKey("drawer_sort_mode")
        val DRAWER_SHOW_CATEGORIES = booleanPreferencesKey("drawer_show_categories")
        val SHOW_STACKED_WIDGET = booleanPreferencesKey("show_stacked_widget")
        val BADGE_STYLE = stringPreferencesKey("badge_style")
        val HOME_ACTION = stringPreferencesKey("home_button_action")
        val ANIM_SPEED = stringPreferencesKey("animation_speed")
        val LOW_END_PERF = booleanPreferencesKey("low_end_performance_mode")
        val REALTIME_BLUR = booleanPreferencesKey("use_realtime_blur")
        val VAULT_GESTURE_MODE = stringPreferencesKey("vault_gesture_mode")
        val LOCK_BG_STYLE = stringPreferencesKey("lock_bg_style")
        val LOCK_ACCENT = stringPreferencesKey("lock_accent_preset")
        val LOCK_KEYPAD = stringPreferencesKey("lock_keypad_style")
        val LOCK_SHOW_CLOCK = booleanPreferencesKey("lock_show_clock")
        val LOCK_GREETING = stringPreferencesKey("lock_greeting_text")
        val LOCK_BIO_LAYOUT = stringPreferencesKey("lock_biometric_layout")
        val SPLIT_PANEL_RATIO = intPreferencesKey("split_panel_ratio")
        val TOP_SWIPE_ZONE_PERCENT = intPreferencesKey("top_swipe_zone_percent")
        val FALLBACK_SYSTEM_SHADE = booleanPreferencesKey("fallback_system_shade")
        val CONTROL_TILE_ORDER = stringPreferencesKey("control_panel_tile_order")
        val CONTROL_TILE_HIDDEN = stringPreferencesKey("control_panel_hidden_tiles")
        val HIDDEN_PACKAGES = stringSetPreferencesKey("hidden_packages")
        val HOME_PACKAGES = stringPreferencesKey("home_packages")
        val DOCK_PACKAGES = stringPreferencesKey("dock_packages")
        val FOLDERS_JSON = stringPreferencesKey("folders_json")
        val FOLDERS_INIT = booleanPreferencesKey("folders_initialized")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt_hex")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash_hex")
        val VOICE_ONBOARDING_SHOWN = booleanPreferencesKey("voice_onboarding_shown")
        val VOICE_ACTIVATION_MODE = stringPreferencesKey("voice_activation_mode")
        val VOICE_WAKE_PHRASE = stringPreferencesKey("voice_wake_phrase")
        val VOICE_BUBBLE_ENABLED = booleanPreferencesKey("voice_bubble_enabled")
        val VOICE_SPEAK_RESPONSES = booleanPreferencesKey("voice_speak_responses")
        val VOICE_WIZARD_COMPLETED = booleanPreferencesKey("voice_wizard_completed")
        val RESPECT_BATTERY_SAVER = booleanPreferencesKey("respect_battery_saver")
        val HIDE_BUBBLE_IN_BATTERY_SAVER = booleanPreferencesKey("hide_bubble_in_battery_saver")
        val VOICE_BUBBLE_OPACITY = intPreferencesKey("voice_bubble_opacity")
        val VOICE_BUBBLE_SIZE_DP = intPreferencesKey("voice_bubble_size_dp")
        val VOICE_BUBBLE_AUTO_FADE = booleanPreferencesKey("voice_bubble_auto_fade")
        val VOICE_BUBBLE_EDGE = stringPreferencesKey("voice_bubble_edge")
        val VOICE_BUBBLE_Y_FRACTION = floatPreferencesKey("voice_bubble_y_fraction")
        val VOICE_CONFIRM_BEFORE_SEND = booleanPreferencesKey("voice_confirm_before_send")
        val VOICE_COMMAND_SESSION_CAP = intPreferencesKey("voice_command_session_cap")
        val VOICE_CHAIN_STEP_CAP = intPreferencesKey("voice_chain_step_cap")
        val VOICE_AUTO_SEND_SECONDS = intPreferencesKey("voice_auto_send_seconds")
        val VOICE_ALLOW_ONDEMAND_BATTERY_SAVER = booleanPreferencesKey("voice_allow_ondemand_battery_saver")
        val FIRST_ICON_LAUNCH_DONE = booleanPreferencesKey("first_icon_launch_done")
        val LAST_SYNCED_SYSTEM_WALLPAPER = stringPreferencesKey("last_synced_system_wallpaper")
        val FROZEN_PACKAGES = stringSetPreferencesKey("frozen_packages")
        val VAULT_PIN_HINT = stringPreferencesKey("vault_pin_hint")
        val SHOW_HOME_BOOSTER = booleanPreferencesKey("show_home_booster")
    }

    val settingsFlow: Flow<PersistedLauncherSettings> = context.gridLaunchStore.data.map { p ->
        PersistedLauncherSettings(
            themeMode = p[Keys.THEME_MODE] ?: "DARK",
            useMaterialYou = p[Keys.MATERIAL_YOU] ?: true,
            wallpaperPresetId = p[Keys.WALLPAPER_PRESET_ID] ?: "horizon_dune",
            columns = p[Keys.COLUMNS] ?: 4,
            rows = p[Keys.ROWS] ?: 5,
            iconPaddingPx = p[Keys.ICON_PADDING] ?: 10,
            iconShape = p[Keys.ICON_SHAPE] ?: "rounded",
            iconSizeDp = p[Keys.ICON_SIZE_DP] ?: 48,
            showAppLabels = p[Keys.SHOW_APP_LABELS] ?: true,
            subgridEnabled = p[Keys.SUBGRID] ?: false,
            dockVisible = p[Keys.DOCK_VISIBLE] ?: true,
            dockOpacity = p[Keys.DOCK_OPACITY] ?: 78,
            wallpaperParallax = p[Keys.PARALLAX] ?: true,
            lockLayout = p[Keys.LOCK_LAYOUT] ?: false,
            showStatusBar = p[Keys.SHOW_STATUS_BAR] ?: true,
            forceDarkStatusIcons = p[Keys.FORCE_DARK_ICONS] ?: false,
            drawerStyle = p[Keys.DRAWER_STYLE] ?: "vertical",
            drawerOpacity = p[Keys.DRAWER_OPACITY] ?: 96,
            drawerSortMode = p[Keys.DRAWER_SORT_MODE] ?: "az",
            drawerShowCategories = p[Keys.DRAWER_SHOW_CATEGORIES] ?: false,
            showStackedWidget = p[Keys.SHOW_STACKED_WIDGET] ?: true,
            badgeStyle = p[Keys.BADGE_STYLE] ?: "numeric",
            homeButtonAction = p[Keys.HOME_ACTION] ?: "search",
            animationSpeed = p[Keys.ANIM_SPEED] ?: "fast",
            lowEndPerformanceMode = p[Keys.LOW_END_PERF] ?: true,
            useRealtimeBlur = p[Keys.REALTIME_BLUR] ?: false,
            vaultGestureMode = p[Keys.VAULT_GESTURE_MODE] ?: "pinch_or_two_finger",
            lockBgStyle = p[Keys.LOCK_BG_STYLE] ?: "scrim",
            lockAccentPreset = p[Keys.LOCK_ACCENT] ?: "auto",
            lockKeypadStyle = p[Keys.LOCK_KEYPAD] ?: "circle",
            lockShowClock = p[Keys.LOCK_SHOW_CLOCK] ?: true,
            lockGreetingText = p[Keys.LOCK_GREETING] ?: "Private Vault",
            lockBiometricLayout = p[Keys.LOCK_BIO_LAYOUT] ?: "inline",
            splitPanelRatio = p[Keys.SPLIT_PANEL_RATIO] ?: 50,
            topSwipeZonePercent = p[Keys.TOP_SWIPE_ZONE_PERCENT] ?: 25,
            fallbackToSystemShade = p[Keys.FALLBACK_SYSTEM_SHADE] ?: false,
            controlPanelTileOrder = p[Keys.CONTROL_TILE_ORDER] ?: "",
            controlPanelHiddenTiles = p[Keys.CONTROL_TILE_HIDDEN] ?: "",
            hiddenPackages = p[Keys.HIDDEN_PACKAGES] ?: emptySet(),
            homePackages = (p[Keys.HOME_PACKAGES] ?: "").split(",").filter { it.isNotBlank() },
            dockPackages = (p[Keys.DOCK_PACKAGES] ?: "").split(",").filter { it.isNotBlank() },
            folders = parseFoldersJson(p[Keys.FOLDERS_JSON]),
            foldersInitialized = p[Keys.FOLDERS_INIT] ?: false,
            vaultPinSaltHex = p[Keys.VAULT_PIN_SALT] ?: "",
            vaultPinHashHex = p[Keys.VAULT_PIN_HASH] ?: "",
            voiceOnboardingShown = p[Keys.VOICE_ONBOARDING_SHOWN] ?: false,
            voiceActivationMode = p[Keys.VOICE_ACTIVATION_MODE] ?: "bubble",
            voiceWakePhrase = p[Keys.VOICE_WAKE_PHRASE] ?: "hey grid",
            voiceBubbleEnabled = p[Keys.VOICE_BUBBLE_ENABLED] ?: true,
            voiceSpeakResponses = p[Keys.VOICE_SPEAK_RESPONSES] ?: true,
            voiceWizardCompleted = p[Keys.VOICE_WIZARD_COMPLETED] ?: false,
            respectBatterySaver = p[Keys.RESPECT_BATTERY_SAVER] ?: true,
            hideBubbleInBatterySaver = p[Keys.HIDE_BUBBLE_IN_BATTERY_SAVER] ?: false,
            voiceBubbleOpacity = (p[Keys.VOICE_BUBBLE_OPACITY] ?: 92).coerceIn(15, 100),
            voiceBubbleSizeDp = (p[Keys.VOICE_BUBBLE_SIZE_DP] ?: 34).coerceIn(24, 64),
            voiceBubbleAutoFade = p[Keys.VOICE_BUBBLE_AUTO_FADE] ?: true,
            voiceBubbleEdge = p[Keys.VOICE_BUBBLE_EDGE] ?: "right",
            voiceBubbleYFraction = (p[Keys.VOICE_BUBBLE_Y_FRACTION] ?: 0.44f).coerceIn(0.08f, 0.85f),
            voiceConfirmBeforeSend = p[Keys.VOICE_CONFIRM_BEFORE_SEND] ?: false,
            voiceCommandSessionCap = (p[Keys.VOICE_COMMAND_SESSION_CAP] ?: 0).coerceAtLeast(0),
            voiceChainStepCap = (p[Keys.VOICE_CHAIN_STEP_CAP] ?: 0).coerceAtLeast(0),
            voiceAutoSendSeconds = (p[Keys.VOICE_AUTO_SEND_SECONDS] ?: 0).coerceIn(0, 5),
            voiceAllowOnDemandInBatterySaver = p[Keys.VOICE_ALLOW_ONDEMAND_BATTERY_SAVER] ?: true,
            hasCompletedFirstIconLaunch = p[Keys.FIRST_ICON_LAUNCH_DONE] ?: false,
            lastSyncedSystemWallpaperPreset = p[Keys.LAST_SYNCED_SYSTEM_WALLPAPER] ?: "",
            frozenPackages = p[Keys.FROZEN_PACKAGES] ?: emptySet(),
            vaultPinHint = p[Keys.VAULT_PIN_HINT] ?: "",
            showHomeBooster = p[Keys.SHOW_HOME_BOOSTER] ?: true
        )
    }

    suspend fun updateThemeMode(mode: String) {
        context.gridLaunchStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setMaterialYou(enabled: Boolean) {
        context.gridLaunchStore.edit { it[Keys.MATERIAL_YOU] = enabled }
    }

    suspend fun setWallpaperPresetId(presetId: String) {
        context.gridLaunchStore.edit { it[Keys.WALLPAPER_PRESET_ID] = presetId }
    }

    suspend fun setGridDimensions(columns: Int, rows: Int) {
        context.gridLaunchStore.edit {
            it[Keys.COLUMNS] = columns.coerceIn(3, 6)
            it[Keys.ROWS] = rows.coerceIn(4, 7)
        }
    }

    suspend fun setIconAppearance(shape: String? = null, sizeDp: Int? = null, showLabels: Boolean? = null) {
        context.gridLaunchStore.edit { prefs ->
            shape?.let { prefs[Keys.ICON_SHAPE] = it }
            sizeDp?.let { prefs[Keys.ICON_SIZE_DP] = it.coerceIn(40, 58) }
            showLabels?.let { prefs[Keys.SHOW_APP_LABELS] = it }
        }
    }

    suspend fun setDockVisible(visible: Boolean) {
        context.gridLaunchStore.edit { it[Keys.DOCK_VISIBLE] = visible }
    }

    suspend fun setLockLayout(locked: Boolean) {
        context.gridLaunchStore.edit { it[Keys.LOCK_LAYOUT] = locked }
    }

    suspend fun setPerformanceProfile(lowEnd: Boolean) {
        context.gridLaunchStore.edit {
            it[Keys.LOW_END_PERF] = lowEnd
            it[Keys.REALTIME_BLUR] = !lowEnd
            it[Keys.ANIM_SPEED] = if (lowEnd) "fast" else "normal"
        }
    }

    suspend fun setRealtimeBlur(enabled: Boolean) {
        context.gridLaunchStore.edit { it[Keys.REALTIME_BLUR] = enabled }
    }

    suspend fun setVaultGestureMode(mode: String) {
        context.gridLaunchStore.edit { it[Keys.VAULT_GESTURE_MODE] = mode }
    }

    suspend fun setTopSwipeZonePercent(percent: Int) {
        context.gridLaunchStore.edit { it[Keys.TOP_SWIPE_ZONE_PERCENT] = percent.coerceIn(15, 35) }
    }

    suspend fun setSplitPanelRatio(ratio: Int) {
        context.gridLaunchStore.edit { it[Keys.SPLIT_PANEL_RATIO] = ratio.coerceIn(25, 75) }
    }

    suspend fun setFallbackToSystemShade(enabled: Boolean) {
        context.gridLaunchStore.edit { it[Keys.FALLBACK_SYSTEM_SHADE] = enabled }
    }

    suspend fun saveControlPanelLayout(orderedIds: List<String>, hiddenIds: List<String>) {
        context.gridLaunchStore.edit {
            it[Keys.CONTROL_TILE_ORDER] = orderedIds.joinToString(",")
            it[Keys.CONTROL_TILE_HIDDEN] = hiddenIds.joinToString(",")
        }
    }

    suspend fun setHomePackages(packages: List<String>) {
        context.gridLaunchStore.edit { it[Keys.HOME_PACKAGES] = packages.distinct().joinToString(",") }
    }

    suspend fun setDockPackages(packages: List<String>) {
        context.gridLaunchStore.edit { it[Keys.DOCK_PACKAGES] = packages.distinct().take(4).joinToString(",") }
    }

    suspend fun saveFolders(folders: List<DrawerFolder>) {
        context.gridLaunchStore.edit {
            it[Keys.FOLDERS_JSON] = encodeFoldersJson(folders)
            it[Keys.FOLDERS_INIT] = true
        }
    }

    suspend fun setDrawerSortMode(mode: String) {
        context.gridLaunchStore.edit { it[Keys.DRAWER_SORT_MODE] = mode }
    }

    suspend fun setDrawerShowCategories(show: Boolean) {
        context.gridLaunchStore.edit { it[Keys.DRAWER_SHOW_CATEGORIES] = show }
    }

    suspend fun setShowStackedWidget(show: Boolean) {
        context.gridLaunchStore.edit { it[Keys.SHOW_STACKED_WIDGET] = show }
    }

    suspend fun setPackageHidden(packageName: String, hidden: Boolean) {
        context.gridLaunchStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_PACKAGES] ?: emptySet()
            prefs[Keys.HIDDEN_PACKAGES] = if (hidden) {
                current + packageName
            } else {
                current - packageName
            }
        }
    }

    suspend fun toggleHiddenPackage(packageName: String) {
        context.gridLaunchStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_PACKAGES] ?: emptySet()
            prefs[Keys.HIDDEN_PACKAGES] = if (packageName in current) {
                current - packageName
            } else {
                current + packageName
            }
        }
    }

    suspend fun saveVaultPin(saltHex: String, hashHex: String, hint: String? = null) {
        context.gridLaunchStore.edit {
            it[Keys.VAULT_PIN_SALT] = saltHex
            it[Keys.VAULT_PIN_HASH] = hashHex
            if (hint != null) {
                it[Keys.VAULT_PIN_HINT] = hint.trim()
            }
        }
    }

    suspend fun setVaultPinHint(hint: String) {
        context.gridLaunchStore.edit { it[Keys.VAULT_PIN_HINT] = hint.trim() }
    }

    suspend fun setPackageFrozen(packageName: String, frozen: Boolean) {
        context.gridLaunchStore.edit { prefs ->
            val current = prefs[Keys.FROZEN_PACKAGES] ?: emptySet()
            prefs[Keys.FROZEN_PACKAGES] = if (frozen) current + packageName else current - packageName
        }
    }

    suspend fun setShowHomeBooster(show: Boolean) {
        context.gridLaunchStore.edit { it[Keys.SHOW_HOME_BOOSTER] = show }
    }

    suspend fun updateLockAppearance(
        bgStyle: String? = null,
        accentPreset: String? = null,
        keypadStyle: String? = null,
        showClock: Boolean? = null,
        greetingText: String? = null,
        biometricLayout: String? = null
    ) {
        context.gridLaunchStore.edit { prefs ->
            bgStyle?.let { prefs[Keys.LOCK_BG_STYLE] = it }
            accentPreset?.let { prefs[Keys.LOCK_ACCENT] = it }
            keypadStyle?.let { prefs[Keys.LOCK_KEYPAD] = it }
            showClock?.let { prefs[Keys.LOCK_SHOW_CLOCK] = it }
            greetingText?.let { prefs[Keys.LOCK_GREETING] = it }
            biometricLayout?.let { prefs[Keys.LOCK_BIO_LAYOUT] = it }
        }
    }

    suspend fun restoreFromBackupJson(config: JSONObject) {
        context.gridLaunchStore.edit { prefs ->
            config.optString("themeMode").takeIf { it.isNotBlank() }?.let { prefs[Keys.THEME_MODE] = it }
            if (config.has("useMaterialYou")) prefs[Keys.MATERIAL_YOU] = config.optBoolean("useMaterialYou", true)
            config.optString("wallpaperPresetId").takeIf { it.isNotBlank() }?.let { prefs[Keys.WALLPAPER_PRESET_ID] = it }
            if (config.has("columns")) prefs[Keys.COLUMNS] = config.optInt("columns", 4).coerceIn(3, 6)
            if (config.has("rows")) prefs[Keys.ROWS] = config.optInt("rows", 5).coerceIn(4, 7)
            config.optString("iconShape").takeIf { it.isNotBlank() }?.let { prefs[Keys.ICON_SHAPE] = it }
            if (config.has("iconSizeDp")) prefs[Keys.ICON_SIZE_DP] = config.optInt("iconSizeDp", 48).coerceIn(40, 58)
            if (config.has("showAppLabels")) prefs[Keys.SHOW_APP_LABELS] = config.optBoolean("showAppLabels", true)
            if (config.has("dockVisible")) prefs[Keys.DOCK_VISIBLE] = config.optBoolean("dockVisible", true)
            if (config.has("lowEndPerformanceMode")) prefs[Keys.LOW_END_PERF] = config.optBoolean("lowEndPerformanceMode", true)
            config.optString("vaultGestureMode").takeIf { it.isNotBlank() }?.let { prefs[Keys.VAULT_GESTURE_MODE] = it }
            config.optString("homePackages").takeIf { config.has("homePackages") }?.let { prefs[Keys.HOME_PACKAGES] = it }
            config.optString("dockPackages").takeIf { config.has("dockPackages") }?.let { prefs[Keys.DOCK_PACKAGES] = it }
            config.optJSONArray("hiddenPackages")?.let { arr ->
                prefs[Keys.HIDDEN_PACKAGES] = List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
            }
            config.optString("foldersJson").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.FOLDERS_JSON] = it
                prefs[Keys.FOLDERS_INIT] = true
            }
            config.optString("voiceActivationMode").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.VOICE_ACTIVATION_MODE] = it
            }
            config.optString("voiceWakePhrase").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.VOICE_WAKE_PHRASE] = it.trim().lowercase()
            }
            if (config.has("voiceBubbleEnabled")) {
                prefs[Keys.VOICE_BUBBLE_ENABLED] = config.optBoolean("voiceBubbleEnabled", true)
            }
            if (config.has("voiceSpeakResponses")) {
                prefs[Keys.VOICE_SPEAK_RESPONSES] = config.optBoolean("voiceSpeakResponses", true)
            }
            if (config.has("respectBatterySaver")) {
                prefs[Keys.RESPECT_BATTERY_SAVER] = config.optBoolean("respectBatterySaver", true)
            }
            if (config.has("hideBubbleInBatterySaver")) {
                prefs[Keys.HIDE_BUBBLE_IN_BATTERY_SAVER] = config.optBoolean("hideBubbleInBatterySaver", false)
            }
            if (config.has("voiceBubbleOpacity")) {
                prefs[Keys.VOICE_BUBBLE_OPACITY] = config.optInt("voiceBubbleOpacity", 92).coerceIn(15, 100)
            }
            if (config.has("voiceBubbleSizeDp")) {
                prefs[Keys.VOICE_BUBBLE_SIZE_DP] = config.optInt("voiceBubbleSizeDp", 34).coerceIn(24, 64)
            }
            if (config.has("voiceBubbleAutoFade")) {
                prefs[Keys.VOICE_BUBBLE_AUTO_FADE] = config.optBoolean("voiceBubbleAutoFade", true)
            }
            if (config.has("voiceConfirmBeforeSend")) {
                prefs[Keys.VOICE_CONFIRM_BEFORE_SEND] = config.optBoolean("voiceConfirmBeforeSend", false)
            }
            if (config.has("voiceCommandSessionCap")) {
                prefs[Keys.VOICE_COMMAND_SESSION_CAP] = config.optInt("voiceCommandSessionCap", 0).coerceAtLeast(0)
            }
            if (config.has("voiceChainStepCap")) {
                prefs[Keys.VOICE_CHAIN_STEP_CAP] = config.optInt("voiceChainStepCap", 0).coerceAtLeast(0)
            }
            if (config.has("voiceAutoSendSeconds")) {
                prefs[Keys.VOICE_AUTO_SEND_SECONDS] = config.optInt("voiceAutoSendSeconds", 0).coerceIn(0, 5)
            }
            if (config.has("voiceAllowOnDemandInBatterySaver")) {
                prefs[Keys.VOICE_ALLOW_ONDEMAND_BATTERY_SAVER] = config.optBoolean("voiceAllowOnDemandInBatterySaver", true)
            }
            if (config.has("iconPaddingPx")) {
                prefs[Keys.ICON_PADDING] = config.optInt("iconPaddingPx", 10).coerceIn(2, 20)
            }
            if (config.has("dockOpacity")) {
                prefs[Keys.DOCK_OPACITY] = config.optInt("dockOpacity", 78).coerceIn(20, 100)
            }
            if (config.has("drawerOpacity")) {
                prefs[Keys.DRAWER_OPACITY] = config.optInt("drawerOpacity", 96).coerceIn(55, 100)
            }
            config.optString("badgeStyle").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.BADGE_STYLE] = it
            }
            config.optString("animationSpeed").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.ANIM_SPEED] = it
            }
            if (config.has("showStatusBar")) {
                prefs[Keys.SHOW_STATUS_BAR] = config.optBoolean("showStatusBar", true)
            }
            if (config.has("forceDarkStatusIcons")) {
                prefs[Keys.FORCE_DARK_ICONS] = config.optBoolean("forceDarkStatusIcons", false)
            }
            config.optString("homeButtonAction").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.HOME_ACTION] = it
            }
            if (config.has("wallpaperParallax")) {
                prefs[Keys.PARALLAX] = config.optBoolean("wallpaperParallax", true)
            }
            if (config.has("showStackedWidget")) {
                prefs[Keys.SHOW_STACKED_WIDGET] = config.optBoolean("showStackedWidget", true)
            }
            config.optString("drawerSortMode").takeIf { it.isNotBlank() }?.let {
                prefs[Keys.DRAWER_SORT_MODE] = it
            }
            if (config.has("drawerShowCategories")) {
                prefs[Keys.DRAWER_SHOW_CATEGORIES] = config.optBoolean("drawerShowCategories", false)
            }
            config.optString("lockBgStyle").takeIf { it.isNotBlank() }?.let { prefs[Keys.LOCK_BG_STYLE] = it }
            config.optString("lockAccentPreset").takeIf { it.isNotBlank() }?.let { prefs[Keys.LOCK_ACCENT] = it }
            config.optString("lockKeypadStyle").takeIf { it.isNotBlank() }?.let { prefs[Keys.LOCK_KEYPAD] = it }
            if (config.has("lockShowClock")) prefs[Keys.LOCK_SHOW_CLOCK] = config.optBoolean("lockShowClock", true)
            config.optString("lockGreetingText").takeIf { it.isNotBlank() }?.let { prefs[Keys.LOCK_GREETING] = it }
            config.optString("lockBiometricLayout").takeIf { it.isNotBlank() }?.let { prefs[Keys.LOCK_BIO_LAYOUT] = it }
            config.optJSONArray("frozenPackages")?.let { arr ->
                prefs[Keys.FROZEN_PACKAGES] = List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
            }
            if (config.has("vaultPinHint")) prefs[Keys.VAULT_PIN_HINT] = config.optString("vaultPinHint", "")
            if (config.has("showHomeBooster")) prefs[Keys.SHOW_HOME_BOOSTER] = config.optBoolean("showHomeBooster", true)
        }
    }

    suspend fun markVoiceOnboardingShown(shown: Boolean = true) {
        context.gridLaunchStore.edit { it[Keys.VOICE_ONBOARDING_SHOWN] = shown }
    }

    suspend fun setVoiceActivationMode(mode: String) {
        val normalized = if (mode == "hands_free") "hands_free" else "bubble"
        context.gridLaunchStore.edit { it[Keys.VOICE_ACTIVATION_MODE] = normalized }
    }

    suspend fun setVoiceWakePhrase(phrase: String) {
        val cleaned = phrase.trim().lowercase().ifBlank { "hey grid" }
        context.gridLaunchStore.edit { it[Keys.VOICE_WAKE_PHRASE] = cleaned }
    }

    suspend fun setVoiceBubbleEnabled(enabled: Boolean) {
        context.gridLaunchStore.edit { it[Keys.VOICE_BUBBLE_ENABLED] = enabled }
    }

    suspend fun setVoiceSpeakResponses(enabled: Boolean) {
        context.gridLaunchStore.edit { it[Keys.VOICE_SPEAK_RESPONSES] = enabled }
    }

    suspend fun setVoiceWizardCompleted(completed: Boolean) {
        context.gridLaunchStore.edit { it[Keys.VOICE_WIZARD_COMPLETED] = completed }
    }

    suspend fun setRespectBatterySaver(enabled: Boolean) {
        context.gridLaunchStore.edit { it[Keys.RESPECT_BATTERY_SAVER] = enabled }
    }

    suspend fun setHideBubbleInBatterySaver(hide: Boolean) {
        context.gridLaunchStore.edit { it[Keys.HIDE_BUBBLE_IN_BATTERY_SAVER] = hide }
    }

    suspend fun setVoiceBubbleOpacity(opacityPercent: Int) {
        context.gridLaunchStore.edit {
            it[Keys.VOICE_BUBBLE_OPACITY] = opacityPercent.coerceIn(15, 100)
        }
    }

    suspend fun setVoiceBubbleSizeDp(sizeDp: Int) {
        context.gridLaunchStore.edit {
            it[Keys.VOICE_BUBBLE_SIZE_DP] = sizeDp.coerceIn(24, 64)
        }
    }

    suspend fun setVoiceBubbleAutoFade(enabled: Boolean) {
        context.gridLaunchStore.edit { it[Keys.VOICE_BUBBLE_AUTO_FADE] = enabled }
    }

    suspend fun setVoiceBubblePosition(edge: String, yFraction: Float) {
        context.gridLaunchStore.edit {
            it[Keys.VOICE_BUBBLE_EDGE] = if (edge == "left") "left" else "right"
            it[Keys.VOICE_BUBBLE_Y_FRACTION] = yFraction.coerceIn(0.08f, 0.85f)
        }
    }

    suspend fun setVoiceConfirmBeforeSend(enabled: Boolean) {
        context.gridLaunchStore.edit { it[Keys.VOICE_CONFIRM_BEFORE_SEND] = enabled }
    }

    suspend fun setVoiceCommandSessionCap(cap: Int) {
        context.gridLaunchStore.edit { it[Keys.VOICE_COMMAND_SESSION_CAP] = cap.coerceAtLeast(0) }
    }

    suspend fun setVoiceChainStepCap(cap: Int) {
        context.gridLaunchStore.edit { it[Keys.VOICE_CHAIN_STEP_CAP] = cap.coerceAtLeast(0) }
    }

    suspend fun setVoiceAutoSendSeconds(seconds: Int) {
        context.gridLaunchStore.edit { it[Keys.VOICE_AUTO_SEND_SECONDS] = seconds.coerceIn(0, 5) }
    }

    suspend fun setVoiceAllowOnDemandInBatterySaver(allow: Boolean) {
        context.gridLaunchStore.edit { it[Keys.VOICE_ALLOW_ONDEMAND_BATTERY_SAVER] = allow }
    }

    suspend fun markFirstIconLaunchCompleted(completed: Boolean = true) {
        context.gridLaunchStore.edit { it[Keys.FIRST_ICON_LAUNCH_DONE] = completed }
    }

    suspend fun setLastSyncedSystemWallpaperPreset(presetId: String) {
        context.gridLaunchStore.edit { it[Keys.LAST_SYNCED_SYSTEM_WALLPAPER] = presetId }
    }

    suspend fun setIconPaddingPx(paddingPx: Int) {
        context.gridLaunchStore.edit { it[Keys.ICON_PADDING] = paddingPx.coerceIn(2, 20) }
    }

    suspend fun setDockOpacity(opacityPercent: Int) {
        context.gridLaunchStore.edit { it[Keys.DOCK_OPACITY] = opacityPercent.coerceIn(20, 100) }
    }

    suspend fun setDrawerOpacity(opacityPercent: Int) {
        context.gridLaunchStore.edit { it[Keys.DRAWER_OPACITY] = opacityPercent.coerceIn(55, 100) }
    }

    suspend fun setBadgeStyle(style: String) {
        context.gridLaunchStore.edit { it[Keys.BADGE_STYLE] = style }
    }

    suspend fun setAnimationSpeed(speed: String) {
        context.gridLaunchStore.edit { it[Keys.ANIM_SPEED] = speed }
    }

    suspend fun setShowStatusBar(show: Boolean) {
        context.gridLaunchStore.edit { it[Keys.SHOW_STATUS_BAR] = show }
    }

    suspend fun setForceDarkStatusIcons(darkIcons: Boolean) {
        context.gridLaunchStore.edit { it[Keys.FORCE_DARK_ICONS] = darkIcons }
    }

    suspend fun setHomeButtonAction(action: String) {
        context.gridLaunchStore.edit { it[Keys.HOME_ACTION] = action }
    }

    suspend fun setWallpaperParallax(enabled: Boolean) {
        context.gridLaunchStore.edit { it[Keys.PARALLAX] = enabled }
    }

    suspend fun setVoiceBubbleEdge(edge: String) {
        context.gridLaunchStore.edit { it[Keys.VOICE_BUBBLE_EDGE] = if (edge == "left") "left" else "right" }
    }

    private fun parseFoldersJson(raw: String?): List<DrawerFolder> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                val pkgsArr = obj.optJSONArray("packages") ?: JSONArray()
                DrawerFolder(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    packageNames = List(pkgsArr.length()) { i -> pkgsArr.getString(i) }
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeFoldersJson(folders: List<DrawerFolder>): String {
        val arr = JSONArray()
        folders.forEach { folder ->
            arr.put(JSONObject().apply {
                put("id", folder.id)
                put("name", folder.name)
                put("packages", JSONArray(folder.packageNames))
            })
        }
        return arr.toString()
    }
}
