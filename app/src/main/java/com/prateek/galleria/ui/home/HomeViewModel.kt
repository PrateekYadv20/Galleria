package com.prateek.galleria.ui.home

import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prateek.galleria.data.AlbumCovers
import com.prateek.galleria.data.MediaLists
import com.prateek.galleria.data.MediaLists.Companion.withoutFolders
import com.prateek.galleria.data.MediaRepository
import com.prateek.galleria.data.model.Album
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.model.MediaSource
import com.prateek.galleria.data.model.ofKinds
import com.prateek.galleria.data.settings.SettingsRepository
import com.prateek.galleria.ui.components.GridEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

data class TimelineUi(val media: List<Media>, val entries: List<GridEntry>)

/** Favorites or the recycle bin, shown on the Albums page like a folder. */
@Immutable
data class SpecialAlbum(val cover: Media?, val count: Int)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    lists: MediaLists,
    private val repository: MediaRepository,
    val settings: SettingsRepository,
    private val covers: AlbumCovers,
) : ViewModel() {

    /** Pull-to-refresh is running. */
    var refreshing by mutableStateOf(false)
        private set

    /** Pull-to-refresh: rescans the media folders and reloads, keeping the spinner up at least a moment. */
    fun refreshLibrary() {
        if (refreshing) return
        refreshing = true
        viewModelScope.launch {
            val started = System.currentTimeMillis()
            runCatching { repository.rescan() }
            delay((MIN_REFRESH_MS - (System.currentTimeMillis() - started)).coerceAtLeast(0))
            refreshing = false
        }
    }

    /** All media in the user's sort/grouping; `null` while the first scan runs. */
    val timeline: StateFlow<TimelineUi?> = lists.observe(MediaSource.All)
        .map { TimelineUi(it.media, it.entries()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Every video, for the Videos page; `null` while the first scan runs. */
    val videos: StateFlow<TimelineUi?> = lists.observe(MediaSource.Videos)
        .map { TimelineUi(it.media, it.entries()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val albums: StateFlow<List<Album>?> = lists.albums
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The Favorites album, or `null` while nothing is starred. */
    val favorites: StateFlow<SpecialAlbum?> = combine(
        repository.media.filterNotNull(),
        settings.flow.map { it.shownKinds to it.exclusion }.distinctUntilChanged(),
        covers.chosen.map { it[AlbumCovers.FAVORITES] }.distinctUntilChanged(),
    ) { all, (kinds, excluded), chosenId ->
        val starred = all.filter { it.isFavorite }.withoutFolders(excluded).ofKinds(kinds)
        if (starred.isEmpty()) {
            null
        } else {
            // The artwork picked for Favorites (while it's still a favourite), else the newest one.
            SpecialAlbum(MediaLists.coverOf(starred, chosenId) { starred.maxBy { it.dateTaken } }, starred.size)
        }
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * The recycle bin album when "Show the recycle bin on the albums page" is on and something
     * is in it, else `null`.
     */
    val recycleBin: StateFlow<SpecialAlbum?> = settings.flow
        .map { it.showRecycleBinInAlbums && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R }
        .distinctUntilChanged()
        .flatMapLatest { show ->
            if (!show) {
                flowOf(null)
            } else {
                // Reloaded after every MediaStore change, so deletes and restores show up at once.
                repository.version.mapLatest {
                    val trash = repository.loadTrash()
                    if (trash.isEmpty()) null else SpecialAlbum(trash.maxByOrNull { it.dateModified }, trash.size)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** The pull-to-refresh spinner shows at least this long, so a quick reload still reads as one. */
private const val MIN_REFRESH_MS = 900L
