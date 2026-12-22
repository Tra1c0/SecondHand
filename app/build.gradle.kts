import com.android.build.api.variant.ApplicationVariant

plugins {
    id("com.android.application")
    kotlin("plugin.serialization") version "2.4.0"
    kotlin("plugin.compose") version "2.4.0"
}

// The owner's own signing key, only in the GitHub workflow (secrets, never in the repository).
// With it, each new APK installs as an update over the previous one and keeps all data.
val ownerKeystore: String? = System.getenv("AGENT_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }

android {
    compileSdk = 37

    signingConfigs {
        if (ownerKeystore != null) create("owner") {
            storeFile = file(ownerKeystore)
            storeType = "pkcs12"
            storePassword = System.getenv("AGENT_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("AGENT_KEY_ALIAS") ?: "agentkeyboard"
            keyPassword = System.getenv("AGENT_KEYSTORE_PASSWORD")
        }
    }

    defaultConfig {
        applicationId = "dev.personal.agentkeyboard"
        minSdk = 21
        targetSdk = 37
        // counted up by the workflow, so that Android accepts each build as an update
        // Stage 63: with the owner's key a missing or invalid number must fail, not fall back to 1
        // (a build with version code 1 would be refused as an update by every installed phone).
        versionCode = System.getenv("AGENT_VERSION_CODE")?.toIntOrNull()?.takeIf { it > 0 }
            ?: if (ownerKeystore != null) throw GradleException("AGENT_VERSION_CODE must be a positive number when AGENT_KEYSTORE_FILE is set (the workflow passes github.run_number)")
            else 1
        versionName = "0.1.0"
        ndk {
            abiFilters.clear()
            abiFilters.addAll(listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64"))
        }
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = false
            isDebuggable = false
            isJniDebuggable = false
        }
        create("nouserlib") { // same as release, but does not allow the user to provide a library
            isMinifyEnabled = true
            isShrinkResources = false
            isDebuggable = false
            isJniDebuggable = false
        }
        debug {
            // "normal" debug has minify for smaller APK to fit the GitHub 25 MB limit when zipped
            // and for better performance in case users want to install a debug APK
            isMinifyEnabled = true
            isJniDebuggable = false
            applicationIdSuffix = ".debug"
        }
        create("runTests") { // build variant for running tests on CI that skips tests known to fail
            isMinifyEnabled = false
            isJniDebuggable = false
        }
        create("debugNoMinify") { // the variant the owner installs (agent-apk.yml) and the IDE default
            // Stage 62: not debuggable. A debuggable app runs without the runtime's optimisations and
            // BuildConfig.DEBUG switches on debug mode (logs every committed word, throws on anomalies
            // a normal build tolerates). Everything else stays as it was, because the installed app and
            // its data depend on it: the variant name, the application id suffix ".debug", the signing
            // and the source set app/src/debugNoMinify. No R8 here (isMinifyEnabled stays false).
            isDebuggable = false
            isMinifyEnabled = false
            isJniDebuggable = false
            signingConfig = signingConfigs.getByName(if (ownerKeystore != null) "owner" else "debug")
            applicationIdSuffix = ".debug"
            isDefault = true
        }

        androidComponents.onVariants { variant: ApplicationVariant ->
            if (variant.buildType == "debug") {
                // got a little too big for GitHub after some dependency upgrades, so we remove the largest dictionary
                variant.androidResources.ignoreAssetsPatterns = listOf("main_ro.dict")
                variant.proguardFiles = emptyList()
                //noinspection ProguardAndroidTxtUsage we intentionally use the "normal" file here
                variant.proguardFiles.add(project.layout.buildDirectory.file(project.buildFile.parent + "/dontoptimize.pro"))
                variant.proguardFiles.add(project.layout.buildDirectory.file(project.buildFile.parent + "/proguard-rules.pro"))
            }
            variant.outputs.forEach { output ->
                if (output is com.android.build.api.variant.impl.VariantOutputImpl) {
                    output.outputFileName = "SecondHand_${defaultConfig.versionName}-${variant.buildType}.apk"
                }
            }
        }
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
        compose = true
    }

    externalNativeBuild {
        ndkBuild {
            path = File("src/main/jni/Android.mk")
        }
    }
    ndkVersion = "28.0.13004108"

    packaging {
        jniLibs {
            // shrinks APK by 3 MB, zipped size unchanged
            useLegacyPackaging = true
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // see https://github.com/HeliBorg/HeliBoard/issues/477
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    namespace = "helium314.keyboard.latin"
    lint {
        abortOnError = true
        // Stage 62: the shipped variant is no longer debuggable, so assemble would run lintVital on it
        // (about a minute more, and a second lint verdict on every build). The full lint
        // (lintDebugNoMinify, python3 tools/dev.py lint) is its own check in agent-tests.yml.
        checkReleaseBuilds = false
        // Only unchanged upstream translation gaps; new code remains checked.
        baseline = file("lint-baseline-upstream.xml")
    }
}

// Stage 54: the release notes of this build inside the APK (asset agent/release_notes.md), for the
// one-time "Neu in Build N" dialog after an update. Offline; local builds get it too.
abstract class EmbedReleaseNotes : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val notes: RegularFileProperty

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun embed() {
        val directory = output.get().asFile.resolve("agent")
        directory.mkdirs()
        notes.get().asFile.copyTo(directory.resolve("release_notes.md"), overwrite = true)
    }
}

androidComponents.onVariants { variant ->
    val embed = tasks.register<EmbedReleaseNotes>("embed${variant.name.replaceFirstChar { it.uppercase() }}ReleaseNotes") {
        notes.set(rootProject.layout.projectDirectory.file("release-notes/next.md"))
    }
    variant.sources.assets?.addGeneratedSourceDirectory(embed, EmbedReleaseNotes::output)
}

// SDK 36's Robolectric sandbox needs Java 21. Keep compilation at Java 17.
tasks.withType<Test>().configureEach {
    // Robolectric retains per-test app directories until its worker exits.
    // Bound temporary disk usage instead of accumulating every dictionary copy in one JVM.
    forkEvery = 1
    javaLauncher.set(project.extensions.getByType<JavaToolchainService>().launcherFor {
        languageVersion.set(JavaLanguageVersion.of(21))
    })
    // Respect explicitly configured local proxy/CA settings in the test worker.
    listOf("http.proxyHost", "http.proxyPort", "https.proxyHost", "https.proxyPort",
        "javax.net.ssl.trustStore").forEach { name ->
        System.getProperty(name)?.let { systemProperty(name, it) }
    }
    // Test classes side by side, for a machine with enough memory (each fork is a JVM of its own).
    (findProperty("testForks") as String?)?.toIntOrNull()?.let { maxParallelForks = it }
    // The real suggestion engine for tests in helium314.keyboard.engine (scripts/host-dictionary-library.sh); without it they are skipped.
    listOf("hostDictionaryLibrary", "engineProbe", "engineMeasure", "engineGuard").forEach { name ->
        (findProperty(name) as String?)?.let { systemProperty("secondhand.$name", it) }
    }
}

dependencies {
    implementation(project(":agent-core"))
    implementation("com.squareup.okhttp3:okhttp-android:5.3.2")
    implementation("androidx.startup:startup-runtime:1.2.0")
    // androidx
    implementation("androidx.core:core-ktx:1.17.0") // 1.18.0 requires minSdk 23
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.autofill:autofill:1.3.0")
    implementation("androidx.viewpager2:viewpager2:1.1.0")

    // kotlin
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")

    // compose
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(platform("androidx.compose:compose-bom:2025.11.01")) // newer requires minSdk 23
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    "debugNoMinifyImplementation"("androidx.compose.ui:ui-tooling")
    implementation("androidx.navigation:navigation-compose:2.9.8")
    implementation("sh.calvin.reorderable:reorderable:3.1.0") // for easier re-ordering
    implementation("com.github.skydoves:colorpicker-compose:1.1.3") // for user-defined colors, newer requires minSdk 23
    implementation("com.google.zxing:core:3.5.4") // QR encoder for the @qr command (Apache-2.0), core only, no scanner

    // test
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit")
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("androidx.test:runner:1.7.0")
    testImplementation("androidx.test:core:1.7.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
