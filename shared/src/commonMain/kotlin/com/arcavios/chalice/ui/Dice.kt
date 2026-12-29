package com.arcavios.chalice.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val ROLL_MS = 1500

/** How long the die pops up for as it lands on the result, and how much bigger it gets. */
private const val POP_MS = 250
private const val POP_GROWTH = 0.12f

/** How many numbers come up before the result, for a die that is only a number. */
private const val NUMBER_CHANGES = 18

/** How far away the dice are looked at from, counted in their radius. Closer by makes the near side look bigger. */
private const val EYE_DISTANCE = 5f

/** The room every die gets, whatever its shape. The corners stick out a little while it spins. */
private val DieSize = 104.dp

private val DieShade = Color(0xFF6A6B7A)
private val DieLine = Color(0xFF3A3B46)

/** A point or direction, with x to the right, y up and z towards the player. */
private data class Vec(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec) = Vec(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec) = Vec(x - o.x, y - o.y, z - o.z)
    operator fun times(n: Float) = Vec(x * n, y * n, z * n)
    fun dot(o: Vec) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec) = Vec(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun length() = sqrt(dot(this))
    fun unit() = this * (1 / length())
}

/** One side of a die. [out] points away from the die, and [up] to the top of what is on this side. */
private class Side(val corners: List<Vec>, val up: Vec, val out: Vec) {
    val center = corners.reduce(Vec::plus) * (1f / corners.size)
    val right = up.cross(out)

    /** From the middle to the nearest edge, which is how much space there is for a number. */
    val space = corners.indices.minOf { i ->
        val edge = (corners[(i + 1) % corners.size] - corners[i]).unit()
        (corners[i] - center).cross(edge).length()
    }
}

/**
 * A die whose furthest corners are 1 from its middle, drawn with that as [radius]. Every side always has the same number, as
 * on a real die: opposite sides add up to one more than the number of sides. The rounder a die is, the smaller its [radius] has
 * to be to look as big as the d6 and the coin.
 */
private class Die(val radius: Dp, val sides: List<Side>, val numbers: List<Int>) {
    /** The sides, in the same order, with the whole die turned so that [number] is in front and upright. */
    fun facing(number: Int): List<Side> {
        val front = sides[numbers.indexOf(number)]
        fun turned(v: Vec) = Vec(v.dot(front.right), v.dot(front.up), v.dot(front.out))
        return sides.map { Side(it.corners.map(::turned), turned(it.up), turned(it.out)) }
    }

    fun opposite(number: Int): Int? {
        val out = sides[numbers.indexOf(number)].out
        return sides.indexOfFirst { it.out.dot(out) < -1 + CLOSE }.takeIf { it >= 0 }?.let { numbers[it] }
    }

    /** The numbers on the sides that share an edge with the one for [number]. */
    fun nextTo(number: Int): Set<Int> {
        val corners = sides[numbers.indexOf(number)].corners
        return sides.indices
            .filter { i -> sides[i].corners.count { a -> corners.any { b -> (a - b).length() < CLOSE } } == 2 }
            .map { numbers[it] }.toSet()
    }
}

/**
 * Makes a die by going over its [sides] in rings around [axis], from near to far and clockwise as seen from outside, starting
 * from [up]. Each side without a number yet gets the next one of [half], and the side opposite it gets what is left to add
 * up to one more than the number of sides. So [half] has half of the numbers, or all four of a d4, which has no opposites.
 */
private fun dieOf(
    radius: Dp,
    sides: List<Side>,
    half: List<Int>,
    axis: Vec = sides[0].out,
    up: Vec = sides[0].up,
): Die {
    val right = up.cross(axis)
    fun ring(side: Side) = (side.out.dot(axis) * 10).roundToInt()
    fun clockwise(side: Side) = atan2(side.out.dot(right), side.out.dot(up)).let { if (it < 0) it + 2 * PI.toFloat() else it }
    val order = sides.indices.sortedWith(compareByDescending<Int> { ring(sides[it]) }.thenBy { clockwise(sides[it]) })

    val numbers = MutableList(sides.size) { 0 }
    val next = half.iterator()
    for (i in order) {
        if (numbers[i] != 0 || !next.hasNext()) continue
        numbers[i] = next.next()
        val opposite = sides.indexOfFirst { it.out.dot(sides[i].out) < -1 + CLOSE }
        if (opposite >= 0) numbers[opposite] = sides.size + 1 - numbers[i]
    }
    return Die(radius, sides, numbers)
}

