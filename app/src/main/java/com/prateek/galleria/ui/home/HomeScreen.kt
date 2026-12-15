package com.prateek.galleria.ui.home

import androidx.compose.material.icons.automirrored.outlined.ViewList
import com.prateek.galleria.ui.components.FolderRow
import com.prateek.galleria.ui.components.ListItemMetrics
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.ViewModule
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prateek.galleria.data.model.Album
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.model.MediaSource
import com.prateek.galleria.data.settings.AlbumSort
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.data.settings.Grouping
import com.prateek.galleria.data.settings.NaturalOrder
import com.prateek.galleria.ui.appViewModel
import com.prateek.galleria.ui.collection.smoothStep
import com.prateek.galleria.ui.components.AlbumLabel
import com.prateek.galleria.ui.components.AlbumSortDialog
import com.prateek.galleria.ui.components.AlbumTileStyle
import com.prateek.galleria.ui.components.AnimatedTitle
import com.prateek.galleria.ui.components.ColumnCountDialog
import com.prateek.galleria.ui.components.DateScrollBar
import com.prateek.galleria.ui.components.ConvertGifDialog
import com.prateek.galleria.ui.components.DeleteConfirmDialog
import com.prateek.galleria.ui.components.EmptyState
import com.prateek.galleria.ui.components.FilterMediaDialog
import com.prateek.galleria.ui.components.FloatingGlassButton
import com.prateek.galleria.ui.components.FloatingLabel
import com.prateek.galleria.ui.components.GalleriaIcons
import com.prateek.galleria.ui.components.GlassDropdown
import com.prateek.galleria.ui.components.GlassDropdownOption
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.components.GridMenu
import com.prateek.galleria.ui.theme.WordmarkFamily
import com.prateek.galleria.ui.theme.WordmarkTracking
import com.prateek.galleria.ui.components.GridMenuTile
import com.prateek.galleria.ui.components.MenuDotsButton
import com.prateek.galleria.ui.components.GlassScaffold
import com.prateek.galleria.ui.components.GlassSegmentedBar
import com.prateek.galleria.ui.components.GlassSegmentedBarGap
import com.prateek.galleria.ui.components.GlassSegmentedBarHeight
import com.prateek.galleria.ui.components.GlassTopBar
import com.prateek.galleria.ui.components.GlassTopBarHeight
import com.prateek.galleria.ui.components.GridEntry
import com.prateek.galleria.ui.components.LoadingState
import com.prateek.galleria.ui.components.MediaGrid
import com.prateek.galleria.ui.components.MediaOrderDialog
import com.prateek.galleria.ui.components.MediaThumbnail
import com.prateek.galleria.ui.components.MoveToFolderDialog
import com.prateek.galleria.ui.components.PullToRefreshContainer
import com.prateek.galleria.ui.components.NewFolderDialog
import com.prateek.galleria.ui.components.RenameSelectionDialog
import com.prateek.galleria.ui.components.VanishTravel
import com.prateek.galleria.ui.components.VideoGroupings
import com.prateek.galleria.ui.components.plusBottom
import com.prateek.galleria.ui.components.rememberFloatingShown
import com.prateek.galleria.ui.components.rememberMediaActions
import com.prateek.galleria.ui.components.rememberScrolledDown
import com.prateek.galleria.ui.components.rememberTopBarHiding
import com.prateek.galleria.ui.components.smoothScrollToTop
import com.prateek.galleria.ui.components.swipeBetweenTabs
import com.prateek.galleria.ui.components.systemBarsAndCutout
import com.prateek.galleria.ui.selection.SelectionBarSwitcher
import com.prateek.galleria.ui.selection.SelectionState
import com.prateek.galleria.ui.selection.pinchColumns
import com.prateek.galleria.ui.selection.SelectionMenu
import com.prateek.galleria.ui.selection.SelectionTopBar
import com.prateek.galleria.ui.selection.StandardSelectionActions
import com.prateek.galleria.ui.selection.rememberSelectionState
import com.prateek.galleria.ui.selection.selectionMenuItems
import com.prateek.galleria.ui.transition.rememberRevealId
import com.prateek.galleria.util.scrollDateLabel
import com.prateek.galleria.util.step
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** The title's letters rising into place when the app opens. */
private const val TITLE_REVEAL_MS = 900

/** One pass of the wave along the title while refreshing, in seconds. */
private const val TITLE_WAVE_PASS_S = 1.1f

/** The wave fading out once the refresh is done. */
private const val TITLE_WAVE_SETTLE_MS = 420

/** The title comes in once per launch of the app (not every time Home comes back). */
private object TitleAnimation {
    var playedThisLaunch = false
}

private const val PAGE_GALLERIA = 0
private const val PAGE_ALBUMS = 1
private const val PAGE_VIDEOS = 2

/** Where the Albums page's "New folder" makes its folders (Galleria makes Pictures too if missing). */
private const val PICTURES_FOLDER = "Pictures/"

/** The home pages from left to right, as swiping along the top bar walks them. */
private val PAGE_ORDER = listOf(PAGE_VIDEOS, PAGE_GALLERIA, PAGE_ALBUMS)

private fun pageTitle(page: Int): String = when (page) {
    PAGE_VIDEOS -> "Videos"
    PAGE_ALBUMS -> "Albums"
    else -> "Galleria"
}

/** The Galleria page's views, in the order its bottom bar shows them. */
private val GalleriaViews = listOf(
    Grouping.NONE to "All",
    Grouping.DAY to "Days",
    Grouping.MONTH to "Months",
    Grouping.YEAR to "Years",
)

/** The Videos page's tabs, in the order its bottom bar shows them: every video, or by folder. */
private const val VIDEOS_ALL = 0
private const val VIDEOS_FOLDERS = 1
private val VideosTabs = listOf(VIDEOS_ALL to "All", VIDEOS_FOLDERS to "Folders")

