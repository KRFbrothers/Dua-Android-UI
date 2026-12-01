# Readable stack traces from a minified release build: keep line numbers and
# map the source file name to one constant. Use the R8 mapping file
# (build/outputs/mapping/release/mapping.txt) to de-obfuscate class names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep the Compose runtime's reflective entry points.
-keep class androidx.compose.runtime.** { *; }

# org.json is part of the platform, but keep the model classes readable in
# stack traces when minification is enabled for a release build.
-keepclassmembers class ai.duagenai.design.** {
    <fields>;
}
