package com.prateek.galleria.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.theme.onStrongAccent
import com.prateek.galleria.ui.theme.strongAccent
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Only grids longer than this many screens get the scroll bar. */
private const val MIN_SCREENS = 3

/** After scrolling (or dragging) stops, the bar stays this long before fading away. */
private const val LINGER_MS = 1_500L

/** Width of the strip along the right edge that the thumb can be grabbed in. */
private val TouchWidth = 36.dp

private val ThumbWidth = 6.dp

/** Held, the thumb grows this much wider (on top of 1). */
private const val HeldThumbGrowth = 0.8f
private val ThumbHeight = 44.dp

/** From the strip's right edge to the track (the thumb's centre line). */
private val TrackInset = 10.dp

/** Space between the date and the thumb. */
private val DateGap = 6.dp

private val DateShape = RoundedCornerShape(10.dp)


/**
 * A grid's side scroll bar, like Google Photos': while the grid scrolls, a thumb appears along the
 * right edge at the current spot. Touching it (a tap or a hold) takes hold of the thumb: it
 * swells, and the date springs out beside it ([label]; album pages show none);
 * dragging then jumps through the whole grid. It fades away shortly after scrolling stops, and
 * takes no touches while hidden, so the grid's own scrolling near the edge is untouched.
 *
 * Positions are read while laying out and drawing, so scrolling never recomposes the page.
 */
@Composable
fun BoxScope.DateScrollBar(
    state: LazyGridState,
    entries: List<GridEntry>,
    /** Grid items before [entries] (a banner). */
    headerCount: Int,
    /** The date shown beside the thumb while it's held; null shows no date (album pages). */
    label: ((Media) -> String)?,
    top: Dp,
    bottom: Dp,
    enabled: Boolean,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    // Long enough to be worth it: a few screens of rows.
    val long by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            info.visibleItemsInfo.isNotEmpty() && info.totalItemsCount > info.visibleItemsInfo.size * MIN_SCREENS
        }
    }
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val scrolling by remember(state) { derivedStateOf { state.isScrollInProgress } }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(scrolling, dragging, enabled, long) {
        if (!enabled || !long) {
            shown = false
        } else if (scrolling || dragging) {
            shown = true
        } else {
            delay(LINGER_MS)
            shown = false
        }
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(if (shown) 150 else 300), label = "date-scroll-bar")
    if (alpha <= 0f && !shown) return

    // How far down the grid is (0 top, 1 bottom); while dragging, where the finger put it.
    val scrolled by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val room = info.totalItemsCount - info.visibleItemsInfo.size
            if (room <= 0) 0f else (state.firstVisibleItemIndex.toFloat() / room).coerceIn(0f, 1f)
        }
    }
    val fraction = { if (dragging) dragFraction else scrolled }
    var trackPx by remember { mutableFloatStateOf(0f) }
    val thumbPx = with(density) { ThumbHeight.toPx() }

    // The item at the thumb, for its date.
    val shownMedia by remember(state, entries, headerCount) {
        derivedStateOf {
            val index = if (dragging) gridIndexAt(state, dragFraction) else state.firstVisibleItemIndex
            mediaNear(entries, index - headerCount)
        }
    }

    val accent = MaterialTheme.colorScheme.strongAccent
    // Holding the thumb: it swells, and the date springs out beside it.
    val held by animateFloatAsState(
        if (dragging) 1f else 0f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "date-scroll-bar-held",
    )

    Box(
        Modifier
            .align(Alignment.TopEnd)
            .padding(top = top, bottom = bottom)
            .fillMaxHeight()
            .width(TouchWidth)
            .graphicsLayer { this.alpha = alpha }
            .onSizeChanged { trackPx = it.height.toFloat() }
            .then(
                if (shown) {
                    // Touching the strip takes hold of the thumb at once (a tap or a hold, no
                    // need to move first): the grid jumps there and the date comes out.
                    Modifier.pointerInput(state, entries) {
                        fun jump(y: Float) {
                            val room = (trackPx - thumbPx).coerceAtLeast(1f)
                            dragFraction = ((y - thumbPx / 2f) / room).coerceIn(0f, 1f)
                            state.requestScrollToItem(gridIndexAt(state, dragFraction))
                        }
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            dragging = true
                            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                            jump(down.position.y)
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    change.consume()
                                    jump(change.position.y)
                                }
                            } finally {
                                dragging = false
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        // The thumb, and the date beside it.
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, (fraction() * (trackPx - thumbPx).coerceAtLeast(0f)).roundToInt()) }
                .padding(end = TrackInset - ThumbWidth / 2)
                .graphicsLayer {
                    scaleX = 1f + HeldThumbGrowth * held
                    scaleY = 1f + 0.12f * held
                }
                .size(ThumbWidth, ThumbHeight)
                .background(accent, RoundedCornerShape(ThumbWidth / 2)),
        )
        val media = if (label != null) shownMedia else null
        if (label != null && media != null && (dragging || held > 0.01f)) {
            Text(
                label(media),
                color = MaterialTheme.colorScheme.onStrongAccent,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    // Just left of the thumb, centred on it.
                    .offset {
                        val y = fraction() * (trackPx - thumbPx).coerceAtLeast(0f) + thumbPx / 2f
                        IntOffset(-(TrackInset + ThumbWidth / 2 + DateGap).roundToPx(), (y - 15.dp.toPx()).roundToInt())
                    }
                    // As wide as the date needs, running out to the left of the narrow strip.
                    .wrapContentWidth(Alignment.End, unbounded = true)
                    // Springs out from the thumb.
                    .graphicsLayer {
                        val p = held.coerceIn(0f, 1.2f)
                        this.alpha = held.coerceIn(0f, 1f)
                        scaleX = 0.7f + 0.3f * p
                        scaleY = 0.7f + 0.3f * p
                        transformOrigin = TransformOrigin(1f, 0.5f)
                        translationX = (1f - held.coerceIn(0f, 1f)) * 12.dp.toPx()
                    }
                    // Corners like the app's cards and search field.
                    .background(accent, DateShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

/** The grid item at [fraction] of the way down. */
private fun gridIndexAt(state: LazyGridState, fraction: Float): Int {
    val info = state.layoutInfo
    val room = (info.totalItemsCount - info.visibleItemsInfo.size).coerceAtLeast(0)
    return (fraction * room).roundToInt().coerceIn(0, (info.totalItemsCount - 1).coerceAtLeast(0))
}

/** The first media item at or after [index] in [entries] (skipping date headers). */
private fun mediaNear(entries: List<GridEntry>, index: Int): Media? {
    for (i in index.coerceAtLeast(0) until entries.size) {
        (entries[i] as? GridEntry.Item)?.let { return it.media }
    }
    return null
}
