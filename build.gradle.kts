buildscript {
    dependencies {
        // The Android plugin compiles Kotlin itself. This keeps its Kotlin version
        // the same as the Compose compiler plugin's.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
