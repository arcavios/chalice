package com.arcavios.chalice.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.arcavios.chalice.GameState
import com.arcavios.chalice.Orientation
import com.arcavios.chalice.resources.Res
import com.arcavios.chalice.resources.ic_mark
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import kotlin.random.Random

private val Gap = 6.dp

/**
 * The whole app. [highlightsFade] is only off for tests that need more time to see a recent life change or a picked player.
 */
@Composable
fun ChaliceApp(state: GameState, version: String, highlightsFade: Boolean = true) {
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

    // The timer can also run out behind a locked screen or another app, with the warning left waiting.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { state.dropOldTimerWarning() }

    fun clearHighlight() {
        pickJob?.cancel()
        highlighted = null
        cycling = false
    }

    // Spin the highlight around the table, slowing down until it lands on a random player.
    fun pickRandomPlayer() {
        clearHighlight()
        pickJob = scope.launch {
            val count = state.playerCount
            val winner = Random.nextInt(count)
            val steps = count * maxOf(3, 12 / count) + winner
            cycling = true
            for (step in 0..steps) {
                highlighted = step % count
                delay(50L + step * 6L)
            }
            cycling = false
            if (highlightsFade) {
                delay(3500)
                highlighted = null
            }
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
                    highlighted != index -> Highlight.None
                    cycling -> Highlight.Cycling
                    else -> Highlight.Picked
                },
                highlightsFade = highlightsFade,
                onOpenPlayerList = { showPlayerList = true },
                modifier = modifier,
            )
        }

        // The brand medallion (a polished onyx stone set in a slate disc) doubles as the menu button.
        Image(
            painter = painterResource(Res.drawable.ic_mark),
            contentDescription = "Game menu",
            modifier = Modifier
                .align(Alignment.Center)
                .size(56.dp)
                .clip(CircleShape)
                .clickable { showMenu = true },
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
            // The menu stays open behind the list.
            onShowPlayerList = { showPlayerList = true },
            onShowHistory = {
                showMenu = false
                showHistory = true
            },
            onShowMana = {
                showMenu = false
                showMana = true
            },
            onShowTimer = {
                showMenu = false
                showTimer = true
            },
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
        TimerDialog(state = state, onDismiss = { showTimer = false })
    }

    if (showPlayerList) {
        PlayerListDialog(state = state, onDismiss = { showPlayerList = false })
    }

    // Last, so that it opens on top of anything else.
    state.timerExpiredAt?.let { expiredAt ->
        TimerExpiredDialog(expiredAt = expiredAt, onDismiss = state::dismissTimerWarning)
    }
}

/**
 * Two players sit either across from each other (portrait: the top panel is upside down) or
 * next to each other (landscape: the app turns to landscape and the panels sit upright, player 1
 * on the left). With more, the phone lies between
 * two rows of players, so panels on the left face left and panels on the right face right.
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
                panel(0, 180, Modifier.weight(1f).fillMaxWidth())
                panel(1, 0, Modifier.weight(1f).fillMaxWidth())
            }
            Orientation.Landscape -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                panel(0, 0, Modifier.weight(1f).fillMaxHeight())
                panel(1, 0, Modifier.weight(1f).fillMaxHeight())
            }
        }
        return
    }

    val leftCount = (count + 1) / 2
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Gap)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Gap)) {
            for (i in 0 until leftCount) panel(i, 90, Modifier.weight(1f).fillMaxWidth())
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Gap)) {
            for (i in leftCount until count) panel(i, 270, Modifier.weight(1f).fillMaxWidth())
        }
    }
}
