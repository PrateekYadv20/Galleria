package com.prateek.galleria.ui.transition

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.prateek.galleria.data.model.MediaSource

/** The enter/exit scope of the current nav destination. */
val LocalNavAnimatedVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** True while the current screen is still opening or closing. */
@Composable
fun isScreenTransitionRunning(): Boolean {
    val transition = LocalNavAnimatedVisibilityScope.current?.transition ?: return false
    return transition.currentState != transition.targetState
}

/** True from the moment the current screen starts closing (it is on its way out). */
@Composable
fun isScreenClosing(): Boolean =
    LocalNavAnimatedVisibilityScope.current?.transition?.targetState == EnterExitState.PostExit

/**
 * Remembers which item the viewer was showing when it closed, so the grid it returns to can
 * bring that tile into view.
 */
class ViewerReturn {
    private var source: MediaSource? = null
    private var mediaId: Long? = null

    /** The item the viewer shows now (or showed last); unlike [take], reading it keeps it. */
    var shownId: Long? = null
        private set

    fun set(source: MediaSource, mediaId: Long) {
        this.source = source
        this.mediaId = mediaId
        shownId = mediaId
    }

    /** The item to reveal for a grid showing [source]; consumed once read. */
    fun take(source: MediaSource): Long? {
        if (this.source != source) return null
        return mediaId.also {
            this.source = null
            mediaId = null
        }
    }
}

val LocalViewerReturn = staticCompositionLocalOf { ViewerReturn() }

/** The item a grid for [source] should reveal when it is (re)created after the viewer closes. */
@Composable
fun rememberRevealId(source: MediaSource): Long? {
    val holder = LocalViewerReturn.current
    return remember { holder.take(source) }
}
