package com.arcavios.chalice

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Every feature of the app, used on a phone. The tests also take the screenshots for the gallery.
 * The rules behind the screens are covered by GameStateTest in the shared module.
 */
@RunWith(AndroidJUnit4::class)
class AppTest {
    @get:Rule
    val compose = createEmptyComposeRule()
    private val app = AppRobot(compose)

    /** The panel of the randomly picked player, which has an outline. */
    private val picked = hasStateDescription("Picked")

    @After
    fun close() = app.close()

    // Life totals

    @Test
    fun tappingChangesLifeByOne() = game {
        tap(lifeHint("+", seat = 1))
        sees("21")
        sees("+1")
        screenshot("Board", "1 after gaining life")
        repeat(2) { tap(lifeHint("−", seat = 0)) }
        sees("18")
    }

    @Test
    fun holdingKeepsChangingLifeFaster() = game {
        hold(lifeHint("+", seat = 1), millis = 1000)
        sees("23")
        hold(lifeHint("−", seat = 0), millis = 3000)
        sees("−7")
    }

    @Test
    fun aDriftingHoldDoesNotOpenTheCounters() = game {
        hold(lifeHint("+", seat = 1), millis = 2000, drift = 300f)
        assertEquals(0, count(hasContentDescription("Change color")))
        assertEquals(1, count(hasText("20")))
    }

    @Test
    fun playersCanCarryOnBelowZeroLife() = game {
        hold(lifeHint("−", seat = 1), millis = 3000)
        // The true minus sign, on the total as on the hints, which both stay.
        sees("−7")
        assertEquals(2, count(hasText("−")))
        screenshot("Board", "2 below zero life")
        repeat(8) { tap(lifeHint("+", seat = 1)) }
        sees("1")
    }

    // A player's panel

    @Test
    fun swipingDownOpensTheCounters() = game {
        text("PLAYER 2").assertIsDisplayed()
        compose.onAllNodes(hasText("20"))[1].performTouchInput { swipeDown(endY = bottom + 200f, durationMillis = 200) }
        compose.waitForIdle()
        label("Change color").assertIsDisplayed()
    }

    @Test
    fun countersShowAsBadges() = game {
        openCounters("Player 2")
        // Poison, energy, experience, commander tax, then commander damage from player 1.
        for (row in 0..4) {
            counterButton("+", row).performScrollTo()
            tap(counterButton("+", row))
        }
        counterButton("+", 1).performScrollTo()
        tap(counterButton("+", 1))
        tap(text("City's Blessing").performScrollTo())
        screenshot("Player panel", "1 counters")
        tapLabel("Close")
        for (badge in listOf("POISON  1", "ENERGY  2", "EXP  1", "TAX  1", "CMDR  1", "BLESSING")) sees(badge)
        // Commander damage is life loss too.
        sees("19")
        screenshot("Player panel", "2 badges")
    }

    @Test
    fun theMonarchPassesToAnotherPlayer() = game {
        openCounters("Player 2")
        tapText("Monarch")
        tapLabel("Close")
        assertTrue("player 2 has it", isOnBottomPanel("MONARCH"))
        tapText("MONARCH")
        screenshot("Player panel", "3 pass the monarch")
        tapText("Player 1")
        assertTrue("player 1 has it", !isOnBottomPanel("MONARCH"))
        tapText("MONARCH")
        tapText("Nobody")
        assertEquals(0, count(hasText("MONARCH")))
    }

    @Test
    fun theInitiativeShowsAsABadge() = game {
        openCounters("Player 1")
        tapText("Initiative")
        tapLabel("Close")
        sees("INITIATIVE")
    }

    @Test
    fun colorsOpenFacingTheirPlayer() = game {
        openColors("Player 1")
        openColors("Player 2")
        val (top, bottom) = List(2) { compose.onAllNodes(hasContentDescription("Emerald"))[it] to compose.onAllNodes(hasContentDescription("Amethyst"))[it] }
        // Each picker is in its own half of the screen, and reads left to right for the player sitting there.
        assertTrue(bounds(top.first).bottom < bounds(bottom.first).top)
        assertTrue("upside down for the top player", bounds(top.first).left > bounds(top.second).left)
        assertTrue("upright for the bottom player", bounds(bottom.first).left < bounds(bottom.second).left)
        screenshot("Player panel", "4 colors")
    }

