package com.prateek.galleria.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Galleria's own icons, drawn on Material's 24 × 24 grid with outlined strokes so they sit with the rest. */
object GalleriaIcons {
    /** The Albums page in the page drop-down: a 2 × 2 grid of album tiles, like the page itself. */
    val Albums: ImageVector by lazy {
        ImageVector.Builder("Galleria.Albums", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                roundRect(3.5f, 3.5f, 10.5f, 10.5f, 2.2f)
                roundRect(13.5f, 3.5f, 20.5f, 10.5f, 2.2f)
                roundRect(3.5f, 13.5f, 10.5f, 20.5f, 2.2f)
                roundRect(13.5f, 13.5f, 20.5f, 20.5f, 2.2f)
            }
        }.build()
    }

    /** "Screenshot" (a video frame): a square viewfinder, four rounded corners around a dot. */
    val FrameCapture: ImageVector by lazy {
        ImageVector.Builder("Galleria.FrameCapture", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Top left, top right, bottom right, bottom left.
                moveTo(3.5f, 9f)
                lineTo(3.5f, 6.5f)
                arcTo(3f, 3f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6.5f, 3.5f)
                lineTo(9f, 3.5f)
                moveTo(15f, 3.5f)
                lineTo(17.5f, 3.5f)
                arcTo(3f, 3f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.5f, 6.5f)
                lineTo(20.5f, 9f)
                moveTo(20.5f, 15f)
                lineTo(20.5f, 17.5f)
                arcTo(3f, 3f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.5f, 20.5f)
                lineTo(15f, 20.5f)
                moveTo(9f, 20.5f)
                lineTo(6.5f, 20.5f)
                arcTo(3f, 3f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3.5f, 17.5f)
                lineTo(3.5f, 15f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 8.8f)
                arcTo(3.2f, 3.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 15.2f)
                arcTo(3.2f, 3.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 8.8f)
                close()
            }
        }.build()
    }
}

private fun PathBuilder.roundRect(left: Float, top: Float, right: Float, bottom: Float, radius: Float) {
    moveTo(left + radius, top)
    lineTo(right - radius, top)
    arcTo(radius, radius, 0f, isMoreThanHalf = false, isPositiveArc = true, right, top + radius)
    lineTo(right, bottom - radius)
    arcTo(radius, radius, 0f, isMoreThanHalf = false, isPositiveArc = true, right - radius, bottom)
    lineTo(left + radius, bottom)
    arcTo(radius, radius, 0f, isMoreThanHalf = false, isPositiveArc = true, left, bottom - radius)
    lineTo(left, top + radius)
    arcTo(radius, radius, 0f, isMoreThanHalf = false, isPositiveArc = true, left + radius, top)
    close()
}