/** A cube with 1, 2 and 3 counterclockwise around a corner, as on dice in the west. */
private val D6 by lazy {
    val x = Vec(1f, 0f, 0f)
    val y = Vec(0f, 1f, 0f)
    val z = Vec(0f, 0f, 1f)
    val half = 1 / sqrt(3f)
    val sides = listOf(z to y, z * -1f to y, y to z * -1f, y * -1f to z, x to y, x * -1f to y).map { (out, up) ->
        val right = up.cross(out)
        Side(listOf(up - right, up + right, right - up, up * -1f - right).map { (it + out) * half }, up, out)
    }
    dieOf(60.dp, sides, listOf(1, 3, 2))
}

private val D4 by lazy {
    val points = listOf(Vec(1f, 1f, 1f), Vec(1f, -1f, -1f), Vec(-1f, 1f, -1f), Vec(-1f, -1f, 1f))
    dieOf(60.dp, sidesBetween(points), listOf(1, 2, 3, 4))
}

/** The odd numbers are around one point, and the even ones around the other. */
private val D8 by lazy {
    val sides = sidesBetween(bothWays(1f).flatMap { cycled(it, 0f, 0f) })
    dieOf(56.dp, sides, listOf(1, 3, 7, 5), axis = Vec(0f, 1f, 0f), up = Vec(1f, 0f, 0f))
}

/** Two points, with a zigzag of ten corners around the middle. The odd numbers are around one point, as on a d8. */
private val D10 by lazy {
    val turn = PI.toFloat() / 5
    // How far the zigzag goes up and down, for the four corners of a side to be flat.
    val zigzag = (1 - cos(turn)) / (1 + cos(turn))
    val around = (0 until 10).map { Vec(cos(it * turn), if (it % 2 == 0) zigzag else -zigzag, sin(it * turn)) }
    val sides = sidesBetween(around + bothWays(1f).map { Vec(0f, it, 0f) })
    dieOf(50.dp, sides, listOf(1, 9, 3, 7, 5), axis = Vec(0f, 1f, 0f), up = Vec(1f, 0f, 0f))
}

private val Golden = (1 + sqrt(5f)) / 2

/** The numbers from 2 to 6 are around the 1. */
private val D12 by lazy {
    val cube = bothWays(1f).flatMap { x -> bothWays(1f).flatMap { y -> bothWays(1f).map { z -> Vec(x, y, z) } } }
    val others = bothWays(1 / Golden).flatMap { a -> bothWays(Golden).flatMap { b -> cycled(0f, a, b) } }
    dieOf(46.dp, sidesBetween(cube + others), listOf(1, 2, 3, 4, 5, 6))
}

/** The usual d20, with 1 in the middle of the odd numbers and 20 in the middle of the even ones. */
private val D20 by lazy {
    val sides = sidesBetween(bothWays(1f).flatMap { a -> bothWays(Golden).flatMap { b -> cycled(0f, a, b) } })
    dieOf(48.dp, sides, listOf(1, 7, 13, 19, 17, 15, 5, 11, 9, 3))
}

private fun bothWays(n: Float) = listOf(n, -n)
private fun cycled(a: Float, b: Float, c: Float) = listOf(Vec(a, b, c), Vec(b, c, a), Vec(c, a, b))

/** Finds the sides of a die with these [points] as its corners. */
private fun sidesBetween(points: List<Vec>): List<Side> {
    val furthest = points.maxOf { it.length() }
    val corners = points.map { it * (1 / furthest) }
    // Every three corners lie on a flat plane, which is a side if no corner is beyond it.
    val found = LinkedHashMap<List<Int>, Vec>()
    for (i in corners.indices) for (j in i + 1..corners.lastIndex) for (k in j + 1..corners.lastIndex) {
        val across = (corners[j] - corners[i]).cross(corners[k] - corners[i])
        if (across.length() < CLOSE) continue
        val out = across.unit().let { if (it.dot(corners[i]) < 0) it * -1f else it }
        val distance = out.dot(corners[i])
        if (corners.none { it.dot(out) > distance + CLOSE }) {
            found[corners.indices.filter { corners[it].dot(out) > distance - CLOSE }] = out
        }
    }
    return found.map { (indices, out) ->
        val on = indices.map { corners[it] }
        val center = on.reduce(Vec::plus) * (1f / on.size)
        // The number's top is towards the furthest corner, which on a d10 is its point.
        val up = (on.maxBy { (it - center).length() } - center).unit()
        val right = up.cross(out)
        Side(on.sortedBy { atan2((it - center).dot(right), (it - center).dot(up)) }, up, out)
    }
}

/** How near two numbers have to be to count as the same, as these are never exact. */
private const val CLOSE = 0.001f

/** The real die with this many [sides], or null if there is none. */
private fun realDie(sides: Int): Die? = when (sides) {
    4 -> D4
    6 -> D6
    8 -> D8
    10 -> D10
    12 -> D12
    20 -> D20
    else -> null
}

