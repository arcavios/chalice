package com.arcavios.chalice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val TileShape = RoundedCornerShape(16.dp)
internal val SmallTileShape = RoundedCornerShape(14.dp)

/** The look of everything that sits on a dialog or sheet: rows, buttons and number fields. */
internal fun Modifier.tile(shape: Shape = TileShape, color: Color = Color.Black.copy(alpha = 0.35f), border: Color = Hairline) =
    clip(shape).background(color).border(1.dp, border, shape)

/** The space above a dialog's title, and below it down to the line. */
@Composable
internal fun titleSpace(): Dp = if (isLandscape()) 12.dp else 16.dp

/** The space around a dialog's content: [edge] on every side but the top, which has the [titleSpace]. */
@Composable
internal fun Modifier.dialogPadding(edge: Dp) = padding(start = edge, top = titleSpace(), end = edge, bottom = edge)

/** A [BrandDialog] with a title and an X. It scrolls, so everything can be reached on a short screen or above the keyboard. */
@Composable
internal fun TitledDialog(
    title: String,
    onDismiss: () -> Unit,
    closeDescription: String = "Close ${title.lowercase()}",
    content: @Composable ColumnScope.() -> Unit,
) {
    val landscape = isLandscape()
    val spacing = if (landscape) 16.dp else 20.dp
    BrandDialog(onDismiss = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .dialogPadding(if (landscape) 20.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            DialogHeader(title, onDismiss, closeDescription)
            content()
        }
    }
}

@Composable
internal fun DialogHeader(title: String, onClose: () -> Unit, closeDescription: String = "Close ${title.lowercase()}") {
    Column(verticalArrangement = Arrangement.spacedBy(titleSpace())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title.uppercase(), color = TextSecondary, style = LabelStyle, modifier = Modifier.weight(1f))
            CloseButton(closeDescription, onClose)
        }
        HorizontalDivider(color = Hairline)
    }
}

@Composable
internal fun CloseButton(description: String, onClick: () -> Unit) =
    RoundIconButton(rememberVectorPainter(Icons.Rounded.Close), description, onClick = onClick)

@Composable
internal fun RoundIconButton(icon: Painter, description: String, iconSize: Dp = 22.dp, onClick: () -> Unit) {
    RoundButton(onClick) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(iconSize))
    }
}

@Composable
internal fun RoundButton(
    onClick: () -> Unit,
    size: Dp = 36.dp,
    color: Color = Color.White.copy(alpha = 0.1f),
    content: @Composable () -> Unit,
) {
    Box(Modifier.roundButton(size, color).clickable(onClick = onClick), contentAlignment = Alignment.Center) { content() }
}

/** The look of a [RoundButton]. */
internal fun Modifier.roundButton(size: Dp = 36.dp, color: Color = Color.White.copy(alpha = 0.1f)) =
    size(size).clip(CircleShape).background(color).border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)

/** A dot in a player's color, to tell players apart. */
@Composable
internal fun PlayerDot(color: Color, size: Dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
    )
}

/**
 * A number to tap: the right side adds one [label] and the left side removes one, or hold to keep going. Anything
 * [between] the sides takes its own taps, while [content] is drawn over them.
 */
@Composable
internal fun StepTile(
    label: String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    between: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit = {},
) {
    Box(modifier.tile(), contentAlignment = Alignment.Center) {
        Row(Modifier.fillMaxSize()) {
            StepZone("Remove one $label", -1, onChange, Modifier.weight(1f))
            between()
            StepZone("Add one $label", 1, onChange, Modifier.weight(1f))
        }
        Glyph("−", Modifier.align(Alignment.CenterStart).padding(start = 16.dp))
        content()
        Glyph("+", Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
    }
}

@Composable
private fun StepZone(description: String, step: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    TapZone(
        onStep = { onChange(step) },
        modifier = modifier
            .fillMaxHeight()
            .semantics {
                contentDescription = description
                onClick { onChange(step); true }
            },
    )
}

/** Writes negative numbers with a true minus sign, which is as wide as the plus. */
internal fun formatNumber(number: Int): String = if (number < 0) "−${-number}" else number.toString()

internal fun formatChange(amount: Int): String = if (amount < 0) formatNumber(amount) else "+$amount"
