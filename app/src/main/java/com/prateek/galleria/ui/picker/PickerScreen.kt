package com.prateek.galleria.ui.picker

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prateek.galleria.data.MediaRepository
import com.prateek.galleria.data.model.Album
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.components.AlbumLabel
import com.prateek.galleria.ui.components.AlbumTileStyle
import com.prateek.galleria.ui.components.EmptyState
import com.prateek.galleria.ui.components.GlassScaffold
import com.prateek.galleria.ui.components.GlassSegmentedBar
import com.prateek.galleria.ui.components.GlassSegmentedBarGap
import com.prateek.galleria.ui.components.GlassSegmentedBarHeight
import com.prateek.galleria.ui.components.GlassTopBar
import com.prateek.galleria.ui.components.LoadingState
import com.prateek.galleria.ui.components.MediaGrid
import com.prateek.galleria.ui.components.MediaThumbnail
import com.prateek.galleria.ui.components.plusBottom
import com.prateek.galleria.ui.components.systemBarsAndCutout
import com.prateek.galleria.ui.selection.rememberSelectionState
import com.prateek.galleria.ui.theme.onStrongAccent
import com.prateek.galleria.ui.theme.strongAccent
import com.prateek.galleria.util.groupByDay

private enum class PickerTab { PHOTOS, ALBUMS }

/**
 * The page another app opens to have a photo or video picked (WhatsApp's profile picture, an
 * attachment…): the photos, newest first by day, or the albums, along the same floating pill as
 * the Galleria page. One item: a tap shows it full screen first ([PickPreviewScreen]), to send
 * as it is, crop ([CropScreen]) or choose another. Several: taps tick them, and Send in the top
 * bar sends them.
 */
