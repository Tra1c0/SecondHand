plugins {
    // the same Android Gradle Plugin version as the main build (docs/BUILD.md)
    id("com.android.application") version "9.1.1" apply false
    // stage 124: the Kotlin version of the main build, for the Compose field
    id("org.jetbrains.kotlin.android") version "2.4.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.0" apply false
}
