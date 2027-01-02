package com.arcavios.chalice

import android.content.Context
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.WindowInsets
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
    private var closingFullScreenTip = false

    /** Opens the app as if newly installed. */
    fun start() {
        // Android's own tip about full-screen apps would cover this one, and an emulator hides its keyboard. Android reads the
        // first setting a moment later, and if the app is full screen before then the tip still shows, even after the setting
        // is read, so closeMessages() also closes the tip.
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
        closeMessages()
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

    fun text(text: String) = compose.onNode(hasText(text))
    fun sees(text: String) = compose.onNode(hasText(text)).assertIsDisplayed()
    fun seesLabel(description: String) = compose.onNode(hasContentDescriptionExactly(description)).assertIsDisplayed()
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

    /** Checks that the whole dialog is just above the keyboard, going by what is at its bottom. */
    fun seesDialogAboveKeyboard(bottomOf: SemanticsNodeInteraction) = waitFor("the dialog above the keyboard") {
        // The space at the bottom of the dialog and below it.
        gapAboveKeyboard(bottomOf)?.let { it in 30f..42f } == true
    }

    /** Checks that all of a field can be seen while typing in it. */
    fun seesAboveKeyboard(field: SemanticsNodeInteraction) = waitFor("the field above the keyboard") {
        val size = field.fetchSemanticsNode().let { it.size.height - it.boundsInWindow.height }
        gapAboveKeyboard(field)?.let { it >= 0 && size < 2 } == true
    }

    /** How many dp are between [node] and the keyboard, or null if the keyboard isn't open. */
    private fun gapAboveKeyboard(node: SemanticsNodeInteraction): Float? {
        compose.waitForIdle()
        val bottom = node.fetchSemanticsNode().boundsInWindow.bottom
        val view = (node.fetchSemanticsNode().root as ViewRootForTest).view
        val keyboard = view.rootWindowInsets.getInsets(WindowInsets.Type.ime()).bottom
        if (keyboard == 0) return null
        return (view.rootView.height - keyboard - bottom) / view.resources.displayMetrics.density
    }

    fun waitForLandscape(landscape: Boolean) = waitFor("landscape: $landscape") {
        compose.waitForIdle()
        instrumentation.uiAutomation.takeScreenshot().let { it.width > it.height } == landscape
    }

    /** Saves the screen once it has stopped moving. [group] is its heading in the gallery. */
    fun screenshot(group: String, title: String) {
        compose.waitForIdle()
        closeMessages()
        var shot = instrumentation.uiAutomation.takeScreenshot()
        waitFor("a still screen for $title") {
            SystemClock.sleep(100)
            // The app only moves while the test waits for it, such as to make room for a keyboard that just opened.
            compose.waitForIdle()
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
            closeMessages()
            SystemClock.sleep(50)
        }
    }

    /**
     * Closes Android's own windows that cover the app and take its focus:
     * - Its tip about full-screen apps. See [closeFullScreenTip].
     * - On a slow computer, its message that another part of Android stopped responding, such as the home screen, with
     *   "Close app". Android then starts that part again. One about this app stays, and fails the test.
     */
    private fun closeMessages() {
        val window = windowOnTop()
        if ("ImmersiveModeConfirmation" in window) return closeFullScreenTip()
        if (closingFullScreenTip) {
            // Closing the tip may have left the setting at no, which would show the tip again.
            shell("settings put secure immersive_mode_confirmations confirmed")
            closingFullScreenTip = false
        }
        val app = window.substringAfter("Application Not Responding: ", "").ifEmpty { window.substringAfter("Application Error: ", "") }
        if (app.isNotEmpty() && instrumentation.targetContext.packageName !in app) click("android:id/aerr_close")
    }

    /**
     * Android hides its tip about full-screen apps from accessibility, so its "Got it" can't be found to tap. But it closes
     * the tip when the setting that it was seen changes from no to yes. Android reads the setting a moment after it changes,
     * so this flips it each time it is called, and [waitFor] calls it until the tip is gone.
     */
    private fun closeFullScreenTip() {
        closingFullScreenTip = true
        val setting = "secure immersive_mode_confirmations"
        if (shell("settings get $setting").trim() == "confirmed") shell("settings delete $setting")
        else shell("settings put $setting confirmed")
    }

    private fun click(viewId: String) {
        instrumentation.uiAutomation.rootInActiveWindow?.findAccessibilityNodeInfosByViewId(viewId)
            ?.firstOrNull()?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun windowOnTop() = shell("dumpsys window").lineSequence().firstOrNull { "mCurrentFocus=" in it }.orEmpty().trim()

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }
}