/** Which home page (Videos, Galleria or Albums) was open last, so the app reopens on it. */
private object LastHomePage {
    private const val PREFS = "home"
    private const val KEY = "last_page"

    fun read(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, PAGE_GALLERIA)
            .takeIf { it in PAGE_ORDER } ?: PAGE_GALLERIA

    fun write(context: Context, page: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putInt(KEY, page) }
    }
}

private enum class HomeDialog { NONE, SORT, FILTER, COLUMNS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    partialAccess: Boolean,
    onRequestMoreAccess: () -> Unit,
    onOpenMedia: (Media) -> Unit,
    /** A video on the Videos page: it opens in the video player. */
    onOpenVideo: (Media) -> Unit,
    /** A folder on the Videos page's Folders tab: its videos, on a page of their own. */
    onOpenVideoFolder: (bucketId: Long, name: String) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    /** Lock Folder (asks for its password or fingerprint first), from the Albums page's ⋮ menu. */
    onOpenLockFolder: () -> Unit,
    onOpenSettings: () -> Unit,
    onSearch: () -> Unit,
    /** "Cleanup" in the ⋮ menu: go through [source] one at a time, keeping or binning each. */
    onOpenCleanup: (MediaSource) -> Unit,
) {
    val vm = appViewModel { c, _ -> HomeViewModel(c.mediaLists, c.mediaRepository, c.settings, c.albumCovers) }
    val container = LocalAppContainer.current
    val timeline by vm.timeline.collectAsStateWithLifecycle()
    val videos by vm.videos.collectAsStateWithLifecycle()
    val albums by vm.albums.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val recycleBin by vm.recycleBin.collectAsStateWithLifecycle()
    val settings by vm.settings.state.collectAsStateWithLifecycle()

    // Galleria and Albums: switched from the drop-down under the title (no swiping). The app
    // opens on whichever of the two was open last.
    val context = LocalContext.current
    var page by rememberSaveable { mutableIntStateOf(LastHomePage.read(context)) }
    LaunchedEffect(page) { LastHomePage.write(context, page) }
    var pageMenuOpen by rememberSaveable { mutableStateOf(false) }
    val photosGrid = rememberLazyGridState()
    val albumsGrid = rememberLazyGridState()
    val videosGrid = rememberLazyGridState()
    val videoFoldersGrid = rememberLazyGridState()
    // The Videos page: All (every video) or Folders (the folders they're in).
    var videosTab by rememberSaveable { mutableIntStateOf(VIDEOS_ALL) }
    // In the Folders tab's own order (its Media Order also arranges the videos inside each folder).
    val foldersSort = settings.videoFoldersView.sort
    val videoFolders = remember(videos, foldersSort) { videos?.media?.let { videoFoldersOf(it, foldersSort) } }
    val revealId = rememberRevealId(MediaSource.All)
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf(HomeDialog.NONE) }

    val selection = rememberSelectionState()
    val actions = rememberMediaActions { confirmed -> if (confirmed) selection.clear() }
    // Selecting works on the page in view (Galleria or Videos); switching pages ends it.
    val pageMedia = { (if (page == PAGE_VIDEOS) videos else timeline)?.media.orEmpty() }
    val selectedMedia = remember(timeline, videos, page, selection.selected) {
        { pageMedia().filter { it.id in selection } }
    }
    // Albums are selected on their own (long-press an album): for moving them to Lock Folder.
    val albumSelection = rememberSelectionState()
    LaunchedEffect(page, videosTab) {
        selection.clear()
        albumSelection.clear()
    }
    val selecting = selection.isActive || albumSelection.isActive

    val photosScrolledDown = rememberScrolledDown(photosGrid)
    val videosScrolledDown = rememberScrolledDown(videosGrid)
    val scope = rememberCoroutineScope()
    // Once the Galleria page (or the Videos page's All tab) is scrolled down a way, "Go to top"
    // comes in, and on the Galleria page the date at the top of the page too. With the top bar
    // staying on screen while scrolling, they come into the bar itself (the date rolls up in place
    // of the title, Go to top joins the bar's Search); with the bar hiding on scroll, they float
    // just below where the bar was, with their own Search.
    val barStays = !settings.hideTopBarOnScroll
    val scrolledDown = when (page) {
        PAGE_GALLERIA -> photosScrolledDown
        PAGE_VIDEOS -> videosTab == VIDEOS_ALL && videosScrolledDown
        else -> false
    }
    val floatingVisible = scrolledDown && !selection.isActive && !pageMenuOpen
    val floatingShown by rememberFloatingShown(floatingVisible)
    // Only the Galleria page shows the date (the title stays put on the Videos page).
    val dateShown = { if (page == PAGE_GALLERIA) floatingShown else 0f }
    val goToTop: () -> Unit = {
        val grid = if (page == PAGE_VIDEOS) videosGrid else photosGrid
        scope.launch { grid.smoothScrollToTop() }
    }
    // The first item showing below the top bar (item offsets start below it).
    val topMedia by remember(photosGrid, partialAccess) {
        derivedStateOf {
            val entries = timeline?.entries ?: return@derivedStateOf null
            val headerCount = if (partialAccess) 1 else 0
            photosGrid.layoutInfo.visibleItemsInfo.firstNotNullOfOrNull { item ->
                if (item.offset.y + item.size.height <= 0) {
                    null
                } else {
                    (entries.getOrNull(item.index - headerCount) as? GridEntry.Item)?.media
                }
            }
        }
    }
    // Kept while the date fades away, so it doesn't blank out first. Read only inside the date
    // labels themselves: reading it here re-ran this whole screen every time a new row reached
    // the top while scrolling, which is what made fast scrolling stutter.
    val lastDate = remember { arrayOf("") }
    val sort = settings.sort
    val grouping = settings.grouping
    val shownDate = remember(sort, grouping) {
        derivedStateOf { topMedia?.let { scrollDateLabel(sort.dateOf(it), grouping) }?.also { lastDate[0] = it } ?: lastDate[0] }
    }
    // "Animated Title" (with High Performance Usage): when the app opens, the title's letters rise
    // into place one after another; pulling down runs a wave along them with the finger, and while
    // the library refreshes the wave keeps going (instead of the bubble and spinner), settling
    // once it's done. After a refresh, the pull is followed again only once it's all the way back up.
    val animatedTitle = settings.highPerformance && settings.animatedTitle
    val titleReveal = remember { Animatable(1f) }
    LaunchedEffect(animatedTitle) {
        if (animatedTitle && !TitleAnimation.playedThisLaunch) {
            TitleAnimation.playedThisLaunch = true
            titleReveal.snapTo(0f)
            titleReveal.animateTo(1f, tween(TITLE_REVEAL_MS, easing = LinearEasing))
        }
    }
    val galleriaPull = rememberPullToRefreshState()
    val albumsPull = rememberPullToRefreshState()
    val videosPull = rememberPullToRefreshState()
    val currentPage by rememberUpdatedState(page)
    val currentPull = {
        when (currentPage) {
            PAGE_GALLERIA -> galleriaPull
            PAGE_VIDEOS -> videosPull
            else -> albumsPull
        }
    }
    var followPull by remember { mutableStateOf(true) }
    LaunchedEffect(vm.refreshing) {
        if (vm.refreshing) followPull = false
    }
    LaunchedEffect(Unit) {
        snapshotFlow { currentPull().distanceFraction <= 0.001f }
            .collect { atRest -> if (atRest && !vm.refreshing) followPull = true }
    }
    val waveAmount = remember { Animatable(0f) }
    var wavePhase by remember { mutableFloatStateOf(0f) }
    val waveRunning = { vm.refreshing || waveAmount.value > 0.001f }
    val titleWaveAmount: () -> Float = {
        val pull = currentPull().distanceFraction
        when {
            waveRunning() -> waveAmount.value
            followPull && pull > 0.001f -> pull.coerceAtMost(1f)
            else -> 0f
        }
    }
    // While pulling, the crest travels along with the finger (half the word by the mark).
    val titleWavePhase: () -> Float = { if (waveRunning()) wavePhase else currentPull().distanceFraction.coerceAtMost(1f) * 0.5f }
    LaunchedEffect(animatedTitle, vm.refreshing) {
        if (!animatedTitle) {
            waveAmount.snapTo(0f)
            return@LaunchedEffect
        }
        suspend fun advance(keepGoing: () -> Boolean) {
            var last = withFrameNanos { it }
            while (keepGoing()) {
                val now = withFrameNanos { it }
                wavePhase = (wavePhase + (now - last) / 1_000_000_000f / TITLE_WAVE_PASS_S) % 1f
                last = now
            }
        }
        if (vm.refreshing) {
            // Picks up from where the pull left the wave, and keeps it running.
            if (waveAmount.value < 0.001f) wavePhase = 0.5f
            waveAmount.snapTo(1f)
            advance { vm.refreshing }
        }
        if (waveAmount.value > 0.001f) {
            // Done: the wave fades out while it carries on moving.
            coroutineScope {
                launch { waveAmount.animateTo(0f, tween(TITLE_WAVE_SETTLE_MS)) }
                advance { waveAmount.value > 0.001f }
            }
        }
    }
    val topBarHidden = rememberTopBarHiding(
        enabled = settings.hideTopBarOnScroll && !selecting && !pageMenuOpen && !menuOpen,
        state = when (page) {
            PAGE_GALLERIA -> photosGrid
            PAGE_VIDEOS -> if (videosTab == VIDEOS_FOLDERS) videoFoldersGrid else videosGrid
            else -> albumsGrid
        },
    )

    GlassScaffold(
        topBarHidden = topBarHidden,
        topBar = {
            // Swiping sideways along the top bar walks the pages round and round: Videos ‹ Galleria
            // › Albums, and past either end on to the page at the other end (taps on its title and
            // buttons still work as before).
            Box(
                Modifier.swipeBetweenTabs(enabled = !selecting && !pageMenuOpen && !menuOpen) { step ->
                    page = PAGE_ORDER[Math.floorMod(PAGE_ORDER.indexOf(page) + step, PAGE_ORDER.size)]
                },
            ) {
                SelectionBarSwitcher(
                    selecting = selecting,
                    selectionBar = {
                        if (albumSelection.isActive) {
                            SelectionTopBar(albumSelection, total = albums?.size ?: 0) {
                                IconButton(
                                    onClick = {
                                        // Every item in them, file by file, into same-name folders
                                        // in Lock Folder (unless "Add to" says otherwise).
                                        val buckets = albumSelection.selected
                                        val ids = container.mediaRepository.media.value.orEmpty()
                                            .filter { it.bucketId in buckets }
                                            .map { it.id }
                                        container.lockRequests.ask(ids, fromAlbums = true)
                                        albumSelection.clear()
                                    },
                                ) {
                                    Icon(Icons.Outlined.Lock, contentDescription = "Move to Lock Folder")
                                }
                            }
                        } else {
                            SelectionTopBar(selection, total = pageMedia().size) {
                                StandardSelectionActions(selectedMedia, actions)
                            }
                        }
                    },
                ) {
                    GlassTopBar(
                        title = pageTitle(page),
                        titleContent = {
                            // With the bar staying on screen: scrolled down, the title and count roll up
                            // and away while the date rises into their place; back near the top they
                            // roll back in.
                            Box(contentAlignment = Alignment.CenterStart) {
                                PageSwitcherTitle(
                                    title = pageTitle(page),
                                    animated = animatedTitle,
                                    reveal = { titleReveal.value },
                                    waveAmount = titleWaveAmount,
                                    wavePhase = titleWavePhase,
                                    subtitle = when {
                                        !settings.showTopBarCount -> null
                                        page == PAGE_GALLERIA -> timeline?.let { "${it.media.size} items" }
                                        page == PAGE_VIDEOS && videosTab == VIDEOS_FOLDERS ->
                                            videoFolders?.let { if (it.size == 1) "1 folder" else "${it.size} folders" }
                                        page == PAGE_VIDEOS -> videos?.let { if (it.media.size == 1) "1 video" else "${it.media.size} videos" }
                                        else -> albums?.let { "${it.size} albums" }
                                    },
                                    open = pageMenuOpen,
                                    onClick = { pageMenuOpen = !pageMenuOpen },
                                    modifier = if (barStays) {
                                        Modifier.graphicsLayer {
                                            val p = dateShown()
                                            alpha = 1f - smoothStep(0f, 0.55f, p)
                                            translationY = -p * TitleRollTravel.toPx()
                                        }
                                    } else {
                                        Modifier
                                    },
                                )
                                if (barStays) TopBarDate({ shownDate.value }, shown = dateShown)
                            }
                        },
                        actions = {
                            // With the bar staying on screen, "Go to top" comes in just left of Search.
                            if (barStays && (page == PAGE_GALLERIA || page == PAGE_VIDEOS)) {
                                TopBarGoToTop(shown = { floatingShown }, onClick = goToTop)
                            }
                            IconButton(onClick = onSearch) {
                                Icon(Icons.Outlined.Search, contentDescription = "Search")
                            }
                            // Stays in sight while its menu is open, as a × that closes it.
                            MenuDotsButton(open = menuOpen) { menuOpen = !menuOpen }
                        },
                    )
                }
            }
        },
        overlay = {
            // With the bar hiding on scroll, once the Galleria page is scrolled down a way, just below
            // where the bar was: the date at the top of the page (as the tab shows dates) on the left;
            // Search and "Go to top" on the right. All three come and go together.
            if (!barStays) Row(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(start = 16.dp, end = 12.dp, top = GlassTopBarHeight + 8.dp)
                    // Follows the top bar when it slides away on scroll.
                    .graphicsLayer { translationY = -topBarHidden() * GlassTopBarHeight.toPx() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f).padding(end = 12.dp)) {
                    FloatingDate({ shownDate.value }, shown = dateShown)
                }
                FloatingGlassButton(
                    icon = Icons.Outlined.Search,
                    contentDescription = "Search",
                    visible = floatingVisible,
                    shown = { floatingShown },
                    travel = VanishTravel,
                    onClick = onSearch,
                )
                Spacer(Modifier.width(12.dp))
                FloatingGlassButton(
                    icon = Icons.Filled.ArrowUpward,
                    contentDescription = "Go to top",
                    visible = floatingVisible,
                    shown = { floatingShown },
                    travel = VanishTravel,
                    onClick = goToTop,
                )
            }
            // All / Days / Months / Years, floating just above the bottom of the Galleria page.
            AnimatedVisibility(
                visible = page == PAGE_GALLERIA && !selection.isActive,
                enter = fadeIn(tween(200)) + slideInVertically(tween(250)) { it / 2 },
                exit = fadeOut(tween(150)) + slideOutVertically(tween(200)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(start = 16.dp, end = 16.dp, bottom = GlassSegmentedBarGap),
            ) {
                GlassSegmentedBar(
                    segments = GalleriaViews,
                    selected = settings.grouping,
                    onSelect = { grouping -> vm.settings.update { it.copy(grouping = grouping) } },
                )
            }
            // All / Folders, floating just above the bottom of the Videos page.
            AnimatedVisibility(
                visible = page == PAGE_VIDEOS && !selection.isActive,
                enter = fadeIn(tween(200)) + slideInVertically(tween(250)) { it / 2 },
                exit = fadeOut(tween(150)) + slideOutVertically(tween(200)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(start = 16.dp, end = 16.dp, bottom = GlassSegmentedBarGap),
            ) {
                GlassSegmentedBar(
                    segments = VideosTabs,
                    selected = videosTab,
                    onSelect = { videosTab = it },
                )
            }
            GlassDropdown(
                visible = pageMenuOpen,
                onDismiss = { pageMenuOpen = false },
                options = listOf(
                    GlassDropdownOption("Galleria", Icons.Outlined.PhotoLibrary, page == PAGE_GALLERIA) { page = PAGE_GALLERIA },
                    GlassDropdownOption("Albums", GalleriaIcons.Albums, page == PAGE_ALBUMS) {
                        selection.clear()
                        page = PAGE_ALBUMS
                    },
                    GlassDropdownOption("Videos", Icons.Outlined.VideoLibrary, page == PAGE_VIDEOS) { page = PAGE_VIDEOS },
                ),
            )
            SelectionMenu(
                selection = selection,
                allIds = { pageMedia().mapTo(HashSet()) { it.id } },
                extra = { selectionMenuItems(selectedMedia, actions) },
            )
            SelectionMenu(
                selection = albumSelection,
                allIds = { albums.orEmpty().mapTo(HashSet()) { it.bucketId } },
            )
            GridMenu(
                visible = menuOpen,
                onDismiss = { menuOpen = false },
                tiles = buildList {
                    // Cleanup first: this page's photos and videos, one at a time.
                    add(
                        GridMenuTile("Cleanup", Icons.Outlined.CleaningServices) {
                            onOpenCleanup(if (page == PAGE_VIDEOS) MediaSource.Videos else MediaSource.All)
                        },
                    )
                    // The Albums page: a new folder (inside Pictures) and Lock Folder.
                    if (page == PAGE_ALBUMS) {
                        add(GridMenuTile("New folder", Icons.Outlined.CreateNewFolder) { actions.newFolder(PICTURES_FOLDER) })
                        add(GridMenuTile("Lock Folder", Icons.Outlined.Lock, onClick = onOpenLockFolder))
                    }
                    add(GridMenuTile(if (page == PAGE_ALBUMS) "Sort by" else "Media Order", Icons.AutoMirrored.Outlined.Sort) { dialog = HomeDialog.SORT })
                    // The Videos page shows every video, so filtering doesn't apply there.
                    if (page != PAGE_VIDEOS) add(GridMenuTile("Filter", Icons.Outlined.FilterList) { dialog = HomeDialog.FILTER })
                    // "View type": the Videos page's folders as a list or a grid, the albums as a
                    // grid or a list.
                    if (page == PAGE_ALBUMS || (page == PAGE_VIDEOS && videosTab == VIDEOS_FOLDERS)) {
                        val grid = if (page == PAGE_ALBUMS) !settings.albumsList else settings.videoFoldersGrid
                        add(
                            GridMenuTile("View type", if (grid) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView) {
                                vm.settings.update {
                                    if (page == PAGE_ALBUMS) it.copy(albumsList = !it.albumsList) else it.copy(videoFoldersGrid = !it.videoFoldersGrid)
                                }
                            },
                        )
                    }
                    // A list has no columns to count.
                    val listShown = (page == PAGE_VIDEOS && videosTab == VIDEOS_FOLDERS) || (page == PAGE_ALBUMS && settings.albumsList)
                    if (!listShown) add(GridMenuTile("Columns", Icons.Outlined.ViewModule) { dialog = HomeDialog.COLUMNS })
                    add(GridMenuTile("Settings", Icons.Outlined.Settings, onClick = onOpenSettings))
                },
            )
            NewFolderDialog(actions)
            val close = { dialog = HomeDialog.NONE }
            FilterMediaDialog(
                visible = dialog == HomeDialog.FILTER,
                shown = settings.shownKinds,
                onApply = { kinds -> vm.settings.update { it.copy(shownKinds = kinds) } },
                onDismiss = close,
            )
            if (page == PAGE_GALLERIA || page == PAGE_VIDEOS) {
                // Each page keeps its own order: Galleria's here, or the Videos page's — where All
                // and Folders each have their own too (Folders: the folders and what's inside them).
                val foldersTab = page == PAGE_VIDEOS && videosTab == VIDEOS_FOLDERS
                MediaOrderDialog(
                    visible = dialog == HomeDialog.SORT,
                    view = when {
                        foldersTab -> settings.videoFoldersView
                        page == PAGE_VIDEOS -> settings.videosView
                        else -> settings.view
                    },
                    onApply = { chosen, _ ->
                        vm.settings.update {
                            when {
                                foldersTab -> it.applyVideoFoldersView(chosen)
                                page == PAGE_VIDEOS -> it.applyVideosView(chosen)
                                else -> it.applyView(null, chosen, albumOnly = false)
                            }
                        }
                    },
                    onDismiss = close,
                    groupings = when {
                        // A list of folders has nothing to group (inside a folder, it can).
                        foldersTab -> emptyList()
                        page == PAGE_VIDEOS -> VideoGroupings
                        else -> Grouping.entries
                    },
                )
                ColumnCountDialog(
                    visible = dialog == HomeDialog.COLUMNS,
                    current = if (page == PAGE_VIDEOS) settings.videoColumns else settings.photoColumns,
                    range = GallerySettings.MIN_COLUMNS..GallerySettings.MAX_COLUMNS,
                    onSelect = { n ->
                        vm.settings.update { if (page == PAGE_VIDEOS) it.copy(videoColumns = n) else it.copy(photoColumns = n) }
                    },
                    onDismiss = close,
                )
            } else {
                AlbumSortDialog(dialog == HomeDialog.SORT, settings, vm.settings::update, close)
                ColumnCountDialog(
                    visible = dialog == HomeDialog.COLUMNS,
                    current = settings.albumColumns,
                    range = GallerySettings.ALBUM_COLUMN_RANGE,
                    onSelect = { n -> vm.settings.update { it.copy(albumColumns = n) } },
                    onDismiss = close,
                )
            }
            DeleteConfirmDialog(actions)
            MoveToFolderDialog(actions)
            RenameSelectionDialog(actions)
            ConvertGifDialog(actions)
        },
    ) { padding ->
        // Material "fade through": the old page fades out quickly, the new one fades in and
        // settles from a slight zoom, so the two never overlap at full strength.
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                (fadeIn(tween(210, delayMillis = 70)) + scaleIn(tween(210, delayMillis = 70), initialScale = 0.96f))
                    .togetherWith(fadeOut(tween(70)))
            },
            label = "home-page",
            modifier = Modifier.fillMaxSize(),
        ) { index ->
            when (index) {
                PAGE_GALLERIA -> Box(
                    Modifier
                        .fillMaxSize()
                        // Swiping sideways across the page moves along All / Days / Months / Years.
                        .swipeBetweenTabs(enabled = !selection.isActive) { step ->
                            GalleriaViews.step(settings.grouping, step)?.let { grouping ->
                                vm.settings.update { it.copy(grouping = grouping) }
                            }
                        },
                ) {
                    val ui = timeline
                    PullToRefreshContainer(
                        enabled = settings.pullToRefresh && !selection.isActive,
                        refreshing = vm.refreshing,
                        onRefresh = vm::refreshLibrary,
                        top = padding.calculateTopPadding(),
                        showSpinner = !animatedTitle,
                        state = galleriaPull,
                    ) {
                    when {
                        ui == null -> LoadingState(padding)
                        ui.media.isEmpty() -> EmptyState(padding, "No photos or videos yet")
                        else -> MediaGrid(
                            entries = ui.entries,
                            // Room under the last row for the All / Days / Months / Years bar.
                            contentPadding = padding.plusBottom(GlassSegmentedBarHeight + GlassSegmentedBarGap * 2),
                            onClick = onOpenMedia,
                            state = photosGrid,
                            columns = settings.photoColumns,
                            onColumnsChange = { n -> vm.settings.update { it.copy(photoColumns = n) } },
                            selection = selection,
                            header = if (partialAccess) {
                                { PartialAccessBanner(onRequestMoreAccess) }
                            } else {
                                null
                            },
                            revealId = revealId,
                        )
                    }
                    }
                    // The dotted date scroll bar along the right edge while scrolling.
                    if (ui != null && ui.media.isNotEmpty()) {
                        DateScrollBar(
                            state = photosGrid,
                            entries = ui.entries,
                            headerCount = if (partialAccess) 1 else 0,
                            label = { scrollDateLabel(settings.sort.dateOf(it), settings.grouping) },
                            top = padding.calculateTopPadding() + 8.dp,
                            bottom = padding.calculateBottomPadding() + GlassSegmentedBarHeight + GlassSegmentedBarGap * 2,
                            enabled = !selection.isActive,
                        )
                    }
                }
                PAGE_VIDEOS -> Box(
                    Modifier
                        .fillMaxSize()
                        // Swiping sideways across the page moves between All and Folders.
                        .swipeBetweenTabs(enabled = !selection.isActive) { step ->
                            VideosTabs.step(videosTab, step)?.let { videosTab = it }
                        },
                ) {
                    val ui = videos
                    // Room under the last row for the All / Folders bar.
                    val listPadding = padding.plusBottom(GlassSegmentedBarHeight + GlassSegmentedBarGap * 2)
                    PullToRefreshContainer(
                        enabled = settings.pullToRefresh && !selection.isActive,
                        refreshing = vm.refreshing,
                        onRefresh = vm::refreshLibrary,
                        top = padding.calculateTopPadding(),
                        showSpinner = !animatedTitle,
                        state = videosPull,
                    ) {
                        // The tabs slide the way the finger went: Folders comes in from the right.
                        AnimatedContent(
                            targetState = videosTab,
                            transitionSpec = {
                                val forward = targetState > initialState
                                (fadeIn(tween(220, delayMillis = 40)) + slideInHorizontally(tween(260)) { w -> if (forward) w / 5 else -w / 5 })
                                    .togetherWith(fadeOut(tween(110)) + slideOutHorizontally(tween(260)) { w -> if (forward) -w / 5 else w / 5 })
                            },
                            label = "videos-tab",
                            modifier = Modifier.fillMaxSize(),
                        ) { tab ->
                            when {
                                ui == null -> LoadingState(padding)
                                ui.media.isEmpty() -> EmptyState(padding, "No videos yet")
                                tab == VIDEOS_FOLDERS && settings.videoFoldersGrid -> VideoFolderGrid(
                                    folders = videoFolders.orEmpty(),
                                    state = videoFoldersGrid,
                                    contentPadding = listPadding,
                                    columns = settings.albumColumns,
                                    style = AlbumTileStyle.of(settings),
                                    onColumnsChange = { n -> vm.settings.update { it.copy(albumColumns = n) } },
                                    onOpen = { onOpenVideoFolder(it.bucketId, it.name) },
                                )
                                tab == VIDEOS_FOLDERS -> VideoFolderList(
                                    folders = videoFolders.orEmpty(),
                                    state = videoFoldersGrid,
                                    contentPadding = listPadding,
                                    itemSize = settings.listItemSize,
                                    onOpen = { onOpenVideoFolder(it.bucketId, it.name) },
                                )
                                else -> MediaGrid(
                                    entries = ui.entries,
                                    contentPadding = listPadding,
                                    onClick = onOpenVideo,
                                    state = videosGrid,
                                    columns = settings.videoColumns,
                                    onColumnsChange = { n -> vm.settings.update { it.copy(videoColumns = n) } },
                                    selection = selection,
                                )
                            }
                        }
                    }
                    if (ui != null && ui.media.isNotEmpty() && videosTab == VIDEOS_ALL) {
                        DateScrollBar(
                            state = videosGrid,
                            entries = ui.entries,
                            headerCount = 0,
                            label = { scrollDateLabel(settings.videosView.sort.dateOf(it), settings.videosView.grouping) },
                            top = padding.calculateTopPadding() + 8.dp,
                            bottom = padding.calculateBottomPadding() + GlassSegmentedBarHeight + GlassSegmentedBarGap * 2,
                            enabled = !selection.isActive,
                        )
                    }
                }
                else -> PullToRefreshContainer(
                    enabled = settings.pullToRefresh && !albumSelection.isActive,
                    refreshing = vm.refreshing,
                    onRefresh = vm::refreshLibrary,
                    top = padding.calculateTopPadding(),
                    showSpinner = !animatedTitle,
                    state = albumsPull,
                ) {
                    val list = albums
                    val bin = recycleBin
                    when {
                        list == null -> LoadingState(padding)
                        else -> AlbumsGrid(
                            albums = list,
                            favorites = favorites,
                            recycleBin = bin,
                            // "Show the recycle bin as the last album"; off, it's sorted in with the albums.
                            recycleBinAt = if (bin == null || settings.recycleBinLast) {
                                list.size
                            } else {
                                recycleBinPosition(list, bin, settings.albumSort)
                            },
                            columns = settings.albumColumns,
                            style = AlbumTileStyle.of(settings),
                            padding = padding,
                            state = albumsGrid,
                            selection = albumSelection,
                            onColumnsChange = { n -> vm.settings.update { it.copy(albumColumns = n) } },
                            listMetrics = if (settings.albumsList) ListItemMetrics.of(settings.listItemSize) else null,
                            onOpenAlbum = onOpenAlbum,
                            onOpenFavorites = onOpenFavorites,
                            onOpenRecycleBin = onOpenRecycleBin,
                        )
                    }
                }
            }
        }
    }
}

