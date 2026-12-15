package com.prateek.galleria.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Rubber-band overscroll for vertical lists: pulling past either end drags the whole list with
 * growing resistance, and it springs back on release. A fling that hits an end carries on a
 * little past it and bounces back.
 */
@Composable
fun rememberBounceOverscroll(): OverscrollEffect {
    val maxPullPx = with(LocalDensity.current) { 220.dp.toPx() }
    return remember(maxPullPx) { BounceOverscroll(maxPullPx) }
}

private class BounceOverscroll(private val maxPull: Float) : OverscrollEffect {
    /** How far the list is pulled past an end, in px (positive = pulled down at the top). */
    private var pull by mutableFloatStateOf(0f)
    private var settling = false
    private val settle = spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        // While pulled out, scrolling back first eats into the pull.
        val current = pull
        val relaxed = if (current != 0f && delta.y != 0f && sign(delta.y) != sign(current)) {
            val next = current + delta.y
            if (sign(next) != sign(current)) {
                pull = 0f
                Offset(0f, -current)
            } else {
                pull = next
                Offset(0f, delta.y)
            }
        } else {
            Offset.Zero
        }
        val left = delta - relaxed
        val consumed = performScroll(left)
        val over = left - consumed
        if (abs(over.y) > 0.5f && source == NestedScrollSource.UserInput) {
            // Resistance grows the further the list is pulled.
            val resistance = (1f - abs(pull) / maxPull).coerceIn(0.08f, 1f) * 0.55f
            pull = (pull + over.y * resistance).coerceIn(-maxPull, maxPull)
            return relaxed + consumed + over
        }
        return relaxed + consumed
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        if (pull != 0f) {
            // Let go while pulled: spring straight back.
            springBack(velocity.y * 0.15f)
            return
        }
        val consumed = performFling(velocity)
        val remaining = velocity - consumed
        if (abs(remaining.y) > 1f) {
            // Hit an end mid-fling: overshoot a little and come back.
            springBack(remaining.y.coerceIn(-6000f, 6000f) * 0.35f)
        }
    }

    private suspend fun springBack(initialVelocity: Float) {
        settling = true
        try {
            animate(pull, 0f, initialVelocity, settle) { value, _ -> pull = value.coerceIn(-maxPull, maxPull) }
        } finally {
            settling = false
        }
    }

    override val isInProgress: Boolean get() = pull != 0f || settling

    override val node: DelegatableNode = object : Modifier.Node(), LayoutModifierNode {
        override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
            val placeable = measurable.measure(constraints)
            return layout(placeable.width, placeable.height) {
                placeable.placeRelativeWithLayer(0, pull.roundToInt())
            }
        }
    }
}
