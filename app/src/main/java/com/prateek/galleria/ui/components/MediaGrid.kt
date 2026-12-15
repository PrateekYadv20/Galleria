package com.prateek.galleria.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.image.preloadPreview
import com.prateek.galleria.ui.selection.DragSelectFlag
import com.prateek.galleria.ui.selection.SELECTION_BAR_FADE_MS
import com.prateek.galleria.ui.selection.SelectionState
import com.prateek.galleria.ui.selection.dragToSelect
import com.prateek.galleria.ui.selection.pinchColumns
import com.prateek.galleria.ui.selection.rememberAutoScroll
import com.prateek.galleria.ui.theme.onStrongAccent
import com.prateek.galleria.ui.theme.strongAccent
import com.prateek.galleria.ui.transition.trackTileBounds
import com.prateek.galleria.ui.viewer.VideoAudio
import com.prateek.galleria.ui.viewer.rememberViewerVideoPlayer
import com.prateek.galleria.util.formatDuration
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** A row in a media grid: either a full-width group header or one thumbnail. */
@Immutable
sealed interface GridEntry {
    val key: Any

    @Immutable
    data class Header(val label: String) : GridEntry {
        override val key: Any get() = "h:$label"
    }

    @Immutable
    data class Item(val media: Media) : GridEntry {
        override val key: Any get() = media.id
    }
}

/** "Animate GIF Thumbnails": GIF tiles (and album covers) play instead of showing a still. */
val LocalAnimateGifs = staticCompositionLocalOf { false }

/** Memory-cache key for a grid thumbnail; the viewer reuses it as an instant placeholder. */
fun thumbnailCacheKey(media: Media): String = "thumb:${media.id}:${media.dateModified}"

private val GridSpacing = 2.dp

/**
 * Column count is defined for a ~360dp-wide phone; wider screens (tablets, landscape)
 * automatically fit proportionally more columns.
 */
fun cellSizeFor(columns: Int, spacing: Dp = GridSpacing): Dp = 360.dp / columns - spacing

