package com.arcavios.chalice.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.arcavios.chalice.GameState
import com.arcavios.chalice.Orientation
import com.arcavios.chalice.resources.Res
import com.arcavios.chalice.resources.ic_mark
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

private val Gap = 6.dp

/** The player picker goes past at least this many players, in whole laps, before the one it lands on. */
private const val PICK_MIN_STEPS = 14

/** How long the player picker stays on the first player it passes, and on the last one before it lands. */
private const val PICK_FIRST_GAP_MS = 90f
private const val PICK_LAST_GAP_MS = 380f
private const val PICK_SHOWN_MS = 3500L

/** When the counters peek out of the panels, how long they take to slide in or out, and how long they stay. */
private const val PEEK_START_MS = 400L
private const val PEEK_SLIDE_MS = 350
private const val PEEK_SHOWN_MS = 700L

@Composable
fun ChaliceApp(state: GameState, version: String) {
    // The menu doubles as the game setup screen, so it opens whenever the app starts.
    var showMenu by rememberSaveable { mutableStateOf(true) }
    var showHistory by remember { mutableStateOf(false) }
    var showMana by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    var showPlayerList by remember { mutableStateOf(false) }
    var highlighted by remember { mutableStateOf<Int?>(null) }
    var cycling by remember { mutableStateOf(false) }
    var pickJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.timerEndsAt) {
        while (state.timerEndsAt != null) {
            state.checkTimer()
            // Checks every second instead of waiting for the end, as a wait stands still while the device sleeps.
            delay((state.timerRemaining() ?: break).coerceIn(1, 1000))
        }
    }

    // Once after the app opens, the counters peek out of every panel, to show that they can be pulled down. It waits until
    // the life totals are in view, and ends early if something covers them.
    val peek = remember { Animatable(0f) }
    val dialogOpen = showMenu || showHistory || showMana || showTimer || showPlayerList || state.timerExpiredAt != null
    val lifeInView = !dialogOpen && highlighted == null
    LaunchedEffect(lifeInView) {
        peek.snapTo(0f)
        if (!lifeInView || state.countersPeeked) return@LaunchedEffect
        delay(PEEK_START_MS)
        state.countersPeeked = true
        if (!state.animations) return@LaunchedEffect
        peek.animateTo(1f, tween(PEEK_SLIDE_MS))
        delay(PEEK_SHOWN_MS)
        peek.animateTo(0f, tween(PEEK_SLIDE_MS))
    }

    // Leaving the menu in any way but a new game carries on with the one from before the app was closed.
    LaunchedEffect(showMenu) { if (!showMenu) state.continueGame() }

    // The timer can also run out behind a locked screen or another app, with the warning left waiting.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { state.dropOldTimerWarning() }

    fun clearHighlight() {
        pickJob?.cancel()
        highlighted = null
        cycling = false
    }

    // Spin the highlight around the table, slowing down until it lands on a random player. Without animations, it is on
    // that player at once.
    fun pickRandomPlayer() {
        clearHighlight()
        pickJob = scope.launch {
            val seats = seatsAroundTable(state.playerCount)
            val laps = (PICK_MIN_STEPS + seats.size - 1) / seats.size
            val steps = laps * seats.size + Random.nextInt(seats.size)
            if (state.animations) {
                cycling = true
                for (step in 0 until steps) {
                    highlighted = seats[step % seats.size]
                    // Barely slows down at first, and most of all at the end.
                    val progress = step / (steps - 1f)
                    delay((PICK_FIRST_GAP_MS + (PICK_LAST_GAP_MS - PICK_FIRST_GAP_MS) * progress * progress).toLong())
                }
            }
            highlighted = seats[steps % seats.size]
            cycling = false
            delay(PICK_SHOWN_MS)
            highlighted = null
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Background)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(Gap)
    ) {
        PlayerGrid(state.playerCount, state.orientation) { index, rotation, modifier ->
            PlayerPanel(
                state = state,
                seat = index,
                rotation = rotation,
                highlight = when {
                    highlighted == null -> Highlight.None
                    highlighted != index -> Highlight.Other
                    cycling -> Highlight.Cycling
                    else -> Highlight.Picked
                },
                peek = { peek.value },
                onOpenPlayerList = { showPlayerList = true },
                modifier = modifier,
            )
        }

        Medallion(
            state,
            onClick = { showMenu = true },
            onOpenTimer = { showTimer = true },
            modifier = Modifier.align(Alignment.Center),
        )
    }

    if (showMenu) {
        GameMenuDialog(
            state = state,
            version = version,
            onNewGame = { count, life ->
                state.newGame(count, life)
                showMenu = false
                clearHighlight()
            },
            onPickPlayer = {
                showMenu = false
                pickRandomPlayer()
            },
            // The menu stays open behind these, so closing them goes back to it, as with the dice and coin.
            onShowPlayerList = { showPlayerList = true },
            onShowHistory = { showHistory = true },
            onShowMana = { showMana = true },
            onShowTimer = { showTimer = true },
            onDismiss = { showMenu = false },
        )
    }

    if (showHistory) {
        HistoryDialog(state = state, onDismiss = { showHistory = false })
    }

    if (showMana) {
        ManaDialog(state = state, onDismiss = { showMana = false })
    }

    if (showTimer) {
        TimerDialog(
            state = state,
            // Goes to the life totals, where the medallion shows the time left.
            onStart = {
                showTimer = false
                showMenu = false
            },
            onDismiss = { showTimer = false },
        )
    }

    if (showPlayerList) {
        PlayerListDialog(state = state, onDismiss = { showPlayerList = false })
    }

    // Last, so that it opens on top of anything else.
    state.timerExpiredAt?.let { expiredAt ->
        TimerExpiredDialog(expiredAt = expiredAt, onDismiss = state::dismissTimerWarning)
    }
}

