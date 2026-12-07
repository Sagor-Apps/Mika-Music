# Keep source file and line numbers for readable crash/log stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Kotlin metadata, @Serializable routes/backup models, and KSerializer companions
-keepattributes *Annotation*,InnerClasses,Signature,EnclosingMethod
-keep,includedescriptorclasses class com.example.ui.navigation.MikaRoute** { *; }
-keep,includedescriptorclasses class com.example.data.backup.BackupManager** { *; }
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keep @kotlinx.serialization.Serializable class * { *; }
-keepclassmembers class * implements kotlinx.serialization.KSerializer {
    public *;
}

# Room Database, Entities, DAOs, and KSP-generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.** { *; }

# Media3 / ExoPlayer & Audio Effects
-dontwarn androidx.media3.**
-keepclassmembers class androidx.media3.** {
    <init>(...);
}

# Widgets, Services, and Dynamic Launcher Activity Aliases referenced by AndroidManifest
-keep class com.example.MikaApplication { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.playback.MikaPlaybackService { *; }
-keep class com.example.widget.** { *; }

# Coil & Palette
-dontwarn coil.**
-dontwarn okio.**
-dontwarn okhttp3.**

# Coroutines & DataStore
-dontwarn kotlinx.coroutines.debug.**
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
