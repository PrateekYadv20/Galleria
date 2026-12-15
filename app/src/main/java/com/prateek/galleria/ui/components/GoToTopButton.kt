package com.prateek.galleria.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyLayoutScrollScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prateek.galleria.ui.collection.smoothStep
import kotlin.math.log2

/** Size of [GoToTopButton]'s round glass. */
val GoToTopSize = 44.dp

/** How far a floating button travels when it vanishes in and out from under the top bar. */
val VanishTravel = 16.dp

/**
 * How far in a floating button (or label) is: 0 hidden, 1 shown. Buttons that come and go
 * together share one, so they move in step.
 */
@Composable
fun rememberFloatingShown(visible: Boolean): State<Float> = animateFloatAsState(
    if (visible) 1f else 0f,
    spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
    label = "floating-button",
)

/** "Go to top" with its own animation; see [FloatingGlassButton]. */
@Composable
fun GoToTopButton(visible: Boolean, travel: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shown by rememberFloatingShown(visible)
    FloatingGlassButton(
        icon = Icons.Filled.ArrowUpward,
        contentDescription = "Go to top",
        visible = visible,
        shown = { shown },
        travel = travel,
        onClick = onClick,
        modifier = modifier,
    )
}

/**
 * A round frosted-glass button that comes and goes (like "Go to top").
 *
 * Coming in, the icon travels [travel] down from where it starts (out of the back button, or
 * from under the top bar) while fading in, and the glass circle grows in behind it as it
 * arrives. Going away, the circle shrinks first and the icon goes back the way it came.
 * It keeps its place in a row while hidden, and takes taps only while [visible].
 */
@Composable
fun FloatingGlassButton(
    icon: ImageVector,
    contentDescription: String,
    visible: Boolean,
    shown: () -> Float,
    travel: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.9f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "floating-press")
    val present by remember { derivedStateOf { shown() > 0.01f } }
    Box(
        modifier
            .size(GoToTopSize)
            .graphicsLayer {
                scaleX = press
                scaleY = press
            }
            .then(if (visible) Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (!present) return@Box
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    val p = smoothStep(0.35f, 1f, shown())
                    alpha = p
                    scaleX = 0.4f + 0.6f * p
                    scaleY = 0.4f + 0.6f * p
                }
                .glassPanel(CircleShape),
        )
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = glassContentColor(),
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    val p = shown()
                    alpha = smoothStep(0f, 0.45f, p)
                    translationY = -(1f - p) * travel.toPx()
                    val s = 0.7f + 0.3f * p
                    scaleX = s
                    scaleY = s
                },
        )
    }
}

/** Text that comes and goes with floating buttons sharing [shown]: same fade, same travel. */
@Composable
fun FloatingLabel(text: String, shown: () -> Float, travel: Dp, style: TextStyle, modifier: Modifier = Modifier) {
    val present by remember { derivedStateOf { shown() > 0.01f } }
    if (!present) return
    Text(
        text,
        style = style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.graphicsLayer {
            val p = shown()
            alpha = smoothStep(0f, 0.45f, p)
            translationY = -(1f - p) * travel.toPx()
        },
    )
}

/** "Go to top" takes this long for a trip of about a screen… */
private const val GLIDE_BASE_MS = 320f

/** …plus this much for every doubling of the distance… */
private const val GLIDE_PER_DOUBLING_MS = 110f

/** …and never longer than this, however far down the grid is. */
private const val GLIDE_MAX_MS = 820f

/**
 * More than this many screens in one frame is a blur anyway, so the grid skips ahead instead of
 * laying out every row it passes (which is what made long trips stutter).
 */
private const val SKIP_AHEAD_SCREENS = 0.6f

/**
 * "Go to top": back to the very top of the grid in one go, on a single ease-in-out curve (starts
 * gently, speeds up, settles softly at the top), the same on every page whatever the grid holds
 * (date headers of any size, an album's artwork). Longer trips take a little longer, up to
 * [GLIDE_MAX_MS].
 *
 * Every frame covers the curve's share of the way that is left, measured again each frame, so a
 * rough estimate of the distance far down never shows as a jerk; once the first item is on
 * screen the distance is exact and it lands precisely. In the fast middle of a long trip, steps
 * longer than [SKIP_AHEAD_SCREENS] jump straight to the right row instead of laying out every
 * row on the way. A touch on the grid stops it.
 */
suspend fun LazyGridState.smoothScrollToTop() {
    if (!canScrollBackward) return
    val grid = this
    scroll {
        val lazy = LazyLayoutScrollScope(grid, this)
        val viewport = layoutInfo.viewportSize.height.coerceAtLeast(1).toFloat()
        val total = distanceToTop()
        if (total <= 0f) return@scroll
        val duration = (GLIDE_BASE_MS + GLIDE_PER_DOUBLING_MS * log2(1f + total / viewport)).coerceAtMost(GLIDE_MAX_MS)
        val start = withFrameNanos { it }
        var covered = 0f // how much of the curve is behind us
        while (true) {
            val now = withFrameNanos { it }
            val remaining = distanceToTop()
            if (remaining <= 0.5f) {
                if (remaining > 0f) scrollBy(-remaining)
                break
            }
            val t = ((now - start) / 1_000_000f / duration).coerceIn(0f, 1f)
            if (t >= 1f) {
                // Time's up: land exactly at the top.
                if (remaining > viewport) lazy.snapToItem(0, 0) else scrollBy(-remaining)
                break
            }
            val eased = FastOutSlowInEasing.transform(t)
            val step = remaining * (eased - covered) / (1f - covered)
            covered = eased
            if (step > viewport * SKIP_AHEAD_SCREENS && firstVisibleItemIndex > 0) {
                // Rows passed on the way are proportional to the distance.
                val index = (firstVisibleItemIndex * ((remaining - step) / remaining)).toInt()
                lazy.snapToItem(index, 0)
            } else if (step > 0f && scrollBy(-step) == 0f) {
                break
            }
        }
    }
}

/** How far the grid is from its top, in pixels: exact once the first item is laid out, else estimated from the rows on screen. */
private fun LazyGridState.distanceToTop(): Float {
    if (firstVisibleItemIndex == 0) return firstVisibleItemScrollOffset.toFloat()
    val items = layoutInfo.visibleItemsInfo
    if (items.isEmpty()) return 0f
    val rows = items.distinctBy { it.row }
    val rowHeight = rows.sumOf { it.size.height }.toFloat() / rows.size + layoutInfo.mainAxisItemSpacing
    val perRow = items.size.toFloat() / rows.size
    return firstVisibleItemIndex / perRow * rowHeight + firstVisibleItemScrollOffset
}

/**
 * Whether a grid has been scrolled down far enough for [GoToTopButton]: about half a screen
 * past its first item.
 */
@Composable
fun rememberScrolledDown(state: LazyGridState): Boolean {
    val scrolled by remember(state) {
        derivedStateOf {
            val first = state.firstVisibleItemIndex
            first > 0 && first >= state.layoutInfo.visibleItemsInfo.size / 2
        }
    }
    return scrolled
}
