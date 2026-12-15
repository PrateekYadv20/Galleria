package com.prateek.galleria.ui.viewer

import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.util.lerp
import kotlin.math.max

/** Without a tile to fly to (opened from another app, zoomed in, tile off screen): this small, faded. */
private const val FALLBACK_SCALE = 0.88f

/**
 * Places the viewer's pages:
 * - opening and closing ([progress] 0 = in the grid tile, 1 = full screen), the media grows out of
 *   its tile and shrinks back into it — scaled and moved, and cropped from its fitted shape to
 *   the tile's square, like the grid's centre-cropped thumbnail;
 * - dragged by swipe-to-close ([swipe]): moved and shrunk with the finger;
 * - with the details panel up ([info]): moved up out of its way.
 * Closing after a swipe starts from wherever the finger left the media.
 */
@Stable
internal class ViewerHero(
    private val swipe: SwipeToCloseState,
    private val info: InfoPanelState,
) {
    /** Where the viewer is in the window (the tiles report window coordinates). */
    private var origin = Offset.Zero

    var progress: () -> Float = { 1f }

    /** The current item's tile in window coordinates, or null to fade instead. */
    var tile: () -> Rect? = { null }

    /** The current item's shape (width / height), or null if unknown. */
    var aspect: () -> Float? = { null }

    private class Frame(val scale: Float, val tx: Float, val ty: Float, val alpha: Float, val clip: Rect?)

    private fun frame(size: Size): Frame {
        val p = progress().coerceIn(0f, 1f)
        val fitted = aspect()?.takeIf { it > 0f && size.width > 0f && size.height > 0f }?.let { fittedRect(it, size.width, size.height) }
        val restScale = swipe.scale
        val restX = swipe.offset.x
        val restY = swipe.offset.y - info.mediaShift(fitted, size.height)
        if (p >= 1f) return Frame(restScale, restX, restY, 1f, null)

        val screen = Rect(Offset.Zero, size)
        val target = tile()?.translate(-origin)?.takeIf { !it.isEmpty && it.overlaps(screen) }
        if (target == null || fitted == null) {
            return Frame(restScale * lerp(FALLBACK_SCALE, 1f, p), restX, restY, p, null)
        }
        // In the tile, the media is drawn big enough to cover it (centre crop) and clipped to it.
        val cropScale = max(target.width / fitted.width, target.height / fitted.height)
        val center = screen.center
        val restClip = Rect(
            center + (fitted.topLeft - center) * restScale + Offset(restX, restY),
            fitted.size * restScale,
        )
        return Frame(
            scale = lerp(cropScale, restScale, p),
            tx = lerp(target.center.x - center.x, restX, p),
            ty = lerp(target.center.y - center.y, restY, p),
            alpha = 1f,
            clip = lerp(target, restClip, p),
        )
    }

    fun Modifier.place(): Modifier = this
        .onGloballyPositioned { origin = it.positionInWindow() }
        .drawWithContent {
            val clip = frame(size).clip
            if (clip == null) {
                drawContent()
            } else {
                clipRect(clip.left, clip.top, clip.right, clip.bottom) { this@drawWithContent.drawContent() }
            }
        }
        .graphicsLayer {
            val f = frame(size)
            scaleX = f.scale
            scaleY = f.scale
            translationX = f.tx
            translationY = f.ty
            alpha = f.alpha
        }
}

private fun lerp(a: Rect, b: Rect, t: Float): Rect = Rect(
    lerp(a.left, b.left, t),
    lerp(a.top, b.top, t),
    lerp(a.right, b.right, t),
    lerp(a.bottom, b.bottom, t),
)