/** "Galleria ⌄": the current page's name with a chevron; tapping it opens the page drop-down. */
@Composable
private fun PageSwitcherTitle(
    title: String,
    /** "Animated Title" is on (see [AnimatedTitle]). */
    animated: Boolean,
    reveal: () -> Float,
    waveAmount: () -> Float,
    wavePhase: () -> Float,
    subtitle: String?,
    open: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chevron by animateFloatAsState(if (open) 180f else 0f, tween(200), label = "chevron")
    Column(
        modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClickLabel = "Switch page",
            onClick = onClick,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The wordmark look: Inter Display Black, tight, at the title's usual size; "Animated
            // Title" moves its letters as before.
            val titleStyle = MaterialTheme.typography.titleLarge.copy(
                fontFamily = WordmarkFamily,
                fontWeight = FontWeight.Black,
                letterSpacing = WordmarkTracking,
            )
            if (animated) {
                AnimatedTitle(title, titleStyle, reveal = reveal, waveAmount = waveAmount, wavePhase = wavePhase)
            } else {
                Text(title, style = titleStyle, maxLines = 1)
            }
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 2.dp)
                    .size(22.dp)
                    .graphicsLayer { rotationZ = chevron },
            )
        }
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                // Tucked up close under the title (the space above its letters and below the
                // title's are mostly empty line height).
                modifier = Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val pull = CountPull.roundToPx()
                    layout(placeable.width, placeable.height - pull) { placeable.place(0, -pull) }
                },
            )
        }
    }
}

