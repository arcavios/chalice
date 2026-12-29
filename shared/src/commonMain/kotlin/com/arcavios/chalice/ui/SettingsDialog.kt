package com.arcavios.chalice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arcavios.chalice.GameState
import com.arcavios.chalice.Orientation
import com.arcavios.chalice.TapOrientation

/**
 * Settings that change how the app is laid out and played, opened from the cog in the game menu.
 * Every choice takes effect at once and keeps the current game going.
 */
@Composable
fun SettingsDialog(state: GameState, version: String, onDismiss: () -> Unit) {
    val optionStyle = LabelStyle.copy(fontSize = 14.sp, letterSpacing = 0.3.sp)
    // Any game can choose it, but only two players sit by it; more always use two facing rows.
    val twoPlayers = state.playerCount == 2

    var showAbout by remember { mutableStateOf(false) }
    if (showAbout) {
        AboutDialog(version = version, onDismiss = { showAbout = false })
    }

    TitledDialog("Settings", onDismiss) {
        Labeled("Orientation") {
            Segmented(
                options = Orientation.entries,
                selected = state.orientation,
                onSelect = state::changeOrientation,
                label = { it.label },
                textStyle = optionStyle,
            )
            if (!twoPlayers) {
                Text("Only used in 2-player games.", color = TextSecondary, fontSize = 13.sp)
            }
        }

        Labeled("Tap orientation") {
            Segmented(
                options = TapOrientation.entries,
                selected = state.tapOrientation,
                onSelect = state::changeTapOrientation,
                label = { "${it.label} taps" },
                icon = { option, color -> TapOrientationIcon(option, color) },
            )
        }

        Labeled("Animations") {
            Segmented(
                options = listOf(true, false),
                selected = state.animations,
                onSelect = state::changeAnimations,
                label = { if (it) "On" else "Off" },
                textStyle = optionStyle,
            )
            Text("For coins, dice and picking the first player.", color = TextSecondary, fontSize = 13.sp)
        }

        Chip("About", Modifier.fillMaxWidth()) { showAbout = true }
    }
}

/** Shows where the + and − taps sit: + over − for portrait, − | + for landscape. */
@Composable
private fun TapOrientationIcon(option: TapOrientation, color: Color) {
    val style = NumberStyle.copy(fontSize = 16.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
    val divider = color.copy(alpha = 0.45f)
    when (option) {
        TapOrientation.Portrait -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text("+", color = color, style = style)
            Box(Modifier.width(14.dp).height(1.5.dp).background(divider))
            Text("−", color = color, style = style)
        }
        TapOrientation.Landscape -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("−", color = color, style = style)
            Box(Modifier.width(1.5.dp).height(16.dp).background(divider))
            Text("+", color = color, style = style)
        }
    }
}
