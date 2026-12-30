package com.teelee.gridlaunch.os

import android.os.Build

enum class TileCategory { CONNECTIVITY, HARDWARE, DISPLAY_BATTERY, PRIVACY_UTILITIES }

data class ControlTileSpec(
    val id: String,
    val label: String,
    val category: TileCategory,
    val minApi: Int = 29,
    val restrictedFallback: Boolean = false
)

object ControlPanelTileLibrary {
    val ALL_TILES: List<ControlTileSpec> = listOf(
        // Connectivity & Internet
        ControlTileSpec("wifi", "Wi-Fi", TileCategory.CONNECTIVITY, restrictedFallback = true),
        ControlTileSpec("mobile_data", "Mobile Data", TileCategory.CONNECTIVITY, restrictedFallback = true),
        ControlTileSpec("hotspot", "Hotspot", TileCategory.CONNECTIVITY, restrictedFallback = true),
        ControlTileSpec("bluetooth", "Bluetooth", TileCategory.CONNECTIVITY, restrictedFallback = true),
        ControlTileSpec("airplane", "Airplane", TileCategory.CONNECTIVITY, restrictedFallback = true),
        ControlTileSpec("nearby_share", "Nearby Share", TileCategory.CONNECTIVITY, restrictedFallback = true),
        ControlTileSpec("internet_panel", "Internet", TileCategory.CONNECTIVITY, minApi = Build.VERSION_CODES.S, restrictedFallback = true),
        // Hardware & Quick Controls
        ControlTileSpec("flashlight", "Flashlight", TileCategory.HARDWARE),
        ControlTileSpec("auto_rotate", "Auto-rotate", TileCategory.HARDWARE),
        ControlTileSpec("sound_mode", "Sound", TileCategory.HARDWARE),
        ControlTileSpec("dnd", "Do Not Disturb", TileCategory.HARDWARE, restrictedFallback = true),
        ControlTileSpec("location", "Location", TileCategory.HARDWARE, restrictedFallback = true),
        // Display & Battery
        ControlTileSpec("battery_saver", "Battery Saver", TileCategory.DISPLAY_BATTERY, restrictedFallback = true),
        ControlTileSpec("adaptive_brightness", "Auto Bright", TileCategory.DISPLAY_BATTERY),
        ControlTileSpec("dark_theme", "Dark Theme", TileCategory.DISPLAY_BATTERY),
        ControlTileSpec("night_light", "Night Light", TileCategory.DISPLAY_BATTERY, restrictedFallback = true),
        ControlTileSpec("screen_timeout", "Timeout", TileCategory.DISPLAY_BATTERY, restrictedFallback = true),
        ControlTileSpec("color_inversion", "Invert Color", TileCategory.DISPLAY_BATTERY, restrictedFallback = true),
        // Privacy & Utilities (Camera/Mic access shown only on Android 12+ / API 31+)
        ControlTileSpec("camera_access", "Camera Access", TileCategory.PRIVACY_UTILITIES, minApi = Build.VERSION_CODES.S, restrictedFallback = true),
        ControlTileSpec("mic_access", "Mic Access", TileCategory.PRIVACY_UTILITIES, minApi = Build.VERSION_CODES.S, restrictedFallback = true),
        ControlTileSpec("screen_record", "Screenshot", TileCategory.PRIVACY_UTILITIES, restrictedFallback = true),
        ControlTileSpec("alarm", "Alarm", TileCategory.PRIVACY_UTILITIES),
        ControlTileSpec("calculator", "Calculator", TileCategory.PRIVACY_UTILITIES),
        ControlTileSpec("launcher_settings", "Settings", TileCategory.PRIVACY_UTILITIES)
    )

    val DEFAULT_ORDER: List<String> = ALL_TILES.map { it.id }

    val DEFAULT_HIDDEN: Set<String> = setOf(
        "nearby_share", "hotspot", "screen_timeout", "color_inversion",
        "screen_record", "adaptive_brightness", "dnd", "night_light",
        "alarm", "calculator", "camera_access", "mic_access"
    )

    fun compatibleTiles(sdkInt: Int = Build.VERSION.SDK_INT): List<ControlTileSpec> =
        ALL_TILES.filter { sdkInt >= it.minApi }
}
