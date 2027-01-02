package com.arcavios.chalice.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Any keyboard is taller than this, and anything else that takes space from a dialog, such as a phone's bars, is not. */
private val KeyboardMinHeight = 120.dp

/** Where [AboveKeyboard] has its content. */
private class DialogPlace {
    /** The most height there has been, so the height without a keyboard. */
    var fullHeight = 0
    var keyboardOpen = false

    /** Where it is, or is sliding to. */
    var target = Float.NaN
    var top: Animatable<Float, AnimationVector1D> = Animatable(0f)
}

/**
 * Keeps [content] in the middle, or with its bottom just above the keyboard while that is open, and slides it from one to
 * the other. It stays put while typing, and when going from one field to the next.
 *
 * The keyboard takes its space away from this, which is how it can tell that it is open (see [FullScreenDialog]).
 */
@Composable
internal fun AboveKeyboard(content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.safeDrawingPadding().fillMaxSize()) {
        // Starts over when the screen turns.
        val place = remember(constraints.maxWidth) { DialogPlace() }
        place.fullHeight = maxOf(place.fullHeight, constraints.maxHeight)
        val keyboardOpen = place.fullHeight - constraints.maxHeight > with(LocalDensity.current) { KeyboardMinHeight.roundToPx() }

        Box(
            Modifier
                .layout { measurable, constraints ->
                    val dialog = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    val space = constraints.maxHeight - dialog.height
                    // The middle without a keyboard, as a keyboard that is only starting to open has taken some space already.
                    val middle = (place.fullHeight - dialog.height) / 2f
                    val target = if (keyboardOpen) space.toFloat() else middle.coerceAtMost(space.toFloat())
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        if (target != place.target) {
                            // Only slides for the keyboard. A dialog that opens or changes its size is in its place at once.
                            if (!place.target.isNaN() && (keyboardOpen || place.keyboardOpen || place.top.isRunning)) {
                                val top = place.top
                                scope.launch { top.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow)) }
                            } else {
                                place.top = Animatable(target)
                            }
                            place.target = target
                        }
                        place.keyboardOpen = keyboardOpen
                        dialog.place((constraints.maxWidth - dialog.width) / 2, place.top.value.roundToInt())
                    }
                }
                .padding(horizontal = 24.dp, vertical = if (keyboardOpen) 12.dp else 24.dp)
        ) {
            content()
        }
    }
}
