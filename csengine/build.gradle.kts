plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    // Extensions resolve com.lagradost.api.R by this exact name, so it must not change.
    namespace = "com.lagradost.api"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // CloudStream's published extension API. Pinned deliberately: see PRD §7.2.
    implementation("com.github.recloudstream.cloudstream:library:master-SNAPSHOT")

    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.16.1")
    implementation("org.mozilla:rhino:1.8.1")
    implementation("com.github.Blatzar:NiceHttp:0.4.18")
    implementation("com.fleeksoft.ksoup:ksoup:0.2.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
}