@Composable
fun MediaGrid(
    entries: List<GridEntry>,
    contentPadding: PaddingValues,
    onClick: (Media) -> Unit,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    columns: Int = 4,
    onColumnsChange: ((Int) -> Unit)? = null,
    selection: SelectionState? = null,
    header: (@Composable () -> Unit)? = null,
    /** An item to bring into view on first composition (the one the viewer just closed on). */
    revealId: Long? = null,
    /** While selecting, a button on each tile opens it full screen; null hides the button. */
    onOpenFullscreen: ((Media) -> Unit)? = onClick,
    /**
     * Shows the items as a list instead (a rounded thumbnail, the name and this line under it),
     * like a file manager; null keeps the grid.
     */
    listSubtitle: ((Media) -> String)? = null,
    /** "Item Size" for the list's rows (Customizations). */
    listItemSize: Int = 0,
) {
    val listMetrics = ListItemMetrics.of(listItemSize)
    val list = listSubtitle != null
    val headerCount = if (header != null) 1 else 0
    RevealOnce(revealId, entries, headerCount, if (list) listMetrics.thumb + listMetrics.padding * 2 else cellSizeFor(columns), list, state)
    val haptics = LocalHapticFeedback.current
    val autoScroll = rememberAutoScroll(state)
    val dragFlag = remember { DragSelectFlag() }
    // "High Performance Usage": one muted player for the grid, built only once a video is in the
    // middle; and each tile reports where it is, for the viewer's grow/shrink animation.
    val highPerformance = LocalHighPerformance.current
    val previewId = rememberPreviewVideoId(
        state = state,
        entries = entries,
        headerCount = headerCount,
        enabled = highPerformance && selection?.isActive != true,
    )
    val previewPlayer = rememberViewerVideoPlayer(VideoAudio.NONE)

    var gridModifier = modifier.fillMaxSize()
    if (onColumnsChange != null && !list) {
        // Pinch: the grid follows the fingers, then settles into the new column count. The
        // callback reads the count at the moment of the pinch (not the one the grid first had).
        gridModifier = gridModifier.pinchColumns(columns, GallerySettings.MIN_COLUMNS..GallerySettings.MAX_COLUMNS, onColumnsChange)
    }
    if (selection != null) {
        gridModifier = gridModifier.dragToSelect(
            state = state,
            selection = selection,
            autoScrollSpeed = autoScroll,
            haptics = haptics,
            dragFlag = dragFlag,
            mediaIdAt = { gridIndex -> (entries.getOrNull(gridIndex - headerCount) as? GridEntry.Item)?.media?.id },
            mediaIdsInRange = { from, to ->
                val start = (from - headerCount).coerceAtLeast(0)
                val end = (to - headerCount).coerceAtMost(entries.lastIndex)
                buildSet {
                    for (i in start..end) (entries[i] as? GridEntry.Item)?.let { add(it.media.id) }
                }
            },
            contentPadding = contentPadding,
        )
    }

    // Previews for the viewer (Preload.kt): the tile a finger comes down on starts loading at once,
    // and with High Performance Usage, so do the few in the middle of the screen once it stops.
    val context = LocalContext.current
    val currentEntries by rememberUpdatedState(entries)
    gridModifier = gridModifier.preloadOnTouch(state) { index ->
        (currentEntries.getOrNull(index - headerCount) as? GridEntry.Item)?.media?.let { preloadPreview(context, it) }
    }
    if (highPerformance) {
        LaunchedEffect(state, headerCount) {
            snapshotFlow { state.isScrollInProgress }.collectLatest { scrolling ->
                if (scrolling) return@collectLatest
                delay(IDLE_PRELOAD_DELAY_MS)
                middleItems(state, IDLE_PRELOAD_COUNT).forEach { index ->
                    (currentEntries.getOrNull(index - headerCount) as? GridEntry.Item)?.media?.let { preloadPreview(context, it) }
                }
            }
        }
    }

    LazyVerticalGrid(
        columns = if (list) GridCells.Fixed(1) else GridCells.Adaptive(cellSizeFor(columns)),
        modifier = gridModifier,
        state = state,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(if (list) 0.dp else GridSpacing),
        verticalArrangement = Arrangement.spacedBy(if (list) 0.dp else GridSpacing),
    ) {
        if (header != null) {
            item(key = "grid-header", span = { GridItemSpan(maxLineSpan) }, contentType = "grid-header") {
                header()
            }
        }
        items(
            count = entries.size,
            key = { entries[it].key },
            span = { if (entries[it] is GridEntry.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            contentType = { if (entries[it] is GridEntry.Header) "header" else "media" },
        ) { index ->
            when (val entry = entries[index]) {
                is GridEntry.Header -> GroupHeader(entry.label)
                is GridEntry.Item -> {
                    val media = entry.media
                    val selecting = selection?.isActive == true
                    val onTap = {
                        when {
                            dragFlag.active -> Unit // finger lifted after a long-press select
                            selecting -> selection.toggle(media.id)
                            else -> onClick(media)
                        }
                    }
                    if (listSubtitle != null) {
                        MediaListRow(
                            media = media,
                            subtitle = listSubtitle(media),
                            metrics = listMetrics,
                            selected = if (selecting) media.id in selection else null,
                            thumbnailModifier = if (highPerformance) Modifier.trackTileBounds(media.id) else Modifier,
                            modifier = Modifier.clickable(onClick = onTap),
                        )
                        return@items
                    }
                    MediaThumbnail(
                        media = media,
                        selected = if (selecting) media.id in selection else null,
                        onOpenFullscreen = onOpenFullscreen?.let { open -> { open(media) } },
                        overlay = if (previewId == media.id) {
                            { VideoThumbnailPreview(media, previewPlayer.get()) }
                        } else {
                            null
                        },
                        // Reports where it is, so the viewer can grow out of it and shrink back into it.
                        modifier = Modifier.then(if (highPerformance) Modifier.trackTileBounds(media.id) else Modifier).clickable(onClick = onTap),
                    )
                }
            }
        }
    }
}

/** Once a grid has stood still this long, the items in the middle of it preload (High Performance Usage). */
private const val IDLE_PRELOAD_DELAY_MS = 250L

/** How many middle items preload: a screen's worth of previews would crowd out the thumbnails. */
private const val IDLE_PRELOAD_COUNT = 6

/**
 * Notes (never consumes) every finger coming down on the grid and hands over the grid index of
 * the tile under it, a good hundred milliseconds before the tap that opens it lands.
 */
private fun Modifier.preloadOnTouch(state: LazyGridState, onTile: (Int) -> Unit): Modifier =
    pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val info = state.layoutInfo
            // Item offsets are measured from below the top padding.
            val y = down.position.y.toInt() - info.beforeContentPadding
            val x = down.position.x.toInt()
            info.visibleItemsInfo.firstOrNull { item ->
                x >= item.offset.x && x < item.offset.x + item.size.width &&
                    y >= item.offset.y && y < item.offset.y + item.size.height
            }?.let { onTile(it.index) }
        }
    }

