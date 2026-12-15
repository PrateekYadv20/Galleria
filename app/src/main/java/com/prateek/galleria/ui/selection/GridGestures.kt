package com.prateek.galleria.ui.selection

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toIntRect
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** A pinch must reach this far (or this far in) to change the column count. */
private const val PINCH_STEP_IN = 1.25f
private const val PINCH_STEP_OUT = 0.8f

/** While pinching, the grid follows the fingers this much (damped, so it never runs away). */
private const val PINCH_FOLLOW = 0.6f

/**
 * Where a pinch on a grid has the grid drawn: following the fingers while they pinch, then
 * settling from the old thumbnail size into the new layout when the column count changes.
 * Everything is drawn through one graphics layer on the grid ([pinchColumnsLayer]), so nothing
 * is laid out again until the count really changes.
 */
@Stable
class PinchColumnsState {
    /** The fingers' zoom so far (damped), before the count changes. */
    internal var live by mutableFloatStateOf(1f)

    /** Where the fingers are, as a fraction of the grid: the zoom's centre. */
    internal var pivot by mutableStateOf(TransformOrigin.Center)

    /** After a change: the new layout's scale on its way back to 1 (it starts at the old size). */
    internal val settle = Animatable(1f)

    /** After a change: the new layout fading in over the last frame of the old one. */
    internal val fade = Animatable(1f)
}

@Composable
fun rememberPinchColumnsState(): PinchColumnsState = remember { PinchColumnsState() }

/** Draws the grid as [state] says while pinching and settling. */
fun Modifier.pinchColumnsLayer(state: PinchColumnsState): Modifier = graphicsLayer {
    val scale = state.live * state.settle.value
    scaleX = scale
    scaleY = scale
    transformOrigin = state.pivot
    alpha = state.fade.value
}

/**
 * Two-finger pinch on a grid: spread for bigger thumbnails (fewer columns), pinch for more.
 * It is continuous: the grid follows the fingers, and each time they've gone far enough [onStep]
 * changes the count by one (-1 fewer columns, +1 more) and returns how much bigger the new
 * thumbnails are than the old (null when there's no further to go); the new layout settles in
 * from the old size while the fingers carry on, so one long pinch walks through several counts.
 * Watches the Initial pass and only consumes while two fingers are down, so normal one-finger
 * scrolling is untouched.
 */
@Composable
fun Modifier.pinchToChangeColumns(state: PinchColumnsState, onStep: (Int) -> Float?): Modifier {
    val step by rememberUpdatedState(onStep)
    val scope = rememberCoroutineScope()
    return pointerInput(state) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // The fingers' zoom since the last step.
            var zoom = 1f
            var pinching = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                    if (!pinching) {
                        pinching = true
                        scope.launch {
                            state.settle.snapTo(1f)
                            state.fade.snapTo(1f)
                        }
                    }
                    zoom *= event.calculateZoom()
                    val centroid = event.calculateCentroid(useCurrent = true)
                    if (centroid.isSpecified && size.width > 0 && size.height > 0) {
                        state.pivot = TransformOrigin(centroid.x / size.width, centroid.y / size.height)
                    }
                    state.live = 1f + (zoom.coerceIn(PINCH_STEP_OUT, PINCH_STEP_IN) - 1f) * PINCH_FOLLOW
                    val direction = when {
                        zoom > PINCH_STEP_IN -> -1
                        zoom < PINCH_STEP_OUT -> 1
                        else -> 0
                    }
                    if (direction != 0) {
                        val grown = step(direction)
                        if (grown != null && grown > 0f) {
                            // The new layout starts drawn at the old thumbnails' size, faded a
                            // little, and eases into place while the pinch goes on.
                            val from = state.live * state.settle.value
                            state.live = 1f
                            zoom = 1f
                            scope.launch {
                                state.settle.snapTo(from / grown)
                                state.settle.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 420f))
                            }
                            scope.launch {
                                state.fade.snapTo(0.6f)
                                state.fade.animateTo(1f, tween(200))
                            }
                        } else {
                            // No further to go: hold at the edge until the fingers turn back.
                            zoom = zoom.coerceIn(PINCH_STEP_OUT, PINCH_STEP_IN)
                        }
                    }
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            } while (event.changes.any { it.pressed })
            // Let go between steps: ease back to the current size.
            if (pinching && state.live != 1f) {
                val from = state.live * state.settle.value
                state.live = 1f
                scope.launch {
                    state.settle.snapTo(from)
                    state.settle.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 500f))
                }
            }
        }
    }
}

