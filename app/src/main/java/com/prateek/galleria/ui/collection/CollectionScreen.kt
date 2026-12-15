package com.prateek.galleria.ui.collection

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.prateek.galleria.data.AlbumCovers
import com.prateek.galleria.data.MediaLists
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.model.MediaSource
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.data.settings.Grouping
import com.prateek.galleria.data.settings.SettingsRepository
import com.prateek.galleria.data.settings.HeaderTitleSize
import com.prateek.galleria.data.settings.columnsKey
import com.prateek.galleria.data.viewKey
import com.prateek.galleria.ui.appViewModel
import com.prateek.galleria.ui.components.AlbumArtworkDialog
import com.prateek.galleria.ui.components.ColumnCountDialog
import com.prateek.galleria.ui.components.DateScrollBar
import com.prateek.galleria.ui.components.ConvertGifDialog
import com.prateek.galleria.ui.components.DeleteConfirmDialog
import com.prateek.galleria.ui.components.EmptyState
import com.prateek.galleria.ui.components.FilterMediaDialog
import com.prateek.galleria.ui.components.GlassMenu
import com.prateek.galleria.ui.components.GlassMenuItem
import com.prateek.galleria.ui.components.GlassScaffold
import com.prateek.galleria.ui.components.GlassTopBar
import com.prateek.galleria.ui.components.GlassTopBarHeight
import com.prateek.galleria.ui.components.GoToTopButton
import com.prateek.galleria.ui.components.GoToTopSize
import com.prateek.galleria.ui.components.GridEntry
import com.prateek.galleria.ui.components.LoadingState
import com.prateek.galleria.ui.components.MediaGrid
import com.prateek.galleria.ui.components.MediaOrderDialog
import com.prateek.galleria.ui.components.MoveToFolderDialog
import com.prateek.galleria.ui.components.NewFolderDialog
import com.prateek.galleria.ui.components.RenameSelectionDialog
import com.prateek.galleria.ui.components.VanishTravel
import com.prateek.galleria.ui.components.VideoFolderGroupings
import com.prateek.galleria.ui.components.ViewTypeDialog
import com.prateek.galleria.ui.components.rememberMediaActions
import com.prateek.galleria.ui.components.rememberScrolledDown
import com.prateek.galleria.ui.components.rememberTopBarHiding
import com.prateek.galleria.ui.components.smoothScrollToTop
import com.prateek.galleria.ui.components.systemBarsAndCutout
import com.prateek.galleria.ui.components.thumbnailCacheKey
import com.prateek.galleria.ui.navigation.CollectionRoute
import com.prateek.galleria.ui.selection.SELECTION_BAR_FADE_MS
import com.prateek.galleria.ui.selection.SelectionBarSwitcher
import com.prateek.galleria.ui.selection.SelectionMenu
import com.prateek.galleria.ui.selection.SelectionTopBar
import com.prateek.galleria.ui.selection.StandardSelectionActions
import com.prateek.galleria.ui.selection.rememberSelectionState
import com.prateek.galleria.ui.selection.selectionMenuItems
import com.prateek.galleria.ui.transition.rememberRevealId
import com.prateek.galleria.ui.viewer.StatusBarIconsOverImage
import com.prateek.galleria.util.formatLongDateTime
import com.prateek.galleria.util.mediaCountLabel
import com.prateek.galleria.util.formatSize
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CollectionUi(
    val media: List<Media>,
    val entries: List<GridEntry>,
    /** The header artwork, the same item the Albums page shows. */
    val cover: Media?,
    /** The artwork was picked with "Select artwork" (rather than the default). */
    val coverChosen: Boolean,
) {
    val gifCount: Int = media.count { it.isGif }
    val videoCount: Int = media.count { it.isVideo }
    val photoCount: Int = media.size - gifCount - videoCount
}

