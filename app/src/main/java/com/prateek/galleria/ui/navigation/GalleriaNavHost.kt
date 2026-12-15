package com.prateek.galleria.ui.navigation

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.core.net.toUri
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.model.MediaKind
import com.prateek.galleria.data.model.MediaSource
import com.prateek.galleria.data.locked.LockSession
import com.prateek.galleria.ui.locked.LockFolderScreen
import com.prateek.galleria.ui.locked.LockGate
import com.prateek.galleria.ui.locked.LockedAlbumScreen
import com.prateek.galleria.data.settings.VideoTapAction
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.cleanup.CleanupScreen
import com.prateek.galleria.ui.collection.CollectionScreen
import com.prateek.galleria.ui.components.openInExternalPlayer
import com.prateek.galleria.ui.home.HomeScreen
import com.prateek.galleria.ui.permission.MediaAccess
import com.prateek.galleria.ui.player.VideoPlayerScreen
import com.prateek.galleria.ui.search.SearchScreen
import com.prateek.galleria.ui.settings.SettingsPage
import com.prateek.galleria.ui.settings.SettingsPageScreen
import com.prateek.galleria.ui.settings.SettingsScreen
import com.prateek.galleria.ui.transition.LocalNavAnimatedVisibilityScope
import com.prateek.galleria.ui.transition.LocalTileBounds
import com.prateek.galleria.ui.transition.LocalViewerReturn
import com.prateek.galleria.ui.transition.TileBounds
import com.prateek.galleria.ui.transition.ViewerReturn
import com.prateek.galleria.ui.trash.RecycleBinScreen
import com.prateek.galleria.ui.viewer.ExternalOpen
import com.prateek.galleria.ui.viewer.ExternalViewerScreen
import com.prateek.galleria.ui.viewer.ViewerScreen
import com.prateek.galleria.ui.viewer.locateExternal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/*
 * Motion follows Bitchord's rules: every animation is short, and back (the system button or
 * gesture, or the in-app arrow) runs the screen's normal closing animation the moment it is
 * released, instead of dragging a half-finished animation along with the finger.
 */
private const val NAV_MS = 200

/** How long a file opened from another app waits for the library before opening on its own. */
private const val LIBRARY_WAIT_MS = 5_000L

/** Photos and videos, albums and the recycle bin zoom open from where they were tapped (see [zoomIn]). */
private fun NavBackStackEntry.zoomsOpen(): Boolean =
    destination.hasRoute<ViewerRoute>() || destination.hasRoute<CollectionRoute>() ||
        destination.hasRoute<RecycleBinRoute>() || destination.hasRoute<ExternalViewerRoute>()

/**
 * With "High Performance Usage" on, photos and videos animate themselves: the media grows out of
 * its grid tile and shrinks back into the tile of the item it closes on (see ViewerHero), so the
 * nav host leaves them alone. Off, they zoom open and closed like albums.
 */
private fun NavBackStackEntry.isViewer(): Boolean = destination.hasRoute<ViewerRoute>()

/*
 * Opening a photo, video or album: the new screen fades in while growing from 88% to full size
 * around the point the finger touched, so it seems to come out of that tile; closing reverses it
 * towards the same point. The screen underneath stays still.
 *
 * Only the top screen's own layer is faded and scaled: nothing is measured, re-laid out or drawn
 * twice (the old "tile grows into the screen" effect copied each screen into an overlay clipped
 * to the moving tile, and that copy is what clipped and lagged). A spring for the scale keeps
 * its speed if the animation is turned around half way, e.g. by backing out of a photo that is
 * still opening.
 */
private const val ZOOM_FROM = 0.88f
private val zoomScale = spring<Float>(dampingRatio = 1f, stiffness = 700f)
private fun zoomIn(origin: TransformOrigin) =
    fadeIn(tween(150)) + scaleIn(zoomScale, initialScale = ZOOM_FROM, transformOrigin = origin)
private fun zoomOut(origin: TransformOrigin) =
    fadeOut(tween(150)) + scaleOut(zoomScale, targetScale = ZOOM_FROM, transformOrigin = origin)

/** Where the last finger came down (as a fraction of the screen), and where each zoomed screen opened from. */
private class TouchOrigins {
    private var x = 0.5f
    private var y = 0.5f
    private val opened = HashMap<String, TransformOrigin>()

    fun touched(fx: Float, fy: Float) {
        x = fx.coerceIn(0f, 1f)
        y = fy.coerceIn(0f, 1f)
    }

