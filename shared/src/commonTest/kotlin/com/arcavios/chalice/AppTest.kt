package com.arcavios.chalice

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.arcavios.chalice.ui.drawnSides
import com.arcavios.chalice.ui.manaSymbol
import com.arcavios.chalice.ui.numbersNextTo
import com.arcavios.chalice.ui.oppositeNumber
import com.arcavios.chalice.ui.seatsAroundTable
import com.arcavios.chalice.ui.slideMillis
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Every feature of the app, used on both phones. The tests also take the screenshots for the gallery.
 * The rules behind the screens are in GameStateTest, and what only a real phone can do is in each phone's PhoneTest.
 */
class AppTest : ScreenTest() {
    /** The panel of the randomly picked player, which has an outline. */
    private val picked = hasStateDescription("Picked")

    /** The outline itself, which is also on the players that the picker passes. */
    private val outline = hasTestTag("outline")

    /** The counters peeking out of a panel. */
    private val peek = hasTestTag("peek")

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
    fun aRecentLifeChangeFades() = game {
        tap(lifeHint("+", seat = 1))
        // It stays on screen as invisible text, so this compares what is drawn.
        val shown = picture()
        play(500)
        assertContentEquals(shown, picture())
        play(1500)
        val faded = picture()
        assertFalse(shown.contentEquals(faded), "it is gone")
        play(1000)
        assertContentEquals(faded, picture())
        sees("21")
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
        sees(1, "20")
    }

    @Test
    fun playersCanCarryOnBelowZeroLife() = game {
        hold(lifeHint("−", seat = 1), millis = 3000)
        // The true minus sign, on the total as on the hints, which both stay.
        sees("−7")
        sees(2, "−")
        screenshot("Board", "2 below zero life")
        repeat(8) { tap(lifeHint("+", seat = 1)) }
        sees("1")
    }

    // A player's panel

    @Test
    fun playerOneSitsAtTheBottom() = game {
        assertTrue(isOnBottomPanel("PLAYER 1"))
        assertFalse(isOnBottomPanel("PLAYER 2"))
    }

    @Test
    fun swipingDownOpensTheCounters() = game {
        sees("PLAYER 2")
        all(hasText("20"))[1].performTouchInput { swipeDown(endY = bottom + 200f, durationMillis = 200) }
        play()
        label("Change color").assertIsDisplayed()
    }

    @Test
    fun theCountersPeekOutOnceAfterTheAppOpens() = app {
        play(3000)
        assertEquals(0, count(peek), "not behind the menu")
        tapLabel("Close menu")
        play(500)
        assertEquals(2, count(peek), "one on each panel")
        // It doesn't get in the way.
        tap(lifeHint("+", seat = 1))
        sees("21")
        play(2000)
        assertEquals(0, count(peek))

        // Not again, even for a new game.
        openMenu()
        tapLabel("Close menu")
        play(500)
        assertEquals(0, count(peek))
        openMenu()
        tapText("NEW GAME")
        play(500)
        assertEquals(0, count(peek))

        // After a cold start, also if that begins with a new game.
        restart()
        tapText("3")
        tapText("NEW GAME")
        play(500)
        assertEquals(3, count(peek))
        // Opening one ends it there.
        openCounters("Player 1")
        assertEquals(2, count(peek))
    }

    @Test
    fun theCountersDoNotPeekOutWithoutAnimations() = app(saved = { putInt("animations", 0) }) {
        tapLabel("Close menu")
        repeat(8) {
            assertEquals(0, count(peek))
            play(250)
        }
    }

    @Test
    fun countersShowAsBadges() = game {
        // The upright player: scrolling to a button in an upside-down sheet scrolls the wrong way in tests.
        openCounters("Player 1")
        fun add(row: Int) {
            counterButton("+", row).performScrollTo()
            play()
            tap(counterButton("+", row))
        }
        // Poison, energy, experience, commander tax, then commander damage from player 2.
        for (row in 0..4) add(row)
        add(1)
        text("City's Blessing").performScrollTo()
        play()
        tapText("City's Blessing")
        screenshot("Player panel", "1 counters")
        tapLabel("Close")
        for (badge in listOf("POISON  1", "ENERGY  2", "EXP  1", "TAX  1", "CMDR  1", "BLESSING")) sees(badge)
        // Commander damage doesn't change a player's life.
        sees(2, "20")
        screenshot("Player panel", "2 badges")
    }