class CollectionViewModel(
    lists: MediaLists,
    val settings: SettingsRepository,
    private val covers: AlbumCovers,
    handle: SavedStateHandle,
) : ViewModel() {
    private val route = handle.toRoute<CollectionRoute>()
    val title: String = route.title
    val source: MediaSource = MediaSource.decode(route.source)

    /** The folder this screen shows, if it is one. */
    val albumId: Long? = (source as? MediaSource.Album)?.bucketId

    /** Where this page's chosen artwork is kept: folders and Favorites can change theirs. */
    val artworkKey: Long? = albumId ?: AlbumCovers.FAVORITES.takeIf { source == MediaSource.Favorites }

    val ui: StateFlow<CollectionUi?> = combine(lists.observe(source), covers.chosen) { arranged, chosen ->
        val media = arranged.media
        val chosenId = artworkKey?.let { chosen[it] }
        val cover = when {
            // Default artwork: the item at the top of the album.
            albumId != null -> MediaLists.coverOf(media, chosenId) { media.firstOrNull() }
            // Favorites: the newest favourite, unless one was picked.
            artworkKey != null -> MediaLists.coverOf(media, chosenId) { media.maxByOrNull { it.dateTaken } }
            else -> media.maxByOrNull { it.dateTaken }
        }
        CollectionUi(media, arranged.entries(), cover, coverChosen = chosenId != null && cover?.id == chosenId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectArtwork(media: Media) {
        artworkKey?.let { covers.select(it, media.id) }
    }

    fun useDefaultArtwork() {
        artworkKey?.let { covers.useDefault(it) }
    }
}

private enum class CollectionDialog { NONE, SORT, FILTER, COLUMNS, ARTWORK, VIEW_TYPE }

private val TitleFadeRange = 48.dp

/** The last stretch of the album name's way up, over which it glides into the top bar. */
private val TitleJoinRange = 96.dp

/** "Go to top" sits under the back button: lined up with it, just below the top bar. */
private val GoToTopStart = 28.dp - GoToTopSize / 2

/** Space between the top bar and "Go to top". */
private val GoToTopGap = 8.dp

/** From the back button's centre to "Go to top"'s: the way the arrow travels coming out. */
private val BackToGoToTop = GlassTopBarHeight + GoToTopGap + GoToTopSize / 2 - (GlassTopBarHeight - 4.dp) / 2

/** How far along the glide the bar's own title starts fading in over the gliding name. */
private const val JoinHandOver = 0.8f

/**
 * The count moves this much closer under the album name: just a little, so the name's
 * descenders (J, y, g…) never touch it…
 */
private val CountLift = 2.dp

/** …and the first date this much closer under the count (out of the 11dp that used to be there, and into the date's own top space)… */
private val CountGapCut = 19.dp

/** …and the artwork grows by all the room taken out, so the grid still starts where it always did. */
private val ArtworkGrowth = CountLift + CountGapCut

/** …the space that used to be under the count. */
private val OldCountGap = 11.dp

/** Without date headers, the space between the count and the first photos. */
private val CountToMediaGap = 10.dp

/** Same inset as the grid's date headers, so the album name, counts and dates line up. */
private val HeaderTextInset = 12.dp

/** Opaque at the top, easing smoothly to fully transparent just before the artwork's bottom edge. */
private val ArtworkFadeMask: Brush = Brush.verticalGradient(
    *Array(11) { i ->
        val x = i / 10f
        val eased = x * x * (3 - 2 * x)
        (0.3f + 0.65f * x) to Color.Black.copy(alpha = 1f - eased)
    },
)

/** One album, Favorites, or any other [MediaSource] as a grid under a large artwork header. */
@Composable
fun CollectionScreen(
    onBack: () -> Unit,
    onOpenMedia: (MediaSource, Media) -> Unit,
    onOpenSettings: () -> Unit,
    /** Search inside this page (an album or Favorites), titled [String]. */
    onSearch: (MediaSource, String) -> Unit,
    /** "Cleanup" in the ⋮ menu: this page's photos and videos one at a time. */
    onOpenCleanup: (MediaSource) -> Unit,
) {
    val vm = appViewModel { c, h -> CollectionViewModel(c.mediaLists, c.settings, c.albumCovers, h) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val settings by vm.settings.state.collectAsStateWithLifecycle()
    val selection = rememberSelectionState()
    val actions = rememberMediaActions { confirmed -> if (confirmed) selection.clear() }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf(CollectionDialog.NONE) }
    // "Select artwork": the next tap on an item makes it the album's artwork.
    var pickingArtwork by rememberSaveable { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val revealId = rememberRevealId(vm.source)
    val selectedMedia = remember(ui, selection.selected) {
        { ui?.media.orEmpty().filter { it.id in selection } }
    }

    // This album's own column count (or the one every album shares), apart from the Galleria page's.
    val columnsKey = vm.source.columnsKey
    val columns = settings.columnsOf(columnsKey)

    // A folder from the Videos page's Folders tab: a list (like a file manager) or a grid, by
    // "Change View Type".
    val videoFolder = vm.source is MediaSource.FolderVideos
    val listView = videoFolder && settings.videoFolderList
    // Settings → Appearance → "Show album artwork": off, the page opens on a plain top bar. The
    // list view has none either way.
    val hasHeader = settings.showAlbumArtwork && ui?.cover != null && !listView
    // How far the header has scrolled under the top bar: 0 = artwork fully shown, 1 = gone.
    val density = LocalDensity.current
    val barPx = WindowInsets.systemBarsAndCutout().getTop(density) + with(density) { GlassTopBarHeight.roundToPx() }
    val fadePx = with(density) { TitleFadeRange.toPx() }
    var headerHeight by remember { mutableIntStateOf(0) }
    val collapse by remember(hasHeader, barPx, fadePx) {
        derivedStateOf {
            when {
                !hasHeader || headerHeight == 0 || gridState.firstVisibleItemIndex > 0 -> 1f
                else -> {
                    val start = headerHeight - barPx - fadePx
                    ((gridState.firstVisibleItemScrollOffset - start) / fadePx).coerceIn(0f, 1f)
                }
            }
        }
    }

    // The album name glides from the header into the top bar title as the header scrolls away.
    // Not while the bar hides on scroll (it's gone by then) or while selecting.
    val join = remember { TitleJoin() }
    val joinRange = with(density) { TitleJoinRange.toPx() }
    val joining = hasHeader && join.ready && !settings.hideTopBarOnScroll && !selection.isActive && !pickingArtwork
    val joinProgress = { join.progress(gridState, joinRange) }

    val overArtwork by remember(hasHeader) { derivedStateOf { hasHeader && collapse < 0.5f } }
    // "Hide the top bar when scrolling": the bar slides away as soon as the album scrolls (artwork
    // included), so it never appears over the album's media; it's back only at the very top.
    val topBarHidden = rememberTopBarHiding(
        enabled = settings.hideTopBarOnScroll && !selection.isActive && !pickingArtwork && !menuOpen,
        state = gridState,
    )
    // The bar's glass fades in with the selection bar instead of popping in.
    val selectingGlass by animateFloatAsState(
        if (selection.isActive || pickingArtwork) 1f else 0f,
        tween(SELECTION_BAR_FADE_MS),
        label = "selection-glass",
    )
    StatusBarIconsOverImage(overArtwork && !selection.isActive && !pickingArtwork)
    val scrolledDown = rememberScrolledDown(gridState)

    GlassScaffold(
        topBarGlassAlpha = { maxOf(collapse, selectingGlass) },
        topBarHidden = topBarHidden,
        topBar = {
            SelectionBarSwitcher(
                selecting = selection.isActive || pickingArtwork,
                selectionBar = {
                    if (pickingArtwork) {
                        PickArtworkBar(onCancel = { pickingArtwork = false })
                    } else {
                        SelectionTopBar(selection, total = ui?.media?.size ?: 0) {
                            StandardSelectionActions(selectedMedia, actions)
                        }
                    }
                },
            ) {
                // Over the artwork the icons are white; they take the normal colour as the bar fills in.
                val iconColor = if (hasHeader) lerp(Color.White, MaterialTheme.colorScheme.onSurface, collapse) else LocalContentColor.current
                CompositionLocalProvider(LocalContentColor provides iconColor) {
                    GlassTopBar(
                        title = vm.title,
                        subtitle = if (hasHeader) null else ui?.let { mediaCountLabel(it.photoCount, it.gifCount, it.videoCount) }?.ifEmpty { null },
                        titleContent = if (hasHeader) {
                            {
                                Text(
                                    vm.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    // While gliding, the same colour as the name it takes over from.
                                    color = if (joining) MaterialTheme.colorScheme.onBackground else Color.Unspecified,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    onTextLayout = { join.barBaseline = it.firstBaseline },
                                    modifier = Modifier
                                        .onGloballyPositioned { join.barTitle = it.positionInRoot() }
                                        .graphicsLayer {
                                            alpha = if (joining) smoothStep(JoinHandOver, 1f, joinProgress()) else collapse
                                        },
                                )
                            }
                        } else {
                            null
                        },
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
            }
        },
        overlay = {
            Box(Modifier.matchParentSize().onGloballyPositioned { join.overlayOrigin = it.positionInRoot() })
            if (joining) GlidingTitle(vm.title, join, joinProgress)
            // "Go to top": comes out of the back button once the album is scrolled down a way.
            GoToTopButton(
                visible = scrolledDown && ui?.cover != null && !selection.isActive && !pickingArtwork,
                // With the top bar staying while scrolling it comes out of the back button above it;
                // with the bar hiding on scroll it vanishes in and out where it is, like the Galleria
                // page's.
                travel = if (settings.hideTopBarOnScroll) VanishTravel else BackToGoToTop,
                onClick = { scope.launch { gridState.smoothScrollToTop() } },
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Top + WindowInsetsSides.Start))
                    .padding(start = GoToTopStart, top = GlassTopBarHeight + GoToTopGap)
                    // Follows the top bar when it slides away on scroll.
                    .graphicsLayer { translationY = -topBarHidden() * GlassTopBarHeight.toPx() },
            )
            SelectionMenu(
                selection = selection,
                allIds = { ui?.media.orEmpty().mapTo(HashSet()) { it.id } },
                extra = { selectionMenuItems(selectedMedia, actions) },
            )
            GlassMenu(
                visible = menuOpen,
                onDismiss = { menuOpen = false },
                items = buildList {
                    // A new folder inside this album's folder (albums only).
                    val folder = if (vm.albumId != null) ui?.media?.firstOrNull()?.relativePath else null
                    if (folder != null && actions.canModify) {
                        add(GlassMenuItem("New folder", Icons.Outlined.CreateNewFolder) { actions.newFolder(folder) })
                    }
                    add(GlassMenuItem("Media Order", Icons.AutoMirrored.Outlined.Sort) { dialog = CollectionDialog.SORT })
                    // A Videos page folder holds only videos: nothing to filter.
                    if (vm.source !is MediaSource.FolderVideos) {
                        add(GlassMenuItem("Filter media", Icons.Outlined.FilterList) { dialog = CollectionDialog.FILTER })
                    }
                    if (videoFolder) {
                        add(GlassMenuItem("Change View Type", Icons.AutoMirrored.Outlined.ViewList) { dialog = CollectionDialog.VIEW_TYPE })
                    }
                    // A list has no columns to count.
                    if (!listView) {
                        add(GlassMenuItem("Column count", Icons.Outlined.GridView) { dialog = CollectionDialog.COLUMNS })
                    }
                    if (vm.artworkKey != null && hasHeader) {
                        add(GlassMenuItem("Album artwork", Icons.Outlined.Wallpaper) { dialog = CollectionDialog.ARTWORK })
                    }
                },
                // Icon boxes along the top, above the options: search inside this album, Cleanup
                // (its photos and videos one at a time), share everything in it, Settings.
                iconRow = buildList {
                    add(GlassMenuItem("Search in ${vm.title}", Icons.Outlined.Search) { onSearch(vm.source, vm.title) })
                    if (!ui?.media.isNullOrEmpty()) {
                        add(GlassMenuItem("Cleanup", Icons.Outlined.CleaningServices) { onOpenCleanup(vm.source) })
                    }
                    add(GlassMenuItem("Share all", Icons.Outlined.Share) { actions.share(ui?.media.orEmpty()) })
                    add(GlassMenuItem("Settings", Icons.Outlined.Settings, onOpenSettings))
                },
            )
            NewFolderDialog(actions)
            val close = { dialog = CollectionDialog.NONE }
            // Albums and Favorites: "This Album Only" keeps the order to this page; without it,
            // every album follows the new order.
            val viewKey = vm.source.viewKey
            // A Videos page folder follows (and changes) the order of the Folders tab: its own, apart
            // from the All tab's. Grouped by date at most (it's all one folder, and all videos).
            MediaOrderDialog(
                visible = dialog == CollectionDialog.SORT,
                view = if (videoFolder) settings.videoFoldersView else settings.viewOf(viewKey),
                onApply = { chosen, albumOnly ->
                    vm.settings.update { if (videoFolder) it.applyVideoFoldersView(chosen) else it.applyView(viewKey, chosen, albumOnly) }
                },
                onDismiss = close,
                groupings = if (videoFolder) VideoFolderGroupings else Grouping.entries.filter { it != Grouping.FOLDER || viewKey == null },
                // Ticked each time it opens: a change here is for this album unless unticked.
                albumOnly = if (viewKey != null) true else null,
            )
            ViewTypeDialog(
                visible = dialog == CollectionDialog.VIEW_TYPE,
                list = settings.videoFolderList,
                onSelect = { list -> vm.settings.update { it.copy(videoFolderList = list) } },
                onDismiss = close,
            )
            FilterMediaDialog(
                visible = dialog == CollectionDialog.FILTER,
                shown = settings.shownKinds,
                onApply = { kinds -> vm.settings.update { it.copy(shownKinds = kinds) } },
                onDismiss = close,
            )
            AlbumArtworkDialog(
                visible = dialog == CollectionDialog.ARTWORK,
                chosen = ui?.coverChosen == true,
                onUseDefault = vm::useDefaultArtwork,
                onSelect = {
                    selection.clear()
                    pickingArtwork = true
                },
                onDismiss = close,
            )
            // Each album (and Favorites) keeps its own count; "Apply to all" sets every album's.
            ColumnCountDialog(
                visible = dialog == CollectionDialog.COLUMNS,
                current = columns,
                range = GallerySettings.MIN_COLUMNS..GallerySettings.MAX_COLUMNS,
                onSelect = { n -> vm.settings.update { it.withColumns(columnsKey, n, applyToAll = false) } },
                onDismiss = close,
                onSelectForAll = { n -> vm.settings.update { it.withColumns(columnsKey, n, applyToAll = true) } },
            )
            DeleteConfirmDialog(actions)
            MoveToFolderDialog(actions)
            RenameSelectionDialog(actions)
            ConvertGifDialog(actions)
        },
    ) { padding ->
        val state = ui
        val cover = state?.cover
        when {
            state == null -> LoadingState(padding)
            cover == null -> EmptyState(
                padding,
                if (vm.source == MediaSource.Favorites) "Tap ♡ on a photo to add it here" else "Nothing here",
            )
            else -> {
                val direction = LocalLayoutDirection.current
                MediaGrid(
                    modifier = Modifier.onGloballyPositioned { join.gridTop = it.positionInRoot().y },
                    entries = state.entries,
                    // The header artwork runs up behind the status bar, so no top padding (without
                    // it, the grid starts below the top bar).
                    contentPadding = PaddingValues(
                        start = padding.calculateStartPadding(direction),
                        top = if (hasHeader) 0.dp else padding.calculateTopPadding(),
                        end = padding.calculateEndPadding(direction),
                        bottom = padding.calculateBottomPadding(),
                    ),
                    state = gridState,
                    columns = columns,
                    onColumnsChange = { n -> vm.settings.update { it.withColumns(columnsKey, n, applyToAll = false) } },
                    // The list view: each video's name, then when it was taken (as the full screen
                    // viewer's top bar shows it) and its size.
                    listSubtitle = if (listView) {
                        { media -> "${formatLongDateTime(settings.videoFoldersView.sort.dateOf(media))} – ${formatSize(media.size)}" }
                    } else {
                        null
                    },
                    // "Item Size" (Customizations), as the folders list above it.
                    listItemSize = settings.listItemSize,
                    // While picking artwork a tap picks (and long-press doesn't start a selection).
                    selection = if (pickingArtwork) null else selection,
                    onClick = { media ->
                        if (pickingArtwork) {
                            vm.selectArtwork(media)
                            pickingArtwork = false
                            // Up to the header, where the new artwork shows.
                            scope.launch { gridState.smoothScrollToTop() }
                        } else {
                            onOpenMedia(vm.source, media)
                        }
                    },
                    header = if (!hasHeader) {
                        null
                    } else {
                        {
                            CollectionHeader(
                                title = vm.title,
                                subtitle = mediaCountLabel(state.photoCount, state.gifCount, state.videoCount),
                                cover = cover,
                                oneLine = settings.albumNameOneLine,
                                titleSize = settings.headerTitleSize,
                                showCount = settings.headerShowCount,
                                dateBelow = state.entries.firstOrNull() is GridEntry.Header,
                                modifier = Modifier.onSizeChanged { headerHeight = it.height },
                                onTitleLayout = { layout ->
                                    join.headerBaseline = layout.firstBaseline
                                    join.headerOneLine = layout.lineCount == 1
                                },
                                titleModifier = Modifier
                                    .onGloballyPositioned {
                                        join.headerLeft = it.positionInRoot().x
                                        join.headerTop = it.positionInParent().y
                                    }
                                    // The gliding copy takes over as soon as the name starts moving.
                                    .graphicsLayer { alpha = if (joining && joinProgress() > 0f) 0f else 1f },
                            )
                        }
                    },
                    revealId = revealId,
                )
                // The dotted scroll bar on the right while scrolling (no date on album pages).
                Box(Modifier.fillMaxSize()) {
                    DateScrollBar(
                        state = gridState,
                        entries = state.entries,
                        headerCount = if (hasHeader) 1 else 0,
                        label = null,
                        top = padding.calculateTopPadding() + 8.dp,
                        bottom = padding.calculateBottomPadding() + 8.dp,
                        enabled = !selection.isActive && !pickingArtwork,
                    )
                }
            }
        }
    }
}

/**
 * The album name on its way from the header into the top bar: the header's big bold name,
 * shrinking and sliding until it sits on the bar's title, which fades in over the last stretch.
 */
@Composable
private fun BoxScope.GlidingTitle(title: String, join: TitleJoin, progress: () -> Float) {
    val endScale = MaterialTheme.typography.titleLarge.fontSize.value / MaterialTheme.typography.displayMedium.fontSize.value
    Text(
        title,
        style = MaterialTheme.typography.displayMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .align(Alignment.TopStart)
            .graphicsLayer {
                val p = progress()
                val g = glide(p)
                val scale = 1f + (endScale - 1f) * g
                val baseline = join.headerBaseline
                // Scale around the left end of the baseline, which is the point being moved.
                transformOrigin = TransformOrigin(0f, if (size.height > 0f) baseline / size.height else 0f)
                scaleX = scale
                scaleY = scale
                val target = join.barTitle.y + join.barBaseline
                val x = join.headerLeft + (join.barTitle.x - join.headerLeft) * g
                val y = target + TitleJoinRange.toPx() * (1f - g)
                translationX = x - join.overlayOrigin.x
                translationY = y - join.overlayOrigin.y - baseline
                alpha = if (p <= 0f) 0f else 1f - smoothStep(JoinHandOver, 1f, p)
            },
    )
}

/** Top bar while picking album artwork: a cancel button and what to do. Back cancels too. */
@Composable
private fun PickArtworkBar(onCancel: () -> Unit) {
    BackHandler(onBack = onCancel)
    GlassTopBar(
        title = "Select artwork",
        subtitle = "Tap a photo or video",
        navigationIcon = {
            IconButton(onClick = onCancel) {
                Icon(Icons.Filled.Close, contentDescription = "Cancel")
            }
        },
    )
}


/**
 * Large artwork that bleeds to the screen edges and fades into the background, with the
 * album name in big bold type over its lower edge and the item count underneath.
 */
@Composable
internal fun CollectionHeader(
    title: String,
    subtitle: String,
    cover: Media,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    /** "Limit album names to 1 line". */
    oneLine: Boolean = true,
    /** "Title size" (Album Thumbnail Style → Artwork header). */
    titleSize: HeaderTitleSize = HeaderTitleSize.MEDIUM,
    /** "Show the file count" under the name. */
    showCount: Boolean = true,
    /** The grid starts with a date header (it has room above it the count can sit in). */
    dateBelow: Boolean = true,
    onTitleLayout: (TextLayoutResult) -> Unit = {},
) {
    val context = LocalContext.current
    val request = remember(cover.id, cover.dateModified) {
        ImageRequest.Builder(context)
            // Photos: the picture itself, decoded at the header's size. (The system's cached
            // thumbnail is small and heavily compressed, which looked noisy blown up this big.)
            .data(if (cover.isVideo) cover else cover.uri)
            // The tile's thumbnail is already in memory: show it at once, sharpen when ready.
            .placeholderMemoryCacheKey(thumbnailCacheKey(cover))
            .build()
    }
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }

    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Square on phones; capped in landscape so the grid stays reachable. Grown by the room
            // taken out under the name and count, so the grid still starts where it did.
            val artHeight = min(maxWidth, windowHeight * 0.62f) + ArtworkGrowth
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(artHeight),
            ) {
                // The artwork itself fades out (an alpha mask, not a colour overlay), so there is no
                // edge where it ends, however bright the picture is.
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(ArtworkFadeMask, blendMode = BlendMode.DstIn)
                        },
                ) {
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    // Keeps the back and menu buttons readable on bright artwork.
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.45f), 0.28f to Color.Transparent)),
                    )
                }
                Text(
                    title,
                    style = when (titleSize) {
                        HeaderTitleSize.SMALL -> MaterialTheme.typography.displaySmall
                        HeaderTitleSize.MEDIUM -> MaterialTheme.typography.displayMedium
                        HeaderTitleSize.LARGE -> MaterialTheme.typography.displayLarge
                    },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = if (oneLine) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = onTitleLayout,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = HeaderTextInset)
                        .then(titleModifier),
                )
            }
        }
        // Tucked close under the name, and the first date close under it: pulled up into the
        // name's empty line space, and laid out shorter than it is.
        if (showCount && subtitle.isNotEmpty()) Text(
            subtitle,
            style = MaterialTheme.typography.titleMedium.copy(lineHeight = 18.sp),
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(start = HeaderTextInset, end = HeaderTextInset)
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val lift = CountLift.roundToPx()
                    // Tucked into the first date's own top space when there is one; with no date
                    // headers (grouped by "All"), the photos start a little below the count
                    // instead of over it.
                    val cut = if (dateBelow) CountGapCut.roundToPx() - OldCountGap.roundToPx() else -CountToMediaGap.roundToPx()
                    layout(placeable.width, (placeable.height - lift - cut).coerceAtLeast(0)) { placeable.place(0, -lift) }
                },
        )
    }
}
