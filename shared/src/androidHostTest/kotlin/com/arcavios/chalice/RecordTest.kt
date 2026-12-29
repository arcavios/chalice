package com.arcavios.chalice

import androidx.compose.ui.test.hasContentDescriptionExactly
import org.junit.Test

class RecordTest : ScreenTest() {
    private fun dN(sides: Int) = runOnPhone(false) {
        AppRobot(this).apply {
            start()
            tapLabel("dN")
            type(field(), "$sides")
            startClip("d$sides")
            record(300)
            recordTap(text("Roll"), 2300)
            recordTap(text("Roll Again"), 500)
            recordTap(text("Roll"), 2300)
        }
    }

    @Test fun d4() = dN(4)
    @Test fun d6() = dN(6)
    @Test fun d8() = dN(8)
    @Test fun d10() = dN(10)
    @Test fun d12() = dN(12)
    @Test fun d20() = dN(20)
    @Test fun d100() = dN(100)
}