    @Test
    fun pickingAColorClosesThePicker() = game {
        openColors("Player 1")
        tapLabel("Jade")
        assertEquals(2, count(hasText("20")))
        screenshot("Player panel", "5 after picking jade")
        openColors("Player 1")
        label("Jade, selected").assertIsDisplayed()
        tapLabel("Close")
        assertEquals(2, count(hasText("20")))
    }

    // The main menu

    @Test
    fun theMenuOpensWithTheApp() {
        app.start()
        app.sees("NEW GAME")
        app.screenshot("Menu", "1 main menu")
        app.tapLabel("Close menu")
        assertEquals(0, app.count(hasText("NEW GAME")))
        app.openMenu()
        app.sees("NEW GAME")
    }

    @Test
    fun newGamesTakeTheChosenPlayersAndLife() {
        app.start()
        for (players in 3..6) {
            app.newGame(players, life = if (players % 2 == 0) 40 else 30)
            assertEquals(players, app.count(hasText(if (players % 2 == 0) "40" else "30")))
            app.openColors("Player 1")
            app.openColors("Player $players")
            app.screenshot("Player counts", "$players players")
            app.openMenu()
        }
    }

    @Test
    fun newGamesDoNotPickAPlayer() {
        app.start()
        app.newGame()
        // Long enough for a pick to have landed on someone.
        compose.mainClock.advanceTimeBy(2500)
        assertEquals(0, app.count(picked))
    }

    @Test
    fun aNewGameStopsAPick() = game {
        openMenu()
        tapText("player")
        compose.mainClock.advanceTimeBy(2500)
        assertEquals(1, count(picked))
        openMenu()
        newGame()
        assertEquals(0, count(picked))
    }

    @Test
    fun aRandomPlayerIsPicked() = game {
        openMenu()
        tapText("player")
        compose.mainClock.advanceTimeBy(2500)
        assertEquals(1, count(picked))
        screenshot("Board", "3 random player")
        compose.mainClock.advanceTimeBy(4000)
        assertEquals(0, count(picked))
    }

    @Test
    fun diceAndCoinsGiveResults() = game {
        openMenu()
        tapText("d6")
        repeat(5) {
            assertRolled("D6") { it.toInt() in 1..6 }
            tapText("Roll Again")
        }
        screenshot("Menu", "2 die roll")
        tapText("Close")

        tapText("dN")
        compose.onNode(hasSetTextAction()).performTextReplacement("1")
        text("Roll").assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextReplacement("20")
        screenshot("Menu", "3 die size")
        tapText("Roll")
        assertRolled("D20") { it.toInt() in 1..20 }
        tapText("Roll Again")
        sees("DIE SIZE")
        tapText("Cancel")

        tapText("coin")
        assertRolled("COIN") { it == "heads" || it == "tails" }
        tapText("Flip Again")
        assertRolled("COIN") { it == "heads" || it == "tails" }
    }

    @Test
    fun historyListsWhatHappened() = game {
        openMenu()
        tapText("History")
        sees("Nothing has happened yet this game.")
        tapText("Close")
        tap(lifeHint("+", seat = 1))
        openMenu()
        tapText("History")
        sees("Life")
        sees("→ 21")
        screenshot("Menu", "4 history")
    }

    @Test
    fun manaAndStormAreCounted() = game {
        openMenu()
        tapText("Mana")
        repeat(3) { tapLabel("Add one White") }
        tapLabel("Remove one White")
        hold(label("Add one Storm"), millis = 3000)
        sees("2")
        sees("27")
        screenshot("Menu", "5 mana")
        tapLabel("Close mana")
        openMenu()
        tapText("Mana")
        sees("27")
        tapText("Reset")
        assertEquals(Tracker.entries.size, count(hasText("0")))
    }

    // The timer

