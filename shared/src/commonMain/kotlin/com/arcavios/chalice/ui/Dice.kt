package com.arcavios.chalice.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val ROLL_MS = 1200

/** How far the die is tossed to the side and up, which keeps it inside the dialog. */
private val RollDistance = 72.dp
private val RollHeight = 48.dp

/** From the middle of a die to its corners. */
private val CubeRadius = 60.dp
private val D20Radius = 70.dp

/** How far away the dice are looked at from, counted in their radius. Closer by makes the near side look bigger. */
private const val EYE_DISTANCE = 5f

/** The d6 rests slightly turned, so that it still looks like a cube. The d20 rests with one side straight ahead. */
private const val CUBE_TILT = 20f

private val DieShade = Color(0xFF6A6B7A)
private val DieLine = Color(0xFF3A3B46)

/** A point or direction, with x to the right, y up and z towards the player. */
private data class Vec(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec) = Vec(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec) = Vec(x - o.x, y - o.y, z - o.z)
    operator fun times(n: Float) = Vec(x * n, y * n, z * n)
    fun dot(o: Vec) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec) = Vec(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun unit() = this * (1 / sqrt(dot(this)))
}

/** One side of a die. [out] points away from the die, and [up] to the top of what is on this side. */
private class Side(val corners: List<Vec>, val up: Vec, val out: Vec) {
    val center = corners.reduce(Vec::plus) * (1f / corners.size)
    val right = up.cross(out)
}

/** The sides of a cube whose corners are 1 from its middle: front, back, top, bottom, right and left. */
private val Cube: List<Side> = run {
    val x = Vec(1f, 0f, 0f)
    val y = Vec(0f, 1f, 0f)
    val z = Vec(0f, 0f, 1f)
    val half = 1 / sqrt(3f)
    listOf(z to y, z * -1f to y, y to z * -1f, y * -1f to z, x to y, x * -1f to y).map { (out, up) ->
        val right = up.cross(out)
        Side(listOf(up - right, up + right, right - up, up * -1f - right).map { (it + out) * half }, up, out)
    }
}

/** The twenty sides of a d20 whose corners are 1 from its middle. The first is in front, standing on its edge. */
private val D20: List<Side> = run {
    val golden = (1 + sqrt(5f)) / 2
    val corners = listOf(-1f, 1f).flatMap { a ->
        listOf(-golden, golden).flatMap { b -> listOf(Vec(0f, a, b), Vec(a, b, 0f), Vec(b, 0f, a)) }
    }
    // Neighboring corners are 2 apart, and the next nearest are more than 3.
    fun touch(a: Vec, b: Vec) = (a - b).let { it.dot(it) } < 5
    val triangles = buildList {
        for (i in corners.indices) for (j in i + 1..corners.lastIndex) for (k in j + 1..corners.lastIndex) {
            val (a, b, c) = listOf(corners[i], corners[j], corners[k])
            if (touch(a, b) && touch(b, c) && touch(a, c)) add(listOf(a, b, c))
        }
    }
    fun side(triangle: List<Vec>): Side {
        val center = triangle.reduce(Vec::plus) * (1 / 3f)
        return Side(triangle, up = (triangle[0] - center).unit(), out = center.unit())
    }
    // Turns the whole die so that the first side is in front.
    val front = side(triangles[0])
    triangles.map { triangle -> side(triangle.map { Vec(it.dot(front.right), it.dot(front.up), it.dot(front.out)).unit() }) }
}

/** What is on each side of a d6 that shows [result] in front. As on a real one, opposite sides add up to 7. */
private fun cubeNumbers(result: Int): List<Int> {
    val top = (1..6).filter { it != result && it != 7 - result }.random()
    val right = (1..6).filter { it != result && it != 7 - result && it != top && it != 7 - top }.random()
    return listOf(result, 7 - result, top, 7 - top, right, 7 - right)
}

/** What is on each side of a d20 that shows [result] in front, for a die with any number of [sides]. */
private fun d20Numbers(result: Int, sides: Int): List<Int> {
    val others = (1..sides).filter { it != result }.shuffled()
    return D20.indices.map { if (it == 0) result else others[(it - 1) % others.size] }
}

/** How high the die is after [time] of a roll, both from 0 to 1. It bounces twice, lower each time. */
private fun bounceHeight(time: Float): Float {
    fun arc(from: Float, to: Float) = ((time - from) / (to - from)).let { 4 * it * (1 - it) }
    return when {
        time < 0.45f -> arc(0f, 0.45f)
        time < 0.75f -> 0.35f * arc(0.45f, 0.75f)
        time < 0.92f -> 0.1f * arc(0.75f, 0.92f)
        else -> 0f
    }
}

/**
 * Tosses a die up and to the left, from where it tumbles back and lands on [result]. It is a cube with pips for a d6, and
 * a d20 for a [d20] die, whatever its number of [sides]. [id] is new for every roll. Until the die has [landed], it is only
 * a picture, so a screen reader doesn't read out the result early.
 */
