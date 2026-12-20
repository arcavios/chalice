import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    android {
        namespace = "com.arcavios.chalice.shared"
        compileSdk { version = release(37) { minorApiLevel = 1 } }
        minSdk = 26
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        // Off by default, but the fonts and images in composeResources need it to reach the APK.
        androidResources { enable = true }
        // Runs commonTest on this computer, without a phone.
        withHostTest {}
    }
    // iPhones and iPads, and the simulator on Apple silicon Macs. Xcode links this into the app in iosApp.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "ChaliceKit"
            isStatic = true
            binaryOption("bundleId", "com.arcavios.chalice.kit")
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.compose.runtime:runtime:1.13.0")
            implementation("org.jetbrains.compose.ui:ui:1.13.0")
            implementation("org.jetbrains.compose.foundation:foundation:1.13.0")
            implementation("org.jetbrains.compose.material3:material3:1.13.0")
            implementation("org.jetbrains.compose.components:components-resources:1.13.0")
            implementation("org.jetbrains.compose.material:material-icons-core:1.7.3")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        iosTest.dependencies {
            implementation("org.jetbrains.compose.ui:ui-test:1.13.0")
        }
        androidMain.dependencies {
            implementation("androidx.core:core-ktx:1.18.0")
        }
    }
}

compose.resources {
    packageOfResClass = "com.arcavios.chalice.resources"
}
