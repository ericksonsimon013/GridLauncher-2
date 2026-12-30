package com.teelee.gridlaunch.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class ThemeMode {
    DARK, LIGHT, AMOLED;

    companion object {
        fun fromString(value: String): ThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DARK
    }
}

@Immutable
data class GridLaunchVisualTokens(
    val scrimColor: Color,
    val cardColor: Color,
    val borderColor: Color,
    val onScrimColor: Color,
    val secondaryTextColor: Color,
    val useRealtimeBlur: Boolean,
    val enableShadows: Boolean,
    val enableComplexTransitions: Boolean
)

val LocalGridLaunchTokens = staticCompositionLocalOf {
    GridLaunchVisualTokens(
        scrimColor = Color(0xDC141518),
        cardColor = Color(0xFF1F2126),
        borderColor = Color(0x28FFFFFF),
        onScrimColor = Color(0xFFF4F4F5),
        secondaryTextColor = Color(0xFFA1A1AA),
        useRealtimeBlur = false,
        enableShadows = true,
        enableComplexTransitions = true
    )
}

private val FallbackDarkScheme = darkColorScheme(
    primary = Color(0xFFD8B48A),
    onPrimary = Color(0xFF1B1611),
    background = Color(0xFF141518),
    surface = Color(0xFF1C1B19),
    onBackground = Color(0xFFF4F4F5),
    onSurface = Color(0xFFF4F4F5)
)

private val FallbackLightScheme = lightColorScheme(
    primary = Color(0xFF7A5C3A),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFF6F5F2),
    surface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF18181B),
    onSurface = Color(0xFF18181B)
)

@Composable
fun GridLaunchTheme(
    mode: ThemeMode,
    useMaterialYou: Boolean,
    lowEndPerformanceMode: Boolean = false,
    useRealtimeBlur: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val supportsDynamic = useMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colors = when (mode) {
        ThemeMode.LIGHT -> if (supportsDynamic) dynamicLightColorScheme(context) else FallbackLightScheme
        ThemeMode.DARK -> if (supportsDynamic) dynamicDarkColorScheme(context) else FallbackDarkScheme
        ThemeMode.AMOLED -> {
            val base = if (supportsDynamic) dynamicDarkColorScheme(context) else FallbackDarkScheme
            base.copy(background = Color.Black, surface = Color(0xFF0A0A0C))
        }
    }

    val tokens = when (mode) {
        ThemeMode.AMOLED -> GridLaunchVisualTokens(
            scrimColor = Color(0xF2000000),
            cardColor = Color(0xFF0E0E11),
            borderColor = Color(0x26FFFFFF),
            onScrimColor = Color(0xFFFAFAFA),
            secondaryTextColor = Color(0xFF9CA3AF),
            useRealtimeBlur = false,
            enableShadows = !lowEndPerformanceMode,
            enableComplexTransitions = !lowEndPerformanceMode
        )
        ThemeMode.DARK -> GridLaunchVisualTokens(
            scrimColor = Color(0xE0141518),
            cardColor = Color(0xFF202227),
            borderColor = Color(0x26FFFFFF),
            onScrimColor = Color(0xFFF4F4F5),
            secondaryTextColor = Color(0xFFA1A1AA),
            useRealtimeBlur = useRealtimeBlur && !lowEndPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
            enableShadows = !lowEndPerformanceMode,
            enableComplexTransitions = !lowEndPerformanceMode
        )
        ThemeMode.LIGHT -> GridLaunchVisualTokens(
            scrimColor = Color(0xE8F6F5F2),
            cardColor = Color(0xFFFFFFFF),
            borderColor = Color(0x1F000000),
            onScrimColor = Color(0xFF18181B),
            secondaryTextColor = Color(0xFF52525B),
            useRealtimeBlur = useRealtimeBlur && !lowEndPerformanceMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
            enableShadows = !lowEndPerformanceMode,
            enableComplexTransitions = !lowEndPerformanceMode
        )
    }

    CompositionLocalProvider(LocalGridLaunchTokens provides tokens) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