    @Test
    fun holdingKeepsChangingACounterFaster() = game {
        openCounters("Player 1")
        // As many as a life total changes in the same time.
        hold(counterButton("+", row = 0), millis = 3000)
        sees("27")
        hold(counterButton("−", row = 0), millis = 1000)
        sees("24")
        // Only for as long as it is held.
        play(2000)
        sees("24")
    }

    @Test
    fun theMonarchPassesToAnotherPlayer() = game {
        openCounters("Player 2")
        tapText("Monarch")
        tapLabel("Close")
        assertFalse(isOnBottomPanel("MONARCH"), "player 2 has it")
        tapText("MONARCH")
        screenshot("Player panel", "3 pass the monarch")
        tapText("Player 1")
        assertTrue(isOnBottomPanel("MONARCH"), "player 1 has it")
        tapText("MONARCH")
        tapText("Nobody")
        sees(0, "MONARCH")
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
        val (topEmerald, bottomEmerald) = List(2) { bounds(all(hasContentDescription("Emerald"))[it]) }
        val (topAmethyst, bottomAmethyst) = List(2) { bounds(all(hasContentDescription("Amethyst"))[it]) }
        // Each picker is in its own half of the screen, and reads left to right for the player sitting there.
        assertTrue(topEmerald.bottom < bottomEmerald.top)
        assertTrue(topEmerald.left > topAmethyst.left, "upside down for the top player")
        assertTrue(bottomEmerald.left < bottomAmethyst.left, "upright for the bottom player")
        screenshot("Player panel", "4 colors")
    }

    @Test
    fun pickingAColorClosesThePicker() = game {
        openColors("Player 1")
        tapLabel("Jade")
        sees(2, "20")
        // Without the ripple of the tap.
        play(1000)
        screenshot("Player panel", "5 after picking jade")
        openColors("Player 1")
        label("Jade, selected").assertIsDisplayed()
        tapLabel("Close")
        sees(2, "20")
    }

    // The main menu

    @Test
    fun theMenuOpensWithTheApp() = app {
        sees("NEW GAME")
        screenshot("Menu", "1 main menu")
        tapLabel("Close menu")
        sees(0, "NEW GAME")
        openMenu()
        sees("NEW GAME")
    }

    @Test
    fun theMenusTitleSitsCloseToItsMark() = app {
        val mark = bounds(tagged("mark"))
        assertEquals(0f, dp(mark.left - bounds(text("PLAYERS")).left), 1f, "the mark lines up with the labels")
        // The C starts almost 1dp into its text.
        val markToTitle = 1f + dp(bounds(text("CHALICE")).left - mark.right)
        assertEquals(16f, markToTitle, 1f, "from the mark to the title")
    }

    @Test
    fun theSelectionSlidesToTheChosenOption() = app {
        // The players are above the starting life.
        for ((row, choices) in listOf(listOf("6", "3", "2"), listOf("40", "30", "20")).withIndex()) {
            for (choice in choices) assertSlidesTo(all(hasText(choice) and hasClickAction())[0], row)
        }
    }

    @Test
    fun theSelectionSlidesInSettingsToo() = game {
        openSettings()
        // After the two in the menu behind the settings.
        for (choice in listOf("Landscape", "Portrait")) assertSlidesTo(text(choice), row = 2)
        for (choice in listOf("Landscape taps", "Portrait taps")) assertSlidesTo(label(choice), row = 3)
        for (choice in listOf("Off", "On")) assertSlidesTo(text(choice), row = 4)
    }

    @Test
    fun theSelectionSlidesFasterWhenItGoesFurther() {
        val near = slideMillis(1 / 5f)
        val far = slideMillis(4 / 5f)
        assertTrue(far > near)
        assertTrue(far < near * 2, "four times as far in less than twice the time")
    }

    @Test
    fun closingWhatTheMenuOpenedGoesBackToTheMenu() = game {
        openMenu()
        for ((button, close) in listOf("History" to "Close history", "Mana" to "Close mana", "Timer" to "Close timer")) {
            tapLabel(button)
            tapLabel(close)
            label(close).assertDoesNotExist()
            sees("NEW GAME")
        }
    }

    @Test
    fun newGamesTakeTheChosenPlayersAndLife() = app {
        for (players in 3..6) {
            val life = if (players % 2 == 0) 40 else 30
            newGame(players, life)
            sees(players, "$life")
            openColors("Player 1")
            openColors("Player $players")
            screenshot("Player counts", "$players players")
            openMenu()
        }
    }

