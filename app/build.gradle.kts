plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

/* ============================================================================
 *  Where the backend lives — resolved ONCE, per build type.
 *
 *  The base URL is NOT a Kotlin literal. It is a generated `BuildConfig` field,
 *  so a debug build, a release build and a CI run can each point at a different
 *  service without editing source. Precedence, highest first:
 *
 *    1. -PduaApiBaseUrlDebug / -PduaApiBaseUrlRelease   (per build type)
 *    2. -PduaApiBaseUrl                                 (all build types)
 *    3. DUA_API_BASE_URL                                (environment)
 *    4. the default below                               (the live Cloud Run service)
 *
 *  Examples:
 *    ./gradlew assembleDebug -PduaApiBaseUrl=http://10.0.2.2:8080
 *    DUA_API_BASE_URL=https://staging.example ./gradlew assembleRelease
 *
 *  No secret belongs here: the base URL is a public host, and the bearer token
 *  is supplied at runtime by TokenStore, never baked into the APK.
 * ==========================================================================*/

/** The live Cloud Run service, used when nothing overrides it. */
val defaultApiBaseUrl = "https://dua-api-228305912525.us-central1.run.app"

/** The live Cloud Run engine, used when nothing overrides it. */
val defaultEngineBaseUrl = "https://dua-ai-engine-228305912525.asia-south1.run.app"

/**
 * Resolves the base URL for one build type.
 *
 * @param buildTypeSuffix the per-build-type property suffix ("Debug" / "Release").
 */
fun apiBaseUrlFor(buildTypeSuffix: String): String {
    val candidates =
        listOf(
            providers.gradleProperty("duaApiBaseUrl$buildTypeSuffix").orNull,
            providers.gradleProperty("duaApiBaseUrl").orNull,
            providers.environmentVariable("DUA_API_BASE_URL").orNull,
        )
    return candidates.firstOrNull { !it.isNullOrBlank() }?.trim()?.trimEnd('/')
        ?: defaultApiBaseUrl
}

/**
 * The Google OAuth Web client ID for native Google sign-in. It is a public
 * identifier, not a secret. Same precedence as [apiBaseUrlFor] without the
 * build-type suffix: the `duaGoogleWebClientId` property, then the
 * `GOOGLE_CLIENT_ID` environment variable. Blank disables the button.
 */
fun googleWebClientId(): String {
    val candidates =
        listOf(
            providers.gradleProperty("duaGoogleWebClientId").orNull,
            providers.environmentVariable("GOOGLE_CLIENT_ID").orNull,
        )
    return candidates.firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
}

/**
 * Resolves the engine URL for one build type.
 *
 * Same precedence as [apiBaseUrlFor]: a per-build-type property, then the
 * shared property, then the environment, then [defaultEngineBaseUrl].
 *
 * @param buildTypeSuffix the per-build-type property suffix ("Debug" / "Release").
 */
fun engineBaseUrlFor(buildTypeSuffix: String): String {
    val candidates =
        listOf(
            providers.gradleProperty("duaEngineBaseUrl$buildTypeSuffix").orNull,
            providers.gradleProperty("duaEngineBaseUrl").orNull,
            providers.environmentVariable("DUA_ENGINE_BASE_URL").orNull,
        )
    return candidates.firstOrNull { !it.isNullOrBlank() }?.trim()?.trimEnd('/')
        ?: defaultEngineBaseUrl
}

/* ============================================================================
 *  Release signing.
 *
 *  A release build is only installable as an update if it is signed with the
 *  SAME key as the build already on the device. Before this block existed the
 *  release build type declared no `signingConfig` at all, so `assembleRelease`
 *  produced an unsigned APK that no store and no device would accept.
 *
 *  The key is never in this repo. `.gitignore` blocks `*.jks`, `*.keystore`,
 *  `keystore.properties` and `signing.properties`, and AGENTS.md section 4
 *  records that no keystore has ever been committed. The four values arrive
 *  from one of two places, in this order:
 *
 *    1. `keystore.properties` at the repo root (local builds, git-ignored)
 *    2. environment variables (CI): DUA_KEYSTORE_PATH, DUA_KEYSTORE_PASSWORD,
 *       DUA_KEY_ALIAS, DUA_KEY_PASSWORD
 *
 *  When neither is present the `release` signing config is not created, and
 *  `checkReleaseSigning` fails `assembleRelease` / `bundleRelease` with the
 *  reason. A release APK signed with the throwaway debug key would install
 *  nowhere and update nothing, so failing is the honest outcome.
 * ==========================================================================*/

