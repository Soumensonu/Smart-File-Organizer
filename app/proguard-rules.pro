# ProGuard / R8 optimization rules for Smart File Organizer
# Keeps essential runtime entry points while stripping unused code & icons
# (especially from androidx.compose.material:material-icons-extended).

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep Application, MainActivity, and AudioPlaybackService entry points
-keep class com.smartfileorganizer.SmartFileOrganizerApp { *; }
-keep class com.smartfileorganizer.MainActivity { *; }
-keep class com.smartfileorganizer.feature.media.AudioPlaybackService { *; }

# Keep AndroidX FileProvider
-keep class androidx.core.content.FileProvider { *; }

# Suppress optional annotation warnings without blocking icon/code shrinking
-dontwarn kotlinx.coroutines.**
-dontwarn org.jetbrains.annotations.**
-dontwarn android.graphics.pdf.**
-dontwarn android.media.session.**

# Strip verbose and debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
