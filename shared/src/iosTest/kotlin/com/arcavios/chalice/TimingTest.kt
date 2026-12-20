package com.arcavios.chalice

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescriptionExactly
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import com.arcavios.chalice.ui.ChaliceApp
import com.arcavios.chalice.ui.ChaliceTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * Everything that depends on time, on an iPhone. The app runs on a clock that only moves when a test says so, which makes the
 * results the same on a slow computer. On Android, AppTest works like this. AppTest.swift can't, as it uses the real app.
 */
@OptIn(ExperimentalTestApi::class)
class TimingTest {
    @Test
    fun holdingKeepsChangingLifeFaster() = game {
        hold(all("+")[1], millis = 1000)
        sees("23")
        hold(all("−")[0], millis = 3000)
        sees("−7")
    }

    @Test
    fun holdingCountsManaAndMinutesToo() = game {
        openFromMenu("Mana")
        hold(label("Add one Storm"), millis = 3000)
        sees("27")
        tap(label("Close mana"))
        openFromMenu("Timer")
        hold(label("Remove one minute"), millis = 1000)
        sees("47")
    }

    @Test
    fun aDriftingHoldDoesNotOpenTheCounters() = game {
        hold(all("+")[1], millis = 2000, drift = 300f)
        onAllNodes(hasContentDescriptionExactly("Change color")).assertCountEquals(0)
        all("20").assertCountEquals(1)
    }

    @Test
    fun aRecentLifeChangeFades() = game {
        tap(all("+")[1])
        // It stays on screen as invisible text, so this compares what is drawn.
        fun picture() = text("+1").captureToImage().toPixelMap().buffer.toList()
        val shown = picture()
        wait(1000)
        assertEquals(shown, picture())
        wait(1500)
        val faded = picture()
        assertNotEquals(shown, faded)
        wait(1000)
        assertEquals(faded, picture())
        sees("21")
    }

    @Test
    fun aRandomPlayerIsPickedForAMoment() = game {
        openFromMenu("player")
        wait(2500)
        onAllNodes(picked).assertCountEquals(1)
        wait(4000)
        onAllNodes(picked).assertCountEquals(0)
    }

    @Test
    fun newGamesDoNotPickAPlayer() = game {
        tap(label("Game menu"))
        tap(text("NEW GAME"))
        // Long enough for a pick to have landed on someone.
        wait(2500)
        onAllNodes(picked).assertCountEquals(0)
    }

    @Test
    fun aNewGameStopsAPickBeforeItLands() = game {
        openFromMenu("player")
        tap(label("Game menu"))
        tap(text("NEW GAME"))
        wait(2500)
        onAllNodes(picked).assertCountEquals(0)
    }

    @Test
    fun theTimerCountsDownAndWarns() = game {
        openFromMenu("Timer")
        tap(text("Start"))
        sees("50:00")
        later(61_000)
        sees("48:59")
        tap(text("Pause"))
        later(60_000)
        sees("48:59")
        tap(text("Resume"))
        sees("48:59")
        later(49 * 60_000)
        onNode(hasText("Timer expired at", substring = true)).assertIsDisplayed()
    }

    /** What the clock on the wall is ahead of the app's animations. */
    private var skipped = 0L

    private val picked = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Picked")

    /** A two-player game at 20 life, with the menu closed. */
    private fun game(test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        mainClock.autoAdvance = false
        val state = GameState(MemoryStore(), clock = { mainClock.currentTime + skipped })
        setContent { ChaliceTheme { ChaliceApp(state, version = "0.0.1") } }
        wait(500)
        tap(label("Close menu"))
        test()
    }

    private fun ComposeUiTest.wait(millis: Long) {
        mainClock.advanceTimeBy(millis)
        waitForIdle()
    }

    /** Jumps ahead without playing every frame in between. The timer looks at the clock once a second. */
    private fun ComposeUiTest.later(millis: Long) {
        skipped += millis - 1000
        wait(1000)
    }

    private fun ComposeUiTest.all(text: String) = onAllNodes(hasText(text))
    private fun ComposeUiTest.text(text: String) = onNode(hasText(text))
    private fun ComposeUiTest.label(description: String) = onNode(hasContentDescriptionExactly(description))
    private fun ComposeUiTest.sees(text: String) = text(text).assertIsDisplayed()

    private fun ComposeUiTest.openFromMenu(button: String) {
        tap(label("Game menu"))
        tap(text(button))
    }

    /** Taps, and gives windows time to open or close. */
    private fun ComposeUiTest.tap(node: SemanticsNodeInteraction) = hold(node, millis = 50)

    /** Holds a finger down for [millis] of the app's time, sliding it down by [drift] halfway. */
    private fun ComposeUiTest.hold(node: SemanticsNodeInteraction, millis: Long, drift: Float = 0f) {
        // From its corner on screen, as an upside-down panel swaps them.
        val middle = node.fetchSemanticsNode().boundsInRoot.let { Offset(it.width / 2, it.height / 2) }
        node.performTouchInput { down(middle) }
        mainClock.advanceTimeBy(millis / 2)
        if (drift != 0f) repeat(3) { node.performTouchInput { moveBy(Offset(0f, drift / 3)) } }
        mainClock.advanceTimeBy(millis / 2)
        node.performTouchInput { up() }
        wait(300)
    }
}
