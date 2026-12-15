package com.prateek.galleria.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private const val BURST_DOTS = 7

/**
 * A heart that animates when it changes. Becoming a favourite: it dips, swaps to the filled
 * heart and springs past full size, while a ring and a few dots burst out around it.
 * Leaving favourites: a quick shrink and back to the outline.
 *
 * [key] identifies the item shown: when it changes (paging to another photo) the heart simply
 * shows the new item's state without animating.
 */
@Composable
fun AnimatedFavoriteIcon(
    favorite: Boolean,
    key: Any,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
) {
    var filled by remember(key) { mutableStateOf(favorite) }
    val scale = remember(key) { Animatable(1f) }
    // 0 → 1 while the burst plays; 1 (or more) draws nothing.
    val burst = remember(key) { Animatable(1f) }

    LaunchedEffect(key, favorite) {
        if (filled == favorite) return@LaunchedEffect
        if (favorite) {
            launch {
                burst.snapTo(0f)
                burst.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
            }
            scale.animateTo(0.7f, tween(90))
            filled = true
            scale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 520f))
        } else {
            scale.animateTo(0.75f, tween(110))
            filled = false
            scale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 650f))
        }
    }

    Box(
        modifier
            .size(size)
            .drawBehind {
                val t = burst.value
                if (t >= 1f) return@drawBehind
                val radius = this.size.minDimension / 2f
                val fade = 1f - t
                // Expanding ring.
                drawCircle(
                    color = tint.copy(alpha = 0.55f * fade),
                    radius = radius * (0.55f + 0.85f * t),
                    style = Stroke(width = 2.dp.toPx() * fade),
                )
                // Dots flying outwards.
                val distance = radius * (0.9f + 0.65f * t)
                val dot = 1.6.dp.toPx() * fade
                repeat(BURST_DOTS) { i ->
                    val angle = (i * 2.0 * Math.PI / BURST_DOTS) - Math.PI / 2
                    drawCircle(
                        color = tint.copy(alpha = fade),
                        radius = dot,
                        center = center + Offset((cos(angle) * distance).toFloat(), (sin(angle) * distance).toFloat()),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (filled) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
        )
    }
}
