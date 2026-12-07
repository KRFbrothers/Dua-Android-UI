// Add these to your app/build.gradle.kts

android {
    defaultConfig {
        buildConfigField(
            "String",
            "DUA_BACKEND_URL",
            "\"https://dua-ai-engine-xxxx-el.a.run.app\""
        )
    }
    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    val ktorVersion = "3.0.3"
    implementation("io.ktor:ktor-client-core:$ktorVersion")
    implementation("io.ktor:ktor-client-okhttp:$ktorVersion")
    implementation("io.ktor:ktor-client-sse:$ktorVersion")
    implementation("io.ktor:ktor-client-content-negotiation:$ktorVersion")
    implementation("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // Streaming Markdown renderer
    implementation("com.github.jeziellago:compose-markdown:0.5.7")
}
