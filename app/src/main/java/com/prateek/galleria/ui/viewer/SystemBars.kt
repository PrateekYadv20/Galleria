package com.prateek.galleria.ui.viewer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.prateek.galleria.ui.transition.isScreenClosing
import com.prateek.galleria.ui.transition.isScreenTransitionRunning

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Light-on-dark system bars for the viewer, hidden while [visible] is false (immersive mode).
 * As soon as the viewer starts closing, the bars come back with the icons of the screen
 * underneath, so they are already in place while the viewer closes.
 */
@Composable
fun ViewerSystemBars(visible: Boolean) {
    val transitioning = isScreenTransitionRunning()
    val closing = isScreenClosing()
    val view = LocalView.current
    val window = remember(view) { view.context.findActivity()?.window } ?: return
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    // The icons the screen underneath uses, put back when the viewer closes.
    val underneath = remember(controller) {
        controller.isAppearanceLightStatusBars to controller.isAppearanceLightNavigationBars
    }

    DisposableEffect(controller) {
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.isAppearanceLightStatusBars = underneath.first
            controller.isAppearanceLightNavigationBars = underneath.second
        }
    }
    // Re-applied when the opening animation ends: the screen underneath may reset the icons as it leaves.
    LaunchedEffect(visible, transitioning, closing) {
        if (closing) {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.isAppearanceLightStatusBars = underneath.first
            controller.isAppearanceLightNavigationBars = underneath.second
            return@LaunchedEffect
        }
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        if (visible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

/**
 * White status bar icons while [overImage] (e.g. over album artwork), otherwise the theme's
 * usual icons. Dark themes already use white icons.
 */
@Composable
fun StatusBarIconsOverImage(overImage: Boolean) {
    val view = LocalView.current
    val window = remember(view) { view.context.findActivity()?.window } ?: return
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    val lightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val transitioning = isScreenTransitionRunning()
    DisposableEffect(controller, overImage, lightTheme, transitioning) {
        controller.isAppearanceLightStatusBars = lightTheme && !overImage
        onDispose { controller.isAppearanceLightStatusBars = lightTheme }
    }
}