/** How much closer the count sits under the page title than plain text would. */
private val CountPull = 5.dp

/**
 * The Albums page's columns: exactly the chosen count on a phone held upright, and proportionally
 * more tiles of about the same size on wider screens (landscape, tablets). A minimum tile width
 * worked out from the count lost a column on narrower phones once the page's side padding and the
 * gaps were taken off, so 4 columns showed as 3.
 */
private data class AlbumColumns(val columns: Int) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val count = maxOf(columns, columns * availableSize / AlbumsReferenceWidth.roundToPx()).coerceAtLeast(1)
        val cells = (availableSize - spacing * (count - 1)).coerceAtLeast(0)
        val size = cells / count
        val extra = cells % count
        return List(count) { size + if (it < extra) 1 else 0 }
    }
}

/**
 * Tile area per chosen count: an upright phone up to ~470dp wide (after the page's padding) shows
 * exactly the chosen count; only wider screens add columns.
 */
private val AlbumsReferenceWidth = 360.dp

private const val FAVORITES_KEY = "favorites"
private const val RECYCLE_BIN_KEY = "recycle-bin"

/**
 * Where the recycle bin goes among [albums] when it isn't pinned last: by the time something was
 * last put in it, by its name ("Recycle bin") or by how many items it holds, like the albums.
 */
