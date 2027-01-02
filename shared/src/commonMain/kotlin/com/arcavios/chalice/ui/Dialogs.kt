package com.arcavios.chalice.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.arcavios.chalice.GameState
import com.arcavios.chalice.HistoryEntry
import com.arcavios.chalice.resources.Res
import com.arcavios.chalice.resources.ic_coin
import com.arcavios.chalice.resources.ic_color_wheel
import com.arcavios.chalice.resources.ic_d20
import com.arcavios.chalice.resources.ic_d6
import com.arcavios.chalice.resources.ic_fortune_wheel
import com.arcavios.chalice.resources.ic_group
import com.arcavios.chalice.resources.ic_hourglass
import com.arcavios.chalice.resources.ic_lore
import com.arcavios.chalice.resources.ic_mark
import org.jetbrains.compose.resources.painterResource
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/** The starting lives to pick from, with null for one to type. */
private val StartingLifeOptions: List<Int?> = GameState.STARTING_LIVES + null
private val DieSizes = 2..1000
private const val DEFAULT_DIE_SIZE = 20
private val DialogShape = RoundedCornerShape(28.dp)

/**
 * A die or coin: what to call it, the button that repeats it, and how to get one result.
 * [sides] is null for the coin. [asksSize] marks the dN die, whose repeat button goes back to the size picker.
 */
private class Randomizer(
    val title: String,
    val againLabel: String,
    val sides: Int? = null,
    val asksSize: Boolean = false,
    val draw: () -> String,
)

private fun die(sides: Int, asksSize: Boolean = false) =
    Randomizer("d$sides", "Roll Again", sides, asksSize) { Random.nextInt(1, sides + 1).toString() }

private val Coin = Randomizer("Coin", "Flip Again") { if (Random.nextBoolean()) HEADS else TAILS }

/** [id] makes a repeated identical result (two 7s in a row) still animate. */
private data class RollResult(val id: Int, val text: String)

@Composable
fun GameMenuDialog(
    state: GameState,
    version: String,
    onNewGame: (playerCount: Int, startingLife: Int) -> Unit,
    onPickPlayer: () -> Unit,
    onShowPlayerList: () -> Unit,
    onShowHistory: () -> Unit,
    onShowMana: () -> Unit,
    onShowTimer: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Settings only take effect on NEW GAME; dismissing the menu discards them.
    var pendingCount by remember { mutableIntStateOf(state.playerCount) }
    var pendingLife by remember { mutableStateOf(state.startingLife.takeIf { it in GameState.STARTING_LIVES }) }
    var askLife by remember { mutableStateOf(false) }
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
        NumberDialog(
            title = "Die size",
            label = "Sides",
            range = DieSizes,
            initial = lastDieSize,
            button = "Roll",
            onEnter = { sides ->
                lastDieSize = sides
                askDieSize = false
                randomize(die(sides, asksSize = true))
            },
            onDismiss = { askDieSize = false },
        )
    }

    if (askLife) {
        NumberDialog(
            title = "Starting life",
            label = "Life",
            range = GameState.CUSTOM_LIFE_RANGE,
            initial = state.customLife,
            button = "Start",
            onEnter = { life -> onNewGame(pendingCount, life) },
            onDismiss = { askLife = false },
        )
    }

    randomizer?.let { r ->
        RollResultDialog(
            randomizer = r,
            result = roll,
            animated = state.animations,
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
                label = { it?.toString() ?: "*" },
            )
        }
    }

    val actions = @Composable {
        Labeled("Random") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("d6", Modifier.weight(1f), icon = painterResource(Res.drawable.ic_d6), iconSize = 34.dp) { randomize(die(6)) }
                Chip("dN", Modifier.weight(1f), icon = painterResource(Res.drawable.ic_d20), iconSize = 30.dp) { askDieSize = true }
                Chip("coin", Modifier.weight(1f), icon = painterResource(Res.drawable.ic_coin), iconSize = 28.dp) { randomize(Coin) }
                Chip("First player", Modifier.weight(1f), icon = painterResource(Res.drawable.ic_fortune_wheel), iconSize = 28.dp, onClick = onPickPlayer)
            }
        }

        Labeled("Tracking") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("History", Modifier.weight(1f), icon = painterResource(Res.drawable.ic_lore), iconSize = 28.dp, onClick = onShowHistory)
                Chip(
                    "Mana",
                    Modifier.weight(1f),
                    icon = painterResource(Res.drawable.ic_color_wheel),
                    iconSize = 28.dp,
                    iconTint = Color.Unspecified,
                    onClick = onShowMana,
                )
                Chip("Timer", Modifier.weight(1f), icon = painterResource(Res.drawable.ic_hourglass), iconSize = 33.dp, onClick = onShowTimer)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuButton("CONTINUE", Modifier.weight(1f), muted = true, onClick = onDismiss)
            MenuButton("NEW GAME", Modifier.weight(1f)) {
                // Without one to pick, it has to be typed first.
                pendingLife?.let { onNewGame(pendingCount, it) } ?: run { askLife = true }
            }
        }
    }

    BrandDialog(onDismiss = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .dialogPadding(if (landscape) 20.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(titleSpace())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Wordmark() }
                    RoundIconButton(painterResource(Res.drawable.ic_group), "Edit players", onClick = onShowPlayerList)
                    Spacer(Modifier.width(10.dp))
                    RoundIconButton(rememberVectorPainter(Icons.Rounded.Settings), "Settings") { showSettings = true }
                    Spacer(Modifier.width(10.dp))
                    CloseButton("Close menu", onDismiss)
                }
                HorizontalDivider(color = Hairline)
            }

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

