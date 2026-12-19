package com.arcavios.chalice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arcavios.chalice.GameState

private const val MAX_NAME_LENGTH = 20
private const val COLORS_PER_ROW = 4
private val SwatchGap = 10.dp

/** Everyone in the game: tap a color to change it, or a name to type a new one. */
@Composable
fun PlayersDialog(state: GameState, onDismiss: () -> Unit) {
    val landscape = isLandscape()
    var coloring by remember { mutableStateOf<Int?>(null) }

    coloring?.let { seat ->
        PlayerColorDialog(
            name = state.players[seat].name,
            selected = state.players[seat].colorIndex,
            onPick = {
                state.changeColor(seat, it)
                coloring = null
            },
            onDismiss = { coloring = null },
        )
    }

    BrandDialog(onDismiss = onDismiss) {
        BrandSurface {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(if (landscape) 20.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(if (landscape) 16.dp else 20.dp),
            ) {
                DialogHeader("PLAYERS", "Close players", onDismiss)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (seat in 0 until state.playerCount) {
                        PlayerRow(
                            name = state.players[seat].name,
                            color = playerColor(state.players[seat].colorIndex),
                            onRename = { state.renamePlayer(seat, it) },
                            onColor = { coloring = seat },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerRow(name: String, color: Color, onRename: (String) -> Unit, onColor: () -> Unit) {
    val focus = LocalFocusManager.current
    var text by remember { mutableStateOf(name) }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(TileShape)
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, Hairline, TileShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clickable(onClickLabel = "Change color", onClick = onColor)
                .semantics { contentDescription = "Color of $name" },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
            )
        }
        BasicTextField(
            value = text,
            // Saved while typing, so that closing the dialog any way keeps it. A blank name isn't saved.
            onValueChange = { new ->
                text = new.take(MAX_NAME_LENGTH)
                text.trim().takeIf { it.isNotEmpty() }?.let(onRename)
            },
            singleLine = true,
            textStyle = TextStyle(fontFamily = Outfit, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier
                .weight(1f)
                .height(56.dp)
                .semantics { contentDescription = "Name" }
                // Shows the saved name again if it was left blank.
                .onFocusChanged { if (!it.isFocused) text = name },
            decorationBox = { field ->
                Box(Modifier.fillMaxSize().padding(end = 16.dp), contentAlignment = Alignment.CenterStart) { field() }
            },
        )
    }
}

@Composable
private fun PlayerColorDialog(name: String, selected: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    BrandDialog(onDismiss = onDismiss) {
        BrandSurface {
            Column(
                Modifier.padding(if (isLandscape()) 20.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                DialogHeader("${name.uppercase()}'S COLOR", "Close colors", onDismiss)
                ColorPicker(selected, onPick, Modifier.fillMaxWidth().height(170.dp))
            }
        }
    }
}

@Composable
private fun DialogHeader(title: String, closeDescription: String, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Text(title, color = TextSecondary, style = LabelStyle)
        }
        RoundIconButton(onClick = onClose) {
            Icon(Icons.Rounded.Close, contentDescription = closeDescription, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
    HorizontalDivider(color = Hairline)
}

/** Every player color in two rows, as large as fits in the space given. */
@Composable
internal fun ColorPicker(selected: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val rows = PlayerColors.indices.chunked(COLORS_PER_ROW)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val size = minOf(
            (maxWidth - SwatchGap * (COLORS_PER_ROW - 1)) / COLORS_PER_ROW,
            (maxHeight - SwatchGap * (rows.size - 1)) / rows.size,
            80.dp,
        )
        Column(verticalArrangement = Arrangement.spacedBy(SwatchGap)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(SwatchGap)) {
                    row.forEach { i ->
                        ColorSwatch(
                            option = PlayerColors[i],
                            selected = i == selected.mod(PlayerColors.size),
                            onClick = { onPick(i) },
                            modifier = Modifier.size(size),
                        )
                    }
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
            .clip(CircleShape)
            .then(if (selected) Modifier.border(2.dp, Accent, CircleShape) else Modifier)
            .clickable(onClick = onClick)
            .semantics { contentDescription = if (selected) "${option.name}, selected" else option.name }
            .padding(5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(option.color)
                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}
