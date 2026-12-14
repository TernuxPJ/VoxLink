# Standard R8/ProGuard optimization rules for VoxLink Android Release
# No packers, encrypted loaders, or hidden services.

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep Android entry points referenced by AndroidManifest.xml
-keep public class com.oryvex.voxlink.android.MainActivity { *; }
-keep public class com.oryvex.voxlink.android.service.VoxMicForegroundService { *; }

# Keep Kotlin Coroutines internal fields used via reflection/atomics
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# Keep shared packet & protocol enum values
-keep enum com.oryvex.voxlink.shared.protocol.** { *; }

# Keep class/method names transparent for Google Play Protect static analysis
-dontobfuscate
