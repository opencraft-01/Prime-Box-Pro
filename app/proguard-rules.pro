# Proguard / R8 rules for :app & :core modules
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod, SourceFile, LineNumberTable

# Native P2P / QuickJS engines
-keep class com.nuvio.engine.** { *; }
-keep class com.quickjs.** { *; }
-keep class app.cash.quickjs.** { *; }

# Kotlinx Serialization (@Serializable models across app & core)
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.primebox.app.pro.** { *; }
-keep class com.primebox.app.pro.**$Companion { *; }
-keep class com.primebox.app.pro.**$$serializer { *; }

# Keep Room Entities & DAOs
-keep @androidx.room.Entity class com.primebox.app.pro.** { *; }
-keep @androidx.room.Dao interface com.primebox.app.pro.** { *; }

# Keep Google Credentials / Play Services Identity flows cleanly under R8 minification
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class com.google.android.gms.auth.api.** { *; }
-keep class com.google.android.gms.common.** { *; }
-keep class com.google.android.gms.tasks.** { *; }

# Suppress benign OkHttp / Conscrypt /BouncyCastle / JSR-305 warnings
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**

# --- Hardening: strip debug logging in release ---
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
}

# --- Hardening: flatten package hierarchy ---
-repackageclasses ''

# --- Hardening: keep JNI native method names ---
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
-keep class com.primebox.app.pro.security.** { *; }

# Rhino (org.mozilla:rhino, used by :csengine) references the JSR-223 javax.script API,
# which does not exist on Android. R8 fails on the missing class without these rules.
-dontwarn javax.script.**
-dontwarn org.mozilla.javascript.engine.**
-dontwarn org.mozilla.javascript.tools.**
-dontwarn java.beans.**
