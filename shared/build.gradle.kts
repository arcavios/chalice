import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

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
        // Runs commonTest on this computer, without a phone. Robolectric stands in for Android.
        withHostTest { isIncludeAndroidResources = true }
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
            implementation("org.jetbrains.compose.ui:ui-test:1.13.0")
        }
        getByName("androidHostTest").dependencies {
            implementation("org.robolectric:robolectric:4.18.1")
            implementation("androidx.activity:activity:1.12.4")
        }
        androidMain.dependencies {
            implementation("androidx.core:core-ktx:1.18.0")
        }
    }
}

compose.resources {
    packageOfResClass = "com.arcavios.chalice.resources"
}

// Both phones' tests save their screenshots here, for screenshots-page.sh to put on one page.
fun screenshots(phone: String) = layout.buildDirectory.dir("screenshots/$phone").get().asFile

tasks.withType<Test>().configureEach {
    val folder = screenshots("android")
    outputs.dir(folder)
    doFirst { folder.listFiles()?.forEach { it.delete() } }
    environment("SCREENSHOTS_DIR", folder.path)
    // Robolectric downloads Android by itself. Here, GitHub keeps it with everything else Gradle downloads.
    systemProperty("maven.repo.local", gradle.gradleUserHomeDir.resolve("caches/robolectric").path)
}
tasks.withType<KotlinNativeSimulatorTest>().configureEach {
    val folder = screenshots("ios")
    outputs.dir(folder)
    doFirst { folder.listFiles()?.forEach { it.delete() } }
    // The simulator passes on variables with this prefix, without it.
    environment("SIMCTL_CHILD_SCREENSHOTS_DIR", folder.path)
}
