# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.

# Keep NanoHTTPD classes
-keep class fi.iki.elonen.** { *; }

# Keep ML Kit classes
-keep class com.google.mlkit.** { *; }

# Keep Jsoup
-keeppackagenames org.jsoup.**
-keep class org.jsoup.** { *; }

# Keep kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.ezrecipe.app.**$$serializer { *; }
-keepclassmembers class com.ezrecipe.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.ezrecipe.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep the Recipe data class for serialization
-keep class com.ezrecipe.app.model.** { *; }

# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
