package com.prateek.galleria.ui.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalView

/**
 * Keeps the screen from sleeping while [awake] says so ("Keep Screen Awake"), and lets it sleep
 * again when this leaves the screen. [awake] is read outside composition, so a video starting or
 * pausing doesn't recompose the caller.
 */
@Composable
fun KeepScreenAwake(awake: () -> Boolean) {
    val view = LocalView.current
    LaunchedEffect(view) {
        snapshotFlow(awake).collect { view.keepScreenOn = it }
    }
    DisposableEffect(view) {
        onDispose { view.keepScreenOn = false }
    }
}
