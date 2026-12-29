package com.arcavios.chalice.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arcavios.chalice.resources.Res
import com.arcavios.chalice.resources.ic_heads
import com.arcavios.chalice.resources.ic_tails
import org.jetbrains.compose.resources.painterResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal const val HEADS = "heads"
internal const val TAILS = "tails"

private const val FLIP_MS = 1100

/** How far up the coin goes, which keeps it inside the dialog, and how much bigger it looks up there. */
private val FlipHeight = 56.dp
private const val FLIP_GROWTH = 0.2f

private val CoinSize = 84.dp
private val CoinRim = 7.dp
private val CoinThickness = 9.dp
private const val BEADS = 44
private const val RIDGES = 30

private val SilverLight = Color(0xFFF6F7FA)
private val Silver = Color(0xFFC3C7D0)
private val SilverDark = Color(0xFF7C818E)

/** The light falls on the rim from the top left, and comes back a little at the bottom right. */
private val RimBrush = Brush.linearGradient(listOf(SilverLight, Silver, SilverDark, Silver, SilverLight))
private val EdgeBrush = Brush.horizontalGradient(listOf(SilverDark, SilverLight, Silver, SilverDark))
private val FaceBrush = Brush.linearGradient(listOf(Color.White, Color(0xFFD5D8DF)))

/**
 * Tosses the coin from the side it last landed on, turning end over end until it lands on [result]. [id] is new for every
 * flip. Until it has [landed], the sides that flash by are only a picture, so a screen reader doesn't read them out.
 */
@Composable
internal fun FlippingCoin(id: Int, result: String, landed: Boolean, onLand: () -> Unit) {
    var lastSide by remember { mutableStateOf(HEADS) }
    // From 0 to 1. A new one for each flip, so the result never shows before the coin is in the air.
    val flight = remember(id) { Animatable(0f) }
    LaunchedEffect(id) {
        flight.animateTo(1f, tween(FLIP_MS, easing = LinearEasing))
        lastSide = result
        onLand()
    }

    // It takes an odd number of half turns to land on the other side.
    val halfTurns = if (result == lastSide) 6 else 7
    // Spins fastest when it is tossed. The number of half turns so far.
    fun turned() = flight.value.let { it * (2 - it) } * halfTurns
    val side by remember(id, lastSide) {
        derivedStateOf { if (turned().roundToInt() % 2 == 0) lastSide else otherSide(lastSide) }
    }
    // Only the tilt of the side that faces the player, from -90 to 90 degrees, so that side is never upside down.
    fun tilt() = (turned() - turned().roundToInt()) * 180
    // How much of the coin's edge shows: nothing when it is flat, and all of it when it stands on its side.
    fun edge() = sin(tilt() * PI.toFloat() / 180)

    Box(
        Modifier
            .fillMaxWidth()
            .then(if (landed) Modifier else Modifier.clearAndSetSemantics {}),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.graphicsLayer {
                val height = 4 * flight.value * (1 - flight.value)
                translationY = -height * FlipHeight.toPx()
                scaleX = 1 + FLIP_GROWTH * height
                scaleY = scaleX
            },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(CoinSize)) { drawCoinEdge(tilt() * PI.toFloat() / 180) }
            CoinSide(
                side,
                Modifier.graphicsLayer {
                    // The side is on one end of the edge.
                    translationY = -edge() * CoinThickness.toPx() / 2
                    rotationX = tilt()
                    // From far away, so that the side keeps the same outline as the edge.
                    cameraDistance = 100 * density
                },
            )
        }
    }
}

private fun otherSide(side: String) = if (side == HEADS) TAILS else HEADS

/** The ridged edge of a coin that is tilted by [tilt], in radians, between the side that shows and the one that doesn't. */
private fun DrawScope.drawCoinEdge(tilt: Float) {
    val radius = size.width / 2
    val halfHeight = radius * cos(tilt)
    val front = center.y - sin(tilt) * CoinThickness.toPx() / 2
    val back = center.y + sin(tilt) * CoinThickness.toPx() / 2
    drawOval(EdgeBrush, topLeft = Offset(0f, back - halfHeight), size = Size(size.width, 2 * halfHeight))
    drawRect(EdgeBrush, topLeft = Offset(0f, minOf(front, back)), size = Size(size.width, maxOf(front, back) - minOf(front, back)))
    // Along the half of the edge that faces the player.
    val towards = if (back > front) 1 else -1
    for (i in 1 until RIDGES) {
        val angle = PI.toFloat() * i / RIDGES
        val x = center.x - cos(angle) * radius
        val y = towards * sin(angle) * halfHeight
        drawLine(SilverDark, Offset(x, front + y), Offset(x, back + y), strokeWidth = 1.dp.toPx())
    }
}

@Composable
private fun CoinSide(side: String, modifier: Modifier = Modifier) {
    val heads = side == HEADS
    // Both are loaded from the start, as the sides swap quickly.
    val sun = painterResource(Res.drawable.ic_heads)
    val moon = painterResource(Res.drawable.ic_tails)
    Box(modifier, contentAlignment = Alignment.Center) {
        // The symbols are dark discs with the sun or moon cut out, which this fills in.
        Box(Modifier.size(68.dp).background(FaceBrush, CircleShape))
        Icon(if (heads) sun else moon, contentDescription = null, tint = Muted, modifier = Modifier.size(72.dp))
        // The raised rim, with a line of beads, just over the edge of the disc so that no gap shows between them.
        Canvas(Modifier.size(CoinSize)) {
            val rim = CoinRim.toPx()
            val middle = size.width / 2 - rim / 2
            drawCircle(RimBrush, radius = middle, style = Stroke(rim))
            drawCircle(SilverDark, radius = middle - rim / 2, style = Stroke(1.dp.toPx()))
            for (i in 0 until BEADS) {
                val angle = 2 * PI.toFloat() * i / BEADS
                drawCircle(SilverDark, radius = 1.dp.toPx(), center = center + Offset(cos(angle), sin(angle)) * middle)
            }
        }
        // Black on the sun, and white on the dark beside the moon.
        Text(
            text = side,
            color = if (heads) Color.Black else Color.White,
            // In dp, as the coin doesn't grow with the phone's text size either.
            fontSize = with(LocalDensity.current) { 14.dp.toSp() },
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            style = NumberStyle,
            modifier = Modifier.offset(x = if (heads) 0.dp else 7.dp),
        )
    }
}
