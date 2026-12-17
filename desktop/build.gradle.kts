import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    id("org.jetbrains.compose") version "1.7.3"
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(compose.components.resources)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")

    // JavaFX gives the desktop app a real in-window video surface (MP4 / H.264).
    val fx = "21.0.2"
    implementation("org.openjfx:javafx-base:$fx:win")
    implementation("org.openjfx:javafx-graphics:$fx:win")
    implementation("org.openjfx:javafx-media:$fx:win")
    implementation("org.openjfx:javafx-controls:$fx:win")
    implementation("org.openjfx:javafx-swing:$fx:win")
}

compose.desktop {
    application {
        mainClass = "com.primebox.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi, TargetFormat.Dmg, TargetFormat.Deb)
            packageName = "PrimeBox Pro"
            packageVersion = "1.0.0"
            description = "PrimeBox Pro for desktop"
            vendor = "PrimeBox"

            windows {
                menu = true
                shortcut = true
                // a stable, valid upgrade UUID so updates replace instead of duplicating
                upgradeUuid = "8f2c1d64-5b3a-4c7e-9a1f-2d6b8e4c0a71"
            }
            macOS {
                bundleID = "com.primebox.desktop"
            }
            linux {
                packageName = "primebox-pro"
            }
        }
    }
}