/**
 * Where the recycle bin goes among [albums] when it isn't pinned last: by when something was last
 * deleted, by its name, or by how many items it holds, like the albums around it.
 */
internal fun recycleBinPosition(albums: List<Album>, bin: SpecialAlbum, sort: AlbumSort): Int {
    val index = when (sort) {
        AlbumSort.LATEST -> {
            val latest = bin.cover?.dateModified ?: 0L
            albums.indexOfFirst { it.latest < latest }
        }
        AlbumSort.NAME -> albums.indexOfFirst { NaturalOrder.compare(it.name, RECYCLE_BIN_NAME) > 0 }
        AlbumSort.COUNT -> albums.indexOfFirst { it.count < bin.count }
    }
    return if (index < 0) albums.size else index
}

private const val RECYCLE_BIN_NAME = "Recycle bin"

@Composable
private fun AlbumsGrid(
    albums: List<Album>,
    favorites: SpecialAlbum?,
    recycleBin: SpecialAlbum?,
    /** How many albums come before the recycle bin. */
    recycleBinAt: Int,
    columns: Int,
    style: AlbumTileStyle,
    padding: PaddingValues,
    state: LazyGridState,
    /** Albums picked by a long-press (then tapped), for Lock Folder. */
    selection: SelectionState,
    onColumnsChange: (Int) -> Unit,
    /** "Change View Type" set to list: each album a row this big ("Item Size"); null keeps the grid. */
    listMetrics: ListItemMetrics?,
    onOpenAlbum: (Album) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenRecycleBin: () -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val haptics = LocalHapticFeedback.current
    val selecting = selection.isActive
    val list = listMetrics != null
    val inset = if (list) 0.dp else 12.dp
    LazyVerticalGrid(
        columns = if (list) GridCells.Fixed(1) else AlbumColumns(columns),
        state = state,
        // Pinch for bigger or smaller album tiles, like the photo grids.
        modifier = if (list) Modifier else Modifier.pinchColumns(columns, GallerySettings.ALBUM_COLUMN_RANGE, onColumnsChange),
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction) + inset,
            top = padding.calculateTopPadding() + if (list) 4.dp else 8.dp,
            end = padding.calculateEndPadding(direction) + inset,
            bottom = padding.calculateBottomPadding(),
        ),
        horizontalArrangement = Arrangement.spacedBy(inset),
        verticalArrangement = Arrangement.spacedBy(if (list) 0.dp else 16.dp),
    ) {
        // Favorites appears only once something is starred, ahead of the folders.
        if (favorites != null) {
            item(key = FAVORITES_KEY, contentType = "album") {
                AlbumTile(
                    name = "Favorites",
                    count = favorites.count,
                    cover = favorites.cover,
                    placeholder = Icons.Outlined.FavoriteBorder,
                    style = style,
                    listMetrics = listMetrics,
                    // While albums are being picked, Favorites and the recycle bin can't be.
                    onClick = { if (!selecting) onOpenFavorites() },
                    favoriteMark = true,
                )
            }
        }
        if (albums.isEmpty() && favorites == null && recycleBin == null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(PaddingValues(), "No albums yet")
            }
        }
        val binAt = recycleBinAt.coerceIn(0, albums.size)
        val albumTile: @Composable (Album) -> Unit = { album ->
            AlbumTile(
                name = album.name,
                count = album.count,
                cover = album.cover,
                placeholder = Icons.Outlined.Photo,
                style = style,
                listMetrics = listMetrics,
                onClick = { if (selecting) selection.toggle(album.bucketId) else onOpenAlbum(album) },
                selected = if (selecting) album.bucketId in selection else null,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    selection.toggle(album.bucketId)
                },
            )
        }
        items(albums.subList(0, binAt), key = { it.bucketId }, contentType = { "album" }) { albumTile(it) }
        if (recycleBin != null) {
            item(key = RECYCLE_BIN_KEY, contentType = "album") {
                AlbumTile(
                    name = RECYCLE_BIN_NAME,
                    count = recycleBin.count,
                    cover = recycleBin.cover,
                    placeholder = Icons.Outlined.Delete,
                    style = style,
                    listMetrics = listMetrics,
                    onClick = { if (!selecting) onOpenRecycleBin() },
                )
            }
        }
        items(albums.subList(binAt, albums.size), key = { it.bucketId }, contentType = { "album" }) { albumTile(it) }
    }
}