/** A large button at the bottom of the menu. A [muted] one is grey, to stand out less than the white one. */
@Composable
private fun MenuButton(text: String, modifier: Modifier = Modifier, muted: Boolean = false, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        colors = if (muted) {
            ButtonDefaults.buttonColors(containerColor = Muted, contentColor = Color.White)
        } else {
            ButtonDefaults.buttonColors()
        },
        border = if (muted) BorderStroke(1.dp, Hairline) else null,
        // Leaves room for the text on a narrow phone.
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        Text(text, style = LabelStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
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
    Dialog(onDismissRequest = onDismiss, properties = FullScreenDialog) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // The dialog window fills the screen, so tapping the backdrop has to close it by hand.
            Spacer(
                Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            )
            AroundKeyboard {
                Box(Modifier.widthIn(max = maxWidth)) {
                    Surface(
                        shape = DialogShape,
                        color = DialogSurface,
                        contentColor = Color.White,
                        border = BorderStroke(1.dp, Hairline),
                        content = content,
                    )
                }
            }
        }
    }
}

/** Asks for a number in [range], starting with [initial], then hands it back with the [button]. */
@Composable
private fun NumberDialog(
    title: String,
    label: String,
    range: IntRange,
    initial: Int,
    button: String,
    onEnter: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initial.toString()) }
    val number = text.toIntOrNull()?.takeIf { it in range }
    val enter: () -> Unit = { number?.let(onEnter) }

    TitledDialog(title, onDismiss) {
        OutlinedTextField(
            value = text,
            onValueChange = { new -> text = new.filter(Char::isDigit).take(range.last.toString().length) },
            label = { Text(label) },
            supportingText = { Text("${range.first}–${range.last}") },
            isError = text.isNotEmpty() && number == null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { enter() }),
            shape = SmallTileShape,
            modifier = Modifier.fillMaxWidth(),
        )
        DialogButton(button, enter, enabled = number != null)
    }
}

