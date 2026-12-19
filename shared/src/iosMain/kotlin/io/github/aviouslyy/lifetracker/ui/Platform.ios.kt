package io.github.aviouslyy.lifetracker.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.PlatformTextStyle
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