    @Test
    fun aStartingLifeCanBeTyped() = game {
        openMenu()
        tapText("*")
        tapText("NEW GAME")
        // Its title, and the label in the menu behind it.
        sees(2, "STARTING LIFE")
        sees("25")
        screenshot("Menu", "12 custom starting life")
        type(field(), "0")
        text("Start").assertIsNotEnabled()
        type(field(), "1234")
        sees("123")

        // Closing it doesn't start a game.
        tapLabel("Close starting life")
        sees("NEW GAME")
        tapText("NEW GAME")
        type(field(), "55")
        tapText("Start")
        sees(0, "NEW GAME")
        sees(2, "55")

        // It starts from the last one that was used, which is still chosen.
        openMenu()
        tapText("NEW GAME")
        assertEquals(1, count(hasSetTextAction() and hasText("55")))
        pressDone(field())
        sees(0, "NEW GAME")
        sees(2, "55")
    }

    @Test
    fun aRandomPlayerIsPickedForAMoment() = game {
        pickAPlayer()
        // Unlike what else the menu opens, this is on the life totals.
        sees(0, "NEW GAME")
        play(4000)
        assertEquals(1, count(picked))
        screenshot("Board", "3 random player")
        play(4000)
        assertEquals(0, count(picked))
    }

    @Test
    fun pickingAPlayerTakesAFewSeconds() = app {
        for (players in 2..6) {
            newGame(players)
            pickAPlayer()
            play(1500)
            assertEquals(0, count(picked), "still going around $players players")
            play(3000)
            assertEquals(1, count(picked), "landed on one of $players players")
            openMenu()
        }
    }

    @Test
    fun aPickOutlinesOnePlayerAtATime() = app {
        newGame(players = 4)
        assertEquals(0, count(outline))
        pickAPlayer()
        // All the way around the table, until after it has landed.
        repeat(70) {
            play(50)
            assertEquals(1, count(outline), "outlined players")
        }
        assertEquals(1, count(picked))
        play(4000)
        assertEquals(0, count(outline))
    }

    @Test
    fun aPickGoesAroundTheTable() {
        assertEquals(listOf(0, 1), seatsAroundTable(2))
        assertEquals(listOf(0, 1, 2), seatsAroundTable(3))
        assertEquals(listOf(0, 1, 3, 2), seatsAroundTable(4))
        assertEquals(listOf(0, 1, 2, 5, 4, 3), seatsAroundTable(6))
    }

    @Test
    fun newGamesDoNotPickAPlayer() = app {
        newGame()
        // Long enough for a pick to have landed on someone.
        play(4000)
        assertEquals(0, count(picked))
    }

    @Test
    fun aNewGameStopsAPick() = game {
        // Before it lands on someone.
        pickAPlayer()
        openMenu()
        newGame()
        play(4000)
        assertEquals(0, count(picked))
        // And after.
        pickAPlayer()
        play(4000)
        assertEquals(1, count(picked))
        openMenu()
        newGame()
        assertEquals(0, count(picked))
    }

    @Test
    fun diceAndCoinsGiveResults() = game {
        openMenu()
        tapLabel("d6")
        assertEquals(0, count(hasTestTag("die")), "no result while the die rolls")
        repeat(5) {
            // Lets the die land, even if the window only opened at the end of the last step.
            play(2000)
            assertRolled("D6") { it.toInt() in 1..6 }
            tapText("Roll Again")
        }
        // The last tap rolled it once more, and it can't be rolled again before it lands.
        tapText("Roll Again")
        play(800)
        assertRolled("D6") { it.toInt() in 1..6 }
        screenshot("Menu", "2 die roll")
        assertEquals(0, count(hasText("Close")), "an X, not a Close button")
        tapLabel("Close d6")
        assertEquals(0, count(hasText("D6")))

        tapLabel("dN")
        nameField("20").assertIsDisplayed()
        type(field(), "1")
        text("Roll").assertIsNotEnabled()
        type(field(), "20")
        screenshot("Menu", "3 die size")
        tapText("Roll")
        play(2000)
        assertRolled("D20") { it.toInt() in 1..20 }
        label("Close d20").assertIsDisplayed()
        tapText("Roll Again")
        sees("DIE SIZE")
        assertEquals(0, count(hasText("Cancel")), "an X, not a Cancel button")
        tapLabel("Close die size")
        assertEquals(0, count(hasText("DIE SIZE")))

        tapLabel("coin")
        assertEquals(0, count(hasText("heads")) + count(hasText("tails")), "no result while the coin is in the air")
        // Flips until both sides have come up, which 100 flips are all but certain to do.
        val sides = mutableSetOf<String>()
        repeat(100) {
            if (sides.size == 2) return@repeat
            // Lets the coin land, even if the window only opened at the end of the last step.
            play(1500)
            val side = listOf("heads", "tails").single { count(hasText(it)) == 1 }
            if (sides.add(side)) screenshot("Menu", if (side == "heads") "7 heads" else "8 tails")
            tapText("Flip Again")
        }
        assertEquals(setOf("heads", "tails"), sides)
        // The last tap flipped it once more, and it can't be flipped again before it lands.
        tapText("Flip Again")
        play(500)
        assertEquals(1, count(hasText("heads")) + count(hasText("tails")))
        tapLabel("Close coin")
        assertEquals(0, count(hasText("COIN")))
    }

