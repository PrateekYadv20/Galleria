package com.prateek.galleria.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

/** A grid of any [com.prateek.galleria.data.model.MediaSource] (an album, Favorites…). */
@Serializable
data class CollectionRoute(val source: String, val title: String)

/**
 * Search; with [within] (an encoded [com.prateek.galleria.data.model.MediaSource]: an album or
 * Favorites) only inside that page, whose [title] the field shows.
 */
@Serializable
data class SearchRoute(val within: String? = null, val title: String? = null)

@Serializable
data object RecycleBinRoute

/** [source] is an encoded [com.prateek.galleria.data.model.MediaSource]. */
@Serializable
data class ViewerRoute(val source: String, val mediaId: Long)

/** The Videos page's player, stepping through [source] (an encoded MediaSource) from [mediaId]. */
@Serializable
data class VideoPlayerRoute(val source: String, val mediaId: Long)

/** A file another app opened that Galleria's library doesn't have ([uri] and its MIME type). */
@Serializable
data class ExternalViewerRoute(val uri: String, val mimeType: String)

@Serializable
data object SettingsRoute

/** One page of Settings; [page] is a [com.prateek.galleria.ui.settings.SettingsPage] name. */
@Serializable
data class SettingsPageRoute(val page: String)

/** Lock Folder (asks for its password first; items sent there wait in its LockRequests). */
@Serializable
data object LockFolderRoute

/** One album inside Lock Folder ([albumId] there). */
@Serializable
data class LockedAlbumRoute(val albumId: String)

/**
 * Cleanup: [source]'s photos and videos (an encoded [com.prateek.galleria.data.model.MediaSource])
 * one at a time, each flicked up into the bin or kept, then the bin deleted in one go.
 */
@Serializable
data class CleanupRoute(val source: String)
