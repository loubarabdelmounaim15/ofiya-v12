# ProGuard / R8 Keep rules for Credential Manager, GoogleID, Supabase and Firebase Auth

-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.** { *; }
-keep class com.example.model.** { *; }
-keep class com.example.supabase.** { *; }
-keep class com.example.auth.** { *; }

-dontwarn com.google.android.gms.**
-dontwarn androidx.credentials.**