@Composable
internal fun RollingDie(id: Int, result: Int, sides: Int, d20: Boolean, landed: Boolean, onLand: () -> Unit) {
    fun numbersFor(front: Int) = if (d20) d20Numbers(front, sides) else cubeNumbers(front)
    val numbers = remember(id) { numbersFor(result) }
    // A roll starts from what the last one landed on, and the first one from any number, which gives nothing away.
    var lastNumbers by remember { mutableStateOf(numbersFor((1..sides).random())) }
    // From 0 to 1. A new one for each roll, so the result never shows before the die is rolling.
    val roll = remember(id) { Animatable(0f) }
    LaunchedEffect(id) {
        roll.animateTo(1f, tween(ROLL_MS, easing = LinearEasing))
        lastNumbers = numbers
        onLand()
    }
    // How far along the roll is, from 0 to 1. Fastest when it is tossed.
    fun rolled() = roll.value.let { it * (2 - it) }

    val measurer = rememberTextMeasurer()
    // In dp, as the die doesn't grow with the phone's text size either.
    val fontSize = with(LocalDensity.current) {
        when ("$sides".length) {
            1, 2 -> 26.dp
            3 -> 20.dp
            else -> 16.dp
        }.toSp()
    }
    val style = NumberStyle.copy(fontSize = fontSize, fontWeight = FontWeight.Bold, color = OnAccent)
    fun texts(of: List<Int>) = if (d20) of.map { measurer.measure("$it", style) } else emptyList()
    val newTexts = remember(numbers, style) { texts(numbers) }
    val lastTexts = remember(lastNumbers, style) { texts(lastNumbers) }

    Box(
        Modifier
            .fillMaxWidth()
            .then(if (landed) Modifier else Modifier.clearAndSetSemantics {}),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .size(if (d20) 136.dp else 104.dp)
                .graphicsLayer {
                    translationX = -sin(PI.toFloat() * rolled()) * RollDistance.toPx()
                    translationY = -bounceHeight(roll.value) * RollHeight.toPx()
                }
                .testTag("die")
                .semantics { contentDescription = "$result" }
        ) {
            val progress = rolled()
            // Two turns over and one around, which end where they started. The numbers change after half a turn over, while
            // the front is facing away.
            val changed = progress >= 0.25f
            val tilt = if (d20) 0f else CUBE_TILT
            drawDie(
                die = if (d20) D20 else Cube,
                numbers = if (changed) numbers else lastNumbers,
                texts = if (changed) newTexts else lastTexts,
                radius = (if (d20) D20Radius else CubeRadius).toPx(),
                over = radians(720 * progress + tilt),
                around = radians(360 * progress - tilt),
            )
        }
    }
}

private fun radians(degrees: Float) = degrees * PI.toFloat() / 180

/** Draws the sides that face the player, each lit from the top left. Those never overlap, as a die has no dents. */
private fun DrawScope.drawDie(
    die: List<Side>,
    numbers: List<Int>,
    texts: List<TextLayoutResult>,
    radius: Float,
    over: Float,
    around: Float,
) {
    val middle = center
    val eye = Vec(0f, 0f, EYE_DISTANCE)
    val light = Vec(-0.35f, 0.5f, 0.8f).unit()

    fun turn(v: Vec): Vec {
        val x = v.x * cos(around) + v.z * sin(around)
        val z = v.z * cos(around) - v.x * sin(around)
        return Vec(x, v.y * cos(over) - z * sin(over), v.y * sin(over) + z * cos(over))
    }

    fun onScreen(v: Vec): Offset {
        val scale = radius * EYE_DISTANCE / (EYE_DISTANCE - v.z)
        return middle + Offset(v.x, -v.y) * scale
    }

    die.forEachIndexed { index, side ->
        val out = turn(side.out)
        val at = turn(side.center)
        if (out.dot(eye - at) <= 0) return@forEachIndexed

        val path = Path().apply {
            side.corners.map { onScreen(turn(it)) }.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            close()
        }
        drawPath(path, lerp(DieShade, Color.White, (out.dot(light) * 0.7f + 0.4f).coerceIn(0f, 1f)))
        drawPath(path, DieLine, style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round))

        // Lays what is on this side flat onto it: one pixel to the right and one down, as they look from here.
        val start = onScreen(at)
        val right = (onScreen(at + turn(side.right) * 0.1f) - start) / (0.1f * radius)
        val down = (onScreen(at - turn(side.up) * 0.1f) - start) / (0.1f * radius)
        val flat = Matrix(
            floatArrayOf(right.x, right.y, 0f, 0f, down.x, down.y, 0f, 0f, 0f, 0f, 1f, 0f, start.x, start.y, 0f, 1f)
        )
        withTransform({ transform(flat) }) {
            val text = texts.getOrNull(index)
            if (text != null) {
                drawText(text, topLeft = Offset(-text.size.width / 2f, -text.size.height / 2f))
            } else {
                // Half of the cube's edge.
                val half = radius / sqrt(3f)
                for (pip in pips(numbers[index])) drawCircle(OnAccent, radius = half * 0.19f, center = pip * (half * 0.52f))
            }
        }
    }
}

/** Where the pips of a d6 are, from -1 to 1 in both directions. */
private fun pips(number: Int): List<Offset> = buildList {
    if (number % 2 == 1) add(Offset.Zero)
    if (number >= 2) addAll(listOf(Offset(-1f, -1f), Offset(1f, 1f)))
    if (number >= 4) addAll(listOf(Offset(1f, -1f), Offset(-1f, 1f)))
    if (number == 6) addAll(listOf(Offset(-1f, 0f), Offset(1f, 0f)))
}
