package com.prateek.galleria.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.collectLatest

/** The blur source of the nearest [GlassScaffold]; glass menus and dialogs sample it. */
val LocalGlassHaze = staticCompositionLocalOf<HazeState?> { null }

/**
 * Edge-to-edge screen frame. Content fills the whole display (under the status and navigation
 * bars) and the top/bottom bars are frosted glass: content scrolls *behind* them and shows
 * through blurred. [content] receives padding equal to the bar heights so the first and last
 * rows can still be scrolled clear of the bars.
 *
 * [overlay] is drawn above everything, full screen, for [GlassMenu] and [GlassDialog].
 * Android 12+ uses a real RenderEffect blur; older versions get Haze's fallback.
 */
@Composable
fun GlassScaffold(
    modifier: Modifier = Modifier,
    topBar: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    overlay: @Composable BoxScope.() -> Unit = {},
    /** 0 hides the top bar's glass (e.g. while it floats over header artwork), 1 shows it. */
    topBarGlassAlpha: () -> Float = { 1f },
    /**
     * 0 = top bar shown, 1 = slid away under the status bar (see [rememberTopBarHiding]).
     * The status bar strip keeps its glass, and the content's padding doesn't change.
     */
    topBarHidden: () -> Float = { 0f },
    /** Insets the content is padded for; add the keyboard's on screens with text fields. */
    contentWindowInsets: WindowInsets = WindowInsets.systemBarsAndCutout(),
    content: @Composable (PaddingValues) -> Unit,
) {
    val statusBarPx = WindowInsets.systemBarsAndCutout().getTop(LocalDensity.current)
    val barGone by remember { derivedStateOf { topBarHidden() > 0.5f } }
    val hazeState = rememberHazeState()
    val glass = HazeMaterials.thin(MaterialTheme.colorScheme.background)

    CompositionLocalProvider(LocalGlassHaze provides hazeState) {
        Box(modifier.fillMaxSize()) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                // Leave a slot empty (not an empty Box) when unused, so Scaffold falls back to the
                // system-bar insets for that edge instead of a zero-height bar.
                topBar = {
                    if (topBar != null) {
                        Box(
                            Modifier.drawWithContent {
                                // Shrink the visible bar from the bottom up to the status bar.
                                val cut = topBarHidden().coerceIn(0f, 1f) * (size.height - statusBarPx).coerceAtLeast(0f)
                                clipRect(bottom = size.height - cut) { this@drawWithContent.drawContent() }
                            },
                        ) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .graphicsLayer { alpha = topBarGlassAlpha() }
                                    .hazeBlur(HazeInput.Sources(hazeState), glass, HazePerformanceMode.Balanced),
                            )
                            Box(
                                Modifier
                                    .graphicsLayer {
                                        val hidden = topBarHidden().coerceIn(0f, 1f)
                                        translationY = -hidden * (size.height - statusBarPx).coerceAtLeast(0f)
                                        alpha = 1f - hidden
                                    }
                                    // Once slid away its buttons must not catch taps under the status bar.
                                    .then(if (barGone) Modifier.blockTouches() else Modifier),
                            ) {
                                topBar()
                            }
                        }
                    }
                },
                bottomBar = {
                    if (bottomBar != null) Box(Modifier.hazeBlur(HazeInput.Sources(hazeState), glass, HazePerformanceMode.Balanced)) { bottomBar() }
                },
                contentWindowInsets = contentWindowInsets,
            ) { padding ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState),
                ) {
                    content(padding)
                }
            }
            overlay()
        }
    }
}

private fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}

/**
 * Hide-on-scroll for a grid's top bar ("Hide the top bar when scrolling"): the bar slides up as
 * the grid scrolls away from the top and comes back only when it is scrolled back to the top.
 */
@Composable
fun rememberTopBarHiding(enabled: Boolean, state: LazyGridState): () -> Float {
    val rangePx = with(LocalDensity.current) { GlassTopBarHeight.toPx() }
    // Animated outside composition: following the scroll here must not re-run the whole screen
    // on every frame.
    val hidden = remember { Animatable(0f) }
    LaunchedEffect(enabled, state, rangePx) {
        snapshotFlow {
            when {
                !enabled -> 0f
                state.firstVisibleItemIndex > 0 -> 1f
                else -> (state.firstVisibleItemScrollOffset / rangePx).coerceIn(0f, 1f)
            }
        }.collectLatest { target ->
            // Follows the scroll closely, and smooths the jump when a short first row scrolls off.
            hidden.animateTo(target, spring(stiffness = Spring.StiffnessMedium))
        }
    }
    return { hidden.value }
}
