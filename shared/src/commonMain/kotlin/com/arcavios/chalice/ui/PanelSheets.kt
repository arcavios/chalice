package com.arcavios.chalice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arcavios.chalice.Counter
import com.arcavios.chalice.GameState
import com.arcavios.chalice.Marker
import com.arcavios.chalice.resources.Res
import com.arcavios.chalice.resources.ic_palette
import org.jetbrains.compose.resources.painterResource

/** A counter in the sheet: its label, optional color dot, current value and how to change it. */
private class CounterItem(
    val label: String,
    val value: Int,
    val dot: Color? = null,
    val onChange: (Int) -> Unit,
)

/** An on/off status a player can hold, such as the monarch. */
private class StatusItem(val label: String, val on: Boolean, val onClick: () -> Unit)

private val SheetTileColor = Color.Black.copy(alpha = 0.22f)

/**
 * Covers a player's own panel, so it faces them like the life total does. [button] goes before the X, and
 * [onTitleClick] makes the title a button too.
 */
@Composable
private fun PanelSheet(
    title: String,
    onClose: () -> Unit,
    onTitleClick: (() -> Unit)? = null,
    button: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .weight(1f)
                    // As tall as the buttons beside it, to be as easy to tap.
                    .height(36.dp)
                    .clip(CircleShape)
                    .then(if (onTitleClick != null) Modifier.clickable(onClick = onTitleClick).padding(horizontal = 8.dp) else Modifier),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = title.uppercase(),
                    color = Color.White,
                    style = LabelStyle.copy(fontSize = 13.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            button()
            CloseButton("Close", onClose)
        }
        Spacer(Modifier.height(8.dp))
        content()
    }
}

/**
 * A player's counters, drawn inside their own panel so it faces them like the life total does.
 * Commander damage is tracked separately for every opponent, and doesn't change the life total.
 */
@Composable
fun CountersSheet(
    state: GameState,
    seat: Int,
    onOpenPlayerList: () -> Unit,
    onPickColor: () -> Unit,
    onClose: () -> Unit,
) {
    val player = state.players[seat]
    val rows = buildList {
        Counter.entries.forEach { counter ->
            add(CounterItem(counter.label, player.counter(counter)) { state.changeCounter(seat, counter, it) })
        }
        for (source in 0 until state.playerCount) {
            if (source == seat) continue
            val opponent = state.players[source]
            add(
                CounterItem(
                    label = "Cmdr · ${opponent.name}",
                    value = player.commanderDamageFrom(source),
                    dot = playerColor(opponent.colorIndex),
                ) { state.changeCommanderDamage(seat, source, it) }
            )
        }
    }
    val toggles = Marker.entries.map { marker ->
        StatusItem(marker.label, state.holder(marker) == seat) { state.toggleMarker(marker, seat) }
    } + StatusItem(GameState.CITYS_BLESSING, player.citysBlessing) { state.toggleCitysBlessing(seat) }

    PanelSheet(player.name, onClose, onTitleClick = onOpenPlayerList, button = {
        RoundIconButton(painterResource(Res.drawable.ic_palette), "Change color", iconSize = 20.dp, onClick = onPickColor)
        Spacer(Modifier.width(8.dp))
    }) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // Sideways panels are wide and short, so use two columns when there is room.
            val columns = if (maxWidth >= 380.dp) 2 else 1
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // All three fit side by side on a wide panel; otherwise they wrap after two.
                toggles.chunked(if (columns == 2) 3 else 2).forEach { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        line.forEach { t -> StatusToggle(t.label, t.on, Modifier.weight(1f), t.onClick) }
                    }
                }
                rows.chunked(columns).forEach { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        line.forEach { row -> CounterRow(row, Modifier.weight(1f)) }
                        if (line.size < columns) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** The colors this player can pick, drawn inside their panel so it faces them. Picking one closes it. */
@Composable
fun ColorSheet(selected: Int, onPick: (Int) -> Unit, onClose: () -> Unit) {
    PanelSheet("Color", onClose) {
        ColorPicker(selected, onPick, Modifier.weight(1f).fillMaxWidth())
    }
}

/**
 * Asks who [marker] goes to next, drawn inside the current holder's panel so it faces them.
 * Picking a player (or nobody) moves it and closes the picker.
 */
@Composable
fun PassMarkerSheet(
    state: GameState,
    seat: Int,
    marker: Marker,
    onClose: () -> Unit,
) {
    PanelSheet("Pass the ${marker.label} to", onClose) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val columns = if (maxWidth >= 380.dp) 3 else 2
            val choices: List<Int?> = (0 until state.playerCount).filter { it != seat } + null
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                choices.chunked(columns).forEach { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        line.forEach { target ->
                            PlayerChoice(
                                label = target?.let { state.players[it].name } ?: "Nobody",
                                dot = target?.let { playerColor(state.players[it].colorIndex) },
                                modifier = Modifier.weight(1f),
                            ) {
                                state.giveMarker(marker, target)
                                onClose()
                            }
                        }
                        repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerChoice(label: String, dot: Color?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .height(48.dp)
            .tile(SmallTileShape, SheetTileColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            PlayerDot(dot, 12.dp)
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = label,
            color = if (dot != null) Color.White else Color.White.copy(alpha = 0.7f),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CounterRow(row: CounterItem, modifier: Modifier = Modifier) {
    Row(
        modifier
            .tile(SmallTileShape, SheetTileColor)
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (row.dot != null) {
            PlayerDot(row.dot, 10.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = row.label,
            color = Color.White,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        StepButton("−") { row.onChange(-1) }
        Text(
            text = row.value.toString(),
            color = Color.White,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            style = NumberStyle,
            modifier = Modifier.width(40.dp),
        )
        StepButton("+") { row.onChange(1) }
    }
}

/** Steps once for a tap, and keeps going while it is held, like the life total. */
@Composable
private fun StepButton(symbol: String, onStep: () -> Unit) {
    Box(
        Modifier
            .roundButton()
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick { onStep(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        TapZone(onStep, Modifier.matchParentSize())
        Text(symbol, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium, style = NumberStyle)
    }
}

@Composable
private fun StatusToggle(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(40.dp)
            .tile(SmallTileShape, if (on) Accent else SheetTileColor, border = if (on) Accent else Hairline)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (on) OnAccent else Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
