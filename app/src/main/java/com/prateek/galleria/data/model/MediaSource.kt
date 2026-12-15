package com.prateek.galleria.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Describes *which list* of media a screen shows. The viewer receives the same source as the
 * screen it was opened from, so left/right swipes walk exactly that list: an album's order,
 * the timeline's order, or — when opened from search — only the search results.
 */
@Serializable
sealed interface MediaSource {
    @Serializable
    @SerialName("all")
    data object All : MediaSource

    @Serializable
    @SerialName("album")
    data class Album(val bucketId: Long) : MediaSource

    @Serializable
    @SerialName("search")
    data class Search(
        val query: String,
        val filter: MediaFilter = MediaFilter.ALL,
        /** Searching inside one album (or Favorites) only; null searches everything. */
        val within: MediaSource? = null,
    ) : MediaSource

    @Serializable
    @SerialName("favorites")
    data object Favorites : MediaSource

    /** The Videos page: every video, whatever "Filter media" shows elsewhere. */
    @Serializable
    @SerialName("videos")
    data object Videos : MediaSource

    /** One folder's videos, opened from the Videos page's Folders tab. */
    @Serializable
    @SerialName("folder_videos")
    data class FolderVideos(val bucketId: Long) : MediaSource

    /** One album inside the Lock Folder (its [albumId] there), shown only while it is unlocked. */
    @Serializable
    @SerialName("locked")
    data class Locked(val albumId: String) : MediaSource

    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        fun decode(value: String): MediaSource = json.decodeFromString(serializer(), value)
    }
}
