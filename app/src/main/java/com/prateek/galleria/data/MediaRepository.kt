package com.prateek.galleria.data

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.prateek.galleria.data.model.Album
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.model.MediaFilter
import com.prateek.galleria.data.model.MediaSource
import com.prateek.galleria.data.source.MediaStoreSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlinx.coroutines.withContext

/**
 * Single in-memory snapshot of the device's media, refreshed when MediaStore changes.
 *
 * Every screen derives its list from this snapshot through [observe], so the grid a user taps
 * in and the viewer they land in always see the same items in the same order.
 */
class MediaRepository(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val source = MediaStoreSource(appContext.contentResolver)

    private val _media = MutableStateFlow<List<Media>?>(null)

    /** All visible media, newest first. `null` until the first load finishes. */
    val media: StateFlow<List<Media>?> = _media.asStateFlow()

    val albums: StateFlow<List<Album>?> = _media
        .filterNotNull()
        .map(::buildAlbums)
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, null)

    private val _version = MutableStateFlow(0)

    /** Bumps after every MediaStore re-read, even if visible media didn't change (e.g. the bin did). */
    val version: StateFlow<Int> = _version.asStateFlow()

    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)
    private var observerRegistered = false

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = refresh()
        override fun onChange(selfChange: Boolean, uri: Uri?) = refresh()
    }

    init {
        scope.launch(Dispatchers.IO) {
            for (request in refreshRequests) {
                _media.value = runCatching { source.queryAll() }.getOrElse { emptyList() }
                _version.value++
                // Coalesce bursts of MediaStore notifications (e.g. a camera burst or bulk copy).
                delay(REFRESH_COALESCE_MS)
            }
        }
    }

    /** Re-reads MediaStore. Cheap to call repeatedly; requests are coalesced. */
    fun refresh() {
        if (!observerRegistered) {
            observerRegistered = true
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Files.getContentUri("external")
            }
            appContext.contentResolver.registerContentObserver(uri, true, observer)
        }
        refreshRequests.trySend(Unit)
    }

    /**
     * Pull-to-refresh: asks Android's media scanner to look through the usual photo and video
     * folders again (picking up files copied in without being indexed), then re-reads MediaStore.
     * Returns once the new list is in, or after [RESCAN_TIMEOUT_MS] at the latest.
     */
    suspend fun rescan() {
        val folders = listOf(
            Environment.DIRECTORY_DCIM,
            Environment.DIRECTORY_PICTURES,
            Environment.DIRECTORY_MOVIES,
            Environment.DIRECTORY_DOWNLOADS,
        ).map { Environment.getExternalStoragePublicDirectory(it).path }
        withTimeoutOrNull(RESCAN_TIMEOUT_MS) {
            suspendCancellableCoroutine { done ->
                var left = folders.size
                MediaScannerConnection.scanFile(appContext, folders.toTypedArray(), null) { _, _ ->
                    synchronized(this@MediaRepository) {
                        if (--left == 0 && done.isActive) done.resume(Unit)
                    }
                }
            }
        }
        val before = _version.value
        refresh()
        withTimeoutOrNull(RESCAN_TIMEOUT_MS) { version.first { it > before } }
    }

    /** Recycle bin contents (Android 11+; empty before). */
    suspend fun loadTrash(): List<Media> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { source.queryTrashed() }.getOrElse { emptyList() }
        } else {
            emptyList()
        }
    }

    /** The ordered list of media for [source]. Used by grids and by the viewer pager. */
    fun observe(source: MediaSource): Flow<List<Media>> = _media
        .filterNotNull()
        .map { all -> all.filterFor(source) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    companion object {
        private const val REFRESH_COALESCE_MS = 400L
        private const val RESCAN_TIMEOUT_MS = 10_000L

        fun List<Media>.filterFor(source: MediaSource): List<Media> = when (source) {
            MediaSource.All -> this
            is MediaSource.Album -> filter { it.bucketId == source.bucketId }
            MediaSource.Favorites -> filter { it.isFavorite }
            MediaSource.Videos -> filter { it.isVideo }
            is MediaSource.FolderVideos -> filter { it.isVideo && it.bucketId == source.bucketId }
            is MediaSource.Search -> (source.within?.let { filterFor(it) } ?: this).search(source.query, source.filter)
            // Never part of the library: [MediaLists] reads it from the Lock Folder.
            is MediaSource.Locked -> emptyList()
        }

        /** Items that pass [filter] and match every word of [query] (see [MediaSearch]). */
        fun List<Media>.search(query: String, filter: MediaFilter): List<Media> {
            val search = MediaSearch(query)
            return filter { media -> filter.matches(media) && search.matches(media) }
        }

        fun buildAlbums(all: List<Media>): List<Album> {
            data class Acc(val first: Media, var count: Int)

            val byBucket = LinkedHashMap<Long, Acc>()
            for (media in all) {
                val acc = byBucket[media.bucketId]
                if (acc == null) byBucket[media.bucketId] = Acc(media, 1) else acc.count++
            }
            return byBucket.values
                .map { (cover, count) ->
                    Album(
                        bucketId = cover.bucketId,
                        name = cover.bucketName,
                        relativePath = cover.relativePath,
                        cover = cover,
                        count = count,
                        latest = cover.dateTaken,
                    )
                }
                .sortedByDescending { it.latest }
        }
    }
}
