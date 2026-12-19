package io.github.aviouslyy.lifetracker.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.aviouslyy.lifetracker.GameState
import io.github.aviouslyy.lifetracker.HistoryEntry
import io.github.aviouslyy.lifetracker.Player
import io.github.aviouslyy.lifetracker.resources.Res
import io.github.aviouslyy.lifetracker.resources.ic_mark
import org.jetbrains.compose.resources.painterResource
import kotlin.random.Random

private val StartingLifeOptions = listOf(20, 30, 40)
private const val MAX_NAME_LENGTH = 20
private const val MIN_DIE_SIZE = 2
private const val MAX_DIE_SIZE = 1000
private const val DEFAULT_DIE_SIZE = 6
private val DialogShape = RoundedCornerShape(28.dp)

/**
 * A die or coin: what to call it, the button that repeats it, and how to get one result.
 * [asksSize] marks the dN die, whose repeat button goes back to the size picker.
 */
private class Randomizer(
    val title: String,
    val againLabel: String,
    val asksSize: Boolean = false,
    val draw: () -> String,
)

private fun die(sides: Int, asksSize: Boolean = false) =
    Randomizer("d$sides", "Roll Again", asksSize) { Random.nextInt(1, sides + 1).toString() }

private val Coin = Randomizer("Coin", "Flip Again") { if (Random.nextBoolean()) "heads" else "tails" }

/** [id] makes a repeated identical result (two 7s in a row) still animate. */
private data class RollResult(val id: Int, val text: String)

@Composable
fun GameMenuDialog(
    state: GameState,
    version: String,
    onNewGame: (playerCount: Int, startingLife: Int) -> Unit,
    onPickPlayer: () -> Unit,
    onShowHistory: () -> Unit,
    onShowTracker: () -> Unit,
    onShowTimer: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Settings only take effect on NEW GAME; dismissing the menu discards them.
    var pendingCount by remember { mutableIntStateOf(state.playerCount) }
    var pendingLife by remember { mutableIntStateOf(state.startingLife) }
    var randomizer by remember { mutableStateOf<Randomizer?>(null) }
    var roll by remember { mutableStateOf(RollResult(0, "")) }
    fun randomize(r: Randomizer) {
        randomizer = r
        roll = RollResult(roll.id + 1, r.draw())
    }
    var askDieSize by remember { mutableStateOf(false) }
    var lastDieSize by remember { mutableIntStateOf(DEFAULT_DIE_SIZE) }
    var showSettings by remember { mutableStateOf(false) }

    if (showSettings) {
        SettingsDialog(state = state, version = version, onDismiss = { showSettings = false })
    }

    if (askDieSize) {
        DieSizeDialog(
            initial = lastDieSize,
            onRoll = { sides ->
                lastDieSize = sides
                askDieSize = false
                randomize(die(sides, asksSize = true))
            },
            onDismiss = { askDieSize = false },
        )
    }

    randomizer?.let { r ->
        RollResultDialog(
            title = r.title,
            againLabel = r.againLabel,
            result = roll,
            onAgain = {
                if (r.asksSize) {
                    // Back to the size picker, filled in with this size, to roll it again or pick another.
                    randomizer = null
                    askDieSize = true
                } else {
                    randomize(r)
                }
            },
            onDismiss = { randomizer = null },
        )
    }

    // A landscape screen (side-by-side players) is short, so the menu splits into two columns.
    val landscape = isLandscape()
    val spacing = if (landscape) 16.dp else 20.dp

    val gameSetup = @Composable {
        Labeled("Players") {
            Segmented(
                options = (GameState.MIN_PLAYERS..GameState.MAX_PLAYERS).toList(),
                selected = pendingCount,
                onSelect = { pendingCount = it },
            )
        }
        Labeled("Starting life") {
            Segmented(
                options = StartingLifeOptions,
                selected = pendingLife,
                onSelect = { pendingLife = it },
            )
        }
    }

    val actions = @Composable {
        Labeled("Random") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("d6", Modifier.weight(1f)) { randomize(die(6)) }
                Chip("dN", Modifier.weight(1f)) { askDieSize = true }
                Chip("coin", Modifier.weight(1f)) { randomize(Coin) }
                Chip("player", Modifier.weight(1f), onClick = onPickPlayer)
            }
        }

        Labeled("Tracking") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("History", Modifier.weight(1f), onClick = onShowHistory)
                Chip("Mana", Modifier.weight(1f), onClick = onShowTracker)
                Chip("Timer", Modifier.weight(1f), onClick = onShowTimer)
            }
        }

        Button(onClick = { onNewGame(pendingCount, pendingLife) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("NEW GAME", style = LabelStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold))
        }
    }

    BrandDialog(onDismiss = onDismiss) {
        BrandSurface {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(if (landscape) 20.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Wordmark() }
                    RoundIconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    RoundIconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close menu", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                HorizontalDivider(color = Hairline)

                if (landscape) {
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing)) { gameSetup() }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing)) { actions() }
                    }
                } else {
                    gameSetup()
                    actions()
                }
            }
        }
    }
}