    @Test
    fun diceOfEverySizeGiveResults() = game {
        openMenu()
        // The dice that exist, which each have a shape of their own, and one that is only a number.
        for ((i, sides) in listOf(4, 6, 8, 10, 12, 20, 1000).withIndex()) {
            tapLabel("dN")
            type(field(), "$sides")
            tapText("Roll")
            assertEquals(0, count(hasTestTag("die")), "no result while the d$sides rolls")
            play(2000)
            assertRolled("D$sides") { it.toInt() in 1..sides }
            if (drawnSides(sides) != null) {
                assertEquals(104f, dp(bounds(tagged("die")).height), 1f, "a d$sides is as big as the others")
            }
            screenshot("Dice", "${i + 1} d$sides")
            tapLabel("Close d$sides")
        }
    }

    @Test
    fun realDiceHaveTheirOwnShape() {
        for (sides in listOf(4, 6, 8, 10, 12, 20)) assertEquals(sides, drawnSides(sides))
        for (sides in listOf(2, 7, 100)) assertNull(drawnSides(sides))
    }

    @Test
    fun oppositeSidesOfADieAddUp() {
        for (sides in listOf(6, 8, 10, 12, 20)) {
            for (number in 1..sides) assertEquals(sides + 1 - number, oppositeNumber(sides, number), "opposite $number on a d$sides")
        }
        for (number in 1..4) {
            assertNull(oppositeNumber(4, number), "a d4 has a point opposite each side")
            assertEquals((1..4).toSet() - number, numbersNextTo(4, number))
        }
    }

    @Test
    fun numbersAreWhereTheyAreOnRealDice() {
        assertEquals(setOf(4, 5, 8, 9), numbersNextTo(10, 1))
        assertEquals(setOf(2, 3, 4, 5, 6), numbersNextTo(12, 1))
        assertEquals(setOf(7, 8, 9, 10, 11), numbersNextTo(12, 12))
        assertEquals(setOf(7, 13, 19), numbersNextTo(20, 1))
        assertEquals(setOf(2, 8, 14), numbersNextTo(20, 20))
        assertEquals(setOf(12, 18, 20), numbersNextTo(20, 2))
        assertEquals(setOf(8, 12, 17), numbersNextTo(20, 10))
    }

    @Test
    fun historyListsWhatHappened() = game {
        openHistory()
        sees("No life changes yet this game.")
        tapText("Other")
        sees("No other changes yet this game.")
        assertEquals(0, count(hasText("Close")), "an X, not a Close button")
        tapLabel("Close history")
        assertEquals(0, count(hasText("HISTORY")))
        tapLabel("Close menu")
        tap(lifeHint("+", seat = 1))
        openHistory()
        sees("Life")
        sees("→ 21")
        sees(0, Regex("\\d+:\\d\\d"))
        screenshot("Menu", "4 history")
    }

    @Test
    fun historyKeepsLifeApartFromOtherChanges() = game {
        tap(lifeHint("+", seat = 1))
        openCounters("Player 1")
        tap(counterButton("+", row = 0))
        counterButton("+", row = 4).performScrollTo()
        play()
        tap(counterButton("+", row = 4))
        text("Monarch").performScrollTo()
        play()
        tapText("Monarch")
        tapLabel("Close")
        openMana()
        repeat(2) { tapLabel("Add one Red") }
        tapLabel("Close mana")
        tapLabel("History")
        sees("→ 21")
        sees(0, "Poison")
        val tabs = bounds(text("Other"))
        tapText("Other")
        sees(0, "→ 21")
        for (line in listOf("Poison", "Commander damage from Player 2", "Monarch", "Gained", "Red", "+2")) sees(line)
        assertEquals(tabs, bounds(text("Other")), "the tabs stay in place")
        screenshot("Menu", "13 other history")
    }

