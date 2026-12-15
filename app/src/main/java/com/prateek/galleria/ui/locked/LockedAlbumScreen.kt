package com.prateek.galleria.ui.locked

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.collection.CollectionHeader
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.ui.components.ColumnCountDialog
import com.prateek.galleria.ui.components.DialogButtons
import com.prateek.galleria.ui.components.EmptyState
import com.prateek.galleria.ui.components.GlassDialog
import com.prateek.galleria.ui.components.GlassMenu
import com.prateek.galleria.ui.components.GlassMenuItem
import com.prateek.galleria.ui.components.GlassScaffold
import com.prateek.galleria.ui.components.GlassTopBar
import com.prateek.galleria.ui.components.LoadingState
import com.prateek.galleria.ui.components.MediaGrid
import com.prateek.galleria.ui.permission.SpecialAccess
import com.prateek.galleria.ui.selection.SelectionBarSwitcher
import com.prateek.galleria.ui.selection.SelectionMenu
import com.prateek.galleria.ui.selection.SelectionTopBar
import com.prateek.galleria.ui.selection.rememberSelectionState
import com.prateek.galleria.util.ungrouped
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One album inside Lock Folder: its photos and videos in a grid, like any album, newest first. */
@Composable
fun LockedAlbumScreen(albumId: String, onBack: () -> Unit, onOpenMedia: (Media) -> Unit) {
    LockGate(onBack = onBack) {
        LockedAlbumContent(albumId, onBack, onOpenMedia)
    }
}

