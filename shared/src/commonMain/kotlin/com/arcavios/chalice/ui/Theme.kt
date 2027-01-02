package com.arcavios.chalice.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.arcavios.chalice.Mana
import com.arcavios.chalice.resources.Res
import com.arcavios.chalice.resources.outfit_bold
import com.arcavios.chalice.resources.outfit_extrabold
import com.arcavios.chalice.resources.outfit_medium
import com.arcavios.chalice.resources.outfit_regular
import com.arcavios.chalice.resources.outfit_semibold
import org.jetbrains.compose.resources.Font

// Flat black and white. Near-black surfaces, solid player colors and white as the one accent.
val Background = Color(0xFF09090C)
val DialogSurface = Color(0xFF15151B)
val Muted = Color(0xFF23232B)
val Hairline = Color.White.copy(alpha = 0.08f)
val TextSecondary = Color.White.copy(alpha = 0.55f)

val Accent = Color.White
val OnAccent = Background

val Gain = Color(0xFF8FD6A8)
val Loss = Color(0xFFF19A9A)

/** The timer's buttons, as soft as [Gain], which is the one that adds time. The mana's reset button is grey too. */
val PauseYellow = Color(0xFFF2D479)
val ResetGrey = Color(0xFFB3B3BD)

// Shared resources can only be loaded while composing, so the theme loads the typeface once and hands it down.
private val LocalOutfit = staticCompositionLocalOf<FontFamily> { error("No ChaliceTheme") }

val Outfit: FontFamily
    @Composable get() = LocalOutfit.current

@Composable
private fun outfitFamily() = FontFamily(
    Font(Res.font.outfit_regular, FontWeight.Normal),
    Font(Res.font.outfit_medium, FontWeight.Medium),
    Font(Res.font.outfit_semibold, FontWeight.SemiBold),
    Font(Res.font.outfit_bold, FontWeight.Bold),
    Font(Res.font.outfit_extrabold, FontWeight.ExtraBold),
)

/** Numbers use tabular figures so totals don't shift sideways as digits change. */
val NumberStyle: TextStyle
    @Composable get() = TextStyle(
        fontFamily = Outfit,
        fontFeatureSettings = "tnum",
        platformStyle = TightTextStyle,
    )

/** Small uppercase labels with wide tracking. */
val LabelStyle: TextStyle
    @Composable get() = TextStyle(
        fontFamily = Outfit,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 1.8.sp,
    )

/** A color a player can pick for their panel; [name] is read out by screen readers. */
class PlayerColor(val name: String, val color: Color)

val PlayerColors = listOf(
    PlayerColor("Sapphire", Color(0xFF2C5FA8)),
    PlayerColor("Ruby", Color(0xFFA8323E)),
    PlayerColor("Emerald", Color(0xFF1E7F57)),
    PlayerColor("Amethyst", Color(0xFF6A45A6)),
    PlayerColor("Amber", Color(0xFFB8741F)),
    PlayerColor("Jade", Color(0xFF167C78)),
    PlayerColor("Garnet", Color(0xFF9E3A63)),
    PlayerColor("Slate", Color(0xFF4A5566)),
)

fun playerColor(index: Int): Color = PlayerColors[index.mod(PlayerColors.size)].color

/** The five colors are those of ic_color_wheel, on the button that opens them. Colorless is Edge of Eternities' Wastes. */
fun manaColor(mana: Mana): Color = when (mana) {
    Mana.White -> Color(0xFFFFFFFF)
    Mana.Blue -> Color(0xFF3B6BA0)
    Mana.Black -> Color(0xFF383431)
    Mana.Red -> Color(0xFFC6553E)
    Mana.Green -> Color(0xFF3D684B)
    Mana.Colorless -> Color(0xFFA09384)
    Mana.Storm -> Color(0xFFB8741F) // The Amber player color.
}

@Composable
fun ChaliceTheme(content: @Composable () -> Unit) {
    val family = outfitFamily()
    fun TextStyle.outfit() = copy(fontFamily = family)
    val base = Typography()
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = OnAccent,
            surface = DialogSurface,
            onSurface = Color.White,
            onSurfaceVariant = TextSecondary,
            surfaceContainerHigh = DialogSurface,
            outline = Color.White.copy(alpha = 0.2f),
            background = Background,
        ),
        typography = Typography(
            displayLarge = base.displayLarge.outfit(),
            displayMedium = base.displayMedium.outfit(),
            displaySmall = base.displaySmall.outfit(),
            headlineLarge = base.headlineLarge.outfit(),
            headlineMedium = base.headlineMedium.outfit(),
            headlineSmall = base.headlineSmall.outfit(),
            titleLarge = base.titleLarge.outfit(),
            titleMedium = base.titleMedium.outfit(),
            titleSmall = base.titleSmall.outfit(),
            bodyLarge = base.bodyLarge.outfit(),
            bodyMedium = base.bodyMedium.outfit(),
            bodySmall = base.bodySmall.outfit(),
            labelLarge = base.labelLarge.outfit(),
            labelMedium = base.labelMedium.outfit(),
            labelSmall = base.labelSmall.outfit(),
        ),
    ) {
        CompositionLocalProvider(LocalOutfit provides family, content = content)
    }
}
