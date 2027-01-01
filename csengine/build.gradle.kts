plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

android {
    // Extensions resolve com.lagradost.api.R by this exact name, so it must not change.
    namespace = "com.lagradost.api"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
        // Replaces upstream buildkonfig (package com.lagradost.api, object BuildConfig).
        buildConfigField("String", "MDL_API_KEY", "\"\"")
        buildConfigField("String", "TRAKT_CLIENT_ID", "\"\"")
    }
    buildFeatures {
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        freeCompilerArgs.addAll(
            "-Xexpect-actual-classes",
            "-opt-in=com.lagradost.cloudstream3.InternalAPI",
            "-opt-in=com.lagradost.cloudstream3.Prerelease"
        )
    }
}

dependencies {
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.jsoup)
    implementation(libs.okhttp)

    // Exact pinned runtime deps from recloudstream/cloudstream (commit f2ffe6a21b62d1e79ae0db31db7fe5cfa4eef57c)
    // Required when compiling upstream library/ sources into :csengine.
    implementation("androidx.annotation:annotation:1.10.0")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.13.1")
    implementation("org.jetbrains.kotlinx:atomicfu:0.33.0")
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-io-core:0.9.1")
    implementation("com.fleeksoft.ksoup:ksoup:0.2.6")
    implementation("io.ktor:ktor-http:3.5.0")
    implementation("com.github.Blatzar:NiceHttp:0.4.18")
    implementation("org.mozilla:rhino:1.8.1")
    implementation("dev.whyoleg.cryptography:cryptography-core:0.6.0")
    implementation("dev.whyoleg.cryptography:cryptography-provider-optimal:0.6.0")
    implementation("com.github.teamnewpipe:NewPipeExtractor:v0.26.3")
    implementation("org.jetbrains.kotlin:kotlin-reflect:2.5.0")
}
