package com.prateek.galleria.ui.viewer

import androidx.compose.ui.geometry.Offset
import me.saket.telephoto.ExperimentalTelephotoApi
import me.saket.telephoto.zoomable.DoubleClickToZoomListener
import me.saket.telephoto.zoomable.ZoomableState
import androidx.compose.ui.geometry.Size
import kotlin.math.max
import kotlin.math.min

/** Double tap zoom when the "1:1" setting is off (or the media already fills the screen). */
private const val DEFAULT_ZOOM = 2f

/** However small the media, pinching can zoom this far. */
private const val MIN_MAX_ZOOM = 6f

/** Zooming goes this far past one media pixel per screen pixel. */
private const val PAST_REAL_PIXELS = 2f

/** Zooms closer to fitted than this count as no zoom at all. */
private const val NO_ZOOM = 1.05f

/**
 * Largest pinch zoom (relative to the fitted size) for content of [contentWidth] × [contentHeight]
 * pixels on a [screenWidth] × [screenHeight] screen: at least 6×, twice real-pixel size (to look
 * closely at fine detail), and enough for the media to fill the screen both ways.
 */
internal fun maxZoomFor(contentWidth: Int, contentHeight: Int, screenWidth: Int, screenHeight: Int): Float {
    val shortScreen = min(screenWidth, screenHeight)
    val longContent = max(contentWidth, contentHeight)
    if (shortScreen <= 0 || longContent <= 0 || contentWidth <= 0 || contentHeight <= 0) return 8f
    val widthScale = screenWidth.toFloat() / contentWidth
    val heightScale = screenHeight.toFloat() / contentHeight
    val fill = max(widthScale, heightScale) / min(widthScale, heightScale)
    return maxOf(MIN_MAX_ZOOM, longContent.toFloat() / shortScreen * PAST_REAL_PIXELS, fill * 1.1f)
}

/**
 * Double tap for photos and videos.
 * - With [fillScreen] ("Allow 1:1 zooming in with two double taps"): zooms until the media fills
 *   the screen; the next double tap zooms back out. Media with room above and below (a wide video
 *   on an upright phone) grows until it is as tall as the screen, around the tapped spot. Media
 *   that is already as tall as the screen (a wide video on a phone turned sideways) grows until
 *   it is as wide as the screen too, around the middle, so the whole picture covers the screen
 *   rather than one part of it being blown up.
 * - Without it: 2× and back.
 */
internal class GalleriaDoubleTap(private val fillScreen: Boolean) : DoubleClickToZoomListener {
    @OptIn(ExperimentalTelephotoApi::class)
    override suspend fun onDoubleClick(state: ZoomableState, centroid: Offset) {
        val transformation = state.contentTransformation
        if (!transformation.isSpecified) return
        val base = transformation.scaleMetadata.initialScale.scaleX
        val userZoom = transformation.scaleMetadata.userZoom
        if (base <= 0f) return
        if (userZoom > NO_ZOOM) {
            state.resetZoom()
            return
        }
        val viewport = state.coordinateSystem.viewportSize
        @Suppress("DEPRECATION") // the replacement returns coordinate-space wrappers; plain bounds are all we need
        val fitted = state.transformedContentBounds.size / userZoom.coerceAtLeast(0.01f)
        val heightFill = if (fitted.height > 0f) viewport.height / fitted.height else 0f
        val widthFill = if (fitted.width > 0f) viewport.width / fitted.width else 0f
        // zoomTo() takes a factor of the real (pixel) size; base is the fitted scale.
        when {
            fillScreen && heightFill > NO_ZOOM -> state.zoomTo(zoomFactor = base * heightFill, centroid = centroid)
            fillScreen && widthFill > NO_ZOOM ->
                state.zoomTo(zoomFactor = base * widthFill, centroid = Offset(viewport.width / 2f, viewport.height / 2f))
            else -> state.zoomTo(zoomFactor = base * DEFAULT_ZOOM, centroid = centroid)
        }
    }
}

/**
 * Double-tap on a video, as in the video player:
 * - right in the middle of the screen, it plays or pauses ([togglePlay]) — zoomed in or not;
 * - with [skip] set (side taps don't change media), on either side it jumps back or ahead —
 *   zoomed in or not;
 * - anywhere else (above and below the middle, and the sides without skipping) it zooms like
 *   [zoom], in or back out.
 */
internal class VideoDoubleTap(
    private val zoom: DoubleClickToZoomListener,
    private val togglePlay: () -> (() -> Unit)?,
    private val skip: () -> ((forward: Boolean) -> Unit)?,
) : DoubleClickToZoomListener {
    @OptIn(ExperimentalTelephotoApi::class)
    override suspend fun onDoubleClick(state: ZoomableState, centroid: Offset) {
        val skipBy = skip()
        val viewport = state.coordinateSystem.viewportSize
        val width = viewport.width
        val height = viewport.height
        val toggle = togglePlay()
        if (toggle != null && width > 0f && height > 0f &&
            centroid.x in width * SKIP_SIDE..width * (1 - SKIP_SIDE) &&
            centroid.y in height * PLAY_TOP..height * (1 - PLAY_TOP)
        ) {
            return toggle()
        }
        if (skipBy != null && width > 0f) {
            when {
                centroid.x < width * SKIP_SIDE -> return skipBy(false)
                centroid.x > width * (1 - SKIP_SIDE) -> return skipBy(true)
            }
        }
        zoom.onDoubleClick(state, centroid)
    }
}

/** How much of each side of a video a skipping double-tap covers. */
private const val SKIP_SIDE = 0.35f

/**
 * The play / pause spot in the middle runs from this far down the screen to as far up from its
 * bottom (between the skipping sides); above and below it, a double-tap zooms.
 */
private const val PLAY_TOP = 0.32f

/** A pinch that ends within this much of filling the screen snaps to fill it. */
private const val FILL_SNAP = 1.15f

/**
 * Two-finger zoom on a video while the screen is sideways: let go after pinching out and the
 * video snaps to fill the whole screen (cropping its top and bottom, or sides, evenly); pinch in
 * and it snaps back to fitting. A pinch well past filling is left where it is. [startZoom] is the
 * zoom when the second finger came down. Independent of the "1:1" double-tap setting.
 */
@OptIn(ExperimentalTelephotoApi::class)
internal suspend fun snapVideoPinch(state: ZoomableState, startZoom: Float) {
    val transformation = state.contentTransformation
    if (!transformation.isSpecified) return
    val base = transformation.scaleMetadata.initialScale.scaleX
    val zoom = transformation.scaleMetadata.userZoom
    if (base <= 0f || zoom <= 0f) return
    val viewport = state.coordinateSystem.viewportSize
    @Suppress("DEPRECATION") // the replacement returns coordinate-space wrappers; plain bounds are all we need
    val fitted: Size = state.transformedContentBounds.size / zoom
    if (fitted.width <= 0f || fitted.height <= 0f) return
    val fill = max(viewport.width / fitted.width, viewport.height / fitted.height)
    if (fill <= NO_ZOOM) return // already fills the screen
    when {
        zoom > startZoom + 0.01f && zoom < fill * FILL_SNAP ->
            state.zoomTo(zoomFactor = base * fill, centroid = Offset(viewport.width / 2f, viewport.height / 2f))
        zoom < startZoom - 0.01f && zoom < fill -> state.resetZoom()
    }
}

/** The video's zoom now (1 = fitted). */
internal fun ZoomableState.userZoom(): Float {
    val transformation = contentTransformation
    return if (transformation.isSpecified) transformation.scaleMetadata.userZoom else 1f
}
