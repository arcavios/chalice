package io.github.aviouslyy.lifetracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aviouslyy.lifetracker.GameState
import io.github.aviouslyy.lifetracker.Tracker
import io.github.aviouslyy.lifetracker.resources.Res
import io.github.aviouslyy.lifetracker.resources.ic_bolt
import org.jetbrains.compose.resources.painterResource

internal val TileShape = RoundedCornerShape(16.dp)

/** Mana of each color plus the storm count. The values outlive this dialog, but not the app. */
@Composable
fun TrackerDialog(state: GameState, onDismiss: () -> Unit) {
    // A landscape screen is wide but short, so the trackers sit side by side.
    val landscape = isLandscape()
    val columns = if (landscape) 3 else 1

    BrandDialog(onDismiss = onDismiss) {
        BrandSurface {
            Column(
                Modifier.padding(if (landscape) 20.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(if (landscape) 12.dp else 20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        Text("MANA", color = TextSecondary, style = LabelStyle)
                    }
                    RoundIconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close mana", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                HorizontalDivider(color = Hairline)

                // Scrolls on a short screen, so the Reset button always stays in view.
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Tracker.entries.chunked(columns).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { tracker ->
                                TrackerTile(
                                    tracker = tracker,
                                    value = state.tracked(tracker),
                                    onChange = { state.changeTracker(tracker, it) },
                                    modifier = Modifier.weight(1f).height(if (landscape) 44.dp else 52.dp),
                                )
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }

                Chip("Reset", Modifier.fillMaxWidth(), onClick = state::resetTrackers)
            }
        }
    }
}

/** Works like a life total: tap the right half to add 1 and the left half to remove 1, or hold for 10. */
@Composable
private fun TrackerTile(tracker: Tracker, value: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(TileShape)
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, Hairline, TileShape),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxSize()) {
            StepZone("Remove one ${tracker.label}", -1, onChange, Modifier.weight(1f))
            StepZone("Add one ${tracker.label}", 1, onChange, Modifier.weight(1f))
        }
        Glyph("−", Modifier.align(Alignment.CenterStart).padding(start = 16.dp))
        // The badge is wider than most numbers, so the pair is nudged right to look centered. The nudge is the
        // same for every number, which keeps the badges lined up and still as the count changes.
        Row(Modifier.offset(x = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { TrackerBadge(tracker) }
            Spacer(Modifier.width(12.dp))
            Text(
                text = value.toString(),
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                style = NumberStyle,
                modifier = Modifier.weight(1f),
            )
        }
        Glyph("+", Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
    }
}

/** Half of a tile: tap to change its number by 1, or hold for 10. */
@Composable
internal fun StepZone(description: String, step: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    TapZone(
        onTap = { onChange(step * SMALL_STEP) },
        onLongPress = { onChange(step * BIG_STEP) },
        modifier = modifier
            .fillMaxHeight()
            .semantics {
                contentDescription = description
                onClick { onChange(step * SMALL_STEP); true }
            },
    )
}

/** A circle the size of a [RoundIconButton] in the tracker's color. */
@Composable
private fun TrackerBadge(tracker: Tracker) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(trackerColor(tracker))
            // Keeps the black badge visible on the near-black tile.
            .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
            .semantics { contentDescription = tracker.label },
        contentAlignment = Alignment.Center,
    ) {
        if (tracker == Tracker.Storm) {
            Icon(painterResource(Res.drawable.ic_bolt), contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}
