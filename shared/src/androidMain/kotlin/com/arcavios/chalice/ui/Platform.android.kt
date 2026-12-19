package com.arcavios.chalice.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.PlatformTextStyle

@Composable
internal actual fun isLandscape(): Boolean = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

internal actual val TightTextStyle: PlatformTextStyle? = PlatformTextStyle(includeFontPadding = false)
