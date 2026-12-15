package com.prateek.galleria.ui.collection

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified

/**
 * The album name's glide from the header into the top bar. As the header scrolls up, the big
 * name keeps pace with it, then slows, shrinks and slides over until it sits exactly on the top
 * bar's title, which takes over. Everything is read while drawing, so scrolling never recomposes.
 *
 * Positions are in root coordinates, measured once each (they don't move while scrolling):
 * where the grid starts, where the name sits inside the header, and where the bar's title is.
 */
@Stable
internal class TitleJoin {
    /** Top of the grid. */
    var gridTop by mutableFloatStateOf(Float.NaN)

    /** The header name: its left edge, its top inside the header, and its baseline. */
    var headerLeft by mutableFloatStateOf(Float.NaN)
    var headerTop by mutableFloatStateOf(Float.NaN)
    var headerBaseline by mutableFloatStateOf(Float.NaN)

    /** False while the header name wraps onto two lines, which the bar's one line can't match. */
    var headerOneLine by mutableStateOf(true)

    /** The top bar title: its top-left corner and its baseline. */
    var barTitle by mutableStateOf(Offset.Unspecified)
    var barBaseline by mutableFloatStateOf(Float.NaN)

    /** Where the overlay that draws the gliding name starts. */
    var overlayOrigin by mutableStateOf(Offset.Unspecified)

    val ready: Boolean
        get() = headerOneLine && !gridTop.isNaN() && !headerLeft.isNaN() && !headerTop.isNaN() &&
            !headerBaseline.isNaN() && barTitle.isSpecified && !barBaseline.isNaN() && overlayOrigin.isSpecified

    /**
     * 0 while the name is still well below the bar, 1 once it has reached the bar's title. It
     * covers the last [range] px of the header name's way up.
     */
    fun progress(state: LazyGridState, range: Float): Float {
        if (state.firstVisibleItemIndex > 0) return 1f
        val baseline = gridTop - state.firstVisibleItemScrollOffset + headerTop + headerBaseline
        val gap = baseline - (barTitle.y + barBaseline)
        return ((range - gap) / range).coerceIn(0f, 1f)
    }
}

/**
 * How far along the glide is, eased: 0 at the start, 1 at the bar. Starts at the scroll's own
 * speed (so the name doesn't jump ahead of the content) and settles gently into the bar.
 */
internal fun glide(progress: Float): Float {
    val t = 1f - progress
    return 1f - (2 * t * t - t * t * t)
}

/** 0 until [from], 1 from [to], smooth in between. */
internal fun smoothStep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}
