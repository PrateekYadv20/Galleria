package com.prateek.galleria.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/** Height of [GlassSegmentedBar]; a grid leaves this much (plus margins) free at its bottom. */
val GlassSegmentedBarHeight = 48.dp

/** Space between a [GlassSegmentedBar] and the bottom of the screen (above the navigation bar). */
val GlassSegmentedBarGap = 12.dp

/**
 * A frosted pill of tabs that floats near the bottom of a page: the Galleria page's
 * All / Days / Months / Years and the search page's All / Photos / Videos / GIFs. Tap a name, or
 * swipe along the bar: the highlight follows the finger and the tab changes where it is let go.
 * [selected] may be none of [segments] (no highlight then).
 */
@Composable
fun <T> GlassSegmentedBar(
    segments: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val select by rememberUpdatedState(onSelect)
    val selectedIndex = segments.indexOfFirst { it.first == selected }
    // While a finger drags along the bar: the highlight's position in segments (0 = the first tab).
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    val settled by animateFloatAsState(
        selectedIndex.coerceAtLeast(0).toFloat(),
        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "segment-highlight",
    )
    val contentColor = glassContentColor()
    val accent = MaterialTheme.colorScheme.primary

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(GlassSegmentedBarHeight)
            .glassPanel(CircleShape),
    ) {
        val inset = 4.dp
        val segmentWidth = (maxWidth - inset * 2) / segments.size
        val segmentPx = with(LocalDensity.current) { segmentWidth.toPx() }
        val insetPx = with(LocalDensity.current) { inset.toPx() }
        fun indexAt(x: Float) = ((x - insetPx) / segmentPx).toInt().coerceIn(0, segments.lastIndex)

        // The highlight: hidden while none of the tabs is selected (e.g. grouped by folder).
        if (selectedIndex >= 0 || dragPosition != null) {
            Box(
                Modifier
                    .padding(inset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .offset {
                        val position = dragPosition ?: settled
                        IntOffset((position * segmentPx).roundToInt(), 0)
                    }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = inset)
                .pointerInput(segmentPx, segments) {
                    detectTapGestures { offset -> select(segments[indexAt(offset.x)].first) }
                }
                .pointerInput(segmentPx, segments) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragPosition = ((offset.x - insetPx) / segmentPx - 0.5f).coerceIn(0f, segments.lastIndex.toFloat())
                        },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            dragPosition = ((dragPosition ?: 0f) + amount / segmentPx).coerceIn(0f, segments.lastIndex.toFloat())
                        },
                        onDragEnd = {
                            dragPosition?.let { select(segments[it.roundToInt()].first) }
                            dragPosition = null
                        },
                        onDragCancel = { dragPosition = null },
                    )
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            segments.forEachIndexed { index, (value, label) ->
                val highlighted = (dragPosition?.roundToInt() ?: selectedIndex) == index
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            role = Role.Tab
                            this.selected = value == selected
                            onClick(label) {
                                select(value)
                                true
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = if (highlighted) accent else contentColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Swiping sideways across a page moves to the next (+1, finger moving left) or previous (-1)
 * tab of its [GlassSegmentedBar]. Only a clear sideways swipe counts: vertical scrolling,
 * long-press selection and two-finger pinches are left alone.
 *
 * It stays in place while not [enabled] (it just lets everything through): taking it off
 * mid-gesture would cancel the grid's gesture under it too, and a long-press that starts a
 * selection is exactly when it turns off, so swiping on to select more items would stop.
 */
fun Modifier.swipeBetweenTabs(enabled: Boolean, onSwipe: (Int) -> Unit): Modifier =
    composed {
        val swipe by rememberUpdatedState(onSwipe)
        val active by rememberUpdatedState(enabled)
        pointerInput(Unit) {
            val distance = SwipeDistance.toPx()
            val flingSpeed = SwipeFlingSpeed.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!active) return@awaitEachGesture
                val velocity = VelocityTracker()
                velocity.addPosition(down.uptimeMillis, down.position)
                var dx = 0f
                var dy = 0f
                var claimed = false
                while (true) {
                    val event = awaitPointerEvent()
                    // Selecting started (a long-press): the grid has this gesture.
                    if (!active) return@awaitEachGesture
                    // A second finger makes it a pinch, not a swipe.
                    if (event.changes.count { it.pressed } > 1) return@awaitEachGesture
                    val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                    if (!change.pressed) {
                        val speed = velocity.calculateVelocity().x
                        if (claimed && (abs(dx) > distance || (abs(speed) > flingSpeed && sign(speed) == sign(dx)))) {
                            swipe(if (dx < 0) 1 else -1)
                        }
                        return@awaitEachGesture
                    }
                    val delta = change.positionChange()
                    velocity.addPosition(change.uptimeMillis, change.position)
                    if (claimed) {
                        dx += delta.x
                        change.consume()
                        continue
                    }
                    // The grid already took it (scrolling, selecting): not a swipe.
                    if (change.isConsumed) return@awaitEachGesture
                    dx += delta.x
                    dy += delta.y
                    val slop = viewConfiguration.touchSlop
                    when {
                        abs(dx) > slop && abs(dx) > abs(dy) * 1.5f -> {
                            claimed = true
                            change.consume()
                        }
                        abs(dy) > slop -> return@awaitEachGesture
                    }
                }
            }
        }
    }

/** How far a finger must travel sideways to change tabs (less for a quick flick). */
private val SwipeDistance = 72.dp

/** A flick at least this fast (per second) changes tabs even when it's short. */
private val SwipeFlingSpeed = 500.dp
