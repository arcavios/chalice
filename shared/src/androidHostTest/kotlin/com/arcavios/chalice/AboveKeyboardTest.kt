package com.arcavios.chalice

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.arcavios.chalice.ui.AboveKeyboard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Only Android's dialogs move for the keyboard by themselves, so this isn't in [AppTest]. iOS moves them for the app. */
class AboveKeyboardTest : ScreenTest() {
    /** The keyboard takes the lower part of the screen, as in PhoneTest, which has a real one. */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun dialogsSlideToJustAboveTheKeyboard() = runOnPhone(landscape = false) {
        var height by mutableStateOf(800.dp)
        var dialogHeight by mutableStateOf(300.dp)
        mainClock.autoAdvance = false
        setContent {
            Box(Modifier.requiredSize(360.dp, 800.dp)) {
                Box(Modifier.fillMaxWidth().height(height)) {
                    AboveKeyboard { Box(Modifier.size(200.dp, dialogHeight).testTag("dialog")) }
                }
            }
        }
        fun play(millis: Long) {
            waitForIdle()
            mainClock.advanceTimeBy(millis)
            waitForIdle()
        }
        fun top() = onNodeWithTag("dialog").fetchSemanticsNode().positionInRoot.y / density.density
        play(500)
        val middle = top()
        val screenTop = middle - 250

        height = 500.dp
        play(50)
        assertTrue(top() < middle && top() > screenTop + 188, "on its way up")
        play(1000)
        assertEquals(screenTop + 188, top(), 1f, "12dp above the keyboard")

        height = 800.dp
        play(1000)
        assertEquals(middle, top(), 1f, "back in the middle")

        // One that is taller than what the keyboard leaves gets smaller, to scroll.
        dialogHeight = 700.dp
        play(1000)
        assertEquals(screenTop + 50, top(), 1f)
        height = 500.dp
        play(1000)
        assertEquals(screenTop + 12, top(), 1f)
    }
}
