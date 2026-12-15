package com.prateek.galleria.data

import android.content.Context
import androidx.core.content.edit
import com.prateek.galleria.data.settings.GallerySettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Album artwork the user picked ("Select artwork"), by album (bucket) id, and Favorites' under
 * [FAVORITES]. An album without an entry here uses its default artwork: the item at the top of
 * the album (for Favorites, the newest favourite).
 */
class AlbumCovers(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("album_covers", Context.MODE_PRIVATE)
    private val _chosen = MutableStateFlow(
        prefs.all.mapNotNull { (key, value) ->
            val bucketId = key.toLongOrNull() ?: return@mapNotNull null
            (value as? Long)?.let { bucketId to it }
        }.toMap(),
    )

    /** Album id → id of the item chosen as its artwork. */
    val chosen: StateFlow<Map<Long, Long>> = _chosen.asStateFlow()

    fun select(bucketId: Long, mediaId: Long) {
        prefs.edit { putLong(bucketId.toString(), mediaId) }
        _chosen.update { it + (bucketId to mediaId) }
    }

    fun useDefault(bucketId: Long) {
        prefs.edit { remove(bucketId.toString()) }
        _chosen.update { it - bucketId }
    }

    companion object {
        /**
         * Stands in for an album id to keep Favorites' artwork alongside the albums'. Real bucket
         * ids are hashes in Int range, so this one can't clash.
         */
        const val FAVORITES: Long = GallerySettings.FAVORITES_KEY
    }
}
