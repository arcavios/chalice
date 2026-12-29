package com.arcavios.chalice

import org.junit.Test

class RecordTest : ScreenTest() {
    private fun dN(sides: Int) = runOnPhone(false) {
        AppRobot(this).apply {
            start()
            tapLabel("dN")
            type(field(), "$sides")
            startClip("d$sides")
            record(300)
            recordTap(text("Roll"), 2800)
        }
    }

    @Test fun d4() = dN(4)
    @Test fun d6() = dN(6)
    @Test fun d8() = dN(8)
    @Test fun d10() = dN(10)
    @Test fun d12() = dN(12)
    @Test fun d20() = dN(20)

    @Test
    fun coin() = runOnPhone(false) {
        AppRobot(this).apply {
            start()
            startClip("coin")
            record(300)
            recordTap(label("coin"), 2800)
        }
    }

    @Test
    fun picker() = runOnPhone(false) {
        AppRobot(this).apply {
            start()
            newGame(players = 4)
            openMenu()
            startClip("picker")
            record(300)
            recordTap(label("First player"), 8000)
        }
    }
}