/** Shows a die roll or coin flip, with a button to do it again. */
@Composable
private fun RollResultDialog(
    randomizer: Randomizer,
    result: RollResult,
    animated: Boolean,
    onAgain: () -> Unit,
    onDismiss: () -> Unit,
) {
    var landedId by remember { mutableIntStateOf(0) }
    val landed = !animated || landedId == result.id
    val onLand = { landedId = result.id }

    BrandDialog(onDismiss = onDismiss) {
        Column(Modifier.dialogPadding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            DialogHeader(randomizer.title, onDismiss)
            if (randomizer.sides == null) {
                FlippingCoin(result.id, result.text, animated, landed, onLand)
            } else {
                RollingDie(result.id, result.text.toInt(), randomizer.sides, animated, landed, onLand)
            }
            // It has to land before it can go again.
            DialogButton(randomizer.againLabel, { if (landed) onAgain() })
        }
    }
}

/** The button that does what the dialog is for, such as rolling, at the bottom right. The dialog's X closes it. */
@Composable
private fun DialogButton(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Button(onClick = onClick, enabled = enabled) { Text(label, fontWeight = FontWeight.SemiBold) }
    }
}

/** The app's mark (a matte chalice, straight on the menu) and wordmark. */
@Composable
private fun Wordmark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        // The chalice is 14dp wide in the middle of its 32dp square, so this lines it up with the menu's left edge.
        // Unlike an offset, it also gives the title the space beside the chalice.
        Box(Modifier.width(14.dp).testTag("mark"), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(Res.drawable.ic_mark),
                contentDescription = null,
                modifier = Modifier.requiredSize(32.dp),
            )
        }
        // Grows to fill the space beside the mark, which a narrow phone has much less of.
        Text(
            "CHALICE",
            color = Accent,
            // In dp, so the letters stay shorter than the mark whatever the phone's text size is.
            autoSize = with(LocalDensity.current) {
                TextAutoSize.StepBased(minFontSize = 12.dp.toSp(), maxFontSize = 24.dp.toSp(), stepSize = 0.5.dp.toSp())
            },
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.1.em,
            maxLines = 1,
            // The title starts 16dp after the chalice, as the C has almost 1dp of space of its own on its left.
            // The space at the end keeps the title from growing up to the buttons on a narrow phone.
            modifier = Modifier.padding(start = 15.dp, end = 15.5.dp),
        )
    }
}

/** The history in two parts, as life totals are what players look for most. */
private enum class HistoryTab(val label: String, val whenEmpty: String) {
    Life("Life", "No life changes yet this game."),
    Other("Other", "No other changes yet this game."),
}

@Composable
fun HistoryDialog(state: GameState, onDismiss: () -> Unit) {
    var tab by remember { mutableStateOf(HistoryTab.Life) }
    val entries = state.history.filter { it.isLife == (tab == HistoryTab.Life) }

    BrandDialog(onDismiss = onDismiss) {
        Column(Modifier.padding(top = titleSpace(), bottom = 24.dp)) {
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(titleSpace())) {
                DialogHeader("History", onDismiss)
                Segmented(HistoryTab.entries, tab, onSelect = { tab = it }, label = { it.label })
            }
            Spacer(Modifier.height(8.dp))
            // As tall for either tab, so the tabs stay in place. Shrinks to keep them on a short landscape screen.
            Box(Modifier.weight(1f, fill = false).fillMaxWidth().height(360.dp)) {
                if (entries.isEmpty()) {
                    Text(tab.whenEmpty, color = TextSecondary, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
                } else {
                    // Only takes up space if a timer was running at some point.
                    val showTimes = entries.any { it.timeLeft != null }
                    // Starts at the top again for the other tab.
                    key(tab) {
                        LazyColumn(Modifier.fillMaxSize()) {
                            items(entries.asReversed()) { entry -> HistoryRow(state, entry, showTimes) }
                        }
                    }
                }
            }
        }
    }
}

