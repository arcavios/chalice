package com.arcavios.chalice

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi

/** For tests that use the app's screens. Each platform says what they run on. */
expect abstract class ScreenTest()

/** Runs a test on a screen the size of a phone's, which is turned sideways for [landscape]. */
@OptIn(ExperimentalTestApi::class)
internal expect fun runOnPhone(landscape: Boolean, test: ComposeUiTest.() -> Unit)

/** The whole screen as a PNG, including any dialogs. */
@OptIn(ExperimentalTestApi::class)
internal expect fun ComposeUiTest.picture(): ByteArray

/** Saves a screenshot for the gallery, in the folder Gradle picked for this phone. */
internal expect fun saveScreenshot(name: String, png: ByteArray)
