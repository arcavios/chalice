package com.arcavios.chalice.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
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
import com.arcavios.chalice.resources.Res
import com.arcavios.chalice.resources.ic_pause
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

private val PrimaryButtonHeight = 46.dp

/** What the dialog to add time starts at. */
private const val DEFAULT_ADDED_MINUTES = 5

private val MinutesStyle
    @Composable get() = NumberStyle.copy(color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)

/**
 * One countdown for the whole table. It keeps running when this dialog closes, and when the app does. [onStart] is
 * called once it has been started.
 */
@Composable
fun TimerDialog(state: GameState, onStart: () -> Unit, onDismiss: () -> Unit) {
    val started = state.timerEndsAt != null || state.timerPausedAt != null

    TitledDialog("Timer", onDismiss) {
        val keyboard = LocalSoftwareKeyboardController.current
        // Both are as tall as each other, so the dialog keeps its size when the timer starts.
        if (started) {
            Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) { TimeLeft(state) }
        } else {
            MinutesTile(state.timerMinutes, state::changeTimerMinutes, state::enterTimerMinutes, Modifier.fillMaxWidth().height(96.dp))
        }

        if (started) {
            TimerButtons(state, Modifier.fillMaxWidth().height(PrimaryButtonHeight))
        } else {
            PrimaryButton("Start", Modifier.fillMaxWidth()) {
                // The minutes may still be being typed.
                keyboard?.hide()
                state.startTimer()
                onStart()
            }
        }
    }
}

/** Resets, pauses or resumes, and adds time to a timer that has been started. */
@Composable
private fun TimerButtons(state: GameState, modifier: Modifier = Modifier) {
    // Kept here, so that it is gone with the timer once the time is up.
    var adding by remember { mutableStateOf(false) }
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ResetButton(state::resetTimer)
        if (state.timerEndsAt != null) {
            TimerButton(painterResource(Res.drawable.ic_pause), "Pause", PauseYellow, state::pauseTimer)
        } else {
            TimerButton(rememberVectorPainter(Icons.Rounded.PlayArrow), "Resume", PauseYellow, state::startTimer)
        }
        TimerButton(rememberVectorPainter(Icons.Rounded.Add), "Add time", Gain) { adding = true }
    }
    if (adding) {
        AddTimeDialog(onAdd = state::addTimerMinutes, onDismiss = { adding = false })
    }
}

/** The small grey button that resets the timer or the mana. */
@Composable
internal fun ResetButton(onClick: () -> Unit) =
    TimerButton(rememberVectorPainter(Icons.Rounded.Refresh), "Reset", ResetGrey, onClick)

@Composable
private fun TimerButton(icon: Painter, description: String, color: Color, onClick: () -> Unit) {
    RoundButton(onClick, size = 40.dp, color = color) {
        Icon(icon, contentDescription = description, tint = OnAccent, modifier = Modifier.size(24.dp))
    }
}

/** Asks how many minutes to add to the timer, which carries on in the meantime. */
@Composable
private fun AddTimeDialog(onAdd: (minutes: Int) -> Unit, onDismiss: () -> Unit) {
    var minutes by remember { mutableIntStateOf(DEFAULT_ADDED_MINUTES) }
    val enter = { new: Int -> minutes = new.coerceIn(GameState.MIN_TIMER_MINUTES, GameState.MAX_TIMER_MINUTES) }

    TitledDialog("Add Time", onDismiss) {
        val keyboard = LocalSoftwareKeyboardController.current
        MinutesTile(minutes, onChange = { enter(minutes + it) }, onEnter = enter, Modifier.fillMaxWidth().height(96.dp))
        PrimaryButton("Add", Modifier.fillMaxWidth()) {
            // The minutes may still be being typed.
            keyboard?.hide()
            onAdd(minutes)
            onDismiss()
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

    StepTile(
        label = "minute",
        onChange = step,
        modifier = modifier,
        between = {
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
        },
    )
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

/**
 * The time left on a running or paused timer as it reads on screen, such as "48:00", or null if there is none. It changes
 * on each whole second.
 */
@Composable
fun rememberTimeLeft(state: GameState): String? {
    var remaining by remember { mutableStateOf(state.timerRemaining()) }
    LaunchedEffect(state.timerEndsAt, state.timerPausedAt) {
        while (true) {
            remaining = state.timerRemaining()
            val left = remaining ?: break
            if (state.timerEndsAt == null || left == 0L) break
            // Until the next whole second, when the text changes.
            delay((left - 1) % 1000 + 1)
        }
    }
    return remaining?.let(::formatTimeLeft)
}

/** Rounded up, so a timer starts at the full time and only reads 0:00 once the time is up. */
internal fun formatTimeLeft(millis: Long): String = formatDuration(millis + 999)

@Composable
private fun TimeLeft(state: GameState) {
    Text(
        text = rememberTimeLeft(state) ?: formatDuration(0),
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
            PrimaryButton("OK", Modifier.fillMaxWidth(), onDismiss)
        }
    }
}

@Composable
private fun PrimaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.height(PrimaryButtonHeight)) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}
