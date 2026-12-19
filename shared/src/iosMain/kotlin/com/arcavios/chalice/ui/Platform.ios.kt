package com.arcavios.chalice.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.PlatformTextStyle

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun isLandscape(): Boolean = LocalWindowInfo.current.containerSize.let { it.width > it.height }

internal actual val TightTextStyle: PlatformTextStyle? = null