/**
 * `keystore.properties` at the repo root, read through a provider.
 *
 * Why a provider and not `file.readText()`: `gradle.properties` turns the
 * configuration cache on. A plain read at configuration time is invisible to
 * the cache, so editing the keystore file would keep serving the old key from
 * a cached configuration. `providers.fileContents` registers the file as a
 * configuration input, so a change invalidates the cache. A missing file
 * yields an empty string, which parses to an empty map.
 *
 * The parse is hand-rolled rather than `java.util.Properties`: the Gradle
 * Kotlin DSL script classpath does not expose the `java.util` package, so
 * `java.util.Properties()` fails to resolve and the whole build script fails to
 * compile. The format here is the one this file actually uses, `key=value` per
 * line with `#` comments, which is a subset of what Properties accepts.
 */
val keystoreProperties: Provider<Map<String, String>> =
    providers
        .fileContents(rootProject.layout.projectDirectory.file("keystore.properties"))
        .asText
        // `orElse("")` is required, not cosmetic: when the file does not exist
        // `asText` is a provider with NO value, and `.get()` on it throws
        // MissingValueException at configuration time. That is the normal case
        // for every build without a keystore, including CI, so without this the
        // whole build script fails before any task runs.
        .orElse("")
        .map { text ->
            text
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val separator = line.indexOf('=')
                    if (separator <= 0) {
                        null
                    } else {
                        line.substring(0, separator).trim() to
                            line.substring(separator + 1).trim()
                    }
                }.toMap()
        }

/** One signing value: `keystore.properties` first, then the environment. */
fun signingValue(
    propertyKey: String,
    envKey: String,
): String? =
    keystoreProperties.get()[propertyKey]?.takeIf { it.isNotBlank() }
        ?: providers.environmentVariable(envKey).orNull?.takeIf { it.isNotBlank() }

val releaseKeystorePath: String? = signingValue("storeFile", "DUA_KEYSTORE_PATH")
val releaseKeystorePassword: String? = signingValue("storePassword", "DUA_KEYSTORE_PASSWORD")
val releaseKeyAlias: String? = signingValue("keyAlias", "DUA_KEY_ALIAS")
val releaseKeyPassword: String? = signingValue("keyPassword", "DUA_KEY_PASSWORD")

/**
 * True only when all four values are present AND the keystore file exists.
 *
 * A provider, so `checkReleaseSigning` evaluates it at execution time against
 * the real filesystem rather than against a cached configuration.
 */
val hasReleaseKeystore: Provider<Boolean> =
    providers.provider {
        val path = releaseKeystorePath ?: return@provider false
        val complete =
            listOf(releaseKeystorePassword, releaseKeyAlias, releaseKeyPassword)
                .all { !it.isNullOrBlank() }
        complete && rootProject.file(path).isFile
    }