@Composable
private fun AlbumTile(
    name: String,
    count: Int,
    cover: Media?,
    placeholder: ImageVector,
    style: AlbumTileStyle,
    onClick: () -> Unit,
    /** Only the Favorites tile shows the heart on its cover. */
    favoriteMark: Boolean = false,
    /** While albums are being picked: whether this one is; null otherwise. */
    selected: Boolean? = null,
    /** Starts picking albums (folders only). */
    onLongClick: (() -> Unit)? = null,
    /** List view: a row this big instead of a tile. */
    listMetrics: ListItemMetrics? = null,
) {
    if (listMetrics != null) {
        val items = if (count == 1) "1 item" else "$count items"
        FolderRow(
            title = name,
            subtitle = items,
            metrics = listMetrics,
            onClick = onClick,
            onLongClick = onLongClick,
            selected = selected,
        ) { thumb ->
            if (cover != null) {
                MediaThumbnail(cover, thumb, shape = RoundedCornerShape(10.dp), badges = false, favoriteMark = favoriteMark)
            } else {
                Box(
                    thumb
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(placeholder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                }
            }
        }
        return
    }
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        if (cover != null) {
            MediaThumbnail(cover, shape = shape, badges = false, favoriteMark = favoriteMark, selected = selected)
        } else {
            // Nothing to show yet (e.g. an empty recycle bin).
            Box(
                Modifier
                    .clip(shape)
                    .aspectRatio(1f)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    placeholder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        AlbumLabel(name, count, style)
    }
}

@Composable
private fun PartialAccessBanner(onManage: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Galleria can only see the photos you selected.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onManage) { Text("Manage") }
        }
    }
}

