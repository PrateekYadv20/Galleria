package com.prateek.galleria.ui.viewer

import android.content.pm.ActivityInfo
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prateek.galleria.data.VideoPositions
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.settings.FullscreenRotation
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.data.settings.VideoTapAction
import com.prateek.galleria.data.settings.ViewerAction
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.appViewModel
import com.prateek.galleria.ui.collection.smoothStep
import com.prateek.galleria.ui.components.AnimatedFavoriteIcon
import com.prateek.galleria.ui.components.DeleteConfirmDialog
import com.prateek.galleria.ui.components.GlassMenu
import com.prateek.galleria.ui.components.GlassMenuItem
import com.prateek.galleria.ui.components.LocalGlassHaze
import com.prateek.galleria.ui.components.MediaActions
import com.prateek.galleria.ui.components.ConvertGifDialog
import com.prateek.galleria.ui.components.MoveToFolderDialog
import com.prateek.galleria.ui.components.RenameDialog
import com.prateek.galleria.ui.components.openInExternalPlayer
import com.prateek.galleria.ui.components.rememberMediaActions
import com.prateek.galleria.ui.components.systemBarsAndCutout
import com.prateek.galleria.ui.transition.LocalNavAnimatedVisibilityScope
import com.prateek.galleria.ui.transition.LocalTileBounds
import com.prateek.galleria.ui.transition.LocalViewerReturn
import com.prateek.galleria.ui.transition.isScreenClosing
import com.prateek.galleria.ui.transition.isScreenTransitionRunning
import com.prateek.galleria.util.VIEWER_NAME_LENGTH
import com.prateek.galleria.util.formatLongDateTime
import com.prateek.galleria.util.shortName
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ActionBarHeight = 64.dp

/** Spring of the open/close animation between the grid tile and full screen. */
private const val HERO_STIFFNESS = 420f

/** "Automatically hide system UI": how long an item shows its bars before they hide. */
private const val AUTO_HIDE_DELAY_MS = 2_000L

/** Taps within this fraction of either screen edge jump to the previous/next item. */
private const val SIDE_TAP_ZONE = 0.15f