/**
 * Pinch to change the column count on any grid (photos, albums, Lock Folder…), with the same
 * follow-the-fingers zoom and settle as the Galleria page: [columns] now, kept within [range].
 */
@Composable
fun Modifier.pinchColumns(columns: Int, range: IntRange, onChange: (Int) -> Unit): Modifier {
    val pinch = rememberPinchColumnsState()
    // The count the pinch has reached: one long pinch steps several times before the saved
    // setting comes back round, so each step goes on from here.
    val reached = remember { intArrayOf(columns) }
    val saved by rememberUpdatedState(columns)
    androidx.compose.runtime.LaunchedEffect(columns) { reached[0] = columns }
    return pinchToChangeColumns(pinch) { direction ->
        val from = reached[0].takeIf { it in range } ?: saved
        val next = (from + direction).coerceIn(range)
        if (next == from) {
            null
        } else {
            reached[0] = next
            onChange(next)
            from.toFloat() / next
        }
    }.pinchColumnsLayer(pinch)
}

/** Auto-scroll speed (px per frame) set while drag-selecting near the grid's top/bottom edge. */
@Composable
fun rememberAutoScroll(state: LazyGridState): MutableFloatState {
    val speed = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(speed.floatValue) {
        if (speed.floatValue != 0f) {
            while (isActive) {
                state.scrollBy(speed.floatValue)
                delay(10)
            }
        }
    }
    return speed
}

/** Plain (non-snapshot) flag: true while a long-press drag-select gesture is in progress. */
class DragSelectFlag {
    var active: Boolean = false
}

/**
 * Long-press an item to start selecting, then drag across items to select a range
 * (Google Photos style). [mediaIdsInRange] maps grid indexes (inclusive) to media ids.
 */
@Composable
fun Modifier.dragToSelect(
    state: LazyGridState,
    selection: SelectionState,
    autoScrollSpeed: MutableFloatState,
    haptics: HapticFeedback,
    dragFlag: DragSelectFlag,
    mediaIdAt: (gridIndex: Int) -> Long?,
    mediaIdsInRange: (fromGridIndex: Int, toGridIndex: Int) -> Set<Long>,
    contentPadding: PaddingValues,
): Modifier {
    val idAt by rememberUpdatedState(mediaIdAt)
    val padding by rememberUpdatedState(contentPadding)
    val direction = LocalLayoutDirection.current
    val density = LocalDensity.current
    val contentStart = { with(density) { padding.calculateLeftPadding(direction).roundToPx() } }
    val idsInRange by rememberUpdatedState(mediaIdsInRange)
    val edge = 64.dp
    return pointerInput(state, selection) {
        var anchor: Int? = null
        var before: Set<Long> = emptySet()
        val edgePx = edge.toPx()

        // Item offsets are measured from inside the grid's content padding (the space under the
        // top bar, for one), so the finger's position is moved in by the same amount first.
        fun indexAt(position: Offset): Int? {
            val info = state.layoutInfo
            val point = position.round() - IntOffset(contentStart(), info.beforeContentPadding)
            return info.visibleItemsInfo
                .firstOrNull { item -> item.size.toIntRect().contains(point - item.offset) }
                ?.index
        }

        detectDragGesturesAfterLongPress(
            onDragStart = { offset ->
                val index = indexAt(offset) ?: return@detectDragGesturesAfterLongPress
                val id = idAt(index) ?: return@detectDragGesturesAfterLongPress
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                dragFlag.active = true
                anchor = index
                before = selection.selected
                selection.set(before + id)
            },
            // Items see the finger lifting before this handler does, so the flag is still set
            // when an item's click fires: that is how items ignore the tap ending a long press.
            onDragEnd = {
                anchor = null
                dragFlag.active = false
                autoScrollSpeed.floatValue = 0f
            },
            onDragCancel = {
                anchor = null
                dragFlag.active = false
                autoScrollSpeed.floatValue = 0f
            },
            onDrag = { change, _ ->
                val start = anchor ?: return@detectDragGesturesAfterLongPress
                val y = change.position.y
                val height = size.height
                autoScrollSpeed.floatValue = when {
                    y < edgePx -> -(edgePx - y) / 3f
                    y > height - edgePx -> (y - (height - edgePx)) / 3f
                    else -> 0f
                }
                val index = indexAt(change.position) ?: return@detectDragGesturesAfterLongPress
                selection.set(before + idsInRange(minOf(start, index), maxOf(start, index)))
            },
        )
    }
}

