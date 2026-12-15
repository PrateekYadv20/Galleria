package com.prateek.galleria.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.transition.isScreenTransitionRunning
import com.prateek.galleria.ui.viewer.VideoSurface
import com.prateek.galleria.ui.viewer.displaySize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * "High Performance Usage": the heavier effects are on — the video tile nearest the middle of a
 * grid plays, muted, and the viewer grows out of and shrinks back into the grid's tiles.
 */
val LocalHighPerformance = staticCompositionLocalOf { false }

/** A video tile must stay the one in the middle this long before it starts (skips flings). */
private const val SETTLE_MS = 350L

/** A tile counts as on screen with at most this fraction of it under a bar or off the edge. */
private const val MAX_HIDDEN_FRACTION = 0.25f

/**
 * Which video in [entries] should play its thumbnail now: the one whose tile is nearest the
 * middle of the uncovered part of the grid (and mostly on screen), once it has stayed there for
 * a moment. Null while [enabled] is off, nothing qualifies, or the screen isn't the one in use.
 */
@Composable
internal fun rememberPreviewVideoId(
    state: LazyGridState,
    entries: List<GridEntry>,
    headerCount: Int,
    enabled: Boolean,
): Long? {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    // Not while this screen is covered, opening or closing (the viewer animates over it).
    val active = enabled && lifecycle.isAtLeast(Lifecycle.State.RESUMED) && !isScreenTransitionRunning()

    val currentEntries by rememberUpdatedState(entries)
    val candidate by remember(state, headerCount) {
        derivedStateOf {
            val info = state.layoutInfo
            // Item offsets start below the top padding (the glass bar); the bottom padding is covered too.
            val bottom = info.viewportEndOffset - info.afterContentPadding
            val middle = bottom / 2f
            var best: Long? = null
            var bestDistance = Float.MAX_VALUE
            for (item in info.visibleItemsInfo) {
                val media = (currentEntries.getOrNull(item.index - headerCount) as? GridEntry.Item)?.media ?: continue
                if (!media.isVideo) continue
                val height = item.size.height.coerceAtLeast(1)
                val top = item.offset.y
                val hidden = (0 - top).coerceAtLeast(0) + (top + height - bottom).coerceAtLeast(0)
                if (hidden > height * MAX_HIDDEN_FRACTION) continue
                val distance = abs(top + height / 2f - middle)
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = media.id
                }
            }
            best
        }
    }
    var playing by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(active) {
        snapshotFlow { if (active) candidate else null }.collectLatest { id ->
            if (id != null && id != playing) {
                delay(SETTLE_MS)
                // A new video starts only once the grid stands still (the one playing carries on
                // meanwhile), so decoders never start up mid-scroll.
                snapshotFlow { state.isScrollInProgress }.first { !it }
            }
            playing = id
        }
    }
    return playing
}

/**
 * [media] playing muted and looping over its thumbnail through the grid's [player], centre-cropped
 * to the tile like the thumbnail. It fades in once the first frame is really drawn, so the tile
 * never flashes black.
 */
@Composable
internal fun VideoThumbnailPreview(media: Media, player: ExoPlayer, modifier: Modifier = Modifier) {
    var aspect by remember(media.id) {
        mutableFloatStateOf(if (media.width > 0 && media.height > 0) media.width.toFloat() / media.height else 1f)
    }
    var rendered by remember(media.id) { mutableStateOf(false) }
    val alpha by animateFloatAsState(if (rendered) 1f else 0f, tween(220), label = "video-thumbnail-preview")

    DisposableEffect(player, media.id) {
        val mediaId = "preview:${media.id}"
        val isMine = { player.currentMediaItem?.mediaId == mediaId }
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                if (isMine()) rendered = true
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (isMine()) displaySize(videoSize)?.let { aspect = it.width / it.height }
            }
        }
        player.addListener(listener)
        player.volume = 0f
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            .build()
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.setMediaItem(MediaItem.Builder().setUri(media.uri).setMediaId(mediaId).build())
        player.playWhenReady = true
        player.prepare()
        onDispose {
            player.removeListener(listener)
            if (isMine()) {
                player.stop()
                player.clearMediaItems()
            }
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .graphicsLayer { this.alpha = alpha },
    ) {
        VideoSurface(
            player = player,
            onView = {},
            modifier = Modifier
                .align(Alignment.Center)
                .cropToFill { aspect },
        )
    }
}

/** Lays the content out at [aspect] just big enough to cover the box, centred (like ContentScale.Crop). */
private fun Modifier.cropToFill(aspect: () -> Float): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val a = aspect().takeIf { it > 0f } ?: 1f
    val (w, h) = if (a > width.toFloat() / height.coerceAtLeast(1)) {
        (height * a).roundToInt() to height
    } else {
        width to (width / a).roundToInt()
    }
    val placeable = measurable.measure(Constraints.fixed(w.coerceAtLeast(1), h.coerceAtLeast(1)))
    layout(width, height) { placeable.place((width - w) / 2, (height - h) / 2) }
}