/** How many sides are drawn for a die with this many [sides], or null if it is only a number. */
internal fun drawnSides(sides: Int): Int? = realDie(sides)?.sides?.size

/** The number opposite [number] on a real die with this many [sides], or null if it has none. */
internal fun oppositeNumber(sides: Int, number: Int): Int? = realDie(sides)?.opposite(number)

/** The numbers next to [number] on a real die with this many [sides]. */
internal fun numbersNextTo(sides: Int, number: Int): Set<Int> = realDie(sides)?.nextTo(number).orEmpty()

/**
 * How far along the spin is after [time], both from 0 to 1. It keeps its speed for the first half, then slows down until it
 * stops.
 */
private fun spun(time: Float) = if (time < 0.5f) time * 4 / 3 else 1 - (1 - time) * (1 - time) * 4 / 3

/**
 * Rolls a die that stops on [result], with a little pop. A die that exists spins in place, with pips on a d6 and numbers on
 * the others. For any other number of [sides], it is just a number that keeps changing. If it isn't [animated], the result
 * is there at once. [id] is new for every roll. Until the die has [landed], it is only a picture, so a screen reader doesn't
 * read out the result early.
 */
@Composable
internal fun RollingDie(id: Int, result: Int, sides: Int, animated: Boolean, landed: Boolean, onLand: () -> Unit) {
    // From 0 to 1. A new one for each roll, so the result never shows before the die is rolling.
    val roll = remember(id) { Animatable(if (animated) 0f else 1f) }
    val pop = remember(id) { Animatable(0f) }
    LaunchedEffect(id) {
        if (animated) roll.animateTo(1f, tween(ROLL_MS, easing = LinearEasing))
        onLand()
        if (animated) pop.animateTo(1f, tween(POP_MS, easing = LinearEasing))
    }

    Box(
        Modifier
            .fillMaxWidth()
            .then(if (landed) Modifier else Modifier.clearAndSetSemantics {}),
        contentAlignment = Alignment.Center,
    ) {
        val modifier = Modifier
            .graphicsLayer {
                scaleX = 1 + POP_GROWTH * sin(PI.toFloat() * pop.value)
                scaleY = scaleX
            }
            .clearAndSetSemantics {
                testTag = "die"
                contentDescription = "$result"
            }
        val die = realDie(sides)
        if (die != null) {
            SpinningDie(die, id, result, landed, progress = { spun(roll.value) }, modifier)
        } else {
            ChangingNumber(id, result, sides, progress = { spun(roll.value) }, modifier)
        }
    }
}

/** A number that keeps changing, more and more slowly, until it is the [result]. */
@Composable
private fun ChangingNumber(id: Int, result: Int, sides: Int, progress: () -> Float, modifier: Modifier) {
    // Never the same number twice in a row, so that every change shows.
    val numbers = remember(id) {
        val before = mutableListOf(result)
        repeat(NUMBER_CHANGES) { before.add(0, (1..sides).filter { it != before.first() }.random()) }
        before.toList()
    }
    val shown by remember(id) { derivedStateOf { numbers[(progress() * NUMBER_CHANGES).toInt()] } }
    Text(
        text = "$shown",
        color = Accent,
        fontSize = 56.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        style = NumberStyle,
        modifier = modifier,
    )
}

@Composable
private fun SpinningDie(die: Die, id: Int, result: Int, landed: Boolean, progress: () -> Float, modifier: Modifier) {
    val pips = die === D6
    val sides = remember(id) { die.facing(result) }
    // A roll starts from what the last one landed on, and the first one from any number, which gives nothing away.
    var lastSides by remember { mutableStateOf(die.facing(die.numbers.random())) }
    LaunchedEffect(id, landed) { if (landed) lastSides = sides }

    val measurer = rememberTextMeasurer()
    // As big as fits on a side. In dp, as the die doesn't grow with the phone's text size either.
    val fontSize = with(LocalDensity.current) { (die.radius * die.sides.first().space * 1.22f).coerceAtMost(38.dp).toSp() }
    val style = NumberStyle.copy(fontSize = fontSize, fontWeight = FontWeight.Bold, color = OnAccent)
    val texts = remember(style) { if (pips) emptyList() else die.numbers.map { measurer.measure("$it", style) } }

    Canvas(modifier.size(DieSize)) {
        // Four turns over and two around, which end with the front straight ahead. A cube then only shows that side, so
        // nobody reads the one on top instead. The die is turned to its new result after half a turn over, at full speed.
        drawDie(
            die = if (progress() >= 1 / 8f) sides else lastSides,
            numbers = die.numbers,
            texts = texts,
            radius = die.radius.toPx(),
            over = radians(4 * 360 * progress()),
            around = radians(2 * 360 * progress()),
        )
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
