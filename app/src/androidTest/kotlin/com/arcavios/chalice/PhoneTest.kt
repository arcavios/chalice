package com.arcavios.chalice

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What only a real phone can show: its keyboard, turning the screen, and what is left after closing the app.
 * Every feature is tested in AppTest in the shared module. PhoneTest.swift does the same as this on an iPhone.
 */
@RunWith(AndroidJUnit4::class)
class PhoneTest {
    @get:Rule
    val compose = createEmptyComposeRule()
    private val app = PhoneRobot(compose)

    @After
    fun close() = app.close()

    @Test
    fun theAppKnowsItsVersion() = game {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        openMenu()
        tapLabel("Settings")
        tapText("About")
        sees("Chalice ${context.packageManager.getPackageInfo(context.packageName, 0).versionName}")
    }

    @Test
    fun namesAreTypedAboveTheKeyboard() = game {
        openMenu()
        tapLabel("Edit players")
        tap(nameField("Player 1"))
        waitForKeyboard(shown = true)
        screenshot("Player list", "2 typing")
        nameField("Player 1").performTextReplacement("Ada")
        nameField("Ada").performImeAction()
        waitForKeyboard(shown = false)
        tapLabel("Close players")

        // The last of six would be behind the keyboard if the list didn't make room.
        tapText("6")
        tapText("NEW GAME")
        openMenu()
        tapLabel("Edit players")
        tap(nameField("Player 6"))
        waitForKeyboard(shown = true)
        seesDialogAboveKeyboard(bottomOf = nameField("Player 6"))
        screenshot("Player list", "4 six players")
    }

    @Test
    fun theTimersMinutesAreTypedOnTheKeyboard() = game {
        openMenu()
        tapLabel("Timer")
        tapText("MINUTES")
        waitForKeyboard(shown = true)
        // Typing replaces the number instead of adding to it.
        field().performTextInput("90")
        seesDialogAboveKeyboard(bottomOf = text("Start"))
        screenshot("Timer", "4 typing the minutes")
        field().performImeAction()
        waitForKeyboard(shown = false)
        sees("90")
    }

    @Test
    fun theScreenTurnsForPlayersSideBySide() = game {
        openMenu()
        tapLabel("Settings")
        tapText("Landscape")
        waitForLandscape(true)
        tapLabel("Close settings")
        tapLabel("Edit players")
        tap(nameField("Player 2"))
        waitForKeyboard(shown = true)
        seesAboveKeyboard(nameField("Player 2"))
        screenshot("Side by side", "3 typing a name")
        nameField("Player 2").performImeAction()
        waitForKeyboard(shown = false)
        tapLabel("Close players")

        tapLabel("Timer")
        tapText("MINUTES")
        waitForKeyboard(shown = true)
        seesAboveKeyboard(field())
        screenshot("Side by side", "5 typing the minutes")
        field().performImeAction()
        waitForKeyboard(shown = false)
        tapLabel("Close timer")

        tapLabel("Settings")
        tapText("Portrait")
        waitForLandscape(false)
    }

    @Test
    fun aColdStartKeepsTheSettingsAndTheTimer() {
        app.start()
        app.tapText("40")
        app.tapText("NEW GAME")
        app.tap(app.lifeHint("+", seat = 1))
        app.sees("41")
        app.openMenu()
        app.tapLabel("Timer")
        app.tapText("Start")
        app.restart()
        app.tapLabel("Timer")
        app.seesLabel("Pause")
        app.tapLabel("Close timer")
        app.tapLabel("Close menu")
        assertEquals("a fresh game at 40", 2, app.count(hasText("40")))
    }

    @Test
    fun theGameStaysWhileTheAppIsOpen() = game {
        tap(lifeHint("+", seat = 1))
        sees("21")
        rebuild()
        sees("21")
    }

    /** A two-player game at 20 life, with the menu closed. */
    private fun game(test: PhoneRobot.() -> Unit) {
        app.start()
        app.tapLabel("Close menu")
        app.test()
    }
}