/** Grid indexes of the [count] visible items nearest the middle of the screen. */
private fun middleItems(state: LazyGridState, count: Int): List<Int> {
    val info = state.layoutInfo
    val middle = (info.viewportEndOffset - info.afterContentPadding) / 2f
    return info.visibleItemsInfo
        .sortedBy { abs(it.offset.y + it.size.height / 2f - middle) }
        .take(count)
        .map { it.index }
}

/**
 * When the viewer closes on an item that is off screen (it was swiped far), scroll so it is
 * visible before the grid's first frame, so the user lands where they left off.
 */
@Composable
private fun RevealOnce(revealId: Long?, entries: List<GridEntry>, headerCount: Int, cell: Dp, list: Boolean, state: LazyGridState) {
    if (revealId == null) return
    val window = LocalWindowInfo.current.containerSize
    val cellPx = with(LocalDensity.current) { cell.toPx() }
    // Once per return, during composition, so the grid's first frame is already scrolled.
    remember(revealId) {
        val index = entries.indexOfFirst { it is GridEntry.Item && it.media.id == revealId }
        val perRow = if (list) 1 else if (cellPx > 0f) (window.width / cellPx).toInt().coerceAtLeast(1) else 1
        val rows = if (cellPx > 0f) (window.height / cellPx).toInt().coerceAtLeast(1) else 1
        val gridIndex = index + headerCount
        val first = state.firstVisibleItemIndex
        // Rough visible range; group headers make it a little shorter, hence the margin.
        val offScreen = gridIndex < first || gridIndex > first + perRow * (rows - 2)
        val target = if (index >= 0 && cellPx > 0f && offScreen) (gridIndex - perRow * (rows / 2)).coerceAtLeast(0) else -1
        if (target >= 0) state.requestScrollToItem(target)
        target
    }
}


/**
 * One item of a list: a rounded thumbnail, the name, and [subtitle] (date and size) under it,
 * as a file manager lists files. While selecting, the check comes onto the thumbnail and the row
 * takes a light tint.
 */
@Composable
private fun MediaListRow(
    media: Media,
    subtitle: String,
    metrics: ListItemMetrics,
    selected: Boolean?,
    thumbnailModifier: Modifier,
    modifier: Modifier,
) {
    val tint = MaterialTheme.colorScheme.strongAccent
    Row(
        modifier
            .fillMaxWidth()
            .then(if (selected == true) Modifier.background(tint.copy(alpha = 0.14f)) else Modifier)
            .padding(start = 20.dp, end = 16.dp, top = metrics.padding, bottom = metrics.padding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MediaThumbnail(
            media = media,
            modifier = thumbnailModifier.size(metrics.thumb),
            shape = RoundedCornerShape(9.dp),
            badges = false,
            favoriteMark = true,
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                media.name,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = metrics.title, lineHeight = metrics.title * 1.3f),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = metrics.subtitle, lineHeight = metrics.subtitle * 1.35f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // While selecting: a ring at the end of each row, filled with a check once selected
        // (the thumbnail is too small to carry it).
        if (selected != null) {
            Spacer(Modifier.width(12.dp))
            if (selected) {
                SelectedCheck()
            } else {
                Box(Modifier.size(24.dp).border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape))
            }
        }
    }
}

@Composable
private fun GroupHeader(label: String) {
    Text(
        label,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
    )
}

