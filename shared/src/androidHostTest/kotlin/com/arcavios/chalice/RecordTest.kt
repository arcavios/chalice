package com.arcavios.chalice

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescriptionExactly
import androidx.compose.ui.test.hasText
import org.junit.Test

class RecordTest : ScreenTest() {
    private fun app(test: AppRobot.() -> Unit) = runOnPhone(false) { AppRobot(this).apply { start(); test() } }

    private fun AppRobot.pick(text: String) =
        recordTap(all(hasText(text) and hasClickAction())[0], 750)

    @Test
    fun players() = app {
        startClip("players")
        record(500)
        // 1, 2, 3 and 4 steps, both ways.
        for (count in listOf("3", "5", "2", "6", "5", "3", "6", "2")) pick(count)
    }

    @Test
    fun life() = app {
        startClip("life")
        record(500)
        for (life in listOf("30", "40", "20", "40", "30", "20")) pick(life)
    }

    @Test
    fun coin() = app {
        startClip("coin")
        record(400)
        recordTap(all(hasContentDescriptionExactly("coin"))[0], 2000)
        repeat(4) { recordTap(text("Flip Again"), 1900) }
        record(400)
    }

    private fun AppRobot.picker(players: Int) {
        newGame(players)
        openMenu()
        startClip("picker$players")
        record(400)
        recordTap(label("First player"), 6000)
    }

    @Test
    fun picker2() = app { picker(2) }

    @Test
    fun picker4() = app { picker(4) }

    @Test
    fun picker6() = app { picker(6) }
}
