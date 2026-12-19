package io.github.aviouslyy.lifetracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aviouslyy.lifetracker.GameState
import kotlinx.coroutines.delay

/** One countdown for the whole table. It keeps running when this dialog closes, and when the app does. */
@Composable
fun TimerDialog(state: GameState, onDismiss: () -> Unit) {
    val running = state.timerEndsAt != null
    val started = running || state.timerPausedAt != null

    BrandDialog(onDismiss = onDismiss) {
        BrandSurface {
            Column(
                Modifier.padding(if (isLandscape()) 20.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        Text("TIMER", color = TextSecondary, style = LabelStyle)
                    }
                    RoundIconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close timer", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                HorizontalDivider(color = Hairline)

                // Both are as tall as each other, so the dialog keeps its size when the timer starts.
                if (started) {
                    Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) { TimeLeft(state) }
                } else {
                    MinutesTile(state.timerMinutes, state::changeTimerMinutes, Modifier.fillMaxWidth().height(96.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (started) {
                        Chip("Reset", Modifier.weight(1f), onClick = state::resetTimer)
                    }
                    Button(
                        onClick = { if (running) state.pauseTimer() else state.startTimer() },
                        modifier = Modifier.weight(1f).height(46.dp),
                    ) {
                        Text(
                            when {
                                running -> "Pause"
                                started -> "Resume"
                                else -> "Start"
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

/** Works like the mana counters: tap the right half to add a minute and the left half to remove one, or hold for 10. */
@Composable
private fun MinutesTile(minutes: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(TileShape)
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, Hairline, TileShape),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxSize()) {
            StepZone("Remove one minute", -1, onChange, Modifier.weight(1f))
            StepZone("Add one minute", 1, onChange, Modifier.weight(1f))
        }
        Glyph("−", Modifier.align(Alignment.CenterStart).padding(start = 16.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(minutes.toString(), color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.SemiBold, style = NumberStyle)
            Text(if (minutes == 1) "MINUTE" else "MINUTES", color = TextSecondary, style = LabelStyle)
        }
        Glyph("+", Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
    }
}

@Composable
private fun TimeLeft(state: GameState) {
    var remaining by remember { mutableStateOf(state.timerRemaining() ?: 0) }
    LaunchedEffect(state.timerEndsAt, state.timerPausedAt) {
        while (true) {
            remaining = state.timerRemaining() ?: 0
            if (state.timerEndsAt == null || remaining == 0L) break
            // Until the next whole second, when the text changes.
            delay((remaining - 1) % 1000 + 1)
        }
    }
    Text(
        // Rounded up, so it starts at the full time and only reads 0:00 once the time is up.
        text = formatDuration(remaining + 999),
        color = if (state.timerEndsAt == null) TextSecondary else Accent,
        fontSize = 56.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        style = NumberStyle,
    )
}

/** Warns that the time is up. Only its button closes it, so a stray tap on a life total can't. */
@Composable
fun TimerExpiredDialog(expiredAt: Long, onDismiss: () -> Unit) {
    BrandDialog(onDismiss = {}) {
        BrandSurface {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text("TIMER", color = TextSecondary, style = LabelStyle)
                Text(
                    "Timer expired at: ${formatTimeOfDay(expiredAt)}",
                    color = Accent,
                    fontSize = 24.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(46.dp)) {
                    Text("OK", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
