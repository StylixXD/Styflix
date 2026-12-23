# R8 Optimization & Keep Rules
# Keep kotlinx.serialization models and generated serializers intact under R8 full mode
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.SerializationKt

-keep @kotlinx.serialization.Serializable class com.aperture.app.data.remote.model.** { *; }
-keep,includedescriptorclasses class com.aperture.app.data.remote.model.**$$serializer { *; }
-keepclassmembers class com.aperture.app.data.remote.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.aperture.app.data.remote.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep @kotlinx.serialization.Serializable class com.aperture.app.data.provider.** { *; }
-keep,includedescriptorclasses class com.aperture.app.data.provider.**$$serializer { *; }
-keepclassmembers class com.aperture.app.data.provider.** {
    *** Companion;
}
-keepclasseswithmembers class com.aperture.app.data.provider.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep @kotlinx.serialization.Serializable class com.aperture.app.data.addon.** { *; }
-keep,includedescriptorclasses class com.aperture.app.data.addon.**$$serializer { *; }
-keepclassmembers class com.aperture.app.data.addon.** {
    *** Companion;
}
-keepclasseswithmembers class com.aperture.app.data.addon.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep @kotlinx.serialization.Serializable class com.aperture.app.data.repository.** { *; }
-keep,includedescriptorclasses class com.aperture.app.data.repository.**$$serializer { *; }
-keepclassmembers class com.aperture.app.data.repository.** {
    *** Companion;
}
-keepclasseswithmembers class com.aperture.app.data.repository.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep @kotlinx.serialization.Serializable class com.aperture.app.data.tracker.** { *; }
-keep,includedescriptorclasses class com.aperture.app.data.tracker.**$$serializer { *; }
-keepclassmembers class com.aperture.app.data.tracker.** {
    *** Companion;
}
-keepclasseswithmembers class com.aperture.app.data.tracker.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep @kotlinx.serialization.Serializable class com.aperture.app.data.debrid.** { *; }
-keep,includedescriptorclasses class com.aperture.app.data.debrid.**$$serializer { *; }
-keepclassmembers class com.aperture.app.data.debrid.** {
    *** Companion;
}
-keepclasseswithmembers class com.aperture.app.data.debrid.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep @kotlinx.serialization.Serializable class com.aperture.app.data.preferences.** { *; }
-keep,includedescriptorclasses class com.aperture.app.data.preferences.**$$serializer { *; }
-keepclassmembers class com.aperture.app.data.preferences.** {
    *** Companion;
}
-keepclasseswithmembers class com.aperture.app.data.preferences.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep @kotlinx.serialization.Serializable class com.aperture.app.data.update.** { *; }
-keep,includedescriptorclasses class com.aperture.app.data.update.**$$serializer { *; }
-keepclassmembers class com.aperture.app.data.update.** {
    *** Companion;
}
-keepclasseswithmembers class com.aperture.app.data.update.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep @kotlinx.serialization.Serializable class com.aperture.app.domain.model.** { *; }
-keep,includedescriptorclasses class com.aperture.app.domain.model.**$$serializer { *; }
-keepclassmembers class com.aperture.app.domain.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.aperture.app.domain.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp / Conscrypt optional warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Firebase Firestore cloud models & Credential Manager under R8 full mode
-keep class com.aperture.app.data.cloud.** { *; }
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
}
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**

# Keep WebView @JavascriptInterface bridges intact under R8 full mode (critical for on-device JS addons)
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.aperture.app.data.addon.NuvioJsRunner$JsSandboxBridge { *; }
-keep class com.aperture.app.data.addon.NuvioJsRunner$FetchBuffer { *; }

# Strip verbose and debug android.util.Log calls in R8 release builds
# (Does not affect Aperture's local AppLogger diagnostics file.)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

