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
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // The engine needs no extension library at compile time: every call into a .cs3 goes
    // through reflection, and org.json / HttpURLConnection ship with Android.
    // Only coroutines is real, and its version matches the app's Kotlin.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
