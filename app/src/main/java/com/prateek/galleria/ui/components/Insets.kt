package com.prateek.galleria.ui.components

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp

/**
 * Room for the status and navigation bars (and a camera cutout). Measured as if the bars were
 * showing even while the viewer hides them: otherwise every screen shifted by the status bar's
 * height the moment the bars came back, right as the viewer closed (or the viewer's own buttons
 * jumped as they faded).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WindowInsets.Companion.systemBarsAndCutout(): WindowInsets =
    WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)

/** These paddings with [extra] added at the bottom (room for a bar floating over a grid). */
@Composable
fun PaddingValues.plusBottom(extra: Dp): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(direction),
        top = calculateTopPadding(),
        end = calculateEndPadding(direction),
        bottom = calculateBottomPadding() + extra,
    )
}
