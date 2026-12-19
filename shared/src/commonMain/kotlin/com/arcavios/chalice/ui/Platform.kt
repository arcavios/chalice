package com.arcavios.chalice.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.PlatformTextStyle

/** True when the screen is wider than it is tall, as it is for side-by-side players. */
@Composable
internal expect fun isLandscape(): Boolean

/** Drops the extra space Android can add above and below text, so numbers center properly. */
internal expect val TightTextStyle: PlatformTextStyle?