/** How many players sit on the left with more than two, from the top down. The rest sit on the right, also from the top. */
private fun leftCount(count: Int) = (count + 1) / 2

/** The seats in the order they are around the table, so down the left side and back up the right. */
internal fun seatsAroundTable(count: Int): List<Int> =
    if (count == 2) listOf(0, 1) else (0 until leftCount(count)) + (leftCount(count) until count).reversed()

/**
 * Two players sit either across from each other (portrait: player 1 at the bottom, and player 2
 * on top, upside down) or next to each other (landscape: the app turns to landscape and the panels
 * sit upright, player 1 on the left). With more, the phone lies between two rows of players, so
 * panels on the left face left and panels on the right face right.
 */
@Composable
private fun PlayerGrid(
    count: Int,
    orientation: Orientation,
    panel: @Composable (index: Int, rotation: Int, modifier: Modifier) -> Unit,
) {
    if (count == 2) {
        when (orientation) {
            Orientation.Portrait -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Gap)) {
                panel(1, 180, Modifier.weight(1f).fillMaxWidth())
                panel(0, 0, Modifier.weight(1f).fillMaxWidth())
            }
            Orientation.Landscape -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                panel(0, 0, Modifier.weight(1f).fillMaxHeight())
                panel(1, 0, Modifier.weight(1f).fillMaxHeight())
            }
        }
        return
    }

    val leftCount = leftCount(count)
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Gap)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Gap)) {
            for (i in 0 until leftCount) panel(i, 90, Modifier.weight(1f).fillMaxWidth())
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Gap)) {
            for (i in leftCount until count) panel(i, 270, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

/**
 * The menu button between the players: the app's mark (a matte chalice) or, while there is a timer, the time left on it.
 * Either sits in a disc of the app's background, which blends into the gaps between the panels. A paused timer is dimmed,
 * as in the timer's dialog. Holding the time opens the timer's dialog.
 */
@Composable
private fun Medallion(state: GameState, onClick: () -> Unit, onOpenTimer: () -> Unit, modifier: Modifier = Modifier) {
    val timeLeft = rememberTimeLeft(state)
    Box(
        modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Background)
            .combinedClickable(
                onLongClickLabel = if (timeLeft != null) "Open timer" else null,
                onLongClick = if (timeLeft != null) onOpenTimer else null,
                onClick = onClick,
            )
            // One button, read out as the menu with the time left, so the time isn't also a text of its own.
            .clearAndSetSemantics {
                contentDescription = "Game menu"
                if (timeLeft != null) stateDescription = timeLeft
            },
        contentAlignment = Alignment.Center,
    ) {
        if (timeLeft == null) {
            Image(painterResource(Res.drawable.ic_mark), contentDescription = null, modifier = Modifier.fillMaxSize())
        } else {
            Text(
                timeLeft,
                color = if (state.timerEndsAt == null) TextSecondary else Accent,
                // Smaller once there are hours, such as 1:59:59, to stay inside the disc.
                fontSize = if (timeLeft.length > 5) 12.sp else 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                style = NumberStyle,
            )
        }
    }
}
