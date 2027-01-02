package com.arcavios.chalice.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.arcavios.chalice.Counter
import com.arcavios.chalice.GameState
import com.arcavios.chalice.Marker
import com.arcavios.chalice.TapOrientation
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Whether the player picker is on nobody, on another player, passing this player, or has landed on them. */
enum class Highlight { None, Other, Cycling, Picked }

/** Holding steps after this long, then again after each gap. Every gap is shorter than the last, down to a limit. */
private const val HOLD_START_MS = 400L
private const val HOLD_FIRST_GAP_MS = 300f
private const val HOLD_GAP_FACTOR = 0.85f
private const val HOLD_SHORTEST_GAP_MS = 60f

private val PanelShape = RoundedCornerShape(22.dp)

/** What a panel is showing: the life total, the counters sheet, the colors, or a picker to pass a [Marker] on. */
private sealed interface PanelMode {
    data object Life : PanelMode
    data object Counters : PanelMode
    data object Colors : PanelMode
    data class Pass(val marker: Marker) : PanelMode
}

/**
 * One player's area, modelled on Carbon: tap above the life total to gain 1 and below it to lose 1,
 * or hold to keep going. Swipe down (or tap the name) to open this player's counters.
 *
 * [rotation] turns the whole panel (0, 90, 180 or 270 degrees) so it faces the player's seat. [peek] is how far the
 * counters peek out at the top, from 0 to 1.
 */
@Composable
fun PlayerPanel(
    state: GameState,
    seat: Int,
    rotation: Int,
    highlight: Highlight,
    peek: () -> Float,
    onOpenPlayerList: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val player = state.players[seat]
    // Only fades once the player picker is done. While it goes around, the outline jumps from player to player, as a fade
    // would leave two of them with one.
    val outlined = highlight == Highlight.Cycling || highlight == Highlight.Picked
    val outlineAlpha = animateFloatAsState(
        targetValue = if (outlined) 1f else 0f,
        animationSpec = if (state.animations && highlight == Highlight.None) tween(350) else snap(),
        label = "highlightOutline",
    )
    val fading by remember { derivedStateOf { outlineAlpha.value > 0f } }
    val currentPeek by rememberUpdatedState(peek)
    val peeking by remember { derivedStateOf { currentPeek() > 0f } }

    var mode by remember(state.gameId) { mutableStateOf<PanelMode>(PanelMode.Life) }

    // Running total of recent life changes ("-3"), hidden shortly after the last one.
    var delta by remember(state.gameId) { mutableIntStateOf(0) }
    var deltaVisible by remember(state.gameId) { mutableStateOf(false) }
    var deltaChanges by remember(state.gameId) { mutableIntStateOf(0) }
    LaunchedEffect(state.gameId, deltaChanges) {
        if (deltaChanges > 0) {
            delay(GameState.RECENT_CHANGE_MS)
            deltaVisible = false
        }
    }
    val showDelta = { amount: Int ->
        if (amount != 0) {
            if (!deltaVisible) delta = 0
            delta += amount
            deltaVisible = true
            deltaChanges++
        }
    }
    val changeLife = { amount: Int ->
        state.changeLife(seat, amount)
        showDelta(amount)
    }

    Box(
        modifier
            .rotateLayout(rotation)
            .clip(PanelShape)
            .background(playerColor(player.colorIndex))
            // The outline alone says nothing to a screen reader.
            .semantics { if (highlight == Highlight.Picked) stateDescription = "Picked" }
    ) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                if (targetState != PanelMode.Life) {
                    (slideInVertically { -it } + fadeIn()) togetherWith fadeOut()
                } else {
                    fadeIn() togetherWith (slideOutVertically { -it } + fadeOut())
                }
            },
            label = "sheet",
            modifier = Modifier.fillMaxSize(),
        ) { current ->
            when (current) {
                PanelMode.Counters -> CountersSheet(
                    state = state,
                    seat = seat,
                    onLifeChanged = showDelta,
                    onOpenPlayerList = onOpenPlayerList,
                    onPickColor = { mode = PanelMode.Colors },
                    onClose = { mode = PanelMode.Life },
                )
                PanelMode.Colors -> ColorSheet(
                    selected = player.colorIndex,
                    onPick = {
                        state.changeColor(seat, it)
                        mode = PanelMode.Life
                    },
                    onClose = { mode = PanelMode.Life },
                )
                is PanelMode.Pass -> PassMarkerSheet(
                    state = state,
                    seat = seat,
                    marker = current.marker,
                    onClose = { mode = PanelMode.Life },
                )
                PanelMode.Life -> LifeView(
                    state = state,
                    seat = seat,
                    delta = delta,
                    showDelta = deltaVisible && delta != 0,
                    onLifeChange = changeLife,
                    onOpenCounters = { mode = PanelMode.Counters },
                    onPassMarker = { mode = PanelMode.Pass(it) },
                )
            }
        }
        if (peeking && mode == PanelMode.Life) CountersPeek(peek)
        // The alpha is only read while drawing, so the panel isn't composed again for every frame.
        if (outlined || (highlight == Highlight.None && fading)) {
            Box(
                Modifier
                    .matchParentSize()
                    .testTag("outline")
                    .graphicsLayer { alpha = if (outlined) 1f else outlineAlpha.value }
                    .border(3.dp, Accent, PanelShape)
            )
        }
    }
}