    @Test
    fun theTimerStartsPausesAndResets() = game {
        openMenu()
        tapText("Timer")
        sees("50")
        tapLabel("Add one minute")
        sees("51")
        hold(label("Remove one minute"), millis = 1000)
        sees("48")
        screenshot("Timer", "1 setting the minutes")
        tapText("Start")
        assertEquals(1, count(textMatching(Regex("4[78]:\\d\\d"))))
        tapText("Pause")
        screenshot("Timer", "2 paused")
        tapText("Resume")
        sees("Pause")
        tapText("Reset")
        sees("48")
    }

    @Test
    fun theTimersMinutesCanBeTyped() = game {
        openMenu()
        tapText("Timer")
        val field = compose.onNode(hasSetTextAction())
        fun type(minutes: String) {
            // The middle neither adds nor removes a minute.
            tapText("MINUTES")
            waitForKeyboard(shown = true)
            field.performTextReplacement(minutes)
        }
        tapText("MINUTES")
        sees("50")
        waitForKeyboard(shown = true)
        // Typing replaces the number instead of adding to it.
        field.performTextInput("90")
        screenshot("Timer", "4 typing the minutes")
        field.performImeAction()
        waitForKeyboard(shown = false)
        sees("90")

        // A blank one isn't kept, and a long one is cut to the most the timer can do.
        type("")
        field.performImeAction()
        sees("90")
        type("999")
        tapLabel("Remove one minute")
        sees("239")
        type("5")
        tapText("Start")
        waitForKeyboard(shown = false)
        assertEquals(1, count(textMatching(Regex("5:00|4:5\\d"))))
    }

    @Test
    fun theTimersMinutesCanBeTypedSideBySide() {
        app.start { putString("orientation", "Landscape") }
        app.waitForLandscape()
        app.tapText("Timer")
        app.tapText("MINUTES")
        app.waitForKeyboard(shown = true)
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
        app.screenshot("Side by side", "5 typing the minutes")
    }

    @Test
    fun theTimerWarnsWhenItRunsOut() {
        app.start { putLong("timer_ends_at", System.currentTimeMillis() - 1000) }
        val warning = hasText("Timer expired at:", substring = true)
        assertEquals(1, app.count(warning))
        app.screenshot("Timer", "3 expired")
        app.tapText("OK")
        assertEquals(0, app.count(warning))
    }

    // The player list

    @Test
    fun namesAreTypedInThePlayerList() = game {
        openMenu()
        tapLabel("Edit players")
        screenshot("Player list", "1 two players")
        tap(nameField("Player 1"))
        waitForKeyboard(shown = true)
        screenshot("Player list", "2 typing")
        nameField("Player 1").performTextReplacement("Ada")
        nameField("Ada").performImeAction()
        waitForKeyboard(shown = false)

        // A blank name isn't kept, and a long one is cut short.
        nameField("Player 2").performTextReplacement("")
        compose.onAllNodes(hasSetTextAction())[1].performImeAction()
        nameField("Player 2").assertIsDisplayed()
        nameField("Player 2").performTextReplacement("A name that is far too long")
        nameField("A name that is far t").assertIsDisplayed()
        tapLabel("Close players")
        tapLabel("Close menu")
        sees("ADA")
    }

    @Test
    fun tappingANameInTheCountersOpensThePlayerList() = game {
        openCounters("Player 1")
        tapText("PLAYER 1")
        sees("PLAYERS")
        screenshot("Player list", "5 from the counters")
        nameField("Player 1").performTextReplacement("Ada")
        tapLabel("Close players")
        // Back to the counters, with the new name.
        sees("ADA")
        label("Change color").assertIsDisplayed()
    }

    @Test
    fun colorsCanBePickedInThePlayerList() = game {
        openMenu()
        tapLabel("Edit players")
        tapLabel("Color of Player 2")
        sees("PLAYER 2'S COLOR")
        screenshot("Player list", "3 colors")
        tapLabel("Amber")
        assertEquals(0, count(hasText("PLAYER 2'S COLOR")))
        tapLabel("Color of Player 2")
        label("Amber, selected").assertIsDisplayed()
    }

