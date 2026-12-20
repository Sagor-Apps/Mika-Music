# Keep source file and line numbers for readable crash/log stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Kotlin metadata, @Serializable routes/backup models, and KSerializer companions
-keepattributes *Annotation*,InnerClasses,Signature,EnclosingMethod
-keep,includedescriptorclasses class dev.sagor.mika.ui.navigation.MikaRoute** { *; }
-keep,includedescriptorclasses class dev.sagor.mika.data.backup.BackupManager** { *; }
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
-keep class dev.sagor.mika.data.** { *; }

# Media3 / ExoPlayer & Audio Effects
-dontwarn androidx.media3.**
-keepclassmembers class androidx.media3.** {
    <init>(...);
}

# Widgets, Services, and Dynamic Launcher Activity Aliases referenced by AndroidManifest
-keep class dev.sagor.mika.MikaApplication { *; }
-keep class dev.sagor.mika.MainActivity { *; }
-keep class dev.sagor.mika.playback.MikaPlaybackService { *; }
-keep class dev.sagor.mika.widget.** { *; }

# Coil & Palette
-dontwarn coil.**
-dontwarn okio.**
-dontwarn okhttp3.**

# Coroutines & DataStore
-dontwarn kotlinx.coroutines.debug.**
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# NewPipeExtractor & Mozilla Rhino JS engine
-keep class org.schabi.newpipe.** { *; }
-dontwarn org.schabi.newpipe.**
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**
-dontwarn org.jsoup.**
-dontwarn javax.lang.model.**
-dontwarn java.beans.**
# Rhino's optional JSR-223 (javax.script) ScriptEngine integration and the Nashorn-era
# jdk.dynalink linker classes it references are desktop-JVM-only and absent on Android.
# NewPipeExtractor only uses Rhino as a plain JS interpreter (for YouTube signature/"n"
# parameter deciphering) and never touches this optional integration, so these classes are
# unreachable at runtime — safe to silence rather than keep.
-dontwarn javax.script.**
-dontwarn jdk.dynalink.**

