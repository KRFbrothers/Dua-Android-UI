# Readable stack traces from a minified release build: keep line numbers and
# map the source file name to one constant. Use the R8 mapping file
# (build/outputs/mapping/release/mapping.txt) to de-obfuscate class names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep the Compose runtime's reflective entry points.
-keep class androidx.compose.runtime.** { *; }

# Strip verbose and debug logs from minified release and perf builds so
# exception messages and internal diagnostics never reach production logcat.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

# Tink (pulled in by androidx.security:security-crypto) references
# compile-only annotations that are not on the runtime classpath. They are
# annotations only, never loaded at runtime, so R8 may ignore them. Without
# these lines `minifyReleaseWithR8` fails with "Missing class".
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# Keep Navigation 3 @Serializable NavKey classes and generated serializers for
# rememberNavBackStack() state restoration under R8 minification.
-keepattributes *Annotation*,InnerClasses
-keepclassmembers class ai.duagenai.design.nav.DuaNavKey** {
    *;
}
-keep class ai.duagenai.design.nav.DuaNavKey$** { *; }