    @Test
    fun historyShowsTheTimeLeftOnARunningTimer() = game {
        tap(lifeHint("+", seat = 1))
        openTimer()
        tapText("Start")
        later(61_000)
        tap(lifeHint("−", seat = 0))
        openHistory()
        // Only on the change that was made while it ran.
        sees(Regex("48:5\\d"))
        sees(1, Regex("\\d+:\\d\\d"))
        screenshot("Menu", "11 history with a timer")
    }

    @Test
    fun historyKeepsAChangeThatIsUndoneAfterItsBadgeFades() = game {
        tap(lifeHint("−", seat = 1))
        play(1500)
        tap(lifeHint("+", seat = 1))
        openHistory()
        sees("→ 19")
        sees("→ 20")
    }

    @Test
    fun manaAndStormAreCounted() = game {
        openMana()
        // More than the menu behind it has players to choose from.
        repeat(8) { tapLabel("Add one White") }
        tapLabel("Remove one White")
        hold(label("Add one Storm"), millis = 3000)
        sees("7")
        sees("27")
        // Three digits, the most that a count can have.
        hold(label("Add one Blue"), millis = 15_000)
        sees(Regex("\\d{3}"))
        Mana.entries.forEach {
            assertTrue(bounds(label(it.label)).right <= bounds(label("Remove one ${it.label}")).left, "${it.label} is left of its count")
        }
        screenshot("Menu", "5 mana")
        tapLabel("Close mana")
        tapLabel("Mana")
        sees("27")
        val reset = bounds(label("Reset"))
        assertTrue(dp(reset.width) <= 48, "a small button, unlike one to confirm with")
        tapLabel("Reset")
        sees(Mana.entries.size, "0")
    }

    @Test
    fun eachManaHasItsOwnSymbol() = game {
        openMana()
        Mana.entries.forEach { label(it.label).assertIsDisplayed() }
        assertEquals(Mana.entries.size, Mana.entries.map(::manaSymbol).toSet().size)
    }

    // The timer

    @Test
    fun theTimerStartsPausesAndResets() = game {
        openTimer()
        sees("50")
        tapLabel("Add one minute")
        sees("51")
        hold(label("Remove one minute"), millis = 1000)
        sees("48")
        screenshot("Timer", "1 setting the minutes")
        tapText("Start")
        // The timer's dialog closes by itself, and the menu with it.
        assertEquals(0, count(hasText("TIMER")))
        sees(0, "NEW GAME")
        assertEquals("48:00", medallionTime())
        later(61_000)
        assertEquals("46:59", medallionTime())
        openTimer()
        tapLabel("Pause")
        val paused = medallionTime().orEmpty()
        assertTrue(Regex("46:5\\d").matches(paused), "paused at $paused")
        later(60_000)
        sees(paused)
        screenshot("Timer", "2 paused")
        // Only starting it closes the dialog.
        tapLabel("Resume")
        label("Pause").assertIsDisplayed()
        later(60_000)
        sees(Regex("45:5\\d"))
        tapLabel("Reset")
        sees("48")
    }

    @Test
    fun theTimersMinutesCanBeTyped() = game {
        openTimer()
        // The middle neither adds nor removes a minute.
        tapText("MINUTES")
        sees("50")
        type(field(), "90")
        pressDone(field())
        sees("90")

        // A blank one isn't kept, and a long one is cut to the most the timer can do.
        tapText("MINUTES")
        type(field(), "")
        pressDone(field())
        sees("90")
        tapText("MINUTES")
        type(field(), "999")
        tapLabel("Remove one minute")
        sees("239")
        tapText("MINUTES")
        type(field(), "5")
        tapText("Start")
        assertEquals("5:00", medallionTime())
    }

