package com.arcavios.chalice.ui

import android.content.res.Configuration
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.window.DialogProperties
import java.util.Date

@Composable
internal actual fun isLandscape(): Boolean = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

@Composable
internal actual fun formatTimeOfDay(millis: Long): String = DateFormat.getTimeFormat(LocalContext.current).format(Date(millis))

internal actual val TightTextStyle: PlatformTextStyle? = PlatformTextStyle(includeFontPadding = false)

// Otherwise Android shifts the whole dialog up for the keyboard, only as far as the field, which hides what is below it.
internal actual val FullScreenDialog = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)

@Composable
internal actual fun AroundKeyboard(content: @Composable () -> Unit) = AboveKeyboard(content)
