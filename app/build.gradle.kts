plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// CI passes -PversionCode=<run number> so every published build can install over the last one.
val buildNumber = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1

// The APK on GitHub (-Psideload=true) has an ID of its own, as it is signed with a different key than Google Play's.
// The Google Play ID can never change once it is uploaded.
val sideload = project.findProperty("sideload") == "true"

// The private keys are never in the repository. Without its key, the APK for GitHub is signed with this computer's debug
// key, and the bundle for Google Play comes out unsigned.
val releaseKeystore: String? = System.getenv("ANDROID_KEYSTORE_FILE")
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
        if (releaseKeystore != null) {
            create("sideload") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = "chalice"
                keyPassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            }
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
            signingConfig = if (sideload) {
                signingConfigs.findByName("sideload") ?: signingConfigs.getByName("debug")
            } else {
                signingConfigs.findByName("play")
            }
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

// Puts the screenshots the tests take on one page, app/build/screenshots/index.html, even if a test fails.
val screenshotGallery = tasks.register<Sync>("screenshotGallery") {
    from(layout.buildDirectory.dir("outputs/managed_device_android_test_additional_output")) { include("**/*--*.png") }
    into(layout.buildDirectory.dir("screenshots"))
    eachFile { path = name }
    includeEmptyDirs = false
    doLast {
        val shots = destinationDir.listFiles { file -> file.extension == "png" }.orEmpty().sortedBy { it.name }
        val page = shots.groupBy { it.name.substringBefore("--") }.entries.joinToString("\n") { (group, files) ->
            "<h2>${group.replace('_', ' ')}</h2>\n" + files.joinToString("\n") { file ->
                val title = file.nameWithoutExtension.substringAfter("--").replace('_', ' ').substringAfter(' ')
                "<figure><a href=\"${file.name}\"><img src=\"${file.name}\" alt=\"$title\"></a><figcaption>$title</figcaption></figure>"
            }
        }
        val style = "body{background:#1b1b20;color:#eee;font:15px system-ui;margin:32px}figure{display:inline-block;margin:0 24px 24px 0}" +
            "img{max-height:520px;max-width:90vw;border:1px solid #444;border-radius:14px}figcaption{color:#bbb}"
        destinationDir.resolve("index.html").writeText(
            "<!doctype html><meta charset=\"utf-8\"><title>Chalice screenshots</title><style>$style</style>\n<h1>Chalice screenshots</h1>\n$page\n"
        )
    }
}
tasks.matching { it.name == "pixel7DebugAndroidTest" }.configureEach { finalizedBy(screenshotGallery) }
