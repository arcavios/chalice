package io.github.aviouslyy.lifetracker.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.PlatformTextStyle

/** True when the screen is wider than it is tall, as it is for side-by-side players. */
@Composable
internal expect fun isLandscape(): Boolean

/** The time of day at [millis], written the way the device is set to, such as 3:45 PM or 15:45. */
@Composable
internal expect fun formatTimeOfDay(millis: Long): String

/** Drops the extra space Android can add above and below text, so numbers center properly. */
internal expect val TightTextStyle: PlatformTextStyle?