@Composable
private fun LockedAlbumContent(albumId: String, onBack: () -> Unit, onOpenMedia: (Media) -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val store = container.lockedStore
    val albums by store.albums.collectAsStateWithLifecycle()
    val progress by store.progress.collectAsStateWithLifecycle()
    val settings by container.settings.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { if (store.albums.value == null) store.refresh() }
    val album = albums?.firstOrNull { it.id == albumId }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmMoveOut by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmMoveOutItems by rememberSaveable { mutableStateOf(false) }
    var columnsOpen by rememberSaveable { mutableStateOf(false) }
    // Long-press items to pick them (to delete).
    val selection = rememberSelectionState()
    fun selected() = album?.media.orEmpty().filter { it.id in selection }
    // Moved out (or gone): nothing left to show here.
    LaunchedEffect(albums, album) { if (albums != null && album == null && progress == null) onBack() }

    GlassScaffold(
        topBar = {
            SelectionBarSwitcher(
                selecting = selection.isActive,
                selectionBar = {
                    SelectionTopBar(selection, total = album?.media?.size ?: 0) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete")
                        }
                        IconButton(onClick = { confirmMoveOutItems = true }) {
                            Icon(Icons.Outlined.LockOpen, contentDescription = "Move out of Lock Folder")
                        }
                    }
                },
            ) {
            GlassTopBar(
                title = album?.name ?: "Lock Folder",
                subtitle = album?.let { countOf(it.media) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                    }
                },
            )
            }
        },
        overlay = {
            SelectionMenu(selection, allIds = { album?.media.orEmpty().mapTo(HashSet()) { it.id } })
            // Moving the selected items back to where each came from.
            val movingOut = selected()
            GlassDialog(
                visible = confirmMoveOutItems && movingOut.isNotEmpty(),
                onDismiss = { confirmMoveOutItems = false },
                title = if (movingOut.size == 1) "Move item out?" else "Move ${movingOut.size} items out?",
            ) {
                DialogText("Each goes back to the folder it came from and shows in Galleria and other apps again.")
                DialogButtons {
                    TextButton(onClick = { confirmMoveOutItems = false }) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            confirmMoveOutItems = false
                            val files = movingOut.mapNotNullTo(HashSet()) { it.localPath?.let { path -> java.io.File(path).name } }
                            selection.clear()
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                val app = context.applicationContext
                                container.appScope.launch {
                                    val failed = store.restore(listOf(albumId), SpecialAccess.ALL_FILES.allowed(app), only = files)
                                    withContext(Dispatchers.Main) {
                                        val moved = files.size - failed
                                        val text = if (failed == 0) {
                                            if (moved == 1) "Item moved out" else "$moved items moved out"
                                        } else {
                                            "$failed items couldn't be moved out and stay in Lock Folder"
                                        }
                                        Toast.makeText(app, text, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                    ) { Text("Move out") }
                }
            }
            // Deleting the selected items for good.
            val deleting = selected()
            GlassDialog(
                visible = confirmDelete && deleting.isNotEmpty(),
                onDismiss = { confirmDelete = false },
                title = if (deleting.size == 1) "Delete item?" else "Delete ${deleting.size} items?",
            ) {
                DialogText("${countOf(deleting)} will be deleted for good. This can't be undone.")
                DialogButtons {
                    TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            confirmDelete = false
                            val items = deleting
                            selection.clear()
                            container.appScope.launch { store.deleteItems(albumId, items) }
                            Toast.makeText(context, if (items.size == 1) "Item deleted" else "${items.size} items deleted", Toast.LENGTH_SHORT).show()
                        },
                    ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
            }
            GlassMenu(
                visible = menuOpen,
                onDismiss = { menuOpen = false },
                items = listOf(
                    GlassMenuItem(if (settings.lockedArtworkHeader) "Hide artwork header" else "Show artwork header", Icons.Outlined.Wallpaper) {
                        container.settings.update { it.copy(lockedArtworkHeader = !it.lockedArtworkHeader) }
                    },
                    GlassMenuItem("Column count", Icons.Outlined.GridView) { columnsOpen = true },
                    GlassMenuItem("Move out of Lock Folder", Icons.Outlined.LockOpen) { confirmMoveOut = true },
                ),
            )
            GlassDialog(
                visible = confirmMoveOut && album != null,
                onDismiss = { confirmMoveOut = false },
                title = "Move album out?",
            ) {
                val origins = album?.media?.map { it.relativePath }?.distinct().orEmpty()
                DialogText(
                    if (origins.size == 1 && origins[0].isNotBlank()) {
                        "It goes back to ${origins[0].trimEnd('/')} and shows in Galleria and other apps again."
                    } else {
                        "Each item goes back to the folder it came from and shows in Galleria and other apps again."
                    },
                )
                DialogButtons {
                    TextButton(onClick = { confirmMoveOut = false }) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            confirmMoveOut = false
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                val app = context.applicationContext
                                container.appScope.launch {
                                    val failed = store.restore(listOf(albumId), SpecialAccess.ALL_FILES.allowed(app))
                                    withContext(Dispatchers.Main) {
                                        val text = if (failed == 0) "Album moved out" else "$failed items couldn't be moved out and stay in Lock Folder"
                                        Toast.makeText(app, text, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                    ) { Text("Move out") }
                }
            }
            // Same counts as inside albums (and sharing their setting).
            ColumnCountDialog(
                visible = columnsOpen,
                current = settings.collectionColumns,
                range = GallerySettings.MIN_COLUMNS..GallerySettings.MAX_COLUMNS,
                onSelect = { n -> container.settings.update { it.copy(collectionColumns = n) } },
                onDismiss = { columnsOpen = false },
            )
            progress?.let { ProgressPill(it) }
        },
    ) { padding ->
        when {
            albums == null -> LoadingState(padding)
            album == null || album.media.isEmpty() -> EmptyState(padding, "Nothing here")
            else -> MediaGrid(
                entries = ungrouped(album.media),
                contentPadding = padding,
                onClick = onOpenMedia,
                state = rememberLazyGridState(),
                columns = settings.collectionColumns,
                onColumnsChange = { n -> container.settings.update { it.copy(collectionColumns = n) } },
                // "Show artwork header": the newest item, big, with the album's name over it.
                header = album.media.firstOrNull()?.takeIf { settings.lockedArtworkHeader }?.let { cover ->
                    {
                        CollectionHeader(
                            title = album.name,
                            subtitle = countOf(album.media),
                            cover = cover,
                            oneLine = settings.albumNameOneLine,
                            titleSize = settings.headerTitleSize,
                            showCount = settings.headerShowCount,
                            dateBelow = false,
                        )
                    }
                },
                selection = selection,
                onOpenFullscreen = null,
            )
        }
    }
}
