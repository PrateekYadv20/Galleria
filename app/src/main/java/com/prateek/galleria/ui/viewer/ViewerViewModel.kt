package com.prateek.galleria.ui.viewer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.prateek.galleria.data.MediaLists
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.model.MediaSource
import com.prateek.galleria.ui.navigation.ViewerRoute
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * The pager's pages are `lists.observe(source)`: the very same list the grid showed.
 * Opened from search, that list *is* the search results, so swiping never leaves them.
 */
class ViewerViewModel(lists: MediaLists, private val handle: SavedStateHandle) : ViewModel() {
    private val route = handle.toRoute<ViewerRoute>()
    val source: MediaSource = MediaSource.decode(route.source)

    val items: StateFlow<List<Media>?> = lists.observe(source)
        .map { it.media }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Survives rotation and process death so we reopen on the same photo. */
    var currentId: Long
        get() = handle[KEY_CURRENT] ?: route.mediaId
        set(value) {
            handle[KEY_CURRENT] = value
        }

    private companion object {
        const val KEY_CURRENT = "current"
    }
}