@Composable
fun ViewerScreen(onBack: () -> Unit, onOpenSettings: () -> Unit) {
    val container = LocalAppContainer.current
    val vm = appViewModel { c, h -> ViewerViewModel(c.mediaLists, h) }
    val items by vm.items.collectAsStateWithLifecycle()
    val settings by container.settings.state.collectAsStateWithLifecycle()
    var chromeVisible by rememberSaveable { mutableStateOf(true) }
    // Remembers the item on screen, so the grid can bring it into view when the viewer closes.
    val viewerReturn = LocalViewerReturn.current
    var shownId by remember { mutableStateOf<Long?>(null) }

    // "Automatically hide system UI": 2 s after an item first shows, the bars, buttons and file
    // name hide. Once per item: after a tap brings them back they stay, and coming back to an
    // item doesn't hide them again. A tap during those 2 s counts as the item's turn too.
    var autoHidden by rememberSaveable { mutableStateOf(longArrayOf()) }
    var autoHidePending by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(shownId, settings.autoHideSystemUi) {
        val id = shownId ?: return@LaunchedEffect
        if (!settings.autoHideSystemUi || id in autoHidden) return@LaunchedEffect
        autoHidePending = id
        try {
            delay(AUTO_HIDE_DELAY_MS)
            if (autoHidePending == id) {
                chromeVisible = false
                autoHidden += id
            }
        } finally {
            if (autoHidePending == id) autoHidePending = null
        }
    }

    // "Change orientation" locks the screen only while the viewer is open.
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    val pageInfo = remember { ViewerPageInfo() }
    // "Rotate fullscreen media by"; the orientation lock button holds the screen as it is over it.
    val transitioning = isScreenTransitionRunning()
    val locked = OrientationLock.locked
    val lockHold = OrientationLock.hold
    LaunchedEffect(activity, settings.fullscreenRotation, transitioning, locked, lockHold) {
        if (activity == null) return@LaunchedEffect
        if (locked) {
            activity.requestedOrientation = lockHold
            return@LaunchedEffect
        }
        // Not mid-animation: turning the screen re-lays everything out. Closing keeps the
        // orientation it has; the screen is handed back to the system once the viewer is gone.
        if (transitioning) return@LaunchedEffect
        when (settings.fullscreenRotation) {
            FullscreenRotation.SYSTEM -> activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            // The sensor decides, even with the phone's auto-rotate off.
            FullscreenRotation.DEVICE_ROTATION -> activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            // Wide media turns the screen sideways (either way round), tall or square media upright.
            // Only once the page knows the media's real shape, so it never turns on a guess.
            FullscreenRotation.ASPECT_RATIO -> snapshotFlow { shownId?.let(pageInfo::aspect) }
                .filterNotNull()
                .map { aspect -> aspect > 1f }
                .distinctUntilChanged()
                .collect { wide ->
                    activity.requestedOrientation = if (wide) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }
                }
        }
    }

    ViewerSystemBars(visible = chromeVisible)

    // "High Performance Usage": opening and closing, 0 = the media sits in its grid tile, 1 = full
    // screen. Driven by the screen's own enter/exit transition, so the nav host waits for it before
    // removing the viewer. Off, the nav host zooms the whole viewer in and out instead.
    val hero = settings.highPerformance
    val navTransition = LocalNavAnimatedVisibilityScope.current?.transition?.takeIf { hero }
    val expand = navTransition?.animateFloat(
        transitionSpec = { spring(dampingRatio = 1f, stiffness = HERO_STIFFNESS) },
        label = "viewer-hero",
    ) { if (it == EnterExitState.Visible) 1f else 0f }
    val heroProgress: () -> Float = { expand?.value ?: 1f }

    // The tile the media flies out of (and back into) stays blank meanwhile, so it isn't drawn twice.
    val tiles = LocalTileBounds.current
    DisposableEffect(tiles) {
        if (hero) tiles.hiddenId = vm.currentId
        onDispose { tiles.hiddenId = null }
    }
    val closing = isScreenClosing()
    LaunchedEffect(closing, hero) {
        // Zoomed in: the viewer fades out over the grid instead, so the tile stays.
        if (closing && hero) tiles.hiddenId = shownId?.takeUnless { pageInfo.isZoomed(it) }
    }

    Box(
        Modifier
            .fillMaxSize()
            // The grid shows through as the media flies back into its tile.
            .drawBehind { drawRect(Color.Black, alpha = heroProgress().coerceIn(0f, 1f)) },
    ) {
        val list = items ?: return@Box
        if (list.isEmpty()) {
            // Everything in this list was deleted (or the search no longer matches).
            LaunchedEffect(Unit) { onBack() }
            return@Box
        }
        CompositionLocalProvider(LocalViewerPageInfo provides pageInfo) {
            ViewerPager(
                items = list,
                initialId = vm.currentId,
                settings = settings,
                videoPositions = container.videoPositions,
                chromeVisible = chromeVisible,
                onToggleChrome = {
                    autoHidePending?.let { id ->
                        autoHidePending = null
                        autoHidden += id
                    }
                    chromeVisible = !chromeVisible
                },
                onHideChrome = { chromeVisible = false },
                onPageChanged = {
                    vm.currentId = it.id
                    shownId = it.id
                    viewerReturn.set(vm.source, it.id)
                },
                onBack = onBack,
                onOpenSettings = onOpenSettings,
                heroProgress = heroProgress,
            )
        }
    }
}