/**
 * The app's dialog. On a landscape screen it may grow wider than a portrait one, so the game menu can
 * lay out in two columns.
 *
 * It is the same dialog in both orientations, so turning the screen only resizes it. Swapping in a
 * different dialog would close and reopen it, and a reopened menu would cover any dialog it had
 * opened, such as settings.
 */
@Composable
internal fun BrandDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val maxWidth = if (isLandscape()) 640.dp else 560.dp
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // The dialog window fills the screen, so tapping the backdrop has to close it by hand.
            Spacer(
                Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            )
            Box(
                Modifier
                    .padding(24.dp)
                    .widthIn(max = maxWidth)
            ) { content() }
        }
    }
}

/** Asks how many sides the die has, then hands back that number to roll. */
@Composable
private fun DieSizeDialog(initial: Int, onRoll: (sides: Int) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial.toString()) }
    val sides = text.toIntOrNull()?.takeIf { it in MIN_DIE_SIZE..MAX_DIE_SIZE }
    val roll: () -> Unit = { sides?.let(onRoll) }

    BrandDialog(onDismiss = onDismiss) {
        BrandSurface {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text("DIE SIZE", color = TextSecondary, style = LabelStyle)
                OutlinedTextField(
                    value = text,
                    onValueChange = { new -> text = new.filter(Char::isDigit).take(4) },
                    label = { Text("Sides") },
                    supportingText = { Text("$MIN_DIE_SIZE–$MAX_DIE_SIZE") },
                    isError = text.isNotEmpty() && sides == null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { roll() }),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { roll() }, enabled = sides != null) {
                        Text("Roll", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** Shows a die roll or coin flip, with a button to do it again. */
@Composable
private fun RollResultDialog(
    title: String,
    againLabel: String,
    result: RollResult,
    onAgain: () -> Unit,
    onDismiss: () -> Unit,
) {
    BrandDialog(onDismiss = onDismiss) {
        BrandSurface {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text(title.uppercase(), color = TextSecondary, style = LabelStyle)
                Crossfade(targetState = result, label = "roll") { shown ->
                    Text(
                        text = shown.text,
                        color = Accent,
                        fontSize = 56.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        style = NumberStyle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onAgain) { Text(againLabel, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

/** The app's mark (a polished onyx stone set in a slate disc) and wordmark. */
@Composable
private fun Wordmark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(Res.drawable.ic_mark),
            contentDescription = null,
            modifier = Modifier.size(32.dp),
        )
        Spacer(Modifier.width(14.dp))
        // Grows to fill the space beside the mark, which a narrow phone has much less of.
        Text(
            "RESERVOIR",
            color = Accent,
            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 28.sp, stepSize = 0.5.sp),
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.1.em,
            maxLines = 1,
            modifier = Modifier.padding(end = 8.dp),
        )
    }
}

@Composable
fun EditPlayerDialog(
    player: Player,
    onSave: (name: String, colorIndex: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(player.name) }
    var colorIndex by remember { mutableIntStateOf(player.colorIndex) }
    val save = { onSave(name.trim().ifEmpty { player.name }, colorIndex) }
    // A landscape screen is wide but short, so the colors fit on one row.
    val landscape = isLandscape()
    val colorsPerRow = if (landscape) PlayerColors.size else 4

    BrandDialog(onDismiss = onDismiss) {
        BrandSurface {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(if (landscape) 20.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(if (landscape) 16.dp else 20.dp),
            ) {
                Text("PLAYER", color = TextSecondary, style = LabelStyle)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(MAX_NAME_LENGTH) },
                    label = { Text("Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Labeled("Color") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PlayerColors.indices.chunked(colorsPerRow).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEach { i ->
                                    ColorSwatch(
                                        option = PlayerColors[i],
                                        selected = i == colorIndex,
                                        onClick = { colorIndex = i },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = save) { Text("Save", fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(option: PlayerColor, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // A white ring sits just outside the selected color.
    Box(
        modifier
            .aspectRatio(1f)
            .clip(CircleShape)
            .then(if (selected) Modifier.border(2.dp, Accent, CircleShape) else Modifier)
            .clickable(onClick = onClick)
            .padding(5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(option.color)
                .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = "${option.name}, selected", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun HistoryDialog(state: GameState, onDismiss: () -> Unit) {
    BrandDialog(onDismiss = onDismiss) {
        BrandSurface {
            Column(Modifier.padding(vertical = 24.dp)) {
                Text(
                    "HISTORY",
                    color = TextSecondary,
                    style = LabelStyle,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                Spacer(Modifier.height(12.dp))
                if (state.history.isEmpty()) {
                    Text(
                        "Nothing has happened yet this game.",
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                } else {
                    // Shrinks to leave room for the Close button on a short landscape screen.
                    LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 460.dp)) {
                        items(state.history.asReversed()) { entry -> HistoryRow(state, entry) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End).padding(end = 16.dp),
                ) { Text("Close") }
            }
        }
    }
}

@Composable
private fun HistoryRow(state: GameState, entry: HistoryEntry) {
    val player = state.players[entry.seat]
    val amountColor = when {
        entry.kind != "life" -> Color.White
        entry.amount > 0 -> Gain
        else -> Loss
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = formatDuration(entry.time - state.startedAt),
            fontSize = 12.sp,
            color = TextSecondary,
            style = NumberStyle,
            modifier = Modifier.width(52.dp),
        )
        Box(
            Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(playerColor(player.colorIndex))
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(player.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(state.describe(entry.kind), fontSize = 12.sp, color = TextSecondary, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (entry.amount > 0) "+${entry.amount}" else "−${-entry.amount}",
                color = amountColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                style = NumberStyle,
            )
            Text(
                text = "→ ${entry.valueAfter}",
                fontSize = 12.sp,
                color = TextSecondary,
                style = NumberStyle,
            )
        }
    }
}

@Composable
internal fun BrandSurface(content: @Composable () -> Unit) {
    Surface(
        shape = DialogShape,
        color = DialogSurface,
        contentColor = Color.White,
        border = BorderStroke(1.dp, Hairline),
        content = content,
    )
}

@Composable
internal fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label.uppercase(), color = TextSecondary, style = LabelStyle)
        content()
    }
}

@Composable
internal fun <T> Segmented(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String = { it.toString() },
    textStyle: TextStyle = NumberStyle.copy(fontSize = 16.sp),
    enabled: Boolean = true,
    /** Draws an option in place of its [label], which then only names it for accessibility. */
    icon: (@Composable (option: T, color: Color) -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.38f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, Hairline, RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val color = if (isSelected) OnAccent else Color.White
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) Accent else Color.Transparent)
                    .clickable(enabled = enabled) { onSelect(option) }
                    .then(if (icon != null) Modifier.semantics { contentDescription = label(option) } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) {
                    icon(option, color)
                } else {
                    Text(
                        text = label(option),
                        color = color,
                        fontWeight = FontWeight.SemiBold,
                        style = textStyle,
                    )
                }
            }
        }
    }
}

@Composable
internal fun Chip(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Muted)
            .border(1.dp, Hairline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontWeight = FontWeight.Medium, fontSize = 15.sp)
    }
}

internal fun formatDuration(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = (totalSeconds % 60).toString().padStart(2, '0')
    return if (hours > 0) {
        "$hours:${minutes.toString().padStart(2, '0')}:$seconds"
    } else {
        "$minutes:$seconds"
    }
}