/**
 * @param selected `null` outside selection mode; otherwise whether this item is selected.
 * @param onOpenFullscreen shown as a small button in the top-left corner while selecting.
 * @param badges the video length or "GIF" in the corner; off for album covers.
 * @param favoriteMark the heart on favourites; off for album covers (except Favorites).
 */
@Composable
fun MediaThumbnail(
    media: Media,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape? = null,
    selected: Boolean? = null,
    onOpenFullscreen: (() -> Unit)? = null,
    badges: Boolean = true,
    favoriteMark: Boolean = badges,
    /** Drawn over the picture, under the badges (a playing video preview). */
    overlay: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val animate = LocalAnimateGifs.current && media.isGif
    val request = remember(media.id, media.dateModified, animate) {
        if (animate) {
            // The file itself (sized to the tile) through the animated decoder, not the still thumbnail.
            ImageRequest.Builder(context)
                .data(media.uri)
                .memoryCacheKey("gif:${media.id}:${media.dateModified}")
                .build()
        } else {
            ImageRequest.Builder(context)
                .data(media)
                .memoryCacheKey(thumbnailCacheKey(media))
                .build()
        }
    }
    val base = if (shape != null) modifier.clip(shape) else modifier
    Box(
        base
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        AsyncImage(
            model = request,
            contentDescription = media.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        overlay?.invoke()
        when {
            !badges -> Unit
            media.isVideo -> Badge(formatDuration(media.durationMs), Modifier.align(Alignment.BottomEnd))
            media.isGif -> Badge("GIF", Modifier.align(Alignment.BottomEnd))
        }
        // Pops in (or shrinks away) when the item is added to or removed from favourites.
        TileMark(
            visible = favoriteMark && media.isFavorite,
            fromScale = 0.2f,
            spec = spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(4.dp),
        ) {
            Icon(
                Icons.Filled.Favorite,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
            )
        }
        // Reference style: the tile itself doesn't change; a filled check pops in at the top right.
        TileMark(
            visible = selected == true,
            fromScale = 0.4f,
            spec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(5.dp),
        ) {
            SelectedCheck()
        }
        if (onOpenFullscreen != null) {
            TileMark(
                visible = selected != null,
                fromScale = 1f,
                spec = tween(SELECTION_BAR_FADE_MS),
                modifier = Modifier.align(Alignment.TopStart),
            ) {
                // 40dp touch target around a 24dp button.
                Box(
                    Modifier
                        .size(40.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClickLabel = "Open full screen",
                            onClick = onOpenFullscreen,
                        ),
                ) {
                    Box(
                        Modifier
                            .padding(5.dp)
                            .size(24.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.OpenInFull,
                            contentDescription = "Open full screen",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * A small mark on a tile (favourite heart, selection check, open button) that fades and scales in
 * or out as [visible] changes. Much lighter than AnimatedVisibility, which grid tiles paid for
 * three times over on every row a fast scroll brought in: hidden, it composes nothing at all, and
 * a tile scrolling in shows its marks straight away rather than popping them in.
 */
@Composable
private fun TileMark(
    visible: Boolean,
    fromScale: Float,
    spec: AnimationSpec<Float>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(if (visible) 1f else 0f) }
    val scope = rememberCoroutineScope()
    val target = if (visible) 1f else 0f
    SideEffect {
        if (progress.targetValue != target) scope.launch { progress.animateTo(target, spec) }
    }
    // Only read while hidden (or going), so a shown mark never re-runs this every frame.
    if (!visible && progress.value <= 0f) return
    Box(
        modifier.graphicsLayer {
            val p = progress.value
            alpha = p.coerceIn(0f, 1f)
            val scale = fromScale + (1f - fromScale) * p
            scaleX = scale
            scaleY = scale
        },
    ) { content() }
}

/** Blue filled circle with a white check and a thin white ring, as in the reference. */
@Composable
private fun SelectedCheck() {
    Box(
        Modifier
            .size(24.dp)
            .background(MaterialTheme.colorScheme.strongAccent, CircleShape)
            .border(1.5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.onStrongAccent, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun Badge(text: String, modifier: Modifier) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier
            .padding(4.dp)
            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}
