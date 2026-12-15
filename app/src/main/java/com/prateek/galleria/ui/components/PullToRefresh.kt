package com.prateek.galleria.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.prateek.galleria.ui.theme.strongAccent
import kotlin.math.min

/** Size of the pull-to-refresh bubble. */
private val IndicatorSize = 40.dp

/**
 * "Enable Pull-To-Refresh": pulling down at the top of [content] brings a round bubble down from
 * under the top bar ([top] is where the bar ends). Its arrow turns with the pull; let go past the
 * mark and it spins until [refreshing] is over, then slips back up. Off ([enabled] false), the
 * pull does nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullToRefreshContainer(
    enabled: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    top: Dp,
    modifier: Modifier = Modifier,
    /**
     * Off: no bubble or loading circle at all — the pull and the refresh show some other way
     * (the top bar's title writing itself, reading [state]).
     */
    showSpinner: Boolean = true,
    state: PullToRefreshState = rememberPullToRefreshState(),
    content: @Composable () -> Unit,
) {
    Box(modifier.pullToRefresh(isRefreshing = refreshing, state = state, enabled = enabled, onRefresh = onRefresh)) {
        content()
        if (enabled && showSpinner) RefreshBubble(state, refreshing, top, Modifier.align(Alignment.TopCenter))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefreshBubble(state: PullToRefreshState, refreshing: Boolean, top: Dp, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.strongAccent
    Box(
        modifier
            .graphicsLayer {
                // Follows the finger (with resistance past the mark), parked on the mark while refreshing.
                val pull = if (refreshing) 1f else state.distanceFraction
                val travel = PullToRefreshDefaults.PositionalThreshold.toPx()
                translationY = top.toPx() - size.height + min(pull, 1.6f) * travel * 0.75f
                alpha = if (refreshing) 1f else min(pull * 2f, 1f)
                val grow = 0.5f + 0.5f * min(pull, 1f)
                scaleX = grow
                scaleY = grow
            }
            .size(IndicatorSize)
            .shadow(6.dp, CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(refreshing, animationSpec = tween(180), label = "refresh-bubble") { spinning ->
            if (spinning) {
                CircularProgressIndicator(color = accent, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
            } else {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer { rotationZ = state.distanceFraction * 270f },
                )
            }
        }
    }
}
