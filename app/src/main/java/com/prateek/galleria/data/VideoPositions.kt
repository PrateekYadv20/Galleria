package com.prateek.galleria.data

import android.content.Context
import androidx.core.content.edit

/** Last playback position per video, for "Remember last video playback position". */
class VideoPositions(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("video_positions", Context.MODE_PRIVATE)

    fun get(mediaId: Long): Long = prefs.getLong(mediaId.toString(), 0L)

    /** Saves [positionMs], or forgets it when the video was barely started or nearly finished. */
    fun save(mediaId: Long, positionMs: Long, durationMs: Long) {
        val worthKeeping = positionMs > MIN_MS && (durationMs <= 0 || positionMs < durationMs - END_MARGIN_MS)
        prefs.edit {
            if (worthKeeping) putLong(mediaId.toString(), positionMs) else remove(mediaId.toString())
        }
    }

    private companion object {
        const val MIN_MS = 3_000L
        const val END_MARGIN_MS = 2_000L
    }
}