/** One change. With [showTimes] it starts with what was left on the timer, or a space if the timer wasn't running. */
@Composable
private fun HistoryRow(state: GameState, entry: HistoryEntry, showTimes: Boolean) {
    val player = entry.seat?.let { state.players[it] }
    val mana = entry.mana
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showTimes) {
            Text(
                text = entry.timeLeft?.let(::formatTimeLeft).orEmpty(),
                fontSize = 12.sp,
                color = TextSecondary,
                style = NumberStyle,
                modifier = Modifier.width(52.dp),
            )
        }
        PlayerDot(if (mana != null) manaColor(mana) else playerColor(player?.colorIndex ?: 0), 10.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(mana?.label ?: player?.name.orEmpty(), fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            // The tab already says that it is life.
            if (!entry.isLife) Text(state.describe(entry.kind), fontSize = 12.sp, color = TextSecondary, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = when {
                    !entry.isStatus -> formatChange(entry.amount)
                    entry.amount > 0 -> "Gained"
                    else -> "Lost"
                },
                color = when {
                    !entry.isLife -> Color.White
                    entry.amount > 0 -> Gain
                    else -> Loss
                },
                fontSize = if (entry.isStatus) 15.sp else 17.sp,
                fontWeight = FontWeight.SemiBold,
                style = NumberStyle,
            )
            if (!entry.isStatus) {
                Text(
                    text = "→ ${formatNumber(entry.valueAfter)}",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    style = NumberStyle,
                )
            }
        }
    }
}

@Composable
internal fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label.uppercase(), color = TextSecondary, style = LabelStyle)
        content()
    }
}

/**
 * How long the white background takes to slide over [fraction] of the width. A longer way takes a little longer, but not by
 * as much as it is longer, so it also goes faster.
 */
internal fun slideMillis(fraction: Float): Int = (160 + 160 * fraction).roundToInt()

private val SegmentGap = 4.dp
private val SegmentShape = RoundedCornerShape(12.dp)

/** One of [options], picked by tapping it. The white background slides over to it from the one before. */
@Composable
internal fun <T> Segmented(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String = { it.toString() },
    textStyle: TextStyle = NumberStyle.copy(fontSize = 16.sp),
    /** Draws an option in place of its [label], which then only names it for accessibility. */
    icon: (@Composable (option: T, color: Color) -> Unit)? = null,
) {
    val selectedIndex = options.indexOf(selected)
    // Where the white background is, counted in options. It is between two of them while it slides.
    val position = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex) {
        // From wherever it is now, as it may still be sliding to another option.
        val fraction = abs(selectedIndex - position.value) / options.size
        if (fraction > 0) position.animateTo(selectedIndex.toFloat(), tween(slideMillis(fraction)))
    }

    Box(Modifier.fillMaxWidth().tile().padding(SegmentGap)) {
        if (selectedIndex >= 0) {
            Spacer(
                Modifier
                    .matchParentSize()
                    .layout { measurable, constraints ->
                        val gap = SegmentGap.toPx()
                        val width = (constraints.maxWidth - gap * (options.size - 1)) / options.size
                        val background = measurable.measure(Constraints.fixed(width.roundToInt(), constraints.maxHeight))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            background.placeRelative((position.value * (width + gap)).roundToInt(), 0)
                        }
                    }
                    .testTag("selection")
                    .background(Accent, SegmentShape)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SegmentGap)) {
            options.forEachIndexed { index, option ->
                // Turns dark as the white background slides in behind it.
                val covered = (1 - abs(position.value - index)).coerceIn(0f, 1f)
                val color = lerp(Color.White, OnAccent, covered)
                Box(
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(SegmentShape)
                        .clickable { onSelect(option) }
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
}

/**
 * An [icon] is drawn in place of the [text], which then only names it for accessibility. It keeps its own colors if
 * [iconTint] is unspecified.
 *
 * Icons fill their own square by different amounts, so each has an [iconSize] that makes it about 28dp tall, or a
 * little less if it would look bigger than the rest, like the square d6.
 */
@Composable
internal fun Chip(
    text: String,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
    iconSize: Dp = 28.dp,
    iconTint: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .height(46.dp)
            .tile(SmallTileShape, Muted)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = text, tint = iconTint, modifier = Modifier.size(iconSize))
        } else {
            Text(text, fontWeight = FontWeight.Medium, fontSize = 15.sp)
        }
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
