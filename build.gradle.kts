// Root build file.
//
// Plugins are declared here with `apply false` so the version is defined once
// for the whole build; the `:app` module applies them without repeating it.
plugins {
    id("com.android.application") version "9.1.1" apply false
    id("com.android.library") version "9.1.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.21" apply false
}

// AGP 9.0+ built-in Kotlin removes org.jetbrains.kotlin.android, but Android Studio
// Kotlin DSL (.kts) sync requests prepareKotlinBuildScriptModel on subprojects.
allprojects {
    if (tasks.findByName("prepareKotlinBuildScriptModel") == null) {
        tasks.register("prepareKotlinBuildScriptModel") {
            description = "Prepares models for Kotlin build scripts in Android Studio."
        }
    }
}
