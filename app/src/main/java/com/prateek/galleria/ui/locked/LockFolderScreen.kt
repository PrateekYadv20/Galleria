package com.prateek.galleria.ui.locked

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prateek.galleria.data.locked.LockProgress
import com.prateek.galleria.data.locked.LockSession
import com.prateek.galleria.data.locked.LockedAlbum
import com.prateek.galleria.data.locked.LockedStore
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.components.AlbumLabel
import com.prateek.galleria.ui.components.AlbumTileStyle
import com.prateek.galleria.ui.components.ColumnCountDialog
import com.prateek.galleria.ui.components.DialogButtons
import com.prateek.galleria.ui.components.GlassDialog
import com.prateek.galleria.ui.components.GlassMenu
import com.prateek.galleria.ui.components.GlassMenuItem
import com.prateek.galleria.ui.components.GlassScaffold
import com.prateek.galleria.ui.components.GlassTopBar
import com.prateek.galleria.ui.components.LoadingState
import com.prateek.galleria.ui.components.MediaThumbnail
import com.prateek.galleria.ui.components.glassPanel
import com.prateek.galleria.ui.components.rememberMediaActions
import com.prateek.galleria.ui.components.systemBarsAndCutout
import com.prateek.galleria.ui.permission.SpecialAccess
import com.prateek.galleria.ui.selection.SelectionBarSwitcher
import com.prateek.galleria.ui.selection.SelectionMenu
import com.prateek.galleria.ui.selection.SelectionTopBar
import com.prateek.galleria.ui.selection.pinchColumns
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.ui.selection.rememberSelectionState
import com.prateek.galleria.util.mediaCountLabel
import kotlinx.coroutines.launch

/**
 * Lock Folder: the albums moved out of sight, laid out like the Albums page. Asks for its
 * password (or fingerprint / face) first, and sets one up the first time. Items sent here to be
 * moved in (a selection, or whole albums) wait until it is open, then "Add to" asks where.
 */
