plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// CI passes -PversionCode=<run number> so every published build can install over the last one.
val buildNumber = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1

// The APK on GitHub (-Psideload=true) keeps the app's first ID, so it still updates the copies people already have.
// Google Play gets an ID of its own, which can never change once it is uploaded.
val sideload = project.findProperty("sideload") == "true"

// The private key for Google Play, which is never in the repository. Without it, Play builds come out unsigned.
val playKeystore: String? = System.getenv("PLAY_UPLOAD_KEYSTORE_FILE")

android {
    namespace = "io.github.aviouslyy.lifetracker"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = if (sideload) "io.github.aviouslyy.lifetracker" else "com.arcavios.reservoir"
        minSdk = 26
        targetSdk = 36
        versionCode = buildNumber
        // On Google Play, raise this by hand for each release.
        versionName = if (sideload) "1.0.$buildNumber" else "1.0.0"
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
}
