package com.arcavios.chalice

import androidx.compose.ui.test.hasContentDescriptionExactly
import androidx.compose.ui.test.hasText
import org.junit.Test

class RecordTest : ScreenTest() {
    private fun app(test: AppRobot.() -> Unit) = runOnPhone(false) { AppRobot(this).apply { start(); test() } }

    @Test
    fun coin() = app {
        startClip("coin")
        record(300)
        recordTap(all(hasContentDescriptionExactly("coin"))[0], 1700)
        repeat(3) { recordTap(text("Flip Again"), 1700) }
    }

    @Test
    fun d6() = app {
        startClip("d6")
        record(300)
        recordTap(all(hasContentDescriptionExactly("d6"))[0], 2200)
        repeat(2) { recordTap(text("Roll Again"), 2200) }
    }

    private fun AppRobot.dN(sides: Int, name: String) {
        tapLabel("dN")
        type(field(), "$sides")
        startClip(name)
        record(300)
        recordTap(text("Roll"), 2200)
        recordTap(text("Roll Again"), 500)
        recordTap(text("Roll"), 2200)
    }

    @Test
    fun d20() = app { dN(20, "d20") }

    @Test
    fun d1000() = app { dN(1000, "d1000") }
}