@Composable
fun LockFolderScreen(onBack: () -> Unit, onOpenAlbum: (LockedAlbum) -> Unit) {
    LockGate(onBack = onBack) {
        LockFolderContent(onBack, onOpenAlbum)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LockFolderContent(onBack: () -> Unit, onOpenAlbum: (LockedAlbum) -> Unit) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val store = container.lockedStore
    val key = container.lockKey
    val albums by store.albums.collectAsStateWithLifecycle()
    val progress by store.progress.collectAsStateWithLifecycle()
    val settings by container.settings.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { store.refresh() }

    val selection = rememberSelectionState()
    val actions = rememberMediaActions()
    val all = albums.orEmpty()
    fun selected() = all.filter { LockedStore.lockedId(it.id) in selection }
    var menuOpen by remember { mutableStateOf(false) }
    var lockOnExit by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { if (lockOnExit) LockSession.lock() } }
    var changingPassword by rememberSaveable { mutableStateOf(false) }
    var confirmMoveOut by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var columnsOpen by rememberSaveable { mutableStateOf(false) }
    var biometric by remember { mutableStateOf(key.biometric) }
    val biometricReady = remember { canUseBiometric(context) }

    // Items sent here (a selection, or whole albums), waiting for "Add to".
    val request by container.lockRequests.pending.collectAsStateWithLifecycle()
    val library = container.mediaRepository.media.collectAsStateWithLifecycle().value
    val incomingItems = remember(request, library) {
        val ids = request?.mediaIds ?: return@remember emptyList()
        library.orEmpty().filter { it.id in ids }
    }

    if (changingPassword) {
        LockPage(onBack = { changingPassword = false }) {
            BackHandler { changingPassword = false }
            SecretSetup(
                offerBiometric = biometricReady,
                biometricDefault = key.biometric,
                showWarning = false,
                onSave = { secret, type, useBiometric ->
                    key.set(secret, type)
                    key.biometric = useBiometric
                },
                onSaved = {
                    biometric = key.biometric
                    changingPassword = false
                    Toast.makeText(context, "Lock changed", Toast.LENGTH_SHORT).show()
                },
            )
        }
        return
    }

    val gridState = rememberLazyGridState()
    GlassScaffold(
        topBar = {
            SelectionBarSwitcher(
                selecting = selection.isActive,
                selectionBar = {
                    SelectionTopBar(selection, total = all.size) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete")
                        }
                        IconButton(onClick = { confirmMoveOut = true }) {
                            Icon(Icons.Outlined.LockOpen, contentDescription = "Move out of Lock Folder")
                        }
                    }
                },
            ) {
                GlassTopBar(
                    title = "Lock Folder",
                    subtitle = albums?.let { if (it.size == 1) "1 album" else "${it.size} albums" },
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
            SelectionMenu(selection, allIds = { all.mapTo(HashSet()) { LockedStore.lockedId(it.id) } })
            GlassMenu(
                visible = menuOpen,
                onDismiss = { menuOpen = false },
                items = buildList {
                    add(GlassMenuItem("Column count", Icons.Outlined.GridView) { columnsOpen = true })
                    add(GlassMenuItem("Change PIN or pattern", Icons.Outlined.Password) { changingPassword = true })
                    if (biometricReady) {
                        val label = if (biometric) "Turn off fingerprint unlock" else "Turn on fingerprint unlock"
                        add(
                            GlassMenuItem(label, Icons.Outlined.Fingerprint) {
                                biometric = !biometric
                                key.biometric = biometric
                            },
                        )
                    }
                    add(
                        GlassMenuItem("Lock now", Icons.Outlined.Lock) {
                            // Locks once this screen has gone, so it never asks on the way out.
                            lockOnExit = true
                            onBack()
                        },
                    )
                },
            )
            // Moving in: "Add to" — which album here the items go to.
            AddToDialog(
                visible = incomingItems.isNotEmpty() && progress == null,
                items = incomingItems,
                fromAlbums = request?.fromAlbums == true,
                albums = all,
                onDismiss = container.lockRequests::clear,
                onConfirm = { target ->
                    val items = incomingItems
                    container.lockRequests.clear()
                    actions.moveToLockFolder(items, store, target)
                },
            )
            // Deleting the selected albums for good.
            val deleting = selected()
            GlassDialog(
                visible = confirmDelete && deleting.isNotEmpty(),
                onDismiss = { confirmDelete = false },
                title = if (deleting.size == 1) "Delete album?" else "Delete ${deleting.size} albums?",
            ) {
                DialogText("${countOf(deleting.flatMap { it.media })} will be deleted for good. This can't be undone.")
                DialogButtons {
                    TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            confirmDelete = false
                            val ids = deleting.map { it.id }
                            selection.clear()
                            container.appScope.launch { store.deleteAlbums(ids) }
                            Toast.makeText(context, if (ids.size == 1) "Album deleted" else "${ids.size} albums deleted", Toast.LENGTH_SHORT).show()
                        },
                    ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
            }
            // Moving out: the selected albums back to where they were.
            val outAlbums = selected()
            GlassDialog(
                visible = confirmMoveOut && outAlbums.isNotEmpty(),
                onDismiss = { confirmMoveOut = false },
                title = if (outAlbums.size == 1) "Move album out?" else "Move ${outAlbums.size} albums out?",
            ) {
                DialogText("They go back to the folders they came from and show in Galleria and other apps again.")
                DialogButtons {
                    TextButton(onClick = { confirmMoveOut = false }) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            confirmMoveOut = false
                            val ids = outAlbums.map { it.id }
                            selection.clear()
                            moveOut(container.appScope, store, ids, context)
                        },
                    ) { Text("Move out") }
                }
            }
            // Same counts as the Albums page (and sharing its setting).
            ColumnCountDialog(
                visible = columnsOpen,
                current = settings.albumColumns,
                range = GallerySettings.ALBUM_COLUMN_RANGE,
                onSelect = { n -> container.settings.update { it.copy(albumColumns = n) } },
                onDismiss = { columnsOpen = false },
            )
            progress?.let { ProgressPill(it) }
        },
    ) { padding ->
        val list = albums
        when {
            list == null -> LoadingState(padding)
            list.isEmpty() -> EmptyLockFolder(padding)
            else -> {
                val direction = LocalLayoutDirection.current
                val style = AlbumTileStyle.of(settings)
                val haptics = LocalHapticFeedback.current
                LazyVerticalGrid(
                    columns = GridCells.Fixed(settings.albumColumns),
                    state = gridState,
                    modifier = Modifier.pinchColumns(settings.albumColumns, GallerySettings.ALBUM_COLUMN_RANGE) { n ->
                        container.settings.update { it.copy(albumColumns = n) }
                    },
                    contentPadding = PaddingValues(
                        start = padding.calculateStartPadding(direction) + 12.dp,
                        top = padding.calculateTopPadding() + 8.dp,
                        end = padding.calculateEndPadding(direction) + 12.dp,
                        bottom = padding.calculateBottomPadding() + 80.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(list, key = { it.id }, contentType = { "album" }) { album ->
                        val id = LockedStore.lockedId(album.id)
                        Column(
                            Modifier.combinedClickable(
                                onClick = { if (selection.isActive) selection.toggle(id) else onOpenAlbum(album) },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    selection.toggle(id)
                                },
                            ),
                        ) {
                            val cover = album.cover
                            if (cover != null) {
                                MediaThumbnail(
                                    cover,
                                    shape = RoundedCornerShape(14.dp),
                                    badges = false,
                                    selected = if (selection.isActive) id in selection else null,
                                )
                            }
                            AlbumLabel(album.name, album.count, style)
                        }
                    }
                }
            }
        }
    }
}

