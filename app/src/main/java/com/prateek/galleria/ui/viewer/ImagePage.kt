package com.prateek.galleria.ui.viewer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Constraints
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.image.previewRequest
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.ZoomLimit
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.ZoomableState
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState

/** Degrees a two-finger twist must reach before the image starts turning (pinches stay pinches). */
private const val ROTATION_SLOP = 20f

/** A two-finger gesture that changes the zoom by this much before it twists that far is a pinch, not a turn. */
private const val PINCH_SLOP = 0.1f

/** Zoomed in further than this (from the fitted size), two fingers only zoom and pan. */
private const val TURNS_UP_TO_ZOOM = 1.05f

/**
 * A zoomable photo page.
 *
 * - [rotateWithGestures]: twist with two fingers to turn the photo; it settles on the nearest
 *   quarter turn when the fingers lift.
 * - [turns]: the Rotate button's taps; each turns the photo a quarter clockwise, the same way.
 * - [oneToOneZoom]: the second double tap zooms to 1:1 (one image pixel per screen pixel).
 * - [onTap]: a single tap (taps on the screen sides are handled by the pager).
 */
@Composable
fun ImagePage(
    media: Media,
    rotateWithGestures: Boolean,
    turns: Int = 0,
    oneToOneZoom: Boolean,
    onTap: () -> Unit,
    /**
     * While the viewer is opening: the full photo waits, and only the grid's thumbnail (already
     * in memory, already on the GPU) is drawn. Decoding a full photo, and uploading it to the GPU,
     * in the middle of the opening animation is what made photos stutter as they opened.
     */
    deferFull: Boolean = false,
) {
    val context = LocalContext.current
    val request = remember(media.id, media.dateModified) {
        ImageRequest.Builder(context)
            .data(media.uri)
            // Keyed by the modified time too, so a rotated photo isn't shown from the old cache entry.
            .memoryCacheKey("full:${media.id}:${media.dateModified}")
            // No placeholder here: the zoomable drew it at the thumbnail's own small size, then
            // jumped. The fitted thumbnail below stands in instead.
            .build()
    }
    // The stand-in until the zoomable shows the photo: its screen-sized preview, usually already
    // in memory (preloaded when the finger touched the tile, see Preload.kt), so the photo is sharp
    // the moment it opens; if not, the grid's thumbnail shows while the preview decodes.
    val thumbnail = remember(media.id, media.dateModified) { previewRequest(context, media) }
    // Once started, the full photo keeps loading (closing again doesn't throw it away).
    var loadFull by remember { mutableStateOf(!deferFull) }
    if (!deferFull) loadFull = true
    val window = LocalWindowInfo.current.containerSize
    // Pinch-zoom far enough for 1:1 on large photos.
    val zoomSpec = remember(media.id, window) { ZoomSpec(ZoomLimit(maxZoomFor(media.width, media.height, window.width, window.height))) }
    val zoomState = rememberZoomableState(zoomSpec)
    val imageState = rememberZoomableImageState(zoomState)
    val doubleTap = remember(oneToOneZoom) { GalleriaDoubleTap(oneToOneZoom) }
    // Taps made before this page was (re)built are already part of the turn it starts with.
    val rotation = remember(media.id) { ImageRotation().also { it.quarterTurns = turns.mod(4) } }
    var turnsDone by remember(media.id) { mutableIntStateOf(turns) }
    val scope = rememberCoroutineScope()
    // The photo's shape once the full image is on screen (EXIF rotation applied by the loader).
    ReportPageInfo(media.id, zoomState) {
        if (!imageState.isImageDisplayed) return@ReportPageInfo null
        @Suppress("DEPRECATION") // its replacement returns coordinate-space wrappers; plain bounds are all we need
        val bounds = zoomState.transformedContentBounds
        if (bounds.width > 0f && bounds.height > 0f) bounds.width / bounds.height else null
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            // Watches (never consumes) two-finger twists. A pinch is told apart from a twist at
            // the start: whichever passes its threshold first decides the whole gesture, so a
            // pinch that wobbles a little never turns (or clips) the photo, and a zoomed-in
            // photo only zooms and pans.
            .pointerInput(rotateWithGestures) {
                if (!rotateWithGestures) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val transformation = zoomState.contentTransformation
                    val zoomedIn = transformation.isSpecified && transformation.scaleMetadata.userZoom > TURNS_UP_TO_ZOOM
                    var angle = 0f
                    var zoom = 1f
                    var turning = false
                    var pinching = zoomedIn
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } >= 2) {
                            angle += event.calculateRotation()
                            zoom *= event.calculateZoom()
                            if (!turning && !pinching) {
                                when {
                                    abs(zoom - 1f) > PINCH_SLOP -> pinching = true
                                    abs(angle) > ROTATION_SLOP -> turning = true
                                }
                            }
                            if (turning) rotation.gestureAngle = angle
                        }
                    } while (event.changes.any { it.pressed })
                    if (turning) {
                        scope.settle(rotation, zoomState, size.width, size.height)
                    }
                }
            },
    ) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        // "Rotate": each new tap, a quarter turn clockwise.
        LaunchedEffect(turns) {
            while (turnsDone < turns) {
                turnsDone++
                scope.settle(rotation, zoomState, width, height, extraTurns = 1)
            }
        }
        Box(
            Modifier
                // Quarter-turned photos are laid out in a swapped (height × width) box, so the
                // zoomable fits them to the rotated screen and gestures follow the rotation.
                .layout { measurable, _ ->
                    val odd = rotation.quarterTurns % 2 == 1
                    val w = if (odd) height else width
                    val h = if (odd) width else height
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(width, height) { placeable.place((width - w) / 2, (height - h) / 2) }
                }
                .graphicsLayer {
                    rotationZ = rotation.degrees
                    scaleX = rotation.scale.value
                    scaleY = rotation.scale.value
                },
        ) {
            if (loadFull) ZoomableAsyncImage(
                model = request,
                contentDescription = media.name,
                state = imageState,
                modifier = Modifier.fillMaxSize(),
                onClick = { onTap() },
                onDoubleClick = doubleTap,
            )
        }
        // Until the full photo is on screen, the grid's thumbnail (already in memory) is drawn
        // fitted to the screen on top. The zoomable's own placeholder could show at the
        // thumbnail's small size and then jump, which made photos stutter while opening.
        val thumbnailAlpha by animateFloatAsState(
            if (loadFull && imageState.isImageDisplayed) 0f else 1f,
            if (loadFull && imageState.isImageDisplayed) tween(140) else snap(),
            label = "photo-thumbnail",
        )
        if (thumbnailAlpha > 0f) {
            AsyncImage(
                model = thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = thumbnailAlpha },
            )
        }
    }
}

