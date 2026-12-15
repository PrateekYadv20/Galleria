package com.prateek.galleria.ui.viewer

import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** How far down (as a fraction of the screen's height) the media must be dragged to close on release. */
private const val CLOSE_DISTANCE = 0.18f

/** Over this distance (fraction of the height) the media shrinks and everything around it fades. */
private const val FULL_EFFECT_DISTANCE = 0.4f

/** Smallest the media gets while dragged. */
private const val MIN_SCALE = 0.78f

/** Dragging up past where it started: the media follows only this much of the finger. */
private const val UP_RESISTANCE = 0.3f

/**
 * Swiping down on media that isn't zoomed in drags it down with the finger; let go far enough
 * down (or flick it down) and [onClose] runs, otherwise it springs back. [canStart] is asked at
 * each touch (the setting, no zoom, nothing moving).
 *
 * With [info] ("Swipe up to show info"), swiping up instead slides the details panel up with the
 * finger (while [canShowInfo]), and swiping down while it is open slides it back down.
 * (The drawing side lives in [ViewerHero], which also places the media for the open/close animation.)
 */
internal fun Modifier.swipeDownToClose(
    state: SwipeToCloseState,
    scope: CoroutineScope,
    canStart: () -> Boolean,
    onClose: () -> Unit,
    info: InfoPanelState? = null,
    canShowInfo: () -> Boolean = { false },
): Modifier = with(state) { detect(scope, canStart, onClose, info, canShowInfo) }

/**
 * "Allow closing the fullscreen view with a down gesture": where the dragged media is.
 * [offset] is how far it has been dragged (it springs back to zero if let go early).
 */
@Stable
internal class SwipeToCloseState {
    var offset by mutableStateOf(Offset.Zero)
        private set

    /** Let go far enough: the viewer is on its way out. */
    var closing by mutableStateOf(false)
        private set

    private var height by mutableFloatStateOf(1f)
    private var settle: Job? = null

    /** 0 at rest → 1 dragged well down: drives the shrink and the fading of what's around the media. */
    val progress: Float get() = (offset.y / (height * FULL_EFFECT_DISTANCE)).coerceIn(0f, 1f)

    /** How small the dragged media is drawn (1 at rest). */
    val scale: Float get() = 1f - (1f - MIN_SCALE) * progress

    internal fun Modifier.detect(
        scope: CoroutineScope,
        canStart: () -> Boolean,
        onClose: () -> Unit,
        info: InfoPanelState?,
        canShowInfo: () -> Boolean,
    ): Modifier =
        onSizeChanged { height = it.height.coerceAtLeast(1).toFloat() }
            .pointerInput(this@SwipeToCloseState, info) {
                awaitEachGesture {
                    // Main pass: the pages see every touch first, so a pinch, a pan of zoomed
                    // media, the seek bar or the pager's own sideways swipe keeps what it takes.
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (closing) return@awaitEachGesture
                    val infoOpen = info != null && info.isShown
                    val mayClose = !infoOpen && canStart()
                    val mayInfo = info != null && (infoOpen || canShowInfo())
                    if (!mayClose && !mayInfo) return@awaitEachGesture
                    val slop = viewConfiguration.touchSlop
                    val velocity = VelocityTracker()
                    velocity.addPointerInputChange(down)
                    var travelled = Offset.Zero
                    var forInfo = false
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } > 1) return@awaitEachGesture
                        val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                        if (!change.pressed || change.isConsumed) return@awaitEachGesture
                        velocity.addPointerInputChange(change)
                        travelled += change.positionChange()
                        if (travelled.getDistance() > slop) {
                            // Clearly up or down: ours. Sideways: the pager's.
                            val vertical = abs(travelled.y) > abs(travelled.x) * 1.2f
                            val downwards = travelled.y > 0f
                            when {
                                !vertical -> return@awaitEachGesture
                                // The details panel follows the finger: up opens, down (while open) closes.
                                mayInfo && (infoOpen || !downwards) -> forInfo = true
                                mayClose && downwards -> Unit
                                else -> return@awaitEachGesture
                            }
                            change.consume()
                            break
                        }
                    }

                    if (forInfo && info != null) {
                        info.startDrag()
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed || event.changes.count { it.pressed } > 1) break
                            velocity.addPointerInputChange(change)
                            info.dragBy(change.positionChange().y)
                            change.consume()
                        }
                        info.settle(scope, velocity.calculateVelocity().y, FLING_VELOCITY.toPx())
                        return@awaitEachGesture
                    }

                    // From here the media follows the finger, picked up from wherever a spring
                    // back left it. Taken before the pages see it, so nothing below starts a
                    // swipe or a pan half way.
                    settle?.cancel()
                    var raw = Offset(offset.x, offset.y.let { if (it < 0f) it / UP_RESISTANCE else it })
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed || event.changes.count { it.pressed } > 1) break
                        velocity.addPointerInputChange(change)
                        raw += change.positionChange()
                        change.consume()
                        offset = Offset(raw.x, if (raw.y < 0f) raw.y * UP_RESISTANCE else raw.y)
                    }

                    val speed = velocity.calculateVelocity()
                    val flungDown = speed.y > FLING_VELOCITY.toPx() && speed.y > abs(speed.x)
                    val flungUp = speed.y < -FLING_VELOCITY.toPx()
                    val from = offset
                    if (!flungUp && offset.y > 0f && (flungDown || offset.y > height * CLOSE_DISTANCE)) {
                        // Closes from right here (the viewer's closing fade and zoom run on top);
                        // meanwhile the media carries on the way it was thrown.
                        closing = true
                        onClose()
                        val target = from + Offset(speed.x, speed.y.coerceAtLeast(0f)) * 0.12f + Offset(0f, height * 0.08f)
                        settle = scope.launch { animateOffset(from, target, Offset(speed.x, speed.y)) }
                    } else {
                        settle = scope.launch { animateOffset(from, Offset.Zero, Offset(speed.x, speed.y)) }
                    }
                }
            }

    private suspend fun animateOffset(from: Offset, to: Offset, velocity: Offset) {
        animate(
            typeConverter = OffsetConverter,
            initialValue = from,
            targetValue = to,
            initialVelocity = velocity,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        ) { value, _ -> offset = value }
    }

    private companion object {
        val FLING_VELOCITY = 1200.dp // per second

        val OffsetConverter = TwoWayConverter<Offset, AnimationVector2D>(
            convertToVector = { AnimationVector2D(it.x, it.y) },
            convertFromVector = { Offset(it.v1, it.v2) },
        )
    }
}
