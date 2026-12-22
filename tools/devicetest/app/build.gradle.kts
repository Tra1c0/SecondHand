plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// A tiny target app for the emulator tests: four input fields and helpers the host script needs.
// Java, and one Compose text field in Kotlin (stage 124: apps written with Compose talk to the keyboard differently). It is installed next to the keyboard in the emulator only.
android {
    namespace = "dev.personal.secondhand.devicetest"
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.personal.secondhand.devicetest"
        minSdk = 30
        targetSdk = 34
        versionCode = 1
        versionName = "1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    // Stage 73c: the inline suggestion chip of the fake autofill service (the same library and version
    // as the keyboard uses to style such chips). In this test app only.
    implementation("androidx.autofill:autofill:1.3.0")
    // Stage 124: the Compose text field, the versions of the keyboard's settings pages
    implementation(platform("androidx.compose:compose-bom:2025.11.01"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity:1.11.0")
}
