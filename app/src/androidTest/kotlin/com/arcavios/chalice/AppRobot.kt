package com.arcavios.chalice

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescriptionExactly
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/** Uses the app like a player would, and takes screenshots of the whole phone, keyboard included. */
class AppRobot(private val compose: ComposeTestRule) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var scenario: ActivityScenario<MainActivity>? = null

    /** Opens the app as if newly installed, with anything [saved] already in place. */
    fun start(saved: SharedPreferences.Editor.() -> Unit = {}) {
        // Android's own tip about full-screen apps would cover this one, and an emulator hides its keyboard.
        shell("settings put secure immersive_mode_confirmations confirmed")
        shell("settings put secure show_ime_with_hard_keyboard 1")
        instrumentation.targetContext.getSharedPreferences("game", Context.MODE_PRIVATE).edit().clear().apply(saved).commit()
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
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
    }

    fun close() {
        scenario?.close()
        scenario = null
    }

    /** Starts a game from the open menu. */
    fun newGame(players: Int = 2, life: Int = 20) {
        tap(hasText("$players") and hasClickAction())
        tap(hasText("$life") and hasClickAction())
        tapText("NEW GAME")
    }

    fun openMenu() = tapLabel("Game menu")

    fun openSettings() = openFromMenu { tapLabel("Settings") }
    fun openPlayerList() = openFromMenu { tapLabel("Edit players") }
    fun openHistory() = openFromMenu { tapText("History") }
    fun openMana() = openFromMenu { tapText("Mana") }
    fun openTimer() = openFromMenu { tapText("Timer") }

    private fun openFromMenu(tapButton: () -> Unit) {
        openMenu()
        tapButton()
    }

    /** Opens a player's counters from the badge with their name. */
    fun openCounters(name: String) = tapText(name.uppercase())

    /** Opens the colors inside a player's own panel. */
    fun openColors(name: String) {
        openCounters(name)
        // The button of a panel opened earlier is gone once that panel shows its colors.
        tapLabel("Change color")
    }

    fun text(text: String) = compose.onNode(hasText(text))
    fun label(description: String) = compose.onNode(hasContentDescriptionExactly(description))
    /** The only text field on screen. */
    fun field() = compose.onNode(hasSetTextAction())
    fun nameField(name: String) = compose.onNode(hasSetTextAction() and hasText(name))
    fun tapText(text: String) = tap(hasText(text))
    fun tapLabel(description: String) = tap(hasContentDescriptionExactly(description))
    fun sees(text: String) = text(text).assertIsDisplayed()
    fun count(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().size

    private fun tap(matcher: SemanticsMatcher) = tap(compose.onNode(matcher))

    fun tap(node: SemanticsNodeInteraction) {
        val middle = node.middle()
        node.performTouchInput { click(middle) }
        compose.waitForIdle()
    }

    /** Holds a finger down for [millis] of the app's time, sliding it down by [drift] halfway. */
    fun hold(node: SemanticsNodeInteraction, millis: Long, drift: Float = 0f) {
        val middle = node.middle()
        // A held button never settles, so the clock must not run on by itself until the app does.
        compose.mainClock.autoAdvance = false
        node.performTouchInput { down(middle) }
        compose.mainClock.advanceTimeBy(millis / 2)
        if (drift != 0f) repeat(3) { node.performTouchInput { moveBy(Offset(0f, drift / 3)) } }
        compose.mainClock.advanceTimeBy(millis / 2)
        node.performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    fun bounds(node: SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().boundsInRoot

    /** The "+" or "−" beside a player's life total, which sits on the spot to tap. */
    fun lifeHint(symbol: String, seat: Int) = compose.onAllNodes(hasText(symbol))[seat]

    /** A "+" or "−" button in an open counters sheet, counted from the top. */
    fun counterButton(symbol: String, row: Int) = compose.onAllNodes(hasText(symbol) and hasClickAction())[row]

    /** The middle of a node from its corner on screen, as a sideways panel swaps its width and height. */
    private fun SemanticsNodeInteraction.middle() = bounds(this).let { Offset(it.width / 2, it.height / 2) }

    fun waitForKeyboard(shown: Boolean) =
        waitFor("keyboard shown: $shown") { ("mInputShown=true" in shell("dumpsys input_method")) == shown }

    fun waitForLandscape() = waitFor("a landscape screen") {
        compose.waitForIdle()
        instrumentation.uiAutomation.takeScreenshot().let { it.width > it.height }
    }

    /** Saves the screen once it has stopped moving. [group] is its heading in the gallery. */
    fun screenshot(group: String, title: String) {
        compose.waitForIdle()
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
            check(SystemClock.uptimeMillis() < end) { "Timed out waiting for $what" }
            SystemClock.sleep(50)
        }
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }
}
