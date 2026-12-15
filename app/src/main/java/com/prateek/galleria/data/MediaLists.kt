package com.prateek.galleria.data

import com.prateek.galleria.data.MediaRepository.Companion.filterFor
import com.prateek.galleria.data.locked.LockedStore
import com.prateek.galleria.data.model.Album
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.model.MediaKind
import com.prateek.galleria.data.model.MediaSource
import com.prateek.galleria.data.model.ofKinds
import com.prateek.galleria.data.settings.AlbumSort
import com.prateek.galleria.data.settings.Exclusion
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.data.settings.Grouping
import com.prateek.galleria.data.settings.MediaView
import com.prateek.galleria.data.settings.NaturalOrder
import com.prateek.galleria.data.settings.SettingsRepository
import com.prateek.galleria.data.settings.SortOrder
import com.prateek.galleria.ui.components.GridEntry
import com.prateek.galleria.util.arrange
import com.prateek.galleria.util.withHeaders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** A list in display order plus the grouping it was arranged for. */
data class ArrangedMedia(val media: List<Media>, val sort: SortOrder, val grouping: Grouping) {
    fun entries(): List<GridEntry> = withHeaders(media, sort, grouping)
}

/**
 * Applies the user's sort, grouping and "Filter media" choice to any [MediaSource]. Grids and
 * the viewer both read from here, so the viewer's swipe order is always the order the grid showed.
 */
class MediaLists(
    private val repository: MediaRepository,
    private val settings: SettingsRepository,
    private val covers: AlbumCovers,
    private val locked: LockedStore,
) {
    fun observe(source: MediaSource): Flow<ArrangedMedia> = if (source is MediaSource.Locked) {
        // A Lock Folder album: newest first, as its grid shows it.
        locked.albums.filterNotNull().map { albums ->
            ArrangedMedia(albums.firstOrNull { it.id == source.albumId }?.media.orEmpty(), SortOrder(), Grouping.NONE)
        }.distinctUntilChanged()
    } else {
        library(source)
    }

    private fun library(source: MediaSource): Flow<ArrangedMedia> = combine(
        repository.media.filterNotNull(),
        settings.flow,
    ) { all, s ->
        val view = s.viewFor(source)
        val grouping = groupingFor(source, view.grouping)
        // The Videos page shows every video, whatever "Filter media" hides elsewhere.
        val kinds = if (source == MediaSource.Videos || source is MediaSource.FolderVideos) MediaKind.ALL else s.shownKinds
        val arranged = arrange(all.withoutFolders(s.exclusion).filterFor(source).ofKinds(kinds), view.sort, grouping)
        // Search results: closest matches first, each rank in the chosen sort order (and, grouped
        // by folder, within each folder).
        val media = when {
            source !is MediaSource.Search -> arranged
            grouping == Grouping.FOLDER -> {
                val search = MediaSearch(source.query)
                arranged.groupBy { it.bucketName }.values.flatMap(search::ranked)
            }
            else -> MediaSearch(source.query).ranked(arranged)
        }
        ArrangedMedia(media, view.sort, grouping)
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    /** What the Albums page depends on, so unrelated settings changes don't rebuild it. */
    private data class AlbumsView(
        val view: MediaView,
        val folderViews: Map<Long, MediaView>,
        val albumSort: AlbumSort,
        val kinds: Set<MediaKind>,
        val excluded: Exclusion,
    )

    /**
     * The folders that have something to show, each with its artwork: the item the user chose
     * ("Select artwork"), or else the item at the top of the album as it is sorted.
     */
    val albums: Flow<List<Album>> = combine(
        repository.media.filterNotNull(),
        settings.flow.map { AlbumsView(it.albumsView, it.folderViews, it.albumSort, it.shownKinds, it.exclusion) }.distinctUntilChanged(),
        covers.chosen,
    ) { all, view, chosen ->
        val shown = all.withoutFolders(view.excluded).ofKinds(view.kinds)
        val byAlbum = shown.groupBy { it.bucketId }
        val albums = MediaRepository.buildAlbums(shown).map { album ->
            val items = byAlbum[album.bucketId].orEmpty()
            // The album's own order ("This Folder Only") decides its top item too.
            val own = view.folderViews[album.bucketId] ?: view.view
            val grouping = groupingFor(MediaSource.Album(album.bucketId), own.grouping)
            album.copy(cover = coverOf(items, chosen[album.bucketId]) { arrange(items, own.sort, grouping).firstOrNull() } ?: album.cover)
        }
        when (view.albumSort) {
            AlbumSort.LATEST -> albums
            AlbumSort.NAME -> albums.sortedWith { a, b -> NaturalOrder.compare(a.name, b.name) }
            AlbumSort.COUNT -> albums.sortedByDescending { it.count }
        }
    }.flowOn(Dispatchers.Default)

    private fun groupingFor(source: MediaSource, grouping: Grouping): Grouping = when (source) {
        // Search results: one flat list, or grouped by folder (their own Media Order).
        is MediaSource.Search -> if (grouping == Grouping.FOLDER) Grouping.FOLDER else Grouping.NONE
        // Grouping a single folder by folder is meaningless.
        is MediaSource.Album, is MediaSource.FolderVideos -> if (grouping == Grouping.FOLDER) Grouping.NONE else grouping
        else -> grouping
    }

    companion object {
        /** Everything outside the "Excluded Folders". */
        fun List<Media>.withoutFolders(excluded: Exclusion): List<Media> =
            if (excluded.isEmpty) this else filterNot(excluded::hides)

        /** Everything outside these folders (by id). */
        fun List<Media>.withoutFolders(excluded: Set<Long>): List<Media> = withoutFolders(Exclusion(excluded, emptySet()))

        /**
         * An album's artwork: the chosen item while it is still in the album (and shown), else the
         * default, [top] (the item at the top of the album).
         */
        inline fun coverOf(items: List<Media>, chosenId: Long?, top: () -> Media?): Media? =
            chosenId?.let { id -> items.firstOrNull { it.id == id } } ?: top()
    }
}

/** Where a page's own "Media Order" is kept: an album's id, Favorites' key, or none. */
val MediaSource.viewKey: Long?
    get() = when (this) {
        is MediaSource.Album -> bucketId
        MediaSource.Favorites -> GallerySettings.FAVORITES_KEY
        else -> null
    }

/**
 * How [source] is arranged: each page its own way (Galleria, the Videos page's All tab, its
 * folders, the albums, search results).
 */
fun GallerySettings.viewFor(source: MediaSource): MediaView = when (source) {
    MediaSource.Videos -> videosView
    is MediaSource.Search -> searchView
    is MediaSource.FolderVideos -> videoFoldersView
    else -> viewOf(source.viewKey)
}
