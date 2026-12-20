package com.arcavios.chalice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arcavios.chalice.GameState
import kotlinx.coroutines.delay

private val MinutesStyle
    @Composable get() = NumberStyle.copy(color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)

/** One countdown for the whole table. It keeps running when this dialog closes, and when the app does. */
@Composable
fun TimerDialog(state: GameState, onDismiss: () -> Unit) {
    val running = state.timerEndsAt != null
    val started = running || state.timerPausedAt != null

    BrandDialog(onDismiss = onDismiss) {
        val keyboard = LocalSoftwareKeyboardController.current
        BrandSurface {
            Column(
                Modifier
                    // Scrolls the minutes into view above the keyboard, which leaves little room in landscape.
                    .verticalScroll(rememberScrollState())
                    .padding(if (isLandscape()) 20.dp else 24.dp),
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
                    MinutesTile(state.timerMinutes, state::changeTimerMinutes, state::enterTimerMinutes, Modifier.fillMaxWidth().height(96.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (started) {
                        Chip("Reset", Modifier.weight(1f), onClick = state::resetTimer)
                    }
                    Button(
                        onClick = {
                            // The minutes may still be being typed.
                            keyboard?.hide()
                            if (running) state.pauseTimer() else state.startTimer()
                        },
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

/**
 * Tap the right side to add a minute and the left side to remove one, or hold to keep going. Tapping the number in the
 * middle opens the keyboard to type it.
 */
@Composable
private fun MinutesTile(minutes: Int, onChange: (Int) -> Unit, onEnter: (Int) -> Unit, modifier: Modifier = Modifier) {
    var typing by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val stopTyping = {
        // Only works while the field is still there.
        if (typing) keyboard?.hide()
        typing = false
    }
    val step = { amount: Int ->
        stopTyping()
        onChange(amount)
    }

    Box(
        modifier
            .clip(TileShape)
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, Hairline, TileShape),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxSize()) {
            StepZone("Remove one minute", -1, step, Modifier.weight(1f))
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "Type the minutes",
                        onClick = { typing = true },
                    ),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (typing) {
                    MinutesField(minutes, onEnter, onDone = stopTyping)
                } else {
                    Text(minutes.toString(), style = MinutesStyle)
                }
                Text(if (minutes == 1) "MINUTE" else "MINUTES", color = TextSecondary, style = LabelStyle)
            }
            StepZone("Add one minute", 1, step, Modifier.weight(1f))
        }
        Glyph("−", Modifier.align(Alignment.CenterStart).padding(start = 16.dp))
        Glyph("+", Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
    }
}

/** Opens the keyboard with [minutes] selected, so that typing replaces it. */
@Composable
private fun MinutesField(minutes: Int, onEnter: (Int) -> Unit, onDone: () -> Unit) {
    // What it goes back to if the field is left blank.
    val before = remember { minutes }
    var value by remember { mutableStateOf(minutes.toString().let { TextFieldValue(it, TextRange(0, it.length)) }) }
    var focused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    BasicTextField(
        value = value,
        // Saved while typing, so that starting the timer or closing the dialog uses it.
        onValueChange = { new ->
            if (new.text.length <= 3 && new.text.all { it in '0'..'9' }) {
                if (new.text != value.text) onEnter(new.text.toIntOrNull() ?: before)
                value = new
            }
        },
        singleLine = true,
        textStyle = MinutesStyle,
        cursorBrush = SolidColor(Accent),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .semantics { contentDescription = "Minutes" }
            .onFocusChanged {
                if (focused && !it.isFocused) onDone()
                focused = it.isFocused
            },
    )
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
