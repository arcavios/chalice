package com.arcavios.chalice

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.Image
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import platform.posix.getenv

actual abstract class ScreenTest actual constructor()

@OptIn(ExperimentalTestApi::class)
internal actual fun runOnPhone(landscape: Boolean, test: ComposeUiTest.() -> Unit) {
    // An iPhone 17.
    val size = if (landscape) Size(2622f, 1206f) else Size(1206f, 2622f)
    runSkikoComposeUiTest(size, Density(3f)) { test() }
}

@OptIn(ExperimentalTestApi::class)
internal actual fun ComposeUiTest.picture(): ByteArray =
    Image.makeFromBitmap((this as SkikoComposeUiTest).captureToImage().asSkiaBitmap()).encodeToData()!!.bytes

@OptIn(ExperimentalForeignApi::class)
internal actual fun saveScreenshot(name: String, png: ByteArray) {
    val folder = getenv("SCREENSHOTS_DIR")?.toKString() ?: return
    val file = checkNotNull(fopen("$folder/$name", "wb")) { "couldn't save $folder/$name" }
    png.usePinned { fwrite(it.addressOf(0), 1u, png.size.toULong(), file) }
    fclose(file)
}
