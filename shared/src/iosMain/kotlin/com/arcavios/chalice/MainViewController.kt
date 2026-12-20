package com.arcavios.chalice

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.window.ComposeUIViewController
import com.arcavios.chalice.ui.ChaliceApp
import com.arcavios.chalice.ui.ChaliceTheme
import platform.Foundation.NSBundle
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController

/**
 * The whole app as a view controller, hosted by the Swift code in iosApp. [onLandscapeChange] says which
 * way the screen should turn: landscape for players sitting side by side, portrait for everything else.
 */
@Suppress("FunctionName", "unused") // Called from Swift.
fun MainViewController(onLandscapeChange: (Boolean) -> Unit): UIViewController {
    val state = GameState(UserDefaultsStore())
    val version = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: ""
    // Only the tests in iosApp set this.
    val highlightsStay = NSUserDefaults.standardUserDefaults.boolForKey("highlights_stay")
    return ComposeUIViewController {
        val landscape = state.landscape
        LaunchedEffect(landscape) { onLandscapeChange(landscape) }
        ChaliceTheme {
            ChaliceApp(state, version, highlightsFade = !highlightsStay)
        }
    }
}