    @Test
    fun timeCanBeAddedToThePausedTimer() = app(saved = { putLong("timer_paused_at", 10 * MINUTE) }) {
        // Opened from the medallion, as the menu behind it would have numbers of its own.
        tapLabel("Close menu")
        hold(label("Game menu"), millis = 1000)
        sees("10:00")
        val buttons = listOf("Reset", "Resume", "Add time").map { bounds(label(it)) }
        assertEquals(1, buttons.map { it.size to it.top }.distinct().size, "the same size, in one row")
        assertTrue(buttons.first().top >= bounds(text("10:00")).bottom, "below the time")
        screenshot("Timer", "8 paused with time to add")
        tapLabel("Add time")
        sees("ADD TIME")
        sees("5")
        tapLabel("Add one minute")
        sees("6")
        screenshot("Timer", "9 adding time")
        tapText("Add")
        assertEquals(0, count(hasText("ADD TIME")))
        sees("16:00")
        label("Resume").assertIsDisplayed()

        // The number can be typed, and closing the dialog adds nothing.
        tapLabel("Add time")
        tapText("MINUTES")
        type(field(), "20")
        tapText("Add")
        sees("36:00")
        tapLabel("Add time")
        tapLabel("Close add time")
        sees("36:00")
    }

    @Test
    fun timeCanBeAddedToTheRunningTimer() = app(saved = { putLong("timer_paused_at", 10 * MINUTE) }) {
        tapLabel("Timer")
        tapLabel("Resume")
        tapLabel("Add time")
        tapText("Add")
        sees(Regex("14:5\\d"))
        label("Pause").assertIsDisplayed()

        // Once the time is up there is nothing to add to, so the dialog closes too.
        tapLabel("Add time")
        later(15 * MINUTE)
        play()
        assertEquals(0, count(hasText("ADD TIME")))
        sees("Start")
    }

    @Test
    fun thePausedTimerFitsSideBySide() =
        app(saved = { putString("orientation", "Landscape"); putLong("timer_paused_at", 10 * MINUTE) }, landscape = true) {
            tapLabel("Timer")
            sees("10:00")
            label("Resume").assertIsDisplayed()
            screenshot("Side by side", "6 paused timer")
        }

    @Test
    fun theTimerWarnsWhenItRunsOut() = game {
        val warning = hasText("Timer expired at:", substring = true)
        openTimer()
        tapText("Start")
        later(49 * MINUTE)
        assertEquals(0, count(warning))
        later(MINUTE)
        assertEquals(1, count(warning))
        play()
        screenshot("Timer", "3 expired")
        tapText("OK")
        assertEquals(0, count(warning))
        assertEquals(null, medallionTime(), "the mark is back")
    }

    @Test
    fun theTimerKeepsRunningWhileTheAppIsClosed() = game {
        openTimer()
        tapText("Start")
        later(MINUTE)
        restart()
        tapLabel("Timer")
        sees(Regex("48:5\\d"))
        label("Pause").assertIsDisplayed()
    }

    @Test
    fun theMedallionShowsTheTimeLeft() = game {
        val mark = bounds(label("Game menu"))
        assertEquals(null, medallionTime())
        openTimer()
        tapText("Start")
        assertEquals("50:00", medallionTime())
        later(61_000)
        assertTrue(Regex("48:5\\d").matches(medallionTime().orEmpty()), "counts down")
        // In the mark's place, and no bigger.
        assertEquals(mark, bounds(label("Game menu")))
        screenshot("Timer", "5 on the medallion")

        // It still opens the menu.
        openMenu()
        tapLabel("Timer")
        tapLabel("Pause")
        tapLabel("Close timer")
        tapLabel("Close menu")
        val paused = medallionTime()
        assertTrue(Regex("48:5\\d").matches(paused.orEmpty()), "still shown while paused")
        later(MINUTE)
        assertEquals(paused, medallionTime())
        screenshot("Timer", "6 paused on the medallion")

        openTimer()
        tapLabel("Reset")
        tapLabel("Close timer")
        assertEquals(null, medallionTime())
    }

    @Test
    fun holdingTheTimeOnTheMedallionOpensTheTimer() = game {
        openTimer()
        tapText("Start")
        hold(label("Game menu"), millis = 1000)
        label("Pause").assertIsDisplayed()
        tapLabel("Pause")
        tapLabel("Close timer")
        // Also while it is paused, and a tap still opens the menu.
        hold(label("Game menu"), millis = 1000)
        label("Resume").assertIsDisplayed()
        tapLabel("Close timer")
        // Not opened from the menu, so it doesn't go there.
        sees(0, "NEW GAME")
        openMenu()
        sees("NEW GAME")
    }

