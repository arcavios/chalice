package com.arcavios.chalice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arcavios.chalice.GameState
import com.arcavios.chalice.Mana
import com.arcavios.chalice.resources.Res
import com.arcavios.chalice.resources.ic_mana_black
import com.arcavios.chalice.resources.ic_mana_blue
import com.arcavios.chalice.resources.ic_mana_colorless
import com.arcavios.chalice.resources.ic_mana_green
import com.arcavios.chalice.resources.ic_mana_red
import com.arcavios.chalice.resources.ic_mana_white
import com.arcavios.chalice.resources.ic_storm
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private val BadgeSize = 36.dp
private val BadgeGap = 12.dp

/** Room for three digits between the − and the +. */
private val CounterWidth = 144.dp

/** Mana of each color plus the storm count. The values outlive this dialog, but not the app. */
@Composable
fun ManaDialog(state: GameState, onDismiss: () -> Unit) {
    // A landscape screen is wide but short, so the counts sit side by side.
    val landscape = isLandscape()
    val columns = if (landscape) 3 else 1
    val spacing = if (landscape) 12.dp else 20.dp

    BrandDialog(onDismiss = onDismiss) {
        Column(
            // Upright, the window is only as wide as one symbol and its counter.
            (if (landscape) Modifier else Modifier.width(BadgeSize + BadgeGap + CounterWidth + 48.dp))
                .dialogPadding(if (landscape) 20.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            DialogHeader("Mana", onDismiss)

            // Scrolls on a short screen, so the Reset button always stays in view.
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Mana.entries.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { mana ->
                            ManaCounter(
                                mana = mana,
                                value = state.manaCount(mana),
                                onChange = { state.changeMana(mana, it) },
                                badgeInside = landscape,
                                modifier = Modifier.weight(1f).height(if (landscape) 44.dp else 52.dp),
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            // Small and grey like the timer's, as a wide button here looks like one to confirm with.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ResetButton(state::resetMana) }
        }
    }
}

/**
 * The mana's symbol, with its count to the right. The count works like a life total: tap the right half to add 1 and the
 * left half to remove 1, or hold to keep going.
 *
 * With several counters in a row, the symbol goes inside the counter, as it could seem to belong to the one before it.
 */
@Composable
private fun ManaCounter(
    mana: Mana,
    value: Int,
    onChange: (Int) -> Unit,
    badgeInside: Boolean,
    modifier: Modifier = Modifier,
) {
    val count = @Composable { countModifier: Modifier ->
        Text(
            text = value.toString(),
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            style = NumberStyle,
            modifier = countModifier,
        )
    }

    if (badgeInside) {
        StepTile(mana.label, onChange, modifier) {
            // The badge is wider than most numbers, so the pair is nudged right to look centered. The nudge is the
            // same for every number, which keeps the badges lined up and still as the count changes.
            Row(Modifier.offset(x = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { ManaBadge(mana) }
                Spacer(Modifier.width(BadgeGap))
                count(Modifier.weight(1f))
            }
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(BadgeGap), verticalAlignment = Alignment.CenterVertically) {
            ManaBadge(mana)
            StepTile(mana.label, onChange, Modifier.weight(1f).fillMaxHeight()) { count(Modifier) }
        }
    }
}

/** A circle the size of a [RoundIconButton] in the mana's color, with its symbol. */
@Composable
private fun ManaBadge(mana: Mana) {
    Box(
        Modifier
            .size(BadgeSize)
            .clip(CircleShape)
            .background(manaColor(mana))
            // Keeps the black badge visible on the near-black tile.
            .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
            .semantics { contentDescription = mana.label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(manaSymbol(mana)),
            contentDescription = null,
            // White symbols would be hard to see on the two light circles.
            tint = if (mana == Mana.White || mana == Mana.Colorless) Background else Color.White,
            modifier = Modifier.size(22.dp),
        )
    }
}

internal fun manaSymbol(mana: Mana): DrawableResource = when (mana) {
    Mana.White -> Res.drawable.ic_mana_white
    Mana.Blue -> Res.drawable.ic_mana_blue
    Mana.Black -> Res.drawable.ic_mana_black
    Mana.Red -> Res.drawable.ic_mana_red
    Mana.Green -> Res.drawable.ic_mana_green
    Mana.Colorless -> Res.drawable.ic_mana_colorless
    Mana.Storm -> Res.drawable.ic_storm
}
