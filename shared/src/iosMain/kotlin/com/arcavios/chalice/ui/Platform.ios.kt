package com.arcavios.chalice.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSDateFormatterShortStyle
import platform.Foundation.dateWithTimeIntervalSince1970

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun isLandscape(): Boolean = LocalWindowInfo.current.containerSize.let { it.width > it.height }

@Composable
internal actual fun formatTimeOfDay(millis: Long): String = NSDateFormatter().run {
    dateStyle = NSDateFormatterNoStyle
    timeStyle = NSDateFormatterShortStyle
    stringFromDate(NSDate.dateWithTimeIntervalSince1970(millis / 1000.0))
}

internal actual val TightTextStyle: PlatformTextStyle? = null

internal actual val FullScreenDialog = DialogProperties(usePlatformDefaultWidth = false)

// iOS makes room for the keyboard by itself. Moving the dialog as well could push its top off the screen.
@Composable
internal actual fun AroundKeyboard(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { content() }
}