@Composable
private fun ViewerPager(
    items: List<Media>,
    initialId: Long,
    settings: GallerySettings,
    videoPositions: VideoPositions,
    chromeVisible: Boolean,
    onToggleChrome: () -> Unit,
    onHideChrome: () -> Unit,
    onPageChanged: (Media) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    heroProgress: () -> Float,
) {
    val initialPage = remember { items.indexOfFirst { it.id == initialId }.coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = initialPage) { items.size }
    // "Rotate" taps per photo, while it's in the viewer.
    val rotateTaps = remember { mutableStateMapOf<Long, Int>() }
    val current = items.getOrNull(pagerState.currentPage.coerceIn(0, items.lastIndex))
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Players start once the opening animation is over (a video surface can't be scaled mid-animation).
    val transitioning = isScreenTransitionRunning()
    val videoPlayer = rememberViewerVideoPlayer()
    // "Keep Screen Awake": photos (Fullscreen Media) and videos, paused too (Videos). Without it,
    // a video still keeps the screen on while it plays.
    val currentSettings by rememberUpdatedState(settings)
    val currentMedia by rememberUpdatedState(current)
    KeepScreenAwake {
        val shown = currentMedia
        when {
            shown == null -> false
            shown.isVideo -> currentSettings.keepAwakeVideos || videoPlayer.playing
            else -> currentSettings.keepAwakeImages
        }
    }
    // A video starts as soon as a fling is heading to it, not only once the pager has come to a
    // complete stop; while a finger is still dragging, the page it started on keeps playing.
    val dragging by pagerState.interactionSource.collectIsDraggedAsState()
    val playingPage by remember {
        derivedStateOf {
            if (pagerState.isScrollInProgress && !dragging) pagerState.targetPage else pagerState.settledPage
        }
    }
    // Closing (or opening) mid-swipe: settle on one page at once, so the closing animation
    // doesn't show half of one photo and half of the next.
    LaunchedEffect(transitioning) {
        if (transitioning && pagerState.currentPageOffsetFraction != 0f) {
            pagerState.scrollToPage(pagerState.currentPage)
        }
    }
    // Build the player while nothing is moving, so the first video doesn't pay for it mid-swipe.
    LaunchedEffect(transitioning) {
        if (!transitioning && items.any { it.isVideo }) {
            withFrameNanos { }
            videoPlayer.get()
        }
    }

    LaunchedEffect(pagerState, items) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            items.getOrNull(page)?.let(onPageChanged)
        }
    }

    val currentItem by rememberUpdatedState(current)
    val onVideo by rememberUpdatedState(current?.isVideo == true)
    val showsVideoControls by rememberUpdatedState(chromeVisible)
    val barHidesFully by rememberUpdatedState(settings.hideProgressBar)
    val density = LocalDensity.current
    val bottomInsetPx = WindowInsets.systemBarsAndCutout().getBottom(density)
    val shortcuts = if (settings.showShortcutButtons) ViewerAction.entries.filter { it in settings.shortcutActions } else emptyList()
    // Without shortcut buttons there is no bottom bar, and video controls sit at the bottom.
    val bottomBarHeight = if (shortcuts.isEmpty()) 0.dp else ActionBarHeight
    // Blur source for the top bar's and the delete dialog's glass.
    val haze = rememberHazeState()

    // "Allow closing the fullscreen view with a down gesture": swiping down on media that isn't
    // zoomed in drags it down, shrinking, while the bars and background fade; let go far enough
    // down (or flick it) and the viewer closes from there, otherwise it springs back.
    val swipe = remember { SwipeToCloseState() }
    val pageInfo = LocalViewerPageInfo.current
    val swipeAllowed by rememberUpdatedState(settings.closeWithDownGesture && !transitioning)
    val close by rememberUpdatedState(onBack)

    // "Swipe up to show info": swiping the media up slides its details up from the bottom; a
    // swipe down, a tap on the media, back or the round arrow slides them away again.
    val info = remember { InfoPanelState() }
    val infoAllowed by rememberUpdatedState(settings.swipeUpForInfo && !transitioning)
    BackHandler(enabled = info.isShown) { info.close(scope) }
    val tapMedia: () -> Unit = { if (info.isShown) info.close(scope) else onToggleChrome() }
    val pageChromeVisible = chromeVisible && !info.isOpen

    // Places the pages: grown from / shrunk into the grid tile, dragged, or moved up for the details.
    val tiles = LocalTileBounds.current
    val hero = remember { ViewerHero(swipe, info) }
    hero.progress = heroProgress
    hero.tile = { currentItem?.let { item -> if (pageInfo?.isZoomed(item.id) == true) null else tiles.get(item.id) } }
    hero.aspect = {
        currentItem?.let { item ->
            pageInfo?.aspect(item.id) ?: if (item.width > 0 && item.height > 0) item.width.toFloat() / item.height else null
        }
    }

    // "Media Background": behind the pages, filling the space around the media.
    // With "Ambient Glow" on, videos glow on their own pages instead.
    MediaBackdrop(
        current,
        settings.mediaBackground,
        skip = { settings.ambientGlow && it.isVideo },
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = (1f - swipe.progress) * heroProgress().coerceIn(0f, 1f) },
    )

    HorizontalPager(
        state = pagerState,
        key = { items[it].id },
        beyondViewportPageCount = 1,
        pageSpacing = 12.dp,
        modifier = Modifier
            .fillMaxSize()
            .swipeDownToClose(
                state = swipe,
                scope = scope,
                canStart = {
                    val item = currentItem
                    swipeAllowed && item != null && !pagerState.isScrollInProgress && pageInfo?.isZoomed(item.id) != true
                },
                onClose = { close() },
                info = info,
                canShowInfo = {
                    val item = currentItem
                    infoAllowed && item != null && !pagerState.isScrollInProgress && pageInfo?.isZoomed(item.id) != true
                },
            )
            .hazeSource(haze)
            .then(with(hero) { Modifier.place() })
            .then(
                if (settings.tapSidesToChangeMedia) {
                    Modifier.sideTaps(
                        // Leave the video seek bar alone (shown or hidden): it reaches into the side zones.
                        excludedBottomPx = {
                            when {
                                !onVideo -> 0
                                showsVideoControls -> bottomInsetPx + with(density) { (bottomBarHeight + VideoControlsHeight).roundToPx() }
                                // "Completely Hide Progress Bar": nothing left at the bottom to protect.
                                barHidesFully -> 0
                                else -> with(density) { HiddenSeekBarTouchTop.roundToPx() }
                            }
                        },
                    ) { direction ->
                        val target = pagerState.currentPage + direction
                        if (currentItem != null && target in items.indices) {
                            scope.launch { pagerState.scrollToPage(target) }
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) { page ->
        val media = items[page]
        if (media.isVideo) {
            val external = settings.videoTapAction == VideoTapAction.DEFAULT_PLAYER_APP
            VideoPage(
                media = media,
                active = playingPage == page && !transitioning && !external,
                // High Performance Usage: the videos either side of the playing one wait ready in
                // players of their own, so switching to one plays it at once (1080p or less).
                keepReady = settings.highPerformance && !transitioning && !external &&
                    abs(page - playingPage) == 1 && media.canBeKeptReady(),
                videoPlayer = videoPlayer,
                chromeVisible = pageChromeVisible,
                onTap = tapMedia,
                onHideChrome = onHideChrome,
                onPlayExternally = if (external) {
                    { openInExternalPlayer(context, media) }
                } else {
                    null
                },
                bottomInset = bottomBarHeight,
                autoplay = settings.playVideosAutomatically,
                loop = settings.loopVideos,
                positions = if (settings.rememberVideoPosition) videoPositions else null,
                oneToOneZoom = settings.oneToOneDoubleTap,
                doubleTapSkipMs = if (settings.tapSidesToChangeMedia) null else settings.doubleTapSkipSeconds * 1000L,
                ambientGlow = settings.ambientGlow,
                hideProgressBar = settings.hideProgressBar,
                infoShown = info.isShown,
            )
        } else {
            ImagePage(
                media = media,
                // The Rotate button's taps on this photo, each a quarter turn clockwise.
                turns = rotateTaps[media.id] ?: 0,
                rotateWithGestures = settings.rotateWithGestures,
                oneToOneZoom = settings.oneToOneDoubleTap,
                onTap = tapMedia,
                deferFull = transitioning,
            )
        }
    }

    if (current != null) {
        CompositionLocalProvider(LocalGlassHaze provides haze) {
            ViewerChrome(
                media = current,
                visible = pageChromeVisible,
                shortcuts = shortcuts,
                // Fades away as the media is swiped down to close, the details come up, or the viewer closes.
                modifier = Modifier.graphicsLayer {
                    alpha = (1f - smoothStep(0f, 0.5f, swipe.progress)) * (1f - info.progress) *
                        smoothStep(0.5f, 1f, heroProgress())
                },
                onShowInfo = { info.open(scope) },
                onRotate = { rotateTaps[current.id] = (rotateTaps[current.id] ?: 0) + 1 },
                onBack = onBack,
                // "Show Settings in Three Dots Menu".
                onOpenSettings = onOpenSettings.takeIf { settings.showSettingsInViewerMenu },
                // Where the video on screen is now (its start when it isn't playing here).
                videoPosition = {
                    val playsHere = settings.videoTapAction != VideoTapAction.DEFAULT_PLAYER_APP && !transitioning
                    if (playsHere && current.isVideo && playingPage == pagerState.currentPage) videoPlayer.get().currentPosition else 0L
                },
            )
        }
    }

    InfoPanel(
        state = info,
        media = current,
        haze = haze,
        modifier = Modifier.graphicsLayer { alpha = heroProgress().coerceIn(0f, 1f) },
    )
    // With the details up, a round back arrow over the media puts them away.
    if (info.isShown) {
        Box(
            Modifier
                .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(8.dp)
                .graphicsLayer { alpha = info.progress * heroProgress().coerceIn(0f, 1f) }
                .size(40.dp)
                .background(Color.Black.copy(alpha = 0.45f), CircleShape),
        ) {
            IconButton(onClick = { info.close(scope) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Hide details", tint = Color.White)
            }
        }
    }
}

@Composable
private fun ViewerChrome(
    media: Media,
    visible: Boolean,
    /** "Visible button actions" while "Show shortcut buttons at the bottom" is on; none = no bar. */
    shortcuts: List<ViewerAction>,
    /** "Rotate": a quarter turn clockwise for the photo on screen. */
    onRotate: () -> Unit,
    onBack: () -> Unit,
    /** The ⋮ menu's Settings item; null leaves it out. */
    onOpenSettings: (() -> Unit)?,
    videoPosition: () -> Long,
    /** "Properties": slides the details panel up. */
    onShowInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // "Screenshot": the frame just taken, while its animation plays.
    var shot by remember { mutableStateOf<ImageBitmap?>(null) }
    var shotKey by remember { mutableIntStateOf(0) }
    val context = LocalContext.current.applicationContext
    val appScope = LocalAppContainer.current.appScope
    var menuOpen by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Media?>(null) }
    val haze = LocalGlassHaze.current
    // Trash and favourite go through MediaStore's system consent dialog (Android 11+).
    // The repository's ContentObserver picks up the change and the pager updates itself.
    val actions = rememberMediaActions()
    LaunchedEffect(visible) {
        if (!visible) menuOpen = false
    }

    fun run(action: ViewerAction) {
        when (action) {
            ViewerAction.SHARE -> actions.share(listOf(media))
            ViewerAction.FAVORITE -> actions.setFavorite(listOf(media), !media.isFavorite)
            ViewerAction.PROPERTIES -> onShowInfo()
            ViewerAction.DELETE -> actions.delete(listOf(media))
            ViewerAction.EDIT -> actions.edit(media)
            ViewerAction.ROTATE -> onRotate()
            ViewerAction.RENAME -> renaming = media
            ViewerAction.MOVE -> actions.move(listOf(media))
            ViewerAction.CONVERT -> actions.convert(listOf(media))
            ViewerAction.SET_AS -> actions.setAs(media)
            ViewerAction.SCREENSHOT -> {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !media.isVideo) return
                val item = media
                val at = videoPosition()
                // Saved even if the viewer closes meanwhile; only a failure says anything.
                appScope.launch {
                    val frame = captureVideoFrame(context, item, at)
                    withContext(Dispatchers.Main) {
                        if (frame != null) {
                            shot = frame.asImageBitmap()
                            shotKey++
                        } else {
                            Toast.makeText(context, "Couldn't take a screenshot", Toast.LENGTH_SHORT).show()
                        }
                    }
                    if (frame != null && !saveScreenshot(context, frame)) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "Couldn't save the screenshot", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }
    // A Lock Folder item keeps only what can't share or change it.
    val shortcuts = if (media.isLocked) shortcuts.filter { it.worksOn(media, actions) } else shortcuts
    // Everything that isn't a shortcut button is in the ⋮ menu, then Settings.
    val menuActions = ViewerAction.entries.filter { it !in shortcuts && it.worksOn(media, actions) }
    val menuItems = menuActions.map { action -> GlassMenuItem(action.menuLabel(media, actions)) { run(action) } } +
        listOfNotNull(onOpenSettings?.let { GlassMenuItem("Settings", onClick = it) })

    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(260)) + slideInVertically(tween(320)) { -it / 3 },
            exit = fadeOut(tween(200)) + slideOutVertically(tween(260)) { -it / 3 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    // The same frosted glass as the gallery's top bars, dark to suit the viewer.
                    .then(haze?.let { Modifier.hazeBlur(HazeInput.Sources(it), HazeMaterials.thin(Color.Black)) } ?: Modifier)
                    .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .height(64.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        shortName(media.name, VIEWER_NAME_LENGTH),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        formatLongDateTime(media.dateTaken),
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                }
                // Holds the screen as it is (icon only), just left of ⋮.
                OrientationLockButton()
                if (menuItems.isNotEmpty()) {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = Color.White)
                    }
                }
            }
        }

        if (shortcuts.isNotEmpty()) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(260)) + slideInVertically(tween(320)) { it / 3 },
                exit = fadeOut(tween(200)) + slideOutVertically(tween(260)) { it / 3 },
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                        .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                        .height(ActionBarHeight),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    shortcuts.forEach { action -> ShortcutButton(action, media, actions) { run(action) } }
                }
            }
        }
        GlassMenu(
            visible = menuOpen,
            onDismiss = { menuOpen = false },
            items = menuItems,
            // Fullscreen media keeps the plain menu.
            cascade = false,
        )
        RenameDialog(
            media = renaming,
            onRename = { name -> renaming?.let { actions.rename(it, name) } },
            onDismiss = { renaming = null },
        )
        DeleteConfirmDialog(actions)
        MoveToFolderDialog(actions)
        ConvertGifDialog(actions)
        shot?.let { frame -> ScreenshotAnimation(frame, shotKey) { shot = null } }
    }
}

