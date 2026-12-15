package com.prateek.galleria.ui.viewer

import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToLong

/** How finely the seek bar scrubs: set by how far the finger has slid up off the bar. */
enum class SeekMode { NORMAL, PRECISE, FRAMES }

/**
 * Turns finger movement along the seek bar into a video position.
 *
 * - [SeekMode.NORMAL]: the thumb follows the finger.
 * - [SeekMode.PRECISE]: about one second for every [secondPx] moved.
 * - [SeekMode.FRAMES]: one frame for every [framePx] moved, landing on whole frames.
 *
 * The slow modes are never faster than the normal one (short videos). Coming back to normal
 * after a slow mode, the thumb carries on from where it is instead of jumping to the finger,
 * and still reaches both ends of the bar.
 */
internal class Scrubber(
    private val durationMs: Long,
    private val widthPx: Float,
    private val secondPx: Float,
    private val framePx: Float,
    frameRate: Float,
    startFraction: Float,
) {
    private val frameMs = 1000.0 / frameRate
    private val normalMsPerPx = durationMs / widthPx.toDouble()

    /** Where the thumb is (ms), before snapping to a frame. */
    private var positionMs = startFraction.toDouble() * durationMs
    private var mode = SeekMode.NORMAL
    private var snapToFrame = false

    /** In normal mode, the finger at [anchorX] (fraction of the width) points at [anchorP]. */
    private var anchorX = startFraction.toDouble()
    private var anchorP = startFraction.toDouble()

    /** Where to seek (fraction of the duration). */
    val fraction: Float
        get() = (targetMs / durationMs).toFloat().coerceIn(0f, 1f)

    /** Where to seek (ms). Frame by frame: just before the frame, so the player lands on it. */
    val targetMs: Double
        get() {
            if (!snapToFrame) return positionMs
            val frame = floor(positionMs / frameMs + 0.5)
            return ((frame - 0.5) * frameMs).coerceAtLeast(0.0)
        }

    /** The time to show: the frame's own time, frame by frame. */
    val shownMs: Long
        get() = if (snapToFrame) (floor(positionMs / frameMs + 0.5) * frameMs).roundToLong() else positionMs.roundToLong()

    /** The finger moved to [x] (px), [dx] since the last move. */
    fun move(x: Float, dx: Float, newMode: SeekMode) {
        if (newMode == SeekMode.NORMAL && mode != SeekMode.NORMAL) {
            anchorX = (x / widthPx).toDouble().coerceIn(0.0, 1.0)
            anchorP = positionMs / durationMs
        }
        mode = newMode
        snapToFrame = newMode == SeekMode.FRAMES
        positionMs = when (newMode) {
            SeekMode.NORMAL -> follow((x / widthPx).toDouble().coerceIn(0.0, 1.0)) * durationMs
            SeekMode.PRECISE -> positionMs + dx * min(normalMsPerPx, 1000.0 / secondPx)
            SeekMode.FRAMES -> positionMs + dx * min(normalMsPerPx, frameMs / framePx)
        }.coerceIn(0.0, durationMs.toDouble())
    }

    /** The finger at [f] points here: through the anchor, out to both ends. */
    private fun follow(f: Double): Double = when {
        f <= anchorX -> if (anchorX <= 0.0) anchorP else f / anchorX * anchorP
        anchorX >= 1.0 -> anchorP
        else -> anchorP + (f - anchorX) / (1 - anchorX) * (1 - anchorP)
    }
}
