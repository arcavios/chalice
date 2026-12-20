package com.arcavios.chalice

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File

/** Runs on Robolectric: Android itself, but on this computer instead of a phone. Newer versions of it need a newer Java. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
actual abstract class ScreenTest actual constructor()

@OptIn(ExperimentalTestApi::class)
internal actual fun runOnPhone(landscape: Boolean, test: ComposeUiTest.() -> Unit) {
    // A Pixel 7.
    RuntimeEnvironment.setQualifiers(if (landscape) "w914dp-h411dp-land-420dpi" else "w411dp-h914dp-port-420dpi")
    val context = RuntimeEnvironment.getApplication()
    // The empty screen the test puts the app on.
    shadowOf(context.packageManager).addOrUpdateActivity(ActivityInfo().apply {
        packageName = context.packageName
        name = ComponentActivity::class.java.name
        theme = android.R.style.Theme_Material_NoActionBar_Fullscreen
    })
    runComposeUiTest { test() }
}

/** Draws every window, as a dialog has one of its own that dims what is behind it. */
@OptIn(ExperimentalTestApi::class)
internal actual fun ComposeUiTest.picture(): ByteArray = runOnUiThread {
    val windows = WindowInspector.getGlobalWindowViews().filter { it.visibility == View.VISIBLE }
    val picture = Bitmap.createBitmap(windows.maxOf { it.width }, windows.maxOf { it.height }, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(picture)
    for (window in windows) {
        val params = window.layoutParams as WindowManager.LayoutParams
        if (params.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
            canvas.drawColor(Color.argb((params.dimAmount * 255).toInt(), 0, 0, 0))
        }
        val corner = IntArray(2).also(window::getLocationOnScreen)
        canvas.save()
        canvas.translate(corner[0].toFloat(), corner[1].toFloat())
        window.draw(canvas)
        canvas.restore()
    }
    ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}

internal actual fun saveScreenshot(name: String, png: ByteArray) {
    File(System.getenv("SCREENSHOTS_DIR") ?: return, name).writeBytes(png)
}
