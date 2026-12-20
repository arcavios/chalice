package com.arcavios.chalice

import android.content.Context
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescriptionExactly
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/** Uses the app like a player would, and takes screenshots of the whole phone, keyboard included. */
class PhoneRobot(private val compose: ComposeTestRule) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var scenario: ActivityScenario<MainActivity>? = null

    /** Opens the app as if newly installed. */
    fun start() {
        // Android's own tip about full-screen apps would cover this one, and an emulator hides its keyboard.
        shell("settings put secure immersive_mode_confirmations confirmed")
        shell("settings put secure show_ime_with_hard_keyboard 1")
        instrumentation.targetContext.getSharedPreferences("game", Context.MODE_PRIVATE).edit().clear().commit()
        launch()
    }

    /** Closes the app and opens it again, as a cold start. */
    fun restart() {
        close()
        launch()
    }

    /** Has Android rebuild the screen while the app stays open, as a switch to dark mode does. */
    fun rebuild() {
        scenario!!.recreate()
        compose.waitForIdle()
    }

    private fun launch() {
        closeOthersMessage()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
    }

    fun close() {
        scenario?.close()
        scenario = null
    }

    fun openMenu() = tapLabel("Game menu")

    /** The only text field on screen. */
    fun field() = compose.onNode(hasSetTextAction())
    fun nameField(name: String) = compose.onNode(hasSetTextAction() and hasText(name))

    /** The "+" or "−" beside a player's life total, which sits on the spot to tap. */
    fun lifeHint(symbol: String, seat: Int) = compose.onAllNodes(hasText(symbol))[seat]

    fun sees(text: String) = compose.onNode(hasText(text)).assertIsDisplayed()
    fun count(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().size

    fun tapText(text: String) = tap(compose.onNode(hasText(text)))
    fun tapLabel(description: String) = tap(compose.onNode(hasContentDescriptionExactly(description)))

    fun tap(node: SemanticsNodeInteraction) {
        // A window is drawn before Android makes it the active one, and only the active one can open the keyboard.
        waitFor("the tapped window to be active") { (node.fetchSemanticsNode().root as ViewRootForTest).view.hasWindowFocus() }
        // From its corner on screen, as a sideways panel swaps its width and height.
        val middle = node.fetchSemanticsNode().boundsInRoot.let { Offset(it.width / 2, it.height / 2) }
        node.performTouchInput { click(middle) }
        compose.waitForIdle()
    }

    fun waitForKeyboard(shown: Boolean) =
        waitFor("keyboard shown: $shown") { ("mInputShown=true" in shell("dumpsys input_method")) == shown }

    fun waitForLandscape(landscape: Boolean) = waitFor("landscape: $landscape") {
        compose.waitForIdle()
        instrumentation.uiAutomation.takeScreenshot().let { it.width > it.height } == landscape
    }

    /** Saves the screen once it has stopped moving. [group] is its heading in the gallery. */
    fun screenshot(group: String, title: String) {
        compose.waitForIdle()
        closeOthersMessage()
        var shot = instrumentation.uiAutomation.takeScreenshot()
        waitFor("a still screen for $title") {
            SystemClock.sleep(100)
            val next = instrumentation.uiAutomation.takeScreenshot()
            next.sameAs(shot).also { shot = next }
        }
        // Gradle copies this folder off the phone after the tests.
        val folder = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File)
            ?: instrumentation.targetContext.getExternalFilesDir("screenshots")!!
        folder.mkdirs()
        File(folder, "$group--$title.png".replace(' ', '_')).outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun waitFor(what: String, condition: () -> Boolean) {
        // Only reached when something is wrong, so it is long enough for the slowest computer.
        val end = SystemClock.uptimeMillis() + 90_000
        while (!condition()) {
            check(SystemClock.uptimeMillis() < end) { "Timed out waiting for $what. On top: ${windowOnTop()}" }
            closeOthersMessage()
            SystemClock.sleep(50)
        }
    }

    /**
     * On a slow computer, other parts of Android can stop responding, such as the home screen. Android's message about it
     * covers the app and takes its taps, so this closes it. One about this app stays, and fails the test.
     */
    private fun closeOthersMessage() {
        val window = windowOnTop()
        val app = window.substringAfter("Application Not Responding: ", "").ifEmpty { window.substringAfter("Application Error: ", "") }
        if (app.isNotEmpty() && instrumentation.targetContext.packageName !in app) {
            // Its "Close app" button. Android then starts that part again.
            instrumentation.uiAutomation.rootInActiveWindow?.findAccessibilityNodeInfosByViewId("android:id/aerr_close")
                ?.firstOrNull()?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
    }

    private fun windowOnTop() = shell("dumpsys window").lineSequence().firstOrNull { "mCurrentFocus=" in it }.orEmpty().trim()

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }
}