    fun openFromTouch(entry: NavBackStackEntry): TransformOrigin =
        TransformOrigin(x, y).also { opened[entry.id] = it }

    fun openedFrom(entry: NavBackStackEntry): TransformOrigin? = opened[entry.id]
}

/** Notes every finger-down on the way to the screens, without taking it from them. */
private fun Modifier.trackTouches(origins: TouchOrigins): Modifier = pointerInput(origins) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val down = event.changes.firstOrNull { it.changedToDownIgnoreConsumed() } ?: continue
            origins.touched(down.position.x / size.width.coerceAtLeast(1), down.position.y / size.height.coerceAtLeast(1))
        }
    }
}

private fun NavBackStackEntry.isSearch(): Boolean = destination.hasRoute<SearchRoute>()

private const val SEARCH_FADE_MS = 220
private const val SEARCH_FADE_DELAY_MS = 90

/** Settings and its pages open like the phone's own Settings app (see [pushIn]). */
private fun NavBackStackEntry.isSettings(): Boolean =
    destination.hasRoute<SettingsRoute>() || destination.hasRoute<SettingsPageRoute>()

/*
 * Every screen is opaque, so normally only the screen on top animates: it fades in over the one
 * below, which stays fully drawn until the animation ends, and fades out to reveal it on back.
 * Fading both at once would let the window background show through mid-way and make the two
 * screens bleed into each other.
 *
 * Settings pages push like the reference recording instead: the new page slides in from the
 * right edge over the old one, which drifts a quarter to the left and dims; back reverses it.
 * A critically damped spring rather than a fixed-length curve: it is mostly there in a fifth
 * of a second, and a back tapped mid-push turns the page around from its current speed
 * instead of restarting a full-length animation.
 */
private const val PUSH_STIFFNESS = 600f
private val pushOffset = spring(dampingRatio = 1f, stiffness = PUSH_STIFFNESS, visibilityThreshold = IntOffset.VisibilityThreshold)
private val pushFade = spring<Float>(dampingRatio = 1f, stiffness = PUSH_STIFFNESS)
private const val DIMMED = 0.6f
private val pushIn = slideInHorizontally(pushOffset) { it }
private val pushOutBehind = slideOutHorizontally(pushOffset) { -it / 4 } + fadeOut(pushFade, targetAlpha = DIMMED)
private val popInBehind = slideInHorizontally(pushOffset) { -it / 4 } + fadeIn(pushFade, initialAlpha = DIMMED)
private val popOut = slideOutHorizontally(pushOffset) { it }

/** Goes back from [entry] only while it is still the top screen, so a fast double tap can't pop two screens. */
private fun NavHostController.popFrom(entry: NavBackStackEntry) {
    if (currentBackStackEntry?.id == entry.id) popBackStack()
}

/**
 * Opens [route] from [entry] only while [entry] is the top screen: a second tap on a screen
 * that is already animating away (a tile, a settings row) would otherwise stack another screen.
 */
private fun NavHostController.openFrom(entry: NavBackStackEntry, route: Any) {
    if (currentBackStackEntry?.id == entry.id) navigate(route) { launchSingleTop = true }
}

/**
 * One screen of the nav host. System back leaves it exactly like its in-app back arrow does
 * ([onBack] on release), while it is the screen on top. Anything the screen draws over itself
 * (a selection, a menu, a dialog) registers its own back handler later, so it still closes first.
 *
 * [backDispatcher] is the activity's back dispatcher: the nav host itself is given a switched-off
 * one (see [GalleriaNavHost]), so the screens hand theirs back here.
 */
@Composable
private fun Screen(
    backDispatcher: NavigationEventDispatcherOwner?,
    isTop: Boolean,
    onBack: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val handlers = if (backDispatcher != null) arrayOf(LocalNavigationEventDispatcherOwner provides backDispatcher) else emptyArray()
    CompositionLocalProvider(*handlers) {
        if (onBack != null) BackHandler(enabled = isTop, onBack = onBack)
        content()
    }
}