@Composable
fun PickerScreen(
    request: PickRequest,
    /** The app asking ("WhatsApp"), when Android says. */
    caller: String?,
    onPicked: (List<Media>) -> Unit,
    /** A photo cropped here, to send in place of the photo itself. */
    onPickedCropped: (Media, Bitmap) -> Unit,
    onCancel: () -> Unit,
    /** The shape the app wants a crop to be (width / height), when it says. */
    cropAspect: Float? = null,
) {
    val container = LocalAppContainer.current
    val all by container.mediaRepository.media.collectAsState()
    val settings by container.settings.state.collectAsState()
    val media = remember(all, request) { all?.filter { request.accepts(it.mimeType) } }
    val albums = remember(media) { media?.let(MediaRepository::buildAlbums) }

    var tab by rememberSaveable { mutableStateOf(PickerTab.PHOTOS) }
    var openAlbumId by rememberSaveable { mutableStateOf<Long?>(null) }
    val openAlbum = albums?.firstOrNull { it.bucketId == openAlbumId }
    val selection = rememberSelectionState()
    // One item: the one tapped, shown full screen before it is sent; and whether it's being cropped.
    var previewId by rememberSaveable { mutableStateOf<Long?>(null) }
    var cropping by rememberSaveable { mutableStateOf(false) }
    val preview = media?.firstOrNull { it.id == previewId }

    BackHandler {
        when {
            cropping -> cropping = false
            previewId != null -> previewId = null
            selection.isActive -> selection.clear()
            openAlbumId != null -> openAlbumId = null
            else -> onCancel()
        }
    }

    val pick = { item: Media ->
        if (request.multiple) selection.toggle(item.id) else previewId = item.id
    }
    val send = {
        val chosen = selection.selected
        onPicked(media.orEmpty().filter { it.id in chosen })
    }

    if (preview != null) {
        val sendLabel = if (caller != null) "Send to $caller" else "Send"
        if (cropping) {
            CropScreen(
                media = preview,
                sendLabel = sendLabel,
                lockedAspect = cropAspect,
                onBack = { cropping = false },
                onDone = { cropped -> onPickedCropped(preview, cropped) },
            )
        } else {
            PickPreviewScreen(
                media = preview,
                sendLabel = sendLabel,
                canCrop = request.canCrop(preview.mimeType),
                onBack = { previewId = null },
                onCrop = { cropping = true },
                onSend = { onPicked(listOf(preview)) },
            )
        }
        return
    }

    GlassScaffold(
        topBar = {
            GlassTopBar(
                title = when {
                    selection.isActive -> "${selection.count} selected"
                    openAlbum != null -> openAlbum.name
                    else -> request.title
                },
                subtitle = if (selection.isActive || openAlbum != null) request.title else caller?.let { "For $it" },
                navigationIcon = {
                    IconButton(onClick = { if (openAlbum != null) openAlbumId = null else onCancel() }) {
                        if (openAlbum != null) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to albums")
                        } else {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel")
                        }
                    }
                },
                actions = {
                    if (request.multiple && selection.isActive) SendButton(selection.count, send)
                },
            )
        },
        overlay = {
            // Photos / Albums: the Galleria page's floating pill; inside an album, out of the way.
            AnimatedVisibility(
                visible = openAlbum == null,
                enter = fadeIn(tween(200)) + slideInVertically(tween(250)) { it / 2 },
                exit = fadeOut(tween(150)) + slideOutVertically(tween(200)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(
                        WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                    )
                    .padding(start = 16.dp, end = 16.dp, bottom = GlassSegmentedBarGap),
            ) {
                GlassSegmentedBar(
                    segments = listOf(PickerTab.PHOTOS to if (request.photos || !request.videos) "Photos" else "Videos", PickerTab.ALBUMS to "Albums"),
                    selected = tab,
                    onSelect = { tab = it },
                )
            }
        },
    ) { scaffoldPadding ->
        val padding = scaffoldPadding.plusBottom(GlassSegmentedBarHeight + GlassSegmentedBarGap * 2)
        when {
            media == null || albums == null -> LoadingState(padding)
            media.isEmpty() -> EmptyState(padding, "Nothing here can be sent to ${caller ?: "this app"}")
            openAlbum != null -> {
                val items = remember(media, openAlbum.bucketId) { groupByDay(media.filter { it.bucketId == openAlbum.bucketId }) }
                MediaGrid(
                    entries = items,
                    contentPadding = scaffoldPadding,
                    onClick = pick,
                    state = rememberLazyGridState(),
                    columns = settings.collectionColumns,
                    selection = if (request.multiple) selection else null,
                    onOpenFullscreen = null,
                )
            }
            tab == PickerTab.PHOTOS -> {
                val items = remember(media) { groupByDay(media) }
                MediaGrid(
                    entries = items,
                    contentPadding = padding,
                    onClick = pick,
                    columns = settings.photoColumns,
                    selection = if (request.multiple) selection else null,
                    onOpenFullscreen = null,
                )
            }
            else -> PickerAlbums(albums, AlbumTileStyle.of(settings), settings.albumColumns, padding) { openAlbumId = it.bucketId }
        }
    }
}

/** The albums holding something that can be sent, as tiles like the Albums page's. */
@Composable
private fun PickerAlbums(
    albums: List<Album>,
    style: AlbumTileStyle,
    columns: Int,
    padding: PaddingValues,
    onOpen: (Album) -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val inset = 12.dp
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns.coerceAtLeast(1)),
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction) + inset,
            top = padding.calculateTopPadding() + 8.dp,
            end = padding.calculateEndPadding(direction) + inset,
            bottom = padding.calculateBottomPadding(),
        ),
        horizontalArrangement = Arrangement.spacedBy(inset),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(albums, key = { it.bucketId }, contentType = { "album" }) { album ->
            Column(Modifier.clickable { onOpen(album) }) {
                MediaThumbnail(album.cover, shape = RoundedCornerShape(14.dp), badges = false, favoriteMark = false)
                AlbumLabel(album.name, album.count, style)
            }
        }
    }
}

/** "Send · 3": the accent button that hands the ticked items back. */
@Composable
private fun SendButton(count: Int, onClick: () -> Unit) {
    Row(
        Modifier
            .padding(end = 8.dp)
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.strongAccent)
            .clickable(onClickLabel = "Send $count", onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onStrongAccent, modifier = Modifier.size(20.dp))
        Text(
            "Send $count",
            color = MaterialTheme.colorScheme.onStrongAccent,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}