    @Test
    fun theMedallionFitsATimerOfHours() = game {
        val mark = bounds(label("Game menu"))
        openTimer()
        tapText("MINUTES")
        type(field(), "240")
        tapText("Start")
        assertEquals("4:00:00", medallionTime())
        assertEquals(mark, bounds(label("Game menu")))
        screenshot("Timer", "7 hours on the medallion")
    }

    // The player list

    @Test
    fun namesAreTypedInThePlayerList() = game {
        openPlayerList()
        screenshot("Player list", "1 two players")
        type(nameField("Player 1"), "Ada")
        pressDone(nameField("Ada"))

        // A blank name isn't kept, even when deleted letter by letter, and a long one is cut short.
        type(nameField("Player 2"), "P")
        type(nameField("P"), "")
        pressDone(all(hasSetTextAction())[1])
        nameField("Player 2").assertIsDisplayed()
        type(nameField("Player 2"), "A name that is far too long")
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
        type(nameField("Player 1"), "Ada")
        tapLabel("Close players")
        // Back to the counters, with the new name.
        sees("ADA")
        label("Change color").assertIsDisplayed()
    }

    @Test
    fun colorsCanBePickedInThePlayerList() = game {
        openPlayerList()
        tapLabel("Color of Player 2")
        sees("PLAYER 2'S COLOR")
        screenshot("Player list", "3 colors")
        tapLabel("Amber")
        sees(0, "PLAYER 2'S COLOR")
        tapLabel("Color of Player 2")
        label("Amber, selected").assertIsDisplayed()
    }

    @Test
    fun thePlayerListShowsEveryoneInTheGame() = app {
        newGame(players = 6)
        openPlayerList()
        assertEquals(6, count(hasContentDescription("Color of", substring = true)))
    }

    // Settings

    @Test
    fun sittingSideBySideTurnsTheScreen() = game {
        assertFalse(wantsLandscape)
        openSettings()
        tapText("Landscape")
        assertTrue(wantsLandscape)
        tapText("Portrait")
        assertFalse(wantsLandscape)
    }

    @Test
    fun twoPlayersCanSitSideBySide() = app(saved = { putString("orientation", "Landscape") }, landscape = true) {
        screenshot("Side by side", "2 main menu")
        tapLabel("Settings")
        screenshot("Side by side", "1 settings")
        tapLabel("Close settings")
        tapLabel("Close menu")
        openMana()
        hold(label("Add one Red"), millis = 15_000)
        Mana.entries.forEach {
            assertTrue(bounds(label(it.label)).left > bounds(label("Remove one ${it.label}")).left, "${it.label} is inside its counter")
        }
        screenshot("Side by side", "7 mana")
        tapLabel("Close mana")
        tapLabel("Close menu")
        openColors("Player 1")
        openColors("Player 2")
        val (left, right) = List(2) { bounds(all(hasContentDescription("Emerald"))[it]) }
        assertTrue(left.right < right.left)
        assertEquals(left.top, right.top, "both are upright")
        screenshot("Side by side", "4 colors")
    }

    @Test
    fun lifeCanBeTappedLeftAndRight() = game {
        openSettings()
        tapLabel("Landscape taps")
        tapLabel("Close settings")
        tapLabel("Close menu")
        screenshot("Board", "4 left and right taps")
        assertTrue(bounds(lifeHint("−", seat = 1)).right < bounds(lifeHint("+", seat = 1)).left)
        tap(lifeHint("+", seat = 1))
        sees("21")
    }

    @Test
    fun withoutAnimationsResultsShowAtOnce() = game {
        openSettings()
        tapText("Off")
        screenshot("Menu", "10 animations off")
        tapLabel("Close settings")

        // A tap plays half a second, which is less than any of these takes with animations.
        tapLabel("coin")
        repeat(3) {
            assertEquals(1, count(hasText("heads")) + count(hasText("tails")))
            tapText("Flip Again")
        }
        tapLabel("Close coin")

        tapLabel("d6")
        repeat(3) {
            assertRolled("D6") { it.toInt() in 1..6 }
            tapText("Roll Again")
        }
        tapLabel("Close d6")

        for (sides in listOf(20, 1000)) {
            tapLabel("dN")
            type(field(), "$sides")
            tapText("Roll")
            assertRolled("D$sides") { it.toInt() in 1..sides }
            tapLabel("Close d$sides")
        }
        tapLabel("Close menu")

        pickAPlayer()
        assertEquals(1, count(picked))
        play(4000)
        assertEquals(0, count(picked))
    }

