package com.arcavios.chalice.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.window.DialogProperties

/** True when the screen is wider than it is tall, as it is for side-by-side players. */
@Composable
internal expect fun isLandscape(): Boolean

/** The time of day at [millis], written the way the device is set to, such as 3:45 PM or 15:45. */
@Composable
internal expect fun formatTimeOfDay(millis: Long): String

/** Drops the extra space Android can add above and below text, so numbers center properly. */
internal expect val TightTextStyle: PlatformTextStyle?

/** A dialog that fills the screen, with its content in [AroundKeyboard]. */
internal expect val FullScreenDialog: DialogProperties

/** Keeps the content of a [FullScreenDialog] in the middle, and makes room for the keyboard the way each phone needs. */
@Composable
internal expect fun AroundKeyboard(content: @Composable () -> Unit)