    @Test
    fun thePlayerListShowsEveryoneInTheGame() {
        app.start()
        app.newGame(players = 6)
        app.openMenu()
        app.tapLabel("Edit players")
        assertEquals(6, app.count(hasContentDescription("Color of", substring = true)))
        app.tap(app.nameField("Player 6"))
        app.waitForKeyboard(shown = true)
        app.screenshot("Player list", "4 six players")
    }

    // Settings

    @Test
    fun twoPlayersCanSitSideBySide() = game {
        openMenu()
        tapLabel("Settings")
        tapText("Landscape")
        waitForLandscape()
        screenshot("Side by side", "1 settings")
        tapLabel("Close settings")
        screenshot("Side by side", "2 main menu")
        tapLabel("Edit players")
        tap(nameField("Player 2"))
        waitForKeyboard(shown = true)
        nameField("Player 2").assertIsDisplayed()
        screenshot("Side by side", "3 typing a name")
        nameField("Player 2").performImeAction()
        waitForKeyboard(shown = false)
        tapLabel("Close players")
        tapLabel("Close menu")
        openColors("Player 1")
        openColors("Player 2")
        screenshot("Side by side", "4 colors")
    }

    @Test
    fun lifeCanBeTappedLeftAndRight() = game {
        openMenu()
        tapLabel("Settings")
        tapLabel("Landscape taps")
        tapLabel("Close settings")
        tapLabel("Close menu")
        screenshot("Board", "4 left and right taps")
        assertTrue(bounds(lifeHint("−", seat = 1)).right < bounds(lifeHint("+", seat = 1)).left)
        tap(lifeHint("+", seat = 1))
        sees("21")
    }

    @Test
    fun orientationIsOnlyForTwoPlayers() {
        app.start()
        app.newGame(players = 3)
        app.openMenu()
        app.tapLabel("Settings")
        app.sees("Only for 2-player games.")
    }

    @Test
    fun aboutShowsTheVersionAndPolicy() = game {
        openMenu()
        tapLabel("Settings")
        tapText("About")
        assertEquals(1, count(textMatching(Regex("Chalice \\d+\\.\\d+\\.\\d+"))))
        sees("Privacy Policy")
        assertEquals(1, count(hasText("unofficial Fan Content", substring = true)))
        screenshot("Menu", "6 about")
    }

    // Saving

    @Test
    fun aColdStartIsAFreshGameWithTheSameSettings() {
        app.start()
        app.newGame(life = 40)
        app.tap(app.lifeHint("+", seat = 1))
        app.sees("41")
        app.openColors("Player 1")
        app.tapLabel("Garnet")
        app.restart()
        app.tapLabel("Close menu")
        assertEquals(2, app.count(hasText("40")))
        app.openColors("Player 1")
        app.label("Sapphire, selected").assertIsDisplayed()
    }

    @Test
    fun theGameStaysWhileTheAppIsOpen() = game {
        tap(lifeHint("+", seat = 1))
        openCounters("Player 1")
        tapText("PLAYER 1")
        nameField("Player 1").performTextReplacement("Ada")
        tapLabel("Close players")
        tapLabel("Change color")
        tapLabel("Garnet")
        rebuild()
        sees("21")
        openColors("Ada")
        label("Garnet, selected").assertIsDisplayed()
        openMenu()
        newGame()
        sees("ADA")
    }

    /** A two-player game at 20 life, with the menu closed. */
    private fun game(test: AppRobot.() -> Unit) {
        app.start()
        app.tapLabel("Close menu")
        app.test()
    }

    private fun isOnBottomPanel(text: String) = app.bounds(app.text(text)).top > app.bounds(app.label("Game menu")).center.y

    private fun assertRolled(title: String, valid: (String) -> Boolean) {
        // The result sits in a container of its own, below the title.
        val results = compose.onAllNodes(hasParent(hasAnySibling(hasText(title))) and !hasClickAction()).fetchSemanticsNodes()
            .mapNotNull { it.config.getOrNull(SemanticsProperties.Text)?.single()?.text }
        assertTrue("$title gave $results", results.size == 1 && valid(results.single()))
    }

    private fun textMatching(pattern: Regex) = SemanticsMatcher("text matches $pattern") { node ->
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { pattern.matches(it.text) }
    }
}