/** One shortcut button; dimmed when it can't be used on this item (e.g. Rotate on a video). */
@Composable
private fun ShortcutButton(action: ViewerAction, media: Media, actions: MediaActions, onClick: () -> Unit) {
    val enabled = action.worksOn(media, actions)
    val tint = if (enabled) Color.White else Color.White.copy(alpha = 0.38f)
    val description = action.menuLabel(media, actions)
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.semantics { contentDescription = description }) {
        val icon = action.icon
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint)
        } else {
            AnimatedFavoriteIcon(favorite = media.isFavorite, key = media.id, tint = tint)
        }
    }
}

/**
 * "Allow instantly changing media by clicking on screen sides": a tap in the outer
 * [SIDE_TAP_ZONE] of the screen goes to the previous (-1) or next (+1) item the moment the
 * finger lifts, without waiting to see whether it becomes a double tap. Swipes, long presses
 * and multi-finger gestures pass through untouched.
 */
private fun Modifier.sideTaps(excludedBottomPx: () -> Int, onSideTap: (Int) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val width = size.width.toFloat()
            if (width <= 0f) return@awaitEachGesture
            val direction = when {
                down.position.x < width * SIDE_TAP_ZONE -> -1
                down.position.x > width * (1f - SIDE_TAP_ZONE) -> 1
                else -> return@awaitEachGesture
            }
            if (down.position.y > size.height - excludedBottomPx()) return@awaitEachGesture
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.size > 1) return@awaitEachGesture
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return@awaitEachGesture
                if (change.uptimeMillis - down.uptimeMillis > viewConfiguration.longPressTimeoutMillis) return@awaitEachGesture
                if (!change.pressed) {
                    // Consumed so the zoomable doesn't also count it as a tap or half a double tap.
                    change.consume()
                    onSideTap(direction)
                    return@awaitEachGesture
                }
            }
        }
    }
