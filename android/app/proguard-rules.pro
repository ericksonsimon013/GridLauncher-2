# Keep GridLaunch entry points and OS services
-keep class com.teelee.gridlaunch.GridLaunchApp { *; }
-keep class com.teelee.gridlaunch.MainActivity { *; }
-keep class com.teelee.gridlaunch.os.** { *; }
-keep class com.teelee.gridlaunch.viewmodel.** { *; }

# Keep AppWidgetHost, IconCache, Room, DataStore & Security classes
-keep class com.teelee.gridlaunch.widgets.** { *; }
-keep class com.teelee.gridlaunch.data.** { *; }
-keep class com.teelee.gridlaunch.security.** { *; }
-keep class com.teelee.gridlaunch.theme.** { *; }

# Preserve AndroidX BiometricPrompt callbacks & Room/Lifecycle classes
-keep class androidx.biometric.** { *; }
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Remove noisy debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