@Composable
fun GalleriaNavHost(
    access: MediaAccess,
    requestMoreAccess: () -> Unit,
    /** Photos and videos other apps ask Galleria to open ("Default App for Photos" / "for Videos"). */
    externalOpens: MutableStateFlow<ExternalOpen?>,
) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val settings = container.settings
    val viewerReturn = remember { ViewerReturn() }
    val tileBounds = remember { TileBounds() }
    val origins = remember { TouchOrigins() }
    val top by nav.currentBackStackEntryAsState()
    fun NavBackStackEntry.isTop() = top?.id == id
    // The nav host's own back handling scrubs the closing animation with the finger and then
    // finishes it from wherever the finger let go, which made system back slower than the
    // in-app arrow and let a fast swipe catch a screen half way. It gets a
    // switched-off dispatcher; each screen handles back itself (see [Screen]).
    val backDispatcher = LocalNavigationEventDispatcherOwner.current
    val noNavHostBack = rememberNavigationEventDispatcherOwner(enabled = false, parent = backDispatcher)

    // The Videos page: its own player (or, with "On video tap" set so, the default player app).
    fun openVideo(from: NavBackStackEntry, media: Media, source: MediaSource = MediaSource.Videos) {
        if (settings.state.value.videoTapAction == VideoTapAction.DEFAULT_PLAYER_APP) {
            openInExternalPlayer(context, media)
        } else {
            nav.openFrom(from, VideoPlayerRoute(source.encode(), media.id))
        }
    }
    fun openMedia(from: NavBackStackEntry, source: MediaSource, media: Media) {
        // A folder from the Videos page: its videos play in the video player.
        if (source is MediaSource.FolderVideos) return openVideo(from, media, source)
        if (media.isVideo && settings.state.value.videoTapAction == VideoTapAction.DEFAULT_PLAYER_APP) {
            openInExternalPlayer(context, media)
        } else {
            nav.openFrom(from, ViewerRoute(source.encode(), media.id))
        }
    }
    fun openCollection(from: NavBackStackEntry, source: MediaSource, title: String) =
        nav.openFrom(from, CollectionRoute(source.encode(), title))

    // A photo or video opened from another app: shown in its album when Galleria's library has it
    // (and shows it), else on its own. Back from there returns to that app, not to Galleria's pages.
    var finishOnBack by rememberSaveable { mutableStateOf<String?>(null) }
    // One long-lived collector: taking the request (setting it back to null) must not cancel
    // the work it starts. Keyed on the request itself, it did exactly that on a cold start —
    // Galleria not running, so the wait for the first library scan was still going — and the
    // file never opened.
    LaunchedEffect(externalOpens) {
        externalOpens.filterNotNull().collectLatest { open ->
            externalOpens.value = null
            // Waits for the first scan, but not forever: without it the file still opens on its own.
            val library = withTimeoutOrNull(LIBRARY_WAIT_MS) { container.mediaRepository.media.filterNotNull().first() }
            val media = library?.let { locateExternal(context, open, it) }
            val now = settings.state.value
            val shown = media != null && !now.exclusion.hides(media) && MediaKind.of(media) in now.shownKinds
            // Landscape videos open in the video player (stepping through their folder's videos);
            // portrait videos and photos in the fullscreen viewer.
            val wideVideo = media != null && media.isVideo && media.width > media.height && !now.exclusion.hides(media)
            if (wideVideo && now.videoTapAction != VideoTapAction.DEFAULT_PLAYER_APP) {
                nav.navigate(VideoPlayerRoute(MediaSource.Album(media.bucketId).encode(), media.id))
            } else if (shown) {
                nav.navigate(ViewerRoute(MediaSource.Album(media.bucketId).encode(), media.id))
            } else {
                nav.navigate(ExternalViewerRoute(open.uri.toString(), open.mimeType.orEmpty()))
            }
            // Opened while Galleria was already in use (onNewIntent): back simply returns there.
            finishOnBack = if (open.newIntent) null else nav.currentBackStackEntry?.id
        }
    }
    // Lock Folder, once unlocked, stays open while Galleria is in use and closes when it goes
    // to the background (home, recent apps, screen off): then it asks again.
    // Not in the middle of a move in or out, nor while Android's delete question covers the app.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (!LockSession.awaitingSystemDialog && container.lockedStore.progress.value == null) LockSession.lock()
    }
    // Lock Folder: it asks for the password (or sets one up) first. Items sent there to move in
    // (a selection anywhere, or albums) open it too, from whatever screen is on top.
    fun openLockFolder(from: NavBackStackEntry) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            Toast.makeText(context, "Lock Folder needs Android 11 or newer", Toast.LENGTH_SHORT).show()
            return
        }
        nav.openFrom(from, LockFolderRoute)
    }
    LaunchedEffect(container.lockRequests) {
        container.lockRequests.opens.collect {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                container.lockRequests.clear()
                Toast.makeText(context, "Lock Folder needs Android 11 or newer", Toast.LENGTH_SHORT).show()
            } else if (nav.currentBackStackEntry?.destination?.hasRoute<LockFolderRoute>() != true) {
                nav.navigate(LockFolderRoute) { launchSingleTop = true }
            }
        }
    }

    val activity = LocalActivity.current
    fun leave(entry: NavBackStackEntry) {
        if (entry.id == finishOnBack) activity?.finish() else nav.popFrom(entry)
    }

    CompositionLocalProvider(
        LocalViewerReturn provides viewerReturn,
        LocalTileBounds provides tileBounds,
        LocalNavigationEventDispatcherOwner provides noNavHostBack,
    ) {
        NavHost(
            navController = nav,
            startDestination = HomeRoute,
            // Black behind the screens, so a page dimming under a Settings push darkens in both themes.
            modifier = Modifier
                .background(Color.Black)
                .trackTouches(origins),
            enterTransition = {
                when {
                    targetState.isViewer() && settings.state.value.highPerformance -> EnterTransition.None
                    targetState.zoomsOpen() -> zoomIn(origins.openFromTouch(targetState))
                    targetState.isSettings() -> pushIn
                    // Search fades in while its box slides in across the top bar (SearchScreen).
                    targetState.isSearch() -> fadeIn(tween(SEARCH_FADE_MS))
                    else -> fadeIn(tween(NAV_MS)) + scaleIn(tween(NAV_MS), initialScale = 0.96f)
                }
            },
            exitTransition = { if (targetState.isSettings()) pushOutBehind else ExitTransition.None },
            popEnterTransition = { if (initialState.isSettings()) popInBehind else EnterTransition.None },
            popExitTransition = {
                when {
                    initialState.isViewer() && settings.state.value.highPerformance -> ExitTransition.None
                    initialState.zoomsOpen() -> {
                        // Back towards the tile it opened from; a viewer swiped on to another
                        // item closes towards the middle instead.
                        val swipedAway = initialState.isViewer() &&
                            viewerReturn.shownId.let { it != null && it != initialState.toRoute<ViewerRoute>().mediaId }
                        zoomOut(origins.openedFrom(initialState)?.takeUnless { swipedAway } ?: TransformOrigin.Center)
                    }
                    initialState.isSettings() -> popOut
                    // The box slides back out first, then the page fades.
                    initialState.isSearch() -> fadeOut(tween(SEARCH_FADE_MS, delayMillis = SEARCH_FADE_DELAY_MS))
                    else -> fadeOut(tween(NAV_MS)) + scaleOut(tween(NAV_MS), targetScale = 0.96f)
                }
            },
        ) {
            composable<HomeRoute> { entry ->
                // The first screen leaves back to the system (closing the app, with its own animation).
                Screen(backDispatcher, isTop = entry.isTop(), onBack = null) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        HomeScreen(
                            partialAccess = access == MediaAccess.PARTIAL,
                            onRequestMoreAccess = requestMoreAccess,
                            onOpenMedia = { openMedia(entry, MediaSource.All, it) },
                            onOpenVideo = { openVideo(entry, it) },
                            onOpenVideoFolder = { bucketId, name -> openCollection(entry, MediaSource.FolderVideos(bucketId), name) },
                            onOpenAlbum = { openCollection(entry, MediaSource.Album(it.bucketId), it.name) },
                            onOpenFavorites = { openCollection(entry, MediaSource.Favorites, "Favorites") },
                            onOpenRecycleBin = { nav.openFrom(entry, RecycleBinRoute) },
                            onOpenLockFolder = { openLockFolder(entry) },
                            onOpenSettings = { nav.openFrom(entry, SettingsRoute) },
                            onSearch = { nav.openFrom(entry, SearchRoute()) },
                            onOpenCleanup = { source -> nav.openFrom(entry, CleanupRoute(source.encode())) },
                        )
                    }
                }
            }
            composable<CollectionRoute> { entry ->
                val back = { nav.popFrom(entry) }
                Screen(backDispatcher, isTop = entry.isTop(), onBack = back) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        CollectionScreen(
                            onBack = back,
                            onOpenMedia = { source, media -> openMedia(entry, source, media) },
                            onOpenSettings = { nav.openFrom(entry, SettingsRoute) },
                            onSearch = { source, title -> nav.openFrom(entry, SearchRoute(source.encode(), title)) },
                            onOpenCleanup = { source -> nav.openFrom(entry, CleanupRoute(source.encode())) },
                        )
                    }
                }
            }
            composable<SearchRoute> { entry ->
                val back = { nav.popFrom(entry) }
                Screen(backDispatcher, isTop = entry.isTop(), onBack = back) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        SearchScreen(
                            onBack = back,
                            // The viewer gets the search itself as its source, so swiping stays inside the results.
                            onOpenMedia = { source, media -> openMedia(entry, source, media) },
                        )
                    }
                }
            }
            composable<CleanupRoute> { entry ->
                val back = { nav.popFrom(entry) }
                Screen(backDispatcher, isTop = entry.isTop(), onBack = back) {
                    CleanupScreen(onBack = back)
                }
            }
            composable<RecycleBinRoute> { entry ->
                val back = { nav.popFrom(entry) }
                Screen(backDispatcher, isTop = entry.isTop(), onBack = back) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        RecycleBinScreen(onBack = back)
                    }
                }
            }
            composable<SettingsRoute> { entry ->
                val back = { nav.popFrom(entry) }
                Screen(backDispatcher, isTop = entry.isTop(), onBack = back) {
                    SettingsScreen(
                        onBack = back,
                        onOpenPage = { page -> nav.openFrom(entry, SettingsPageRoute(page.name)) },
                    )
                }
            }
            composable<SettingsPageRoute> { entry ->
                val page = SettingsPage.valueOf(entry.toRoute<SettingsPageRoute>().page)
                val back = { nav.popFrom(entry) }
                Screen(backDispatcher, isTop = entry.isTop(), onBack = back) {
                    SettingsPageScreen(page = page, onBack = back)
                }
            }
            composable<ViewerRoute> { entry ->
                val back = { leave(entry) }
                // A Lock Folder album's item: only while it's unlocked, and never in screenshots.
                val locked = remember(entry) { MediaSource.decode(entry.toRoute<ViewerRoute>().source) is MediaSource.Locked }
                Screen(backDispatcher, isTop = entry.isTop(), onBack = back) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        if (locked) {
                            LockGate(onBack = back) {
                                ViewerScreen(onBack = back, onOpenSettings = { nav.openFrom(entry, SettingsRoute) })
                            }
                        } else {
                            ViewerScreen(onBack = back, onOpenSettings = { nav.openFrom(entry, SettingsRoute) })
                        }
                    }
                }
            }
            composable<LockFolderRoute> { entry ->
                // Leaving without answering "Add to" drops what was sent.
                val back = {
                    container.lockRequests.clear()
                    nav.popFrom(entry)
                }
                Screen(backDispatcher, isTop = entry.isTop(), onBack = back) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        LockFolderScreen(
                            onBack = back,
                            onOpenAlbum = { nav.openFrom(entry, LockedAlbumRoute(it.id)) },
                        )
                    }
                }
            }
            composable<LockedAlbumRoute> { entry ->
                val albumId = entry.toRoute<LockedAlbumRoute>().albumId
                val back = { nav.popFrom(entry) }
                Screen(backDispatcher, isTop = entry.isTop(), onBack = back) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        LockedAlbumScreen(
                            albumId = albumId,
                            onBack = back,
                            onOpenMedia = { media -> nav.openFrom(entry, ViewerRoute(MediaSource.Locked(albumId).encode(), media.id)) },
                        )
                    }
                }
            }
            composable<VideoPlayerRoute> { entry ->
                // Opened from another app, back returns there.
                val back = { leave(entry) }
                Screen(backDispatcher, isTop = entry.isTop(), onBack = back) {
                    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                        VideoPlayerScreen(
                            onBack = back,
                            // Its ⋮ grid's Settings opens straight on the Videos page of Settings.
                            onOpenSettings = { nav.openFrom(entry, SettingsPageRoute(SettingsPage.VIDEOS.name)) },
                        )
                    }
                }
            }
            composable<ExternalViewerRoute> { entry ->
                val route = entry.toRoute<ExternalViewerRoute>()
                val open = remember(route) { ExternalOpen(route.uri.toUri(), route.mimeType.ifEmpty { null }) }
                val back = { leave(entry) }
                Screen(backDispatcher, isTop = entry.isTop(), onBack = back) {
                    ExternalViewerScreen(open, onBack = back)
                }
            }
        }
    }
}
