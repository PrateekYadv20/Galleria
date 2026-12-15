package com.prateek.galleria.ui.cleanup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.prateek.galleria.data.MediaLists
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.model.MediaSource
import com.prateek.galleria.ui.navigation.CleanupRoute
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Cleanup's state: the items being gone through, where it is, and what's in the bin. The bin is
 * only a list here; nothing is deleted until "Delete" in the bin's sheet. Kept across rotation
 * (and, through the [SavedStateHandle], a process restart).
 */
class CleanupViewModel(lists: MediaLists, private val handle: SavedStateHandle) : ViewModel() {
    val source: MediaSource = MediaSource.decode(handle.toRoute<CleanupRoute>().source)

    /**
     * The page's items as they were when Cleanup opened, in its order. Taken once, so nothing
     * shifts under the finger while going through them.
     */
    var items: List<Media>? by mutableStateOf(null)
        private set

    private var indexState by mutableIntStateOf(handle[KEY_INDEX] ?: 0)

    /** The item on screen, as an index into [items]. */
    var index: Int
        get() = indexState
        set(value) {
            indexState = value
            handle[KEY_INDEX] = value
        }

    /** The ids in the bin, in the order they went in (Undo takes out the last one). */
    val bin: SnapshotStateList<Long> = mutableStateListOf<Long>().apply {
        handle.get<LongArray>(KEY_BIN)?.let { addAll(it.toList()) }
    }

    fun putInBin(id: Long) {
        if (id in bin) return
        bin.add(id)
        save()
    }

    fun takeOut(id: Long) {
        bin.remove(id)
        save()
    }

    private fun save() {
        handle[KEY_BIN] = bin.toLongArray()
    }

    init {
        viewModelScope.launch {
            val all = lists.observe(source).first().media
            items = all
            if (indexState > all.lastIndex) index = all.lastIndex.coerceAtLeast(0)
        }
    }

    private companion object {
        const val KEY_INDEX = "index"
        const val KEY_BIN = "bin"
    }
}
