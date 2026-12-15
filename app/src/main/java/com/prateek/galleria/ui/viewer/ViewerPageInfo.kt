package com.prateek.galleria.ui.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import me.saket.telephoto.zoomable.ZoomableState

/**
 * What the viewer needs to know about each page it holds (by media id), told by the pages:
 * - whether it is zoomed in (swiping down to close leaves zoomed media alone: the finger pans it),
 * - the shape of the media as shown (width / height), for "Rotate fullscreen media by: Aspect
 *   ratio"; null until the page really knows it (the full photo is on screen, the video's first
 *   frame is decoded), so the screen never turns on a guess.
 */
@Stable
internal class ViewerPageInfo {
    private class Page(val zoomed: () -> Boolean, val aspect: () -> Float?)

    // Snapshot state, so readers (snapshotFlow) hear about pages arriving and leaving.
    private val pages = mutableStateMapOf<Long, Page>()

    fun isZoomed(id: Long): Boolean = pages[id]?.zoomed?.invoke() == true

    fun aspect(id: Long): Float? = pages[id]?.aspect?.invoke()

    @Composable
    fun Report(id: Long, zoomed: () -> Boolean, aspect: () -> Float?) {
        val currentZoomed = rememberUpdatedState(zoomed)
        val currentAspect = rememberUpdatedState(aspect)
        DisposableEffect(id) {
            val page = Page(zoomed = { currentZoomed.value() }, aspect = { currentAspect.value() })
            pages[id] = page
            onDispose { if (pages[id] === page) pages.remove(id) }
        }
    }
}

internal val LocalViewerPageInfo = staticCompositionLocalOf<ViewerPageInfo?> { null }

/** Tells the viewer about this page; see [ViewerPageInfo]. */
@Composable
internal fun ReportPageInfo(id: Long, zoomState: ZoomableState, aspect: () -> Float?) {
    LocalViewerPageInfo.current?.Report(id, zoomed = { zoomState.isZoomedIn() }, aspect = aspect)
}

/** Zoomed in past the fitted size (pinch or double tap). */
internal fun ZoomableState.isZoomedIn(): Boolean {
    val transformation = contentTransformation
    return transformation.isSpecified && transformation.scaleMetadata.userZoom > 1.01f
}