/** Moves [ids] out in the app's own scope (it keeps going if the screen closes), then says how it went. */
private fun moveOut(scope: kotlinx.coroutines.CoroutineScope, store: LockedStore, ids: List<String>, context: android.content.Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    val app = context.applicationContext
    scope.launch {
        val failed = store.restore(ids, SpecialAccess.ALL_FILES.allowed(app))
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
            val text = if (failed == 0) {
                if (ids.size == 1) "Album moved out" else "${ids.size} albums moved out"
            } else {
                "$failed items couldn't be moved out and stay in Lock Folder"
            }
            Toast.makeText(app, text, Toast.LENGTH_SHORT).show()
        }
    }
}

/** "12 Photos · 2 Videos", for the dialogs. */
internal fun countOf(items: List<Media>): String {
    val videos = items.count { it.isVideo }
    val gifs = items.count { it.isGif }
    return mediaCountLabel(items.size - videos - gifs, gifs, videos)
}

@Composable
internal fun DialogText(text: String) {
    Text(
        text,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
}

@Composable
private fun EmptyLockFolder(padding: PaddingValues) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 320.dp)) {
            Icon(
                Icons.Outlined.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
            )
            Text(
                "No locked albums yet",
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 14.dp),
            )
            Text(
                "On the Albums page, long-press an album, then tap the lock to move it here.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** A glass pill at the bottom while albums move in or out: "Moving to Lock Folder · 12 of 340". */
@Composable
internal fun BoxScope.ProgressPill(progress: LockProgress) {
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(16.dp)
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .glassPanel(RoundedCornerShape(16.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        val what = if (progress.movingIn) "Moving to Lock Folder" else "Moving out"
        Text("$what · ${progress.done} of ${progress.total}", fontSize = 15.sp)
        LinearProgressIndicator(
            progress = { if (progress.total == 0) 0f else progress.done / progress.total.toFloat() },
            modifier = Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .height(4.dp),
        )
    }
}