/** How far the top bar's title rolls up and away, and the date (and Go to top) rise from. */
private val TitleRollTravel = 20.dp

/**
 * "Go to top" in the top bar, left of Search (while the bar stays on screen when scrolling).
 * It rises, grows and fades in with the date that takes the title's place, sharing its [shown].
 * Its slot is kept while hidden, so Search and ⋮ never shift.
 */
@Composable
private fun TopBarGoToTop(shown: () -> Float, onClick: () -> Unit) {
    val present by remember { derivedStateOf { shown() > 0.01f } }
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        if (!present) return@Box
        IconButton(
            onClick = onClick,
            modifier = Modifier.graphicsLayer {
                val p = shown()
                alpha = smoothStep(0.1f, 0.7f, p)
                translationY = (1f - p) * TitleRollTravel.toPx()
                val s = 0.6f + 0.4f * p
                scaleX = s
                scaleY = s
            },
        ) {
            Icon(Icons.Filled.ArrowUpward, contentDescription = "Go to top")
        }
    }
}

/**
 * The date in the top bar, in place of the title and count: as bold as the floating one (no
 * shadow needed on the glass). It rises into place as they roll away, fading in a little after
 * they start fading out, so the two read as one replacing the other.
 */
@Composable
private fun TopBarDate(text: () -> String, shown: () -> Float) {
    val present by remember { derivedStateOf { shown() > 0.01f } }
    if (!present) return
    Text(
        text(),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.graphicsLayer {
            val p = shown()
            alpha = smoothStep(0.2f, 0.8f, p)
            translationY = (1f - p) * TitleRollTravel.toPx()
        },
    )
}

/** The floating date (bar hiding on scroll), reading [text] in its own scope. */
@Composable
private fun FloatingDate(text: () -> String, shown: () -> Float) {
    FloatingLabel(text = text(), shown = shown, travel = VanishTravel, style = scrollDateStyle())
}

/**
 * The date over the Galleria page while scrolling: big, bold and white with a soft dark shadow in
 * both themes, so it reads over photos (dark text got lost in them on the light theme).
 */
@Composable
private fun scrollDateStyle(): TextStyle = MaterialTheme.typography.headlineSmall.copy(
    color = Color.White,
    fontWeight = FontWeight.Bold,
    letterSpacing = (-0.2).sp,
    shadow = Shadow(color = Color.Black.copy(alpha = 0.6f), blurRadius = 12f),
)