    @Test
    fun orientationCanBeSetForAnyGameButOnlyTurnsTwoPlayers() = app {
        newGame(players = 3)
        openSettings()
        sees("Only used in 2-player games.")
        tapText("Landscape")
        screenshot("Player counts", "7 settings")
        assertFalse(wantsLandscape, "three players stay in rows")
        tapLabel("Close settings")
        newGame(players = 2)
        assertTrue(wantsLandscape, "kept for two players")
    }

    @Test
    fun aboutShowsTheVersionAndPolicy() = game {
        openSettings()
        tapText("About")
        sees("Chalice 1.2.3")
        sees("Privacy Policy")
        assertTrue(bounds(text("Credits")).right <= bounds(text("Privacy Policy")).left, "credits are on the left")
        assertEquals(0, count(hasText("unofficial Fan Content", substring = true)), "only in the credits")
        screenshot("Menu", "6 about")
    }

    @Test
    fun creditsShowTheFanContentNoticeAndIconCredit() = game {
        openSettings()
        tapText("About")
        tapText("Credits")
        assertEquals(1, count(hasText("unofficial Fan Content", substring = true)))
        assertEquals(1, count(hasText("Wheel of fortune icons created by smashingstocks - Flaticon", substring = true)))
        screenshot("Menu", "9 credits")
        tapLabel("Close credits")
        assertEquals(0, count(hasText("unofficial Fan Content", substring = true)))
        sees("Chalice 1.2.3")
    }

    // Saving

    @Test
    fun aColdStartCanContinueTheGame() = app {
        newGame(life = 40)
        openPlayerList()
        type(nameField("Player 1"), "Ada")
        tapLabel("Close players")
        tapText("CONTINUE")
        sees(0, "NEW GAME")
        tap(lifeHint("+", seat = 1))
        sees("41")
        openColors("Ada")
        tapLabel("Garnet")
        restart()
        tapText("CONTINUE")
        play(2000)
        sees("41")
        openColors("Ada")
        label("Garnet, selected").assertIsDisplayed()
        openHistory()
        sees("→ 41")
    }

    @Test
    fun aColdStartCanStartANewGameInstead() = app {
        newGame(life = 40)
        openPlayerList()
        type(nameField("Player 1"), "Ada")
        tapLabel("Close players")
        tapLabel("Close menu")
        tap(lifeHint("+", seat = 1))
        openColors("Ada")
        tapLabel("Garnet")
        restart()
        newGame(life = 40)
        sees(2, "40")
        // The next game may be with other people.
        openColors("Player 1")
        label("Garnet, selected").assertIsDisplayed()
    }

    @Test
    fun aNewGameKeepsTheNames() = game {
        openPlayerList()
        type(nameField("Player 1"), "Ada")
        tapLabel("Close players")
        newGame()
        sees("ADA")
    }

    /** The app as it opens, with anything [saved] already in place. */
    private fun app(saved: GameStore.Editor.() -> Unit = {}, landscape: Boolean = false, test: AppRobot.() -> Unit) =
        runOnPhone(landscape) {
            AppRobot(this).apply {
                store.edit(saved)
                start()
                test()
            }
        }

    /** A two-player game at 20 life, with the menu closed. */
    private fun game(test: AppRobot.() -> Unit) = app {
        tapLabel("Close menu")
        // The counters peek out first.
        play(2000)
        test()
    }

    /** The time left that the medallion shows, or null while it shows the app's mark. */
    private fun AppRobot.medallionTime() =
        label("Game menu").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    /** Taps [option], and checks that the white background of its [row] slides over to it. */
    private fun AppRobot.assertSlidesTo(option: SemanticsNodeInteraction, row: Int) {
        fun selection() = bounds(all(hasTestTag("selection"))[row]).center.x
        val start = selection()
        val end = bounds(option).center.x
        tap(option, playAfter = 100)
        val between = selection()
        assertTrue(between > minOf(start, end) + 2 && between < maxOf(start, end) - 2, "on its way from $start to $end")
        play(500)
        assertEquals(end, selection(), 2f, "behind what was chosen")
    }

    private fun AppRobot.isOnBottomPanel(text: String) = bounds(text(text)).top > bounds(label("Game menu")).center.y

    private fun AppRobot.assertRolled(title: String, valid: (String) -> Boolean) {
        sees(title)
        val results = all(hasTestTag("die")).fetchSemanticsNodes()
            .mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.single() }
        assertTrue(results.size == 1 && valid(results.single()), "$title gave $results")
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}
