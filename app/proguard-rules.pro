# ProGuard / R8 keep rules for OfiYa release builds (isMinifyEnabled = true)

# Preserve generic signatures, annotations, and nested class metadata
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, Exceptions, SourceFile, LineNumberTable
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}

# App models, auth, and Supabase layers
-keep class com.example.model.** { *; }
-keep class com.example.auth.** { *; }
-keep class com.example.supabase.** { *; }
-keep class com.example.update.** { *; }

# AndroidX Credential Manager & Google Identity (googleid)
-keep class androidx.credentials.** { *; }
-keep interface androidx.credentials.** { *; }
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keepclassmembers class com.google.android.libraries.identity.googleid.** { *; }
-keep class com.google.android.gms.auth.** { *; }
-keep class com.google.android.gms.common.** { *; }
-keep class com.google.android.gms.tasks.** { *; }
-keep class com.google.android.gms.location.** { *; }

# Firebase Messaging & Remote Config
-keep class com.google.firebase.** { *; }
-keepclassmembers class com.google.firebase.messaging.** { *; }
-keepclassmembers class com.google.firebase.remoteconfig.** { *; }

# MapLibre Native SDK
-keep class org.maplibre.** { *; }
-keep interface org.maplibre.** { *; }
-keepclassmembers class org.maplibre.** { *; }

# Retrofit / OkHttp / Moshi
-keepattributes *Annotation*, Signature
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep class retrofit2.** { *; }
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-keep class okio.** { *; }
-keep class com.squareup.moshi.** { *; }
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}

# Silence benign optional dependency warnings
-dontwarn com.google.android.gms.**
-dontwarn androidx.credentials.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-dontwarn org.maplibre.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