/**
 * The bottom of the counters sheet, peeking out at the top of the panel. It is only there to be seen: taps and swipes go
 * through to the life total behind it.
 */
@Composable
private fun CountersPeek(peek: () -> Float) {
    Column(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.33f)
            .graphicsLayer { translationY = -size.height * (1f - peek()) }
            .background(Color.Black.copy(alpha = 0.45f))
            .clearAndSetSemantics { testTag = "peek" }
            .padding(bottom = 4.dp),
        // At the bottom, clear of the medallion, which can reach into the middle of a panel's top edge.
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("COUNTERS", color = Color.White, style = LabelStyle, maxLines = 1)
        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun LifeView(
    state: GameState,
    seat: Int,
    delta: Int,
    showDelta: Boolean,
    onLifeChange: (Int) -> Unit,
    onOpenCounters: () -> Unit,
    onPassMarker: (Marker) -> Unit,
) {
    val player = state.players[seat]
    // In a landscape two-player game, player 2's left edge meets player 1's on the centre line under the medallion,
    // so their badges swap to the right edge to stay on the outside.
    val badgesAtEnd = state.landscape && seat == 1
    val currentOnOpenCounters by rememberUpdatedState(onOpenCounters)
    val deltaAlpha by animateFloatAsState(
        targetValue = if (showDelta) 1f else 0f,
        animationSpec = tween(if (showDelta) 80 else 400),
        label = "deltaAlpha",
    )

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            // Pull down on a player to reach their counters.
            .pointerInput(Unit) {
                val threshold = 40.dp.toPx()
                var dragged = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        dragged += amount
                    },
                    onDragEnd = { if (dragged > threshold) currentOnOpenCounters() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val digitHeight = minOf(maxHeight * 0.38f, maxWidth * 0.3f)
        val lifeSize = with(LocalDensity.current) { digitHeight.toSp() }
        val glyphOffset = digitHeight * 0.64f + 16.dp

        // Portrait taps gain life on the top half and lose it on the bottom; landscape taps lose it
        // on the left half and gain it on the right.
        val sideTaps = state.tapOrientation == TapOrientation.Landscape
        val gain = @Composable { modifier: Modifier ->
            TapZone(onStep = { onLifeChange(1) }, modifier = modifier)
        }
        val lose = @Composable { modifier: Modifier ->
            TapZone(onStep = { onLifeChange(-1) }, modifier = modifier)
        }
        if (sideTaps) {
            Row(Modifier.fillMaxSize()) {
                lose(Modifier.weight(1f).fillMaxHeight())
                gain(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                gain(Modifier.weight(1f).fillMaxWidth())
                lose(Modifier.weight(1f).fillMaxWidth())
            }
        }

        if (!sideTaps) {
            // The life change pill takes the place of the "+" hint while it shows.
            Glyph("+", Modifier.offset(y = -glyphOffset).alpha(1f - deltaAlpha))
            Glyph("−", Modifier.offset(y = glyphOffset))
        }

        // With side taps the hints sit either side of the total and move out as it widens.
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (sideTaps) {
                Glyph("−")
                Spacer(Modifier.width(16.dp))
            }
            // Gains roll up into place, losses roll down.
            AnimatedContent(
                targetState = player.life,
                transitionSpec = {
                    val up = targetState > initialState
                    (slideInVertically(tween(160)) { if (up) it / 3 else -it / 3 } + fadeIn(tween(160))) togetherWith
                        (slideOutVertically(tween(160)) { if (up) -it / 3 else it / 3 } + fadeOut(tween(120))) using
                        SizeTransform(clip = false)
                },
                label = "life",
            ) { life ->
                Text(
                    text = formatNumber(life),
                    color = Color.White,
                    fontSize = lifeSize,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.02).em,
                    style = NumberStyle,
                )
            }
            if (sideTaps) {
                Spacer(Modifier.width(16.dp))
                Glyph("+")
            }
        }

        // Above the total, but below the medallion, which can reach into the middle of a panel's top edge.
        Text(
            text = formatChange(delta),
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            style = NumberStyle,
            modifier = Modifier
                .offset(y = -minOf(glyphOffset, maxHeight / 2 - 48.dp))
                .alpha(deltaAlpha)
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.25f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
        )

        CounterBadges(
            state = state,
            seat = seat,
            onPassMarker = onPassMarker,
            alignEnd = badgesAtEnd,
            modifier = if (badgesAtEnd) {
                Modifier.align(Alignment.CenterEnd).padding(end = 12.dp)
            } else {
                Modifier.align(Alignment.CenterStart).padding(start = 12.dp)
            },
        )

        // A panel's own bottom edge always faces the edge of the screen, well clear of the
        // centre medallion, whatever the rotation.
        Text(
            text = player.name.uppercase(),
            color = Color.White.copy(alpha = 0.9f),
            style = LabelStyle.copy(fontSize = 12.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .widthIn(max = maxWidth * 0.36f)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onOpenCounters)
                .background(Color.Black.copy(alpha = 0.16f))
                // Shows that it is a button.
                .border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

/**
 * Small badges beside the life total for every counter that is in use. Tapping the monarch or
 * initiative badge offers to pass it to another player. [alignEnd] lines them up on their right
 * edge, for badges that sit at the end of the panel.
 */
@Composable
private fun CounterBadges(
    state: GameState,
    seat: Int,
    onPassMarker: (Marker) -> Unit,
    alignEnd: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val player = state.players[seat]
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Marker.entries.forEach { marker ->
            if (state.holder(marker) == seat) {
                Badge(marker.label.uppercase(), accent = true, onClick = { onPassMarker(marker) })
            }
        }
        if (player.citysBlessing) Badge("BLESSING", accent = true)
        Counter.entries.forEach { counter ->
            val value = player.counter(counter)
            if (value > 0) Badge("${counter.short.uppercase()}  $value")
        }
        player.commanderDamage.entries.sortedBy { it.key }.forEach { (source, value) ->
            if (value > 0 && source < state.playerCount) {
                Badge("CMDR  $value", dot = playerColor(state.players[source].colorIndex))
            }
        }
    }
}

@Composable
private fun Badge(text: String, dot: Color? = null, accent: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .background(if (accent) Accent else Color.Black.copy(alpha = 0.24f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot != null) {
            PlayerDot(dot, 9.dp)
        }
        Text(
            text = text,
            color = if (accent) OnAccent else Color.White,
            style = LabelStyle.copy(fontSize = 10.sp, letterSpacing = 1.2.sp, fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
internal fun Glyph(symbol: String, modifier: Modifier = Modifier) {
    Text(
        text = symbol,
        color = Color.White.copy(alpha = 0.32f),
        fontSize = 24.sp,
        fontWeight = FontWeight.Normal,
        style = NumberStyle,
        modifier = modifier,
    )
}

/** Tap for one step, or hold to keep stepping: slowly at first, then faster up to a limit. */
@Composable
internal fun TapZone(onStep: () -> Unit, modifier: Modifier = Modifier) {
    val currentOnStep by rememberUpdatedState(onStep)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val flash = remember { Animatable(0f) }

    Box(
        modifier
            .drawBehind { drawRect(Color.White.copy(alpha = flash.value)) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    scope.launch { flash.snapTo(0.08f) }
                    var holding: Job? = null
                    try {
                        val up = withTimeout(HOLD_START_MS) { waitForUpOrCancellation() }
                        if (up != null) {
                            up.consume()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnStep()
                        }
                    } catch (_: PointerEventTimeoutCancellationException) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        holding = scope.launch {
                            var gap = HOLD_FIRST_GAP_MS
                            while (true) {
                                currentOnStep()
                                delay(gap.toLong())
                                gap = (gap * HOLD_GAP_FACTOR).coerceAtLeast(HOLD_SHORTEST_GAP_MS)
                            }
                        }
                        // Consumed, so that a finger drifting while it holds doesn't also swipe the counters open.
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.id == down.id && it.pressed })
                    } finally {
                        holding?.cancel()
                        scope.launch { flash.animateTo(0f, tween(320)) }
                    }
                }
            }
    )
}

/**
 * Rotates content by a multiple of 90 degrees. Unlike [Modifier.rotate], a quarter turn also swaps
 * the width and height the content is laid out with, so a tall slot gets wide, sideways content.
 */
fun Modifier.rotateLayout(degrees: Int): Modifier {
    if (degrees % 180 == 0) return rotate(degrees.toFloat())
    return this
        .layout { measurable, constraints ->
            val placeable = measurable.measure(
                Constraints(
                    minWidth = constraints.minHeight,
                    maxWidth = constraints.maxHeight,
                    minHeight = constraints.minWidth,
                    maxHeight = constraints.maxWidth,
                )
            )
            layout(placeable.height, placeable.width) {
                placeable.place(
                    x = -(placeable.width - placeable.height) / 2,
                    y = -(placeable.height - placeable.width) / 2,
                )
            }
        }
        .rotate(degrees.toFloat())
}
