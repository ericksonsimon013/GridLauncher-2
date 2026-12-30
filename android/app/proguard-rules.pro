# Keep GridLaunch OS service entry points
-keep class com.teelee.gridlaunch.os.GridLockAccessibilityService { *; }
-keep class com.teelee.gridlaunch.os.GridNotificationListener { *; }

# Keep AppWidgetHost data structures & backup serialization classes
-keep class com.teelee.gridlaunch.widgets.** { *; }
-keep class com.teelee.gridlaunch.data.** { *; }

# Preserve AndroidX BiometricPrompt callbacks
-keep class androidx.biometric.** { *; }

# Remove noisy debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
