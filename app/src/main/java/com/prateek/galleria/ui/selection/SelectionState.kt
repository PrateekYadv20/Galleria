package com.prateek.galleria.ui.selection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** Multi-select state for a grid, keyed by media id. Survives rotation. */
@Stable
class SelectionState(initial: Set<Long> = emptySet()) {
    var selected: Set<Long> by mutableStateOf(initial)
        private set

    /** The selection bar's ⋮ menu. */
    var menuOpen: Boolean by mutableStateOf(false)

    val isActive: Boolean get() = selected.isNotEmpty()
    val count: Int get() = selected.size

    operator fun contains(id: Long): Boolean = id in selected

    fun toggle(id: Long) {
        selected = if (id in selected) selected - id else selected + id
    }

    fun set(ids: Set<Long>) {
        selected = ids
    }

    fun clear() {
        selected = emptySet()
        menuOpen = false
    }

    companion object {
        val Saver = listSaver<SelectionState, Long>(
            save = { it.selected.toList() },
            restore = { SelectionState(it.toSet()) },
        )
    }
}

@Composable
fun rememberSelectionState(): SelectionState =
    rememberSaveable(saver = SelectionState.Saver) { SelectionState() }
