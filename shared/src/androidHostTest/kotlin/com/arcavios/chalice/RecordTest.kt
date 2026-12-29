package com.arcavios.chalice

import androidx.compose.ui.test.hasContentDescriptionExactly
import org.junit.Test

class RecordTest : ScreenTest() {
    @Test
    fun settings() = runOnPhone(false) {
        AppRobot(this).apply {
            start()
            tapLabel("Settings")
            startClip("settings")
            record(400)
            for (choice in listOf("Landscape", "Portrait")) recordTap(text(choice), 800)
            for (choice in listOf("Landscape taps", "Portrait taps")) recordTap(label(choice), 800)
            for (choice in listOf("Off", "On")) recordTap(text(choice), 800)
        }
    }
}
