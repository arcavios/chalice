plugins {
    id("com.android.application") version "9.4.1" apply false
    id("com.android.kotlin.multiplatform.library") version "9.4.1" apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.5.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
    id("org.jetbrains.compose") version "1.13.0" apply false
}

// Puts the screenshots the tests take on one page: build/screenshots-android/index.html and build/screenshots-ios/index.html.
fun registerScreenshots(phone: String, source: String) = tasks.register<Sync>("screenshots$phone") {
    val heading = "Chalice on $phone"
    from(source) { include("**/*--*.png") }
    into(layout.buildDirectory.dir("screenshots-${phone.lowercase()}"))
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
            "<!doctype html><meta charset=\"utf-8\"><title>$heading</title><style>$style</style>\n<h1>$heading</h1>\n$page\n"
        )
    }
}
registerScreenshots("Android", "app/build/outputs/managed_device_android_test_additional_output")
registerScreenshots("Ios", "build/ios-tests/screenshots")