android {
    namespace = "ai.duagenai.design"
    compileSdk = 37

    defaultConfig {
        applicationId = "ai.krfbrothers.dua"
        minSdk = 24
        targetSdk = 36
        // Bumped by hand on every release. Android refuses to install an update
        // whose versionCode is not higher than the installed one, so a release
        // without a bump cannot ship.
        versionCode = 2
        versionName = "1.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Created only when a key is actually configured. `release` below reads it
    // with `findByName`, which returns null when it is absent, and
    // `checkReleaseSigning` then fails the release build instead of letting an
    // unsigned artefact through.
    signingConfigs {
        // CI signs every debug APK with one fixed key (debug-apk-release.yml
        // writes it from a secret and sets DUA_DEBUG_KEYSTORE_PATH), so a new
        // build installs as an update over the previous one. Locally the
        // variable is unset and AGP's own ~/.android/debug.keystore is used.
        // The passwords and alias are the standard public debug values; the
        // keystore file itself is what stays secret.
        val fixedDebugKeystore = providers.environmentVariable("DUA_DEBUG_KEYSTORE_PATH").orNull
        if (!fixedDebugKeystore.isNullOrBlank()) {
            getByName("debug") {
                storeFile = file(fixedDebugKeystore)
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
        if (hasReleaseKeystore.get()) {
            create("release") {
                storeFile = rootProject.file(releaseKeystorePath.orEmpty())
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // The default for a debug build is the live service too: the app is
            // being wired to a real backend, so "debug" must not silently mean
            // "the placeholder". Override with -PduaApiBaseUrlDebug=... to point
            // at a local emulator host (http://10.0.2.2:8080) instead.
            buildConfigField("String", "API_BASE_URL", "\"${apiBaseUrlFor("Debug")}\"")
            buildConfigField("String", "ENGINE_BASE_URL", "\"${engineBaseUrlFor("Debug")}\"")
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${googleWebClientId()}\"")
        }
        release {
            // R8 shrinks and obfuscates the release build, and drops unused
            // resources. pr-checks.yml runs `minifyReleaseWithR8` on every PR
            // so a missing keep rule fails CI, not a release. Keep the
            // mapping file of every shipped build (build/outputs/mapping/release/)
            // to read its crash stack traces.
            isMinifyEnabled = true
            isShrinkResources = true
            // Null when no keystore is configured; `checkReleaseSigning` fails
            // assembleRelease / bundleRelease in that case, so an unsigned
            // artefact is never produced silently.
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            buildConfigField("String", "API_BASE_URL", "\"${apiBaseUrlFor("Release")}\"")
            buildConfigField("String", "ENGINE_BASE_URL", "\"${engineBaseUrlFor("Release")}\"")
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${googleWebClientId()}\"")
        }
        create("perf") {
            initWith(getByName("release"))
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        // Required for the generated API_BASE_URL and ENGINE_BASE_URL fields
        // above. AGP 8.x turns BuildConfig generation off by default, so without
        // this the fields do not exist and ApiConfig would not compile.
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    // Android lint runs in pr-checks.yml. The baseline records the warnings
    // that existed when lint was turned on, so CI fails only on NEW issues.
    // Fix an old one and regenerate the baseline; never add to it by hand.
    lint {
        baseline = file("lint-baseline.xml")
        abortOnError = true
        // A new WARNING fails too, not only a new error: the baseline already
        // holds every warning that existed when lint was turned on.
        warningsAsErrors = true
        // Version-availability checks change on their own whenever a library
        // ships a release, so they would fail CI with no code change.
        // Upgrades are an owner decision anyway (AGENTS.md 6.10).
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xannotation-default-target=param-property")
    }
}

// Not on the test classpath. Robolectric loads this jar in its own sandbox.
// Gradle 9 accepts dependencies only on a dependency scope, not on a resolvable view.
val robolectricAndroidAllDeps = configurations.dependencyScope("robolectricAndroidAllDeps")
val robolectricAndroidAll =
    configurations.resolvable("robolectricAndroidAll") {
        extendsFrom(robolectricAndroidAllDeps.get())
    }

dependencies {
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")

    // Compose BOM pins every Compose artifact to one compatible set.
    // 2026.11.01 ships Material3 1.5.0.
    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    // Create Agent's shape morph (Morph + RoundedPolygon).
    implementation("androidx.graphics:graphics-shapes:1.0.1")

    // Backdrop blur behind the chat's glass controls. 1.7.2 is the last release built with this
    // project's Kotlin 2.2.21; 1.7.3 and later need Kotlin 2.3.
    implementation("dev.chrisbanes.haze:haze:1.7.2")

    // Large-screen window size classes (currentWindowAdaptiveInfo) for the dual-pane nav host.
    // No version: compose-bom above pins it, to the same set as Material3 and Navigation 3.
    implementation("androidx.compose.material3.adaptive:adaptive")

    implementation("androidx.navigation3:navigation3-runtime:1.2.2")
    implementation("androidx.navigation3:navigation3-ui:1.2.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-navigation3:2.11.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.9.0")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    // Native Google sign-in (Credential Manager). The ID token goes to
    // POST /api/account/google-token; the app never talks to Google's servers itself.
    implementation("androidx.credentials:credentials:1.6.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    // SDK 34 jar Robolectric 4.18.1 loads (DefaultSdkProvider: 10818077, instrumentation i7). Gradle fetches it so tests do not HTTP-download it.
    add("robolectricAndroidAllDeps", "org.robolectric:android-all-instrumented:14-robolectric-10818077-i7")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("androidx.test:core:1.7.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Robolectric 4.18.1 skips its own download only when this exact jar is already in ~/.m2.
val copyRobolectricAndroidAll =
    tasks.register<Copy>("copyRobolectricAndroidAll") {
        from(robolectricAndroidAll.get())
        into(
            providers.systemProperty("user.home").map { home ->
                File(
                    home,
                    ".m2/repository/org/robolectric/android-all-instrumented/14-robolectric-10818077-i7",
                )
            },
        )
    }

/**
 * Closed local port passed to JVM unit tests as `dua.test.apiBaseUrl` and
 * `dua.test.engineBaseUrl` so unmocked HTTP calls refuse immediately in both
 * local and CI runs without altering `BuildConfig` compile inputs.
 */
val defaultTestOfflineUrl = "https://127.0.0.1:9"

fun testBaseUrlFor(
    propertyName: String,
    envName: String,
): String {
    val candidates =
        listOf(
            providers.gradleProperty(propertyName).orNull,
            providers.environmentVariable(envName).orNull,
        )
    return candidates.firstOrNull { !it.isNullOrBlank() }?.trim()?.trimEnd('/')
        ?: defaultTestOfflineUrl
}

val testApiBaseUrl = testBaseUrlFor("duaTestApiBaseUrl", "DUA_TEST_API_BASE_URL")
val testEngineBaseUrl = testBaseUrlFor("duaTestEngineBaseUrl", "DUA_TEST_ENGINE_BASE_URL")

tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    dependsOn(copyRobolectricAndroidAll)
    systemProperty("dua.test.apiBaseUrl", testApiBaseUrl)
    systemProperty("dua.test.engineBaseUrl", testEngineBaseUrl)
}

/* ============================================================================
 *  Release signing gate.
 *
 *  `assembleRelease` and `bundleRelease` depend on this task, which fails when
 *  no release keystore is configured. Without it the release build type would
 *  quietly produce `app-release-unsigned.apk`, which installs nowhere, and the
 *  failure would surface only when someone tried to ship it.
 *
 *  `tasks.matching { ... }.configureEach` rather than `tasks.named(...)`: the
 *  AGP tasks are registered after this script body runs, and `named` would
 *  throw at configuration time. `configureEach` is also configuration-cache
 *  safe, which `gradle.properties` requires.
 * ==========================================================================*/

val checkReleaseSigning =
    tasks.register("checkReleaseSigning") {
        group = "verification"
        description = "Fails when a release build would have no signing key."
        doLast {
            if (!hasReleaseKeystore.get()) {
                throw GradleException(
                    "No release keystore configured, so a release build cannot be signed. " +
                        "Provide keystore.properties at the repo root (storeFile, storePassword, " +
                        "keyAlias, keyPassword) or the DUA_KEYSTORE_PATH, DUA_KEYSTORE_PASSWORD, " +
                        "DUA_KEY_ALIAS and DUA_KEY_PASSWORD environment variables. " +
                        "An unsigned APK installs nowhere, and one signed with the debug key " +
                        "cannot update an install signed with the release key.",
                )
            }
        }
    }

tasks
    .matching { it.name == "assembleRelease" || it.name == "bundleRelease" }
    .configureEach { dependsOn(checkReleaseSigning) }