@Stable
private class ImageRotation {
    var quarterTurns by mutableIntStateOf(0)

    /** Live twist while fingers are down. */
    var gestureAngle by mutableFloatStateOf(0f)

    /** Leftover angle animating to 0 after the fingers lift. */
    val settleAngle = Animatable(0f)

    /** Smooths the size jump when the photo switches between portrait and landscape layout. */
    val scale = Animatable(1f)

    val degrees: Float get() = quarterTurns * 90f + gestureAngle + settleAngle.value
}

/**
 * Snaps the photo to the nearest quarter turn once the fingers lift, or turns it [extraTurns]
 * quarters further clockwise (the Rotate button), animating from where it is.
 */
private fun CoroutineScope.settle(rotation: ImageRotation, zoom: ZoomableState, width: Int, height: Int, extraTurns: Int = 0) = launch {
    val total = rotation.quarterTurns * 90f + rotation.gestureAngle + rotation.settleAngle.value
    val target = (total / 90f).roundToInt() + extraTurns
    val newTurns = target.mod(4)
    val residual = total - target * 90f

    var startScale = 1f
    val transformation = zoom.contentTransformation
    if (newTurns % 2 != rotation.quarterTurns % 2 && transformation.isSpecified) {
        // Fitted size of the photo now, and in the swapped box it is about to get.
        @Suppress("DEPRECATION") // its replacement returns coordinate-space wrappers; plain bounds are all we need
        val bounds = zoom.transformedContentBounds
        val userZoom = transformation.scaleMetadata.userZoom.coerceAtLeast(0.01f)
        val fittedW = bounds.width / userZoom
        val fittedH = bounds.height / userZoom
        val oddNow = newTurns % 2 == 1
        val boxW = if (oddNow) height else width
        val boxH = if (oddNow) width else height
        if (fittedW > 0f && fittedH > 0f) {
            val grow = min(boxW / fittedW, boxH / fittedH)
            if (grow > 0f) startScale = 1f / grow
        }
        launch { zoom.resetZoom() }
    }

    rotation.settleAngle.snapTo(residual)
    rotation.scale.snapTo(startScale)
    rotation.quarterTurns = newTurns
    rotation.gestureAngle = 0f
    launch { rotation.settleAngle.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 400f)) }
    launch { rotation.scale.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 400f)) }
}
