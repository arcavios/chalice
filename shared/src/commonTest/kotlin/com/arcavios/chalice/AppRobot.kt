package com.arcavios.chalice

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescriptionExactly
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import com.arcavios.chalice.ui.ChaliceApp
import com.arcavios.chalice.ui.ChaliceTheme
import kotlin.test.assertEquals

/**
 * Uses the app like a player would. Its clock only moves when a step or a test says so, which makes the results the same on
 * a slow computer.
 */
@OptIn(ExperimentalTestApi::class)
internal class AppRobot(private val compose: ComposeUiTest) {
    /** What the app saves between launches. */
    val store = MemoryStore()

    /** How far the time of day is ahead of the app's animations. It starts on some day in 2026. */
    private var ahead = 1_790_000_000_000L
    val now get() = compose.mainClock.currentTime + ahead

    private var launches by mutableStateOf(0)
    private lateinit var state: GameState

    /** Whether the app wants the phone turned sideways, which is up to each phone to do. */
    val wantsLandscape get() = state.landscape

    /** Opens the app, with whatever is in the [store]. */
    fun start() {
        compose.mainClock.autoAdvance = false
        state = GameState(store, clock = { now })
        compose.setContent { key(launches) { ChaliceTheme { ChaliceApp(state, version = "1.2.3") } } }
        play()
    }

    /** Closes the app and opens it again, as a cold start. */
    fun restart() {
        state = GameState(store, clock = { now })
        launches++
        play()
    }

    // Time

    /** Plays [millis] of the app's time. The usual amount lets windows and sheets finish opening or closing. */
    fun play(millis: Long = 500) {
        // Lets the app take in a tap before the clock moves on.
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    /** Jumps ahead without playing every frame in between. The timer looks at the clock once a second. */
    fun later(millis: Long) {
        ahead += millis - 1000
        play(1000)
    }

    private var clip = ""
    private var frame = 0

    fun startClip(name: String) { clip = name; frame = 0 }

    /** Saves every frame of the next [millis]. */
    fun record(millis: Long) = repeat((millis / 16).toInt()) {
        play(16)
        saveScreenshot("rec-$clip-${"$frame".padStart(5, '0')}.png", picture())
        frame++
    }

    fun recordTap(node: SemanticsNodeInteraction, millis: Long) {
        val middle = bounds(node).let { Offset(it.width / 2, it.height / 2) }
        node.performTouchInput { down(middle) }
        record(64)
        node.performTouchInput { up() }
        record(millis)
    }

    // Steps

    /** Starts a game from the open menu. */
    fun newGame(players: Int = 2, life: Int = 20) {
        tap(hasText("$players") and hasClickAction())
        tap(hasText("$life") and hasClickAction())
        tapText("NEW GAME")
    }

    fun openMenu() = tapLabel("Game menu")

    fun openSettings() = openFromMenu { tapLabel("Settings") }
    fun openPlayerList() = openFromMenu { tapLabel("Edit players") }
    fun openHistory() = openFromMenu { tapLabel("History") }
    fun openMana() = openFromMenu { tapLabel("Mana") }
    fun openTimer() = openFromMenu { tapLabel("Timer") }
    fun pickAPlayer() = openFromMenu { tapLabel("First player") }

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

    fun tapText(text: String) = tap(hasText(text))
    fun tapLabel(description: String) = tap(hasContentDescriptionExactly(description))
    private fun tap(matcher: SemanticsMatcher) = tap(compose.onNode(matcher))
    fun tap(node: SemanticsNodeInteraction, playAfter: Long = 500) = hold(node, millis = 50, playAfter = playAfter)

    /** Holds a finger down for [millis], sliding it down by [drift] halfway, then plays [playAfter] of the app's time. */
    fun hold(node: SemanticsNodeInteraction, millis: Long, drift: Float = 0f, playAfter: Long = 500) {
        // From its corner on screen, as a sideways panel swaps its width and height.
        val middle = bounds(node).let { Offset(it.width / 2, it.height / 2) }
        node.performTouchInput { down(middle) }
        play(millis / 2)
        if (drift != 0f) repeat(3) { node.performTouchInput { moveBy(Offset(0f, drift / 3)) } }
        play(millis / 2)
        node.performTouchInput { up() }
        play(playAfter)
    }

    /** Replaces what is in a field. The phone's own keyboard is in PhoneTest, as only a real phone has one. */
    fun type(field: SemanticsNodeInteraction, text: String) {
        field.performTextReplacement(text)
        play()
    }

    /** Presses the keyboard's Done key. */
    fun pressDone(field: SemanticsNodeInteraction) {
        field.performImeAction()
        play()
    }

    // What is on screen

    fun all(matcher: SemanticsMatcher) = compose.onAllNodes(matcher)
    fun count(matcher: SemanticsMatcher) = all(matcher).fetchSemanticsNodes().size
    fun text(text: String) = compose.onNode(hasText(text))
    fun label(description: String) = compose.onNode(hasContentDescriptionExactly(description))
    fun bounds(node: SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().boundsInRoot

    fun tagged(tag: String) = compose.onNode(hasTestTag(tag))

    /** How many dp [pixels] are on this phone. */
    fun dp(pixels: Float) = pixels / compose.density.density

    /** The only text field on screen. */
    fun field() = compose.onNode(hasSetTextAction())
    fun nameField(name: String) = compose.onNode(hasSetTextAction() and hasText(name))

    /** The "+" or "−" beside a player's life total, which sits on the spot to tap. */
    fun lifeHint(symbol: String, seat: Int) = all(hasText(symbol))[seat]

    /** A "+" or "−" button in an open counters sheet, counted from the top. */
    fun counterButton(symbol: String, row: Int) = all(hasText(symbol) and hasClickAction())[row]

    // Checks

    fun sees(text: String) = text(text).assertIsDisplayed()
    fun sees(count: Int, text: String) = assertEquals(count, count(hasText(text)), "\"$text\" on screen")
    fun sees(pattern: Regex) = assertEquals(1, count(SemanticsMatcher("text matches $pattern") { node ->
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { pattern.matches(it.text) }
    }), "$pattern on screen")

    fun picture() = compose.picture()

    /** Adds the screen to the gallery. [group] is its heading there. */
    fun screenshot(group: String, title: String) = saveScreenshot("$group--$title.png".replace(' ', '_'), picture())
}
