plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// CI passes -PversionCode=<run number> so every published build can install over the last one.
val buildNumber = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1

// The APK on GitHub (-Psideload=true) has an ID of its own, as it is signed with a different key than Google Play's.
// The Google Play ID can never change once it is uploaded.
val sideload = project.findProperty("sideload") == "true"

// The private key for Google Play, which is never in the repository. Without it, Play builds come out unsigned.
val playKeystore: String? = System.getenv("PLAY_UPLOAD_KEYSTORE_FILE")

android {
    namespace = "com.arcavios.chalice"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = if (sideload) "com.arcavios.chalice.sideload" else "com.arcavios.chalice"
        minSdk = 26
        targetSdk = 36
        versionCode = buildNumber
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // CI passes the version of the APK on GitHub. On Google Play, raise this by hand for each release.
        versionName = project.findProperty("versionName") as String? ?: "0.0.1"
    }

    signingConfigs {
        // Public, as it is in the repository. Only for the APK on GitHub.
        create("sideload") {
            storeFile = file("release.keystore")
            storePassword = "lifetracker"
            keyAlias = "lifetracker"
            keyPassword = "lifetracker"
        }
        if (playKeystore != null) {
            create("play") {
                storeFile = file(playKeystore)
                storePassword = System.getenv("PLAY_UPLOAD_PASSWORD")
                keyAlias = "upload"
                keyPassword = System.getenv("PLAY_UPLOAD_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName(if (sideload) "sideload" else "play")
        }
    }

    testOptions {
        animationsDisabled = true
        // A virtual phone that Gradle downloads, starts and stops by itself: ./gradlew pixel7DebugAndroidTest
        managedDevices.localDevices.create("pixel7") {
            device = "Pixel 7"
            apiLevel = 36
            systemImageSource = "google_apis"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":shared"))
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("org.jetbrains.compose.runtime:runtime:1.13.0")
    androidTestImplementation("org.jetbrains.compose.ui:ui-test-junit4:1.13.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}

// The page with the screenshots the tests take, even if a test fails.
tasks.matching { it.name == "pixel7DebugAndroidTest" }.configureEach { finalizedBy(":screenshotsAndroid") }
