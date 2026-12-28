plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.toaakash.timeline"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1 // The lowest that this Compose version accepts.
        }
    }

    defaultConfig {
        applicationId = "io.github.toaakash.timeline"
        minSdk = 26 // Android 8.0. Requirements D1, recommended answer.
        targetSdk = 36 // Android 16. Requirements D7, recommended answer.
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.lifecycle.runtime.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
