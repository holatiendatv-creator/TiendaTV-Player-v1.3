# TiendaTV Player ProGuard / R8 Rules
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*

# Keep all data models, Room entities/DAOs, Gson DTOs, ViewerProfile, SyncPayload
-keep class com.tiendatv.player.data.** { *; }
-keep class com.tiendatv.player.update.** { *; }
-keep class com.tiendatv.player.player.StreamDiagnostics** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Keep Gson TypeToken generic types
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# Keep Media3 + Jellyfin FFmpeg native JNI decoder classes
-keep class androidx.media3.** { *; }
-keep class org.jellyfin.media3.** { *; }
-dontwarn androidx.media3.**
-dontwarn org.jellyfin.media3.**

# Keep Embedded LibVLC JNI bridge classes (in-app fallback for legacy VOD codecs)
-keep class org.videolan.libvlc.** { *; }
-dontwarn org.videolan.libvlc.**

# OkHttp / Okio optional JVM platform classes
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
