package com.prateek.galleria.ui.trash

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.prateek.galleria.data.MediaRepository
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.appViewModel
import com.prateek.galleria.ui.components.EmptyState
import com.prateek.galleria.ui.components.GlassScaffold
import com.prateek.galleria.ui.components.GlassTopBar
import com.prateek.galleria.ui.components.LoadingState
import com.prateek.galleria.ui.components.MediaGrid
import com.prateek.galleria.ui.components.rememberMediaActions
import com.prateek.galleria.ui.components.rememberTopBarHiding
import com.prateek.galleria.ui.selection.SelectionBarSwitcher
import com.prateek.galleria.ui.selection.SelectionMenu
import com.prateek.galleria.ui.selection.SelectionTopBar
import com.prateek.galleria.ui.selection.rememberSelectionState
import com.prateek.galleria.util.ungrouped
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class RecycleBinViewModel(repository: MediaRepository) : ViewModel() {
    /** Reloaded after every MediaStore change, so restores and deletes show up immediately. */
    val items: StateFlow<List<Media>?> = repository.version
        .mapLatest { repository.loadTrash() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/**
 * Android's own trash (Android 11+): items stay 30 days, then the system deletes them.
 * Tap to select; restore or delete for good.
 */
@Composable
fun RecycleBinScreen(onBack: () -> Unit) {
    val vm = appViewModel { c, _ -> RecycleBinViewModel(c.mediaRepository) }
    val items by vm.items.collectAsStateWithLifecycle()
    val selection = rememberSelectionState()
    val actions = rememberMediaActions { confirmed -> if (confirmed) selection.clear() }
    val all = items.orEmpty()
    fun selected() = all.filter { it.id in selection }
    val settingsRepository = LocalAppContainer.current.settings
    val settings by settingsRepository.state.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()
    val topBarHidden = rememberTopBarHiding(settings.hideTopBarOnScroll && !selection.isActive, gridState)
    var confirmEmpty by rememberSaveable { mutableStateOf(false) }

    GlassScaffold(
        topBarHidden = topBarHidden,
        topBar = {
            SelectionBarSwitcher(
                selecting = selection.isActive,
                selectionBar = {
                    SelectionTopBar(selection, total = all.size) {
                        IconButton(onClick = { actions.restore(selected()) }) {
                            Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore")
                        }
                        IconButton(onClick = { actions.deleteForever(selected()) }) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = "Delete forever")
                        }
                    }
                },
            ) {
                GlassTopBar(
                    title = "Recycle bin",
                    subtitle = items?.let { "${it.size} items" },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (all.isNotEmpty()) {
                            TextButton(onClick = { confirmEmpty = true }) { Text("Empty") }
                        }
                    },
                )
            }
        },
        overlay = {
            SelectionMenu(selection, allIds = { all.mapTo(HashSet()) { it.id } })
            EmptyRecycleBinDialog(
                visible = confirmEmpty && all.isNotEmpty(),
                items = all,
                onDismiss = { confirmEmpty = false },
                onConfirm = {
                    confirmEmpty = false
                    actions.deleteForever(all)
                },
            )
        },
    ) { padding ->
        val list = items
        when {
            list == null -> LoadingState(padding)
            list.isEmpty() -> EmptyState(padding, "Recycle bin is empty")
            else -> MediaGrid(
                entries = ungrouped(list),
                contentPadding = padding,
                columns = settings.photoColumns,
                onColumnsChange = { n -> settingsRepository.update { it.copy(photoColumns = n) } },
                selection = selection,
                onClick = { selection.toggle(it.id) },
                onOpenFullscreen = null,
                state = gridState,
                header = {
                    Text(
                        "Items are deleted forever after 30 days. Tap to select.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                },
            )
        }
    }
}
