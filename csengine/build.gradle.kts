plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    // Extensions resolve com.lagradost.api.R by this exact name, so it must not change.
    namespace = "com.lagradost.api"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // Aligned with root gradle/libs.versions.toml (coroutines = 1.11.0).
    // Pinned upstream recloudstream/cloudstream library/ source has not been compiled in yet;
    // see SYMBOL_MATRIX.md for exact additional Gradle deps required when importing library/.
    implementation(libs.kotlinx.coroutines.android)
}
