package com.arcavios.chalice

import android.app.Application
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.AndroidViewModel
import com.arcavios.chalice.ui.LifeTrackerApp
import com.arcavios.chalice.ui.LifeTrackerTheme

/**
 * Keeps the game when Android rebuilds the activity, such as on a switch to dark mode. Names and colors are never
 * saved, so they would be lost in the middle of a game.
 */
class GameHolder(application: Application) : AndroidViewModel(application) {
    val state = GameState(SharedPreferencesStore(application.getSharedPreferences("game", Context.MODE_PRIVATE)))
}

class MainActivity : ComponentActivity() {
    private val game by viewModels<GameHolder>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The phone sits on the table for the whole game; don't let it go to sleep.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        val state = game.state
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        setContent {
            // Players sitting side by side lay the phone sideways in front of them, so the app (and with it
            // the keyboard) turns to landscape; every other layout reads in portrait.
            val landscape = state.landscape
            LaunchedEffect(landscape) {
                requestedOrientation = if (landscape) {
                    ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            }
            LifeTrackerTheme {
                LifeTrackerApp(state, version)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}
