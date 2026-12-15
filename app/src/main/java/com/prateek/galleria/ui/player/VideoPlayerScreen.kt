package com.prateek.galleria.ui.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.geometry.Rect
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.BrightnessLow
import androidx.compose.material.icons.outlined.LightMode
import android.media.AudioManager
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.ScreenLockRotation
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.ScreenRotationAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.prateek.galleria.image.previewRequest
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.SeekParameters
import androidx.navigation.toRoute
import com.prateek.galleria.data.MediaLists
import com.prateek.galleria.data.VideoPositions
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.model.MediaSource
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.appViewModel
import com.prateek.galleria.ui.navigation.VideoPlayerRoute
import com.prateek.galleria.ui.theme.accentOnDark
import com.prateek.galleria.ui.viewer.AmbientGlow
import com.prateek.galleria.ui.viewer.AmbientGlowState
import com.prateek.galleria.ui.viewer.GLOW_PAUSED_SAMPLE_MS
import com.prateek.galleria.ui.viewer.GLOW_SAMPLE_MS
import com.prateek.galleria.ui.viewer.MediaDetails
import com.prateek.galleria.ui.viewer.ScreenshotAnimation
import com.prateek.galleria.ui.viewer.Track
import com.prateek.galleria.ui.viewer.VideoSurface
import com.prateek.galleria.ui.viewer.ViewerSystemBars
import com.prateek.galleria.ui.viewer.captureVideoFrame
import com.prateek.galleria.ui.viewer.displaySize
import com.prateek.galleria.ui.viewer.VideoAudio
import com.prateek.galleria.ui.viewer.rememberViewerVideoPlayer
import com.prateek.galleria.ui.viewer.saveScreenshot
import com.prateek.galleria.util.VIEWER_NAME_LENGTH
import com.prateek.galleria.util.formatDuration
import com.prateek.galleria.util.formatPreciseTime
import com.prateek.galleria.util.shortName
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Controls hide on their own this long after the last touch while a video plays. */
private const val CONTROLS_HIDE_MS = 3_000L

/** How often the time and progress bar follow the video. */
private const val POSITION_TICK_MS = 200L

/** Double taps this close together on the same side add up ("+10 s", "+15 s"…). */
private const val SKIP_CHAIN_MS = 800L

/** Holding with "x2 speed": the speed, and how rewinding steps back. */
private const val HOLD_SPEED = 2f

/** Sideways, the video's name shows this many letters before "...." (upright: the viewer's 17). */
private const val PLAYER_NAME_LENGTH_SIDEWAYS = 22

/** How much closer the hide-buttons button sits to ⋮ than two plain icon buttons would. */
private val TopButtonsPull = 10.dp

/** The progress bar's touch height; its track runs through the middle. */
private val ProgressBarHeight = 36.dp

/** With the buttons hidden, the track sits this far above the screen's edge, as on fullscreen media. */
private val CompactTrackAboveBottom = 20.dp

/**
 * Sliding sideways on the picture: how far one dp moves the video (ms), from a slow slide (fine
 * steps, exact frames) to a quick one (big jumps), and the slide speeds (dp per ms) between.
 */
private const val SLOW_MS_PER_DP = 40f
private const val FAST_MS_PER_DP = 400f
private const val FINE_SLIDE_SPEED = 0.25f
private const val FAST_SLIDE_SPEED = 1.5f

/** While sliding, the video seeks to the finger at most this often (ms). */
private const val SLIDE_SEEK_INTERVAL_MS = 16L
private const val REWIND_STEP_MS = 60L

/** The side sliders' track: shorter sideways, where the top and bottom controls are closer. */
private val SliderTrackSideways = 90.dp
private val SliderTrackUpright = 150.dp

/** How much spreading two fingers fills the screen: 1.4× as far apart goes all the way. */
private const val PINCH_GAIN = 2.5f

/** How often the volume slider checks the phone's volume while it shows. */
private const val VOLUME_REFRESH_MS = 500L

class VideoPlayerViewModel(lists: MediaLists, private val handle: SavedStateHandle) : ViewModel() {
    private val route = handle.toRoute<VideoPlayerRoute>()
    private val source = MediaSource.decode(route.source)

    /** The video playing (next / previous move it along [items]). */
    var currentId: Long
        get() = handle[KEY_CURRENT] ?: route.mediaId
        set(value) {
            handle[KEY_CURRENT] = value
        }

    /**
     * Where the current video was when the player last went away (Settings opened over it, say),
     * so it carries on from there when it comes back.
     */
    var resumeAt: Long
        get() = handle[KEY_RESUME] ?: 0L
        set(value) {
            handle[KEY_RESUME] = value
        }

    /** The videos the player steps through, in the order the page showed them. */
    val items: StateFlow<List<Media>?> = lists.observe(source)
        .map { arranged -> arranged.media.filter { it.isVideo } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private companion object {
        const val KEY_CURRENT = "current"
        const val KEY_RESUME = "resume"
    }
}

/**
 * The Videos page's player, laid out like a dedicated video player app:
 * - at the top, back, the video's name (shortened like the viewer's) and ⋮, which opens a grid of
 *   icon buttons on blurred glass: Ambient mode, x2 speed, Screenshot, Information, Settings;
 * - along the bottom, the elapsed time, the progress bar (the app's own, white) and the length,
 *   then Mute on the left, previous / play-pause / next in the middle, and on the right Rotate
 *   (portrait ⇄ landscape) and the aspect button (fit ⇄ fill the screen).
 * The screen turns to suit the video (landscape for wide videos, portrait otherwise), whatever
 * the app's rotation setting, until Rotate turns it; sideways, the status and navigation bars
 * stay hidden. One tap shows or hides the controls; a double tap on the left or right half skips
 * back or ahead ("Double-tap to skip" seconds) — or, with x2 speed on, touching and holding the
 * right half plays at double speed and the left half rewinds at double speed. Brightness and
 * volume have sliders by the left and right edges (showing with the controls), changed by sliding
 * on them or just beside them, or with their buttons; two fingers spread fill the screen, pinched
 * fit it again.
 */
@Composable
fun VideoPlayerScreen(onBack: () -> Unit, onOpenSettings: () -> Unit) {
    val container = LocalAppContainer.current
    val vm = appViewModel { c, h -> VideoPlayerViewModel(c.mediaLists, h) }
    val items by vm.items.collectAsStateWithLifecycle()
    val settings by container.settings.state.collectAsStateWithLifecycle()
    var currentId by remember { mutableLongStateOf(vm.currentId) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        val list = items ?: return@Box
        val index = list.indexOfFirst { it.id == currentId }
        if (index < 0) {
            // Deleted meanwhile (or the list emptied): back out.
            LaunchedEffect(Unit) { onBack() }
            return@Box
        }
        val select = { media: Media ->
            currentId = media.id
            vm.currentId = media.id
            vm.resumeAt = 0L
        }
        Player(
            media = list[index],
            previous = list.getOrNull(index - 1),
            next = list.getOrNull(index + 1),
            onSelect = select,
            onBack = onBack,
            onOpenSettings = onOpenSettings,
            loop = settings.loopVideos,
            positions = if (settings.rememberVideoPosition) container.videoPositions else null,
            resumeAt = vm.resumeAt,
            onLeave = { vm.resumeAt = it },
            skipMs = settings.doubleTapSkipSeconds * 1000L,
            keepAwake = settings.keepAwakeVideos,
            ambient = settings.ambientGlow,
            onAmbient = { on -> container.settings.update { it.copy(ambientGlow = on) } },
            holdSpeed = settings.playerHoldSpeed,
            onHoldSpeed = { on -> container.settings.update { it.copy(playerHoldSpeed = on) } },
            // The ⋮ menu's skip button: 2 → 5 → 10 → 30 seconds, then round again.
            onCycleSkip = {
                container.settings.update {
                    val choices = GallerySettings.SKIP_CHOICES
                    it.copy(doubleTapSkipSeconds = choices[(choices.indexOf(it.doubleTapSkipSeconds) + 1) % choices.size])
                }
            },
            compact = settings.playerCompactControls,
            onCompact = { on -> container.settings.update { it.copy(playerCompactControls = on) } },
            autoNext = settings.playerAutoNext,
            onAutoNext = { on -> container.settings.update { it.copy(playerAutoNext = on) } },
            autoRotate = settings.videoAutoRotate,
        )
    }
}

/** A double-tap skip: which way, and how many in a row. */
private data class Skip(val forward: Boolean, val count: Int, val at: Long)

@OptIn(UnstableApi::class)
@Composable
private fun BoxScope.Player(
    media: Media,
    previous: Media?,
    next: Media?,
    onSelect: (Media) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    loop: Boolean,
    positions: VideoPositions?,
    resumeAt: Long,
    onLeave: (Long) -> Unit,
    skipMs: Long,
    /** "Keep Screen Awake": the screen stays on while paused too. */
    keepAwake: Boolean,
    ambient: Boolean,
    onAmbient: (Boolean) -> Unit,
    holdSpeed: Boolean,
    onHoldSpeed: (Boolean) -> Unit,
    onCycleSkip: () -> Unit,
    /** The buttons under the progress bar hidden, the bar lowered (the button beside ⋮). */
    compact: Boolean,
    onCompact: (Boolean) -> Unit,
    /** The ⋮ menu's "Auto Next": the next video starts when this one ends. */
    autoNext: Boolean,
    onAutoNext: (Boolean) -> Unit,
    /** "Auto Rotate": the screen turns to suit the video; off, it stays upright (Rotate still turns it). */
    autoRotate: Boolean,
) {
    val holder = rememberViewerVideoPlayer(VideoAudio.TAKE)
    val player = holder.get()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var playing by remember { mutableStateOf(false) }
    var position by remember(media.id) { mutableLongStateOf(0L) }
    var duration by remember(media.id) { mutableLongStateOf(media.durationMs) }
    var aspect by remember(media.id) {
        mutableFloatStateOf(if (media.width > 0 && media.height > 0) media.width.toFloat() / media.height else 16f / 9f)
    }
    var scrubbing by remember { mutableStateOf<Float?>(null) }
    var controls by remember { mutableStateOf(true) }
    // Bumped by every touch on the controls, so they stay up a while longer.
    var touched by remember { mutableIntStateOf(0) }
    var fill by remember { mutableStateOf(false) }
    // How far between fitted (0) and filling the screen (1) the picture is: eased by the aspect
    // button, carried by the fingers while pinching.
    val fillLevel = remember { Animatable(0f) }
    // "Filling the screen" / "Fitted to the screen" after a pinch.
    var zoomSign by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    var muted by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    // Audio, Subtitles, Decoder or Information, from the ⋮ menu.
    var panel by remember { mutableStateOf<PlayerPanel?>(null) }
    // The video's audio and subtitle tracks, and which is chosen (Auto, unless picked for this video).
    var tracks by remember { mutableStateOf(player.currentTracks) }
    var audioPick by remember(media.id) { mutableIntStateOf(TRACK_AUTO) }
    var textPick by remember(media.id) { mutableIntStateOf(TRACK_AUTO) }
    // The decoders (Auto unless picked; they stay picked from video to video while the player is open).
    var videoDecoder by remember { mutableStateOf(DecoderMode.AUTO) }
    var audioDecoder by remember { mutableStateOf(DecoderMode.AUTO) }
    // Auto moved on to FFmpeg after the phone's decoder failed on this video.
    var fellBack by remember(media.id) { mutableStateOf(false) }
    var surface by remember { mutableStateOf<TextureView?>(null) }
    // The one video surface is reused from video to video, and keeps the last video's final
    // frame until the next one draws its first. Laid out at the new video's shape (and turned
    // with the screen), that old frame showed squeezed or stretched, so until the new video's
    // first frame is really on screen its own still covers the surface.
    var frameRendered by remember(media.id) { mutableStateOf(false) }
    var showsVideo by remember(media.id) { mutableStateOf(false) }

    // "Auto Next": when this video ends, on to the next one (read when it ends, not when it began).
    val playNextOnEnd by rememberUpdatedState(if (autoNext) next else null)
    val selectVideo by rememberUpdatedState(onSelect)

    // The video itself.
    val mediaId = media.id.toString()
    val isMine = { player.currentMediaItem?.mediaId == mediaId }
    DisposableEffect(player, media.id) {
        val start = resumeAt.takeIf { it > 0 } ?: positions?.get(media.id)?.takeIf { it > 0 } ?: 0L
        // A new video starts with its own audio and subtitles (Auto).
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
        // …and Auto decoders again if Auto had moved on to FFmpeg for the last one.
        holder.decoders?.let { manager ->
            if (videoDecoder == DecoderMode.AUTO && manager.videoMode != DecoderMode.AUTO) manager.selectVideoDecoder(DecoderMode.AUTO)
            if (audioDecoder == DecoderMode.AUTO && manager.audioMode != DecoderMode.AUTO) manager.selectAudioDecoder(DecoderMode.AUTO)
        }
        player.setMediaItem(MediaItem.Builder().setUri(media.uri).setMediaId(mediaId).build(), start)
        player.prepare()
        player.playWhenReady = true
        position = start
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isMine()) playing = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (!isMine()) return
                if (player.duration > 0) duration = player.duration
                if (playbackState == Player.STATE_ENDED) {
                    val upNext = playNextOnEnd
                    if (upNext != null) selectVideo(upNext) else controls = true
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (isMine()) displaySize(videoSize)?.let { aspect = it.width / it.height }
            }

            override fun onRenderedFirstFrame() {
                if (isMine()) frameRendered = true
            }

            override fun onTracksChanged(changed: Tracks) {
                tracks = changed
            }

            override fun onPlayerError(error: PlaybackException) {
                // Auto: when the phone's decoder fails on this video, FFmpeg's takes over, once.
                val format = (error as? ExoPlaybackException)
                    ?.takeIf { it.type == ExoPlaybackException.TYPE_RENDERER }
                    ?.rendererFormat
                val manager = holder.decoders
                val mime = format?.sampleMimeType.orEmpty()
                val video = mime.startsWith("video/")
                val audio = mime.startsWith("audio/")
                if (manager != null && !fellBack && ((video && videoDecoder == DecoderMode.AUTO) || (audio && audioDecoder == DecoderMode.AUTO))) {
                    fellBack = true
                    if (video) manager.selectVideoDecoder(DecoderMode.FFMPEG) else manager.selectAudioDecoder(DecoderMode.FFMPEG)
                    player.prepare()
                    Toast.makeText(context, "Playing with FFmpeg's decoder", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Couldn't play this video (${error.errorCodeName})", Toast.LENGTH_LONG).show()
                }
            }
        }
        player.addListener(listener)
        onDispose {
            if (isMine()) {
                onLeave(player.currentPosition)
                positions?.save(media.id, player.currentPosition, player.duration.takeIf { it > 0 } ?: media.durationMs)
            }
            player.removeListener(listener)
        }
    }
    // One more frame or two for the surface to lay out at this video's size before it shows.
    LaunchedEffect(frameRendered) {
        if (frameRendered && !showsVideo) {
            withFrameNanos { }
            withFrameNanos { }
            showsVideo = true
        }
    }
    // "Loop videos" — unless Auto Next is on, which needs the video to end.
    LaunchedEffect(player, loop, autoNext) {
        player.repeatMode = if (loop && !autoNext) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }
    LaunchedEffect(player, muted) { player.volume = if (muted) 0f else 1f }
    // Pauses only once the player is out of sight (not for another app's floating window or
    // bubble over it), and carries on when it's back.
    val resumeOnStart = remember { booleanArrayOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        resumeOnStart[0] = player.playWhenReady
        player.pause()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (resumeOnStart[0]) player.play()
        resumeOnStart[0] = false
    }
    LaunchedEffect(player, playing, media.id) {
        while (true) {
            if (scrubbing == null && isMine()) position = player.currentPosition
            if (!playing) break
            delay(POSITION_TICK_MS)
        }
    }
    LaunchedEffect(controls, playing, touched, scrubbing, menuOpen) {
        if (controls && playing && scrubbing == null && !menuOpen && panel == null) {
            delay(CONTROLS_HIDE_MS)
            controls = false
        }
    }

    // The screen turns to suit the video ("Auto Rotate"; off, it stays upright); Rotate turns it
    // the other way until the next video.
    val activity = LocalActivity.current
    var turned by remember(media.id) { mutableStateOf<Boolean?>(null) }
    val landscape = turned ?: (autoRotate && aspect > 1f)
    // The screen orientation lock (sideways only, beside the hide-buttons button): holds the
    // screen exactly as it is, from video to video, until it's unlocked or Rotate is tapped.
    var orientationLocked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(activity, landscape, orientationLocked) {
        activity?.requestedOrientation = when {
            orientationLocked -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
            landscape -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }
    DisposableEffect(activity) {
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    // Brightness (the left side) and volume (the right side): slid up or down anywhere on that
    // half, or on their sliders by the screen's edges, which show with the controls.
    val levels = remember(activity) { PlayerLevels(activity, context.getSystemService(AudioManager::class.java)) }
    DisposableEffect(levels) { onDispose { levels.restoreBrightness() } }
    // Which one a finger is changing right now (its slider shows even with the controls hidden).
    var adjusting by remember { mutableStateOf<Level?>(null) }
    // Where each slider takes a slide (in the window), kept while it's hidden so the same spot
    // still works then; forgotten when the screen turns (the sliders move).
    var brightnessZone by remember(LocalConfiguration.current.orientation) { mutableStateOf(Rect.Zero) }
    var volumeZone by remember(LocalConfiguration.current.orientation) { mutableStateOf(Rect.Zero) }
    // The volume while sliding, between the phone's steps.
    var volumeSlide by remember { mutableFloatStateOf(0f) }
    var gestureOrigin by remember { mutableStateOf(Offset.Zero) }
    // Keeps the volume slider in step with the phone's own volume buttons while it shows.
    LaunchedEffect(controls, levels) {
        while (controls) {
            levels.refreshVolume()
            delay(VOLUME_REFRESH_MS)
        }
    }
    val changeVolume = { steps: Int ->
        // Turning it up brings the sound back if Mute had silenced the player.
        if (steps > levels.volume) muted = false
        levels.applyVolume(steps)
        touched++
    }
    // Sideways, the status and navigation bars stay out of the way; upright, they come and go
    // with the controls.
    val sideways = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // With the buttons hidden (the bar lowered to the bottom edge), they stay away too.
    ViewerSystemBars(visible = controls && !sideways && !compact)
    // "Keep Screen Awake" (Videos): the screen stays on, paused too; without it, while playing.
    val view = LocalView.current
    DisposableEffect(view, playing, keepAwake) {
        view.keepScreenOn = playing || keepAwake
        onDispose { view.keepScreenOn = false }
    }

    // "Ambient mode": the picture's colours glow around it, following it as it plays.
    val glow = remember(media.id) { AmbientGlowState() }
    if (ambient) {
        LaunchedEffect(media.id, surface, playing, showsVideo) {
            while (true) {
                val textureView = surface
                if (textureView != null && isMine() && showsVideo) glow.sample(textureView, aspect)
                delay(if (playing) GLOW_SAMPLE_MS else GLOW_PAUSED_SAMPLE_MS)
            }
        }
    }

    // The picture: fitted, or filling the screen (cropped), easing between the two. The ⋮ grid's
    // glass blurs it.
    val haze = rememberHazeState()
    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .hazeSource(haze),
    ) {
        if (ambient) AmbientGlow(glow, aspect)
        VideoSurface(
            player = player,
            onView = { surface = it },
            modifier = Modifier
                .align(Alignment.Center)
                .fitOrFill({ aspect }, { fillLevel.value }),
        )
        val stillAlpha by animateFloatAsState(
            if (showsVideo) 0f else 1f,
            if (showsVideo) tween(160) else snap(),
            label = "video-still",
        )
        if (stillAlpha > 0f) {
            // Black over the whole surface (the old frame may be bigger than the new video),
            // with this video's own still, at its own shape, on top.
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = stillAlpha }
                    .background(Color.Black),
            ) {
                AsyncImage(
                    model = remember(media.id, media.dateModified) { previewRequest(context, media) },
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fitOrFill({ aspect }, { fillLevel.value }),
                )
            }
        }
        // The video's subtitles, lifted clear of the controls while they show.
        PlayerSubtitles(player, lifted = controls, modifier = Modifier.fillMaxSize())
    }

    // Taps: one shows or hides the controls. Two on either half skip back or ahead — or, with
    // x2 speed on, touching and holding the right half plays at double speed and the left half
    // rewinds at double speed until the finger lifts.
    var skip by remember { mutableStateOf<Skip?>(null) }
    // A double tap in the middle third plays or pauses; the boxy sign shows which.
    var toggled by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    val togglePlay = {
        val nowPlaying = when {
            player.isPlaying -> {
                player.pause()
                false
            }
            player.playbackState == Player.STATE_ENDED -> {
                player.seekTo(0)
                player.play()
                true
            }
            else -> {
                player.play()
                true
            }
        }
        toggled = nowPlaying to ((toggled?.second ?: 0) + 1)
    }
    // Sliding sideways seeks (MX Player style): the frames follow the finger, with the time
    // over them as on fullscreen media's bar (to the hundredth while sliding slowly); slow slides
    // step finely through exact frames, quick ones cover more ground.
    var slideTarget by remember { mutableStateOf<Long?>(null) }
    var slideFine by remember { mutableStateOf(false) }
    LaunchedEffect(player) {
        snapshotFlow { slideTarget }
            .filterNotNull()
            .conflate()
            .collect { target ->
                player.seekTo(target)
                delay(SLIDE_SEEK_INTERVAL_MS)
            }
    }
    var holding by remember { mutableStateOf<Boolean?>(null) } // true forward, false rewinding
    val heldFor = remember { arrayOfNulls<Job>(1) }
    Box(
        Modifier
            .fillMaxSize()
            // Two fingers: spread to fill the screen, pinch to fit it again (YouTube-style), the
            // picture following the fingers until they lift.
            .pointerInput(Unit) {
                var from = 0f
                detectTwoFingerPinch(
                    onPinchStart = { from = fillLevel.value },
                    onPinch = { ratio ->
                        val level = (from + (ratio - 1f) * PINCH_GAIN).coerceIn(0f, 1f)
                        scope.launch { fillLevel.snapTo(level) }
                    },
                    onPinchEnd = {
                        val filling = fillLevel.value > 0.5f
                        val changed = filling != fill
                        fill = filling
                        scope.launch { fillLevel.animateTo(if (filling) 1f else 0f, tween(220)) }
                        if (changed) zoomSign = filling to ((zoomSign?.second ?: 0) + 1)
                    },
                )
            }
            .onGloballyPositioned { gestureOrigin = it.boundsInWindow().topLeft }
            // Up or down where a hidden slider sits (brightness by the left edge, volume by the
            // right): changes it and brings it back. Nowhere else on the screen does.
            .pointerInput(levels, sideways) {
                var level = 0f
                val range = (if (sideways) SliderTrackSideways else SliderTrackUpright).toPx()
                detectUpDownSlide(
                    accepts = { at -> (at + gestureOrigin).let { brightnessZone.contains(it) || volumeZone.contains(it) } },
                    onStart = { at ->
                        val side = if (brightnessZone.contains(at + gestureOrigin)) Level.BRIGHTNESS else Level.VOLUME
                        adjusting = side
                        level = if (side == Level.BRIGHTNESS) levels.brightness else levels.volumeLevel
                    },
                    onSlide = { dy ->
                        // The whole range over the slider's own height, as on the slider.
                        level = (level - dy / range).coerceIn(0f, 1f)
                        if (adjusting == Level.BRIGHTNESS) {
                            levels.applyBrightness(level)
                        } else {
                            changeVolume((level * levels.maxVolume).roundToInt())
                        }
                    },
                    onEnd = { adjusting = null },
                )
            }
            .pointerInput(player, skipMs, holdSpeed) {
                if (holdSpeed) {
                    detectTapGestures(
                        onTap = { controls = !controls },
                        onDoubleTap = { at -> if (at.x > size.width / 3f && at.x < size.width * 2f / 3f) togglePlay() },
                        onPress = { at ->
                            val forward = at.x > size.width / 2f
                            heldFor[0] = scope.launch {
                                delay(viewConfiguration.longPressTimeoutMillis)
                                holding = forward
                                val wasPlaying = player.isPlaying
                                if (forward) {
                                    player.setPlaybackSpeed(HOLD_SPEED)
                                    player.play()
                                } else {
                                    // Rewinding: step back twice as fast as the video would play.
                                    player.pause()
                                    player.setScrubbingModeEnabled(true)
                                    try {
                                        while (true) {
                                            val back = (player.currentPosition - (REWIND_STEP_MS * HOLD_SPEED).toLong()).coerceAtLeast(0L)
                                            player.seekTo(back)
                                            position = back
                                            delay(REWIND_STEP_MS)
                                        }
                                    } finally {
                                        player.setScrubbingModeEnabled(false)
                                        if (wasPlaying) player.play()
                                    }
                                }
                            }
                            tryAwaitRelease()
                            heldFor[0]?.cancel()
                            if (holding == true) player.setPlaybackSpeed(1f)
                            holding = null
                        },
                    )
                } else {
                    detectTapGestures(
                        onTap = { controls = !controls },
                        onDoubleTap = { at ->
                            if (at.x > size.width / 3f && at.x < size.width * 2f / 3f) {
                                togglePlay()
                                return@detectTapGestures
                            }
                            val forward = at.x > size.width / 2f
                            val end = player.duration.takeIf { it > 0 } ?: duration
                            val target = (player.currentPosition + if (forward) skipMs else -skipMs).coerceIn(0L, end.coerceAtLeast(0L))
                            player.seekTo(target)
                            position = target
                            val now = System.currentTimeMillis()
                            val last = skip
                            skip = Skip(
                                forward,
                                if (last != null && last.forward == forward && now - last.at < SKIP_CHAIN_MS) last.count + 1 else 1,
                                now,
                            )
                        },
                    )
                }
            }
            .pointerInput(player) {
                var target = 0L
                var wasPlaying = false
                var lastTime = 0L
                var fine: Boolean? = null
                fun finish() {
                    slideTarget = null
                    player.setScrubbingModeEnabled(false)
                    player.setSeekParameters(SeekParameters.EXACT)
                    player.seekTo(target)
                    position = target
                    if (wasPlaying) player.play()
                }
                detectSidewaysSlide(
                    onDragStart = {
                        // The player's scrubbing mode keeps only the newest seek, so frames keep up.
                        wasPlaying = player.isPlaying
                        player.pause()
                        player.setScrubbingModeEnabled(true)
                        target = player.currentPosition
                        lastTime = SystemClock.uptimeMillis()
                        fine = null
                    },
                    onDragEnd = { finish() },
                    onHorizontalDrag = { change, dx ->
                        val elapsed = (change.uptimeMillis - lastTime).coerceAtLeast(1L)
                        lastTime = change.uptimeMillis
                        val dxDp = dx / density
                        val speed = abs(dxDp) / elapsed
                        // Exact frames while sliding slowly; quick key-frame seeks while sweeping.
                        val nowFine = speed < FINE_SLIDE_SPEED
                        if (nowFine != fine) {
                            player.setSeekParameters(if (nowFine) SeekParameters.EXACT else SeekParameters.CLOSEST_SYNC)
                            fine = nowFine
                            slideFine = nowFine
                        }
                        val msPerDp = lerp(SLOW_MS_PER_DP, FAST_MS_PER_DP, (speed / FAST_SLIDE_SPEED).coerceIn(0f, 1f))
                        val end = (player.duration.takeIf { it > 0 } ?: duration).coerceAtLeast(0L)
                        target = (target + (dxDp * msPerDp).toLong()).coerceIn(0L, end)
                        position = target
                        slideTarget = target
                    },
                )
            },
    )
    skip?.let { SkipLabel(it.forward, (skipMs / 1000 * it.count).toInt(), key = it) }
    zoomSign?.let { (filling, key) -> ZoomSign(filling, key) }
    SlideTimeLabel(target = { slideTarget }, fine = { slideFine })
    toggled?.let { (nowPlaying, key) -> PlayPauseSign(nowPlaying, key) }
    holding?.let { forward -> HoldSpeedLabel(forward) }

    // "Screenshot": the frame just taken, while its animation plays.
    var shot by remember { mutableStateOf<ImageBitmap?>(null) }
    var shotKey by remember { mutableIntStateOf(0) }
    val takeScreenshot = {
        val appContext = context.applicationContext
        val at = player.currentPosition
        scope.launch {
            val frame = captureVideoFrame(appContext, media, at)
            if (frame == null) {
                Toast.makeText(appContext, "Couldn't take a screenshot", Toast.LENGTH_SHORT).show()
                return@launch
            }
            shot = frame.asImageBitmap()
            shotKey++
            // Saving into Pictures/Screenshots takes Android 10 (the menu button is off below it).
            val saved = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                withContext(Dispatchers.IO) { saveScreenshot(appContext, frame) }
            if (!saved) Toast.makeText(appContext, "Couldn't save the screenshot", Toast.LENGTH_SHORT).show()
        }
    }

    AnimatedVisibility(
        visible = controls,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(220)),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(Modifier.fillMaxSize()) {
            // Top: back, the video's name, ⋮.
            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                // Shortened the way the fullscreen viewer shortens names.
                Text(
                    // Sideways there's room for a longer name.
                    shortName(media.name, if (sideways) PLAYER_NAME_LENGTH_SIDEWAYS else VIEWER_NAME_LENGTH),
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp, end = 8.dp),
                )
                // Hides the buttons under the progress bar and lowers the bar to the bottom edge
                // (where fullscreen media's sits with its controls hidden), or brings them back.
                // Sideways only: the screen orientation lock, left of the hide-buttons button (nudged
                // twice as far, so the three sit evenly close).
                if (sideways) {
                    IconButton(
                        onClick = {
                            orientationLocked = !orientationLocked
                            touched++
                        },
                        modifier = Modifier.offset(x = TopButtonsPull * 2),
                    ) {
                        Icon(
                            if (orientationLocked) Icons.Outlined.ScreenLockRotation else Icons.Outlined.ScreenRotationAlt,
                            contentDescription = if (orientationLocked) "Unlock screen orientation" else "Lock screen orientation",
                            tint = Color.White,
                        )
                    }
                }
                // Nudged towards ⋮ so the two sit closer together.
                IconButton(
                    onClick = {
                        onCompact(!compact)
                        touched++
                    },
                    modifier = Modifier.offset(x = TopButtonsPull),
                ) {
                    Icon(
                        if (compact) Icons.Filled.KeyboardDoubleArrowUp else Icons.Filled.KeyboardDoubleArrowDown,
                        contentDescription = if (compact) "Show the buttons" else "Hide the buttons",
                        tint = Color.White,
                    )
                }
                IconButton(onClick = {
                    menuOpen = true
                    touched++
                }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = Color.White)
                }
            }

            // Bottom: times and progress bar, then the buttons. With the buttons hidden, the bar
            // lowers to fullscreen media's spot: its track 20dp above the screen's edge.
            val navBottom = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
            val bottomPad by animateDpAsState(
                if (compact) CompactTrackAboveBottom - ProgressBarHeight / 2 else navBottom + 8.dp,
                tween(320, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
                label = "bar-lower",
            )
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = bottomPad),
            ) {
                val total = duration.coerceAtLeast(1L)
                val shownPosition = scrubbing?.let { (it * total).toLong() } ?: position
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TimeLabel(formatDuration(shownPosition))
                    ProgressBar(
                        fraction = scrubbing ?: (position.toFloat() / total).coerceIn(0f, 1f),
                        onScrub = { fraction ->
                            if (scrubbing == null) player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                            scrubbing = fraction
                            player.seekTo((fraction * total).toLong())
                        },
                        onScrubEnd = {
                            scrubbing?.let { fraction ->
                                player.setSeekParameters(SeekParameters.EXACT)
                                player.seekTo((fraction * total).toLong())
                                position = (fraction * total).toLong()
                            }
                            scrubbing = null
                            touched++
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                    )
                    TimeLabel(formatDuration(duration))
                }
                AnimatedVisibility(
                    visible = !compact,
                    enter = fadeIn(tween(200)) + expandVertically(tween(320, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(320, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))),
                ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                ) {
                    // Mute, at the left end of the row.
                    ControlButton(
                        if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        if (muted) "Unmute" else "Mute",
                        size = 24,
                        modifier = Modifier.align(Alignment.CenterStart),
                    ) {
                        muted = !muted
                        touched++
                    }
                    // Upright, previous and next close in on either side of play / pause; sideways
                    // there's room to spread them out (the player's first, roomier layout).
                    val sideSize = if (sideways) 32 else 28
                    val transportPad = if (sideways) 20 else 12
                    Row(
                        Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(if (sideways) 28.dp else 0.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Upright, tighter touch areas than the other buttons, so the three sit close together.
                        ControlButton(Icons.Filled.SkipPrevious, "Previous video", enabled = previous != null, size = sideSize, pad = transportPad) {
                            previous?.let(onSelect)
                            touched++
                        }
                        ControlButton(
                            if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            if (playing) "Pause" else "Play",
                            size = 44,
                            pad = transportPad,
                        ) {
                            when {
                                player.isPlaying -> player.pause()
                                player.playbackState == Player.STATE_ENDED -> {
                                    player.seekTo(0)
                                    player.play()
                                }
                                else -> player.play()
                            }
                            touched++
                        }
                        ControlButton(Icons.Filled.SkipNext, "Next video", enabled = next != null, size = sideSize, pad = transportPad) {
                            next?.let(onSelect)
                            touched++
                        }
                    }
                    Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                        // Rotate, to the left of the aspect button.
                        ControlButton(Icons.Outlined.ScreenRotation, if (landscape) "Turn to portrait" else "Turn to landscape", size = 24) {
                            // Turning the screen by hand frees the lock (it's only offered sideways).
                            orientationLocked = false
                            turned = !landscape
                            touched++
                        }
                        ControlButton(
                            if (fill) Icons.Outlined.FitScreen else Icons.Outlined.AspectRatio,
                            if (fill) "Fit to screen" else "Fill the screen",
                            size = 24,
                        ) {
                            fill = !fill
                            scope.launch { fillLevel.animateTo(if (fill) 1f else 0f, tween(260)) }
                            touched++
                        }
                    }
                }
                }
            }
        }
    }

    // The side sliders: brightness by the left edge, volume by the right, each with a button
    // above that turns it up and one below that turns it down.
    val slidersFree = !menuOpen && panel == null
    AnimatedVisibility(
        visible = slidersFree && (controls || adjusting == Level.BRIGHTNESS),
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(220)),
        modifier = Modifier
            .align(Alignment.CenterStart)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
            .padding(start = 6.dp),
    ) {
        SideSlider(
            level = levels.brightness,
            upIcon = Icons.Outlined.LightMode,
            upLabel = "Brighter",
            downIcon = Icons.Outlined.BrightnessLow,
            downLabel = "Dimmer",
            active = adjusting == Level.BRIGHTNESS,
            valueText = percent(levels.brightness),
            textAfter = true,
            onUp = {
                levels.applyBrightness(levels.brightness + PlayerLevels.BRIGHTNESS_STEP)
                touched++
            },
            onDown = {
                levels.applyBrightness(levels.brightness - PlayerLevels.BRIGHTNESS_STEP)
                touched++
            },
            onSlideStart = { adjusting = Level.BRIGHTNESS },
            onSlide = { delta ->
                levels.applyBrightness(levels.brightness + delta)
                touched++
            },
            onSlideEnd = { adjusting = null },
            onPlaced = { brightnessZone = it },
            trackHeight = if (sideways) SliderTrackSideways else SliderTrackUpright,
        )
    }
    AnimatedVisibility(
        visible = slidersFree && (controls || adjusting == Level.VOLUME),
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(220)),
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
            .padding(end = 6.dp),
    ) {
        SideSlider(
            level = levels.volumeLevel,
            upIcon = Icons.AutoMirrored.Outlined.VolumeUp,
            upLabel = "Louder",
            downIcon = Icons.AutoMirrored.Outlined.VolumeDown,
            downLabel = "Quieter",
            active = adjusting == Level.VOLUME,
            valueText = percent(levels.volumeLevel),
            textAfter = false,
            // A real step of loudness, as the phone's volume keys take.
            onUp = {
                muted = false
                levels.stepVolume(up = true)
                touched++
            },
            onDown = {
                levels.stepVolume(up = false)
                touched++
            },
            onSlideStart = {
                adjusting = Level.VOLUME
                volumeSlide = levels.volumeLevel
            },
            onSlide = { delta ->
                volumeSlide = (volumeSlide + delta).coerceIn(0f, 1f)
                changeVolume((volumeSlide * levels.maxVolume).roundToInt())
            },
            onSlideEnd = { adjusting = null },
            onPlaced = { volumeZone = it },
            trackHeight = if (sideways) SliderTrackSideways else SliderTrackUpright,
        )
    }

    // The ⋮ grid: icon buttons on blurred glass, out of the ⋮ button's corner.
    PlayerMenu(
        upright = !sideways,
        visible = menuOpen,
        onDismiss = { menuOpen = false },
        hazeSource = haze,
        buttons = listOf(
            MenuButton(Icons.Outlined.Audiotrack, "Audio") {
                menuOpen = false
                panel = PlayerPanel.AUDIO
            },
            MenuButton(Icons.Outlined.Subtitles, "Subtitles") {
                menuOpen = false
                panel = PlayerPanel.SUBTITLES
            },
            MenuButton(Icons.Outlined.Memory, "Decoder") {
                menuOpen = false
                panel = PlayerPanel.DECODER
            },
            MenuButton(Icons.Outlined.BlurOn, "Ambient Mode", on = ambient) { onAmbient(!ambient) },
            MenuButton(Icons.Outlined.FastForward, "Hold for 2×", on = holdSpeed) { onHoldSpeed(!holdSpeed) },
            // When a video ends, the next one starts (it outranks "Loop videos" while on).
            MenuButton(Icons.AutoMirrored.Outlined.PlaylistPlay, "Auto Next", on = autoNext) { onAutoNext(!autoNext) },
            // "Double-tap to skip": each tap steps 2 → 5 → 10 → 30 seconds and round again.
            MenuButton(Icons.Outlined.FastForward, "Double-tap skip", text = "${skipMs / 1000}s", onClick = onCycleSkip),
            MenuButton(Icons.Outlined.PhotoCamera, "Screenshot", enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                menuOpen = false
                takeScreenshot()
            },
            MenuButton(Icons.Outlined.Info, "Information") {
                menuOpen = false
                panel = PlayerPanel.INFO
            },
            MenuButton(Icons.Outlined.Settings, "Settings") {
                menuOpen = false
                onOpenSettings()
            },
        ),
    )
    // Audio, Subtitles, Decoder and Information open on the right, where the ⋮ menu is (a column
    // down the right side when sideways).
    val audioTracks = remember(tracks) { trackOptions(tracks, C.TRACK_TYPE_AUDIO) }
    val textTracks = remember(tracks) { trackOptions(tracks, C.TRACK_TYPE_TEXT) }
    var shownPanel by remember { mutableStateOf<PlayerPanel?>(null) }
    if (panel != null) shownPanel = panel
    SidePanel(visible = panel != null, sideways = sideways, hazeSource = haze, onDismiss = { panel = null }) {
        when (shownPanel) {
            PlayerPanel.AUDIO -> AudioPanelContent(
                tracks = audioTracks,
                pick = audioPick,
                onPick = { pick ->
                    audioPick = pick
                    val chosen = audioTracks.getOrNull(pick)
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().apply {
                        if (chosen == null) {
                            clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                        } else {
                            setOverrideForType(TrackSelectionOverride(chosen.group.mediaTrackGroup, chosen.index))
                        }
                    }.build()
                },
                decoder = audioDecoder,
                onDecoder = { mode ->
                    audioDecoder = mode
                    holder.decoders?.selectAudioDecoder(mode)
                },
                decoderInUse = holder.audioDecoderName,
            )
            PlayerPanel.SUBTITLES -> SubtitlesPanelContent(
                tracks = textTracks,
                pick = textPick,
                onPick = { pick ->
                    textPick = pick
                    val chosen = textTracks.getOrNull(pick)
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().apply {
                        setTrackTypeDisabled(C.TRACK_TYPE_TEXT, pick == TRACK_OFF)
                        if (chosen == null) {
                            clearOverridesOfType(C.TRACK_TYPE_TEXT)
                        } else {
                            setOverrideForType(TrackSelectionOverride(chosen.group.mediaTrackGroup, chosen.index))
                        }
                    }.build()
                },
            )
            PlayerPanel.DECODER -> DecoderPanelContent(
                decoder = videoDecoder,
                onDecoder = { mode ->
                    videoDecoder = mode
                    holder.decoders?.selectVideoDecoder(mode)
                },
                decoderInUse = holder.videoDecoderName,
                fellBack = fellBack && videoDecoder == DecoderMode.AUTO && holder.decoders?.videoMode == DecoderMode.FFMPEG,
            )
            PlayerPanel.INFO -> {
                PanelTitle("Information")
                MediaDetails(media)
            }
            null -> Unit
        }
    }
    shot?.let { frame -> ScreenshotAnimation(frame, shotKey) { shot = null } }
}

/** "+10 s" / "−10 s" on the side that was double-tapped; repeats add up. */
@Composable
private fun BoxScope.SkipLabel(forward: Boolean, seconds: Int, key: Any) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(key) {
        alpha.animateTo(1f, tween(90))
        delay(500)
        alpha.animateTo(0f, tween(250))
    }
    SkipPill(forward, seconds, Modifier.graphicsLayer { this.alpha = alpha.value })
}

/** The skip label itself, shared with the fullscreen viewer's double-tap skip. */
@Composable
fun BoxScope.SkipPill(forward: Boolean, seconds: Int, modifier: Modifier = Modifier) {
    Text(
        if (forward) "+$seconds s" else "−$seconds s",
        color = Color.White,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .align(if (forward) Alignment.CenterEnd else Alignment.CenterStart)
            .padding(horizontal = 56.dp)
            .then(modifier)
            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/**
 * While sliding to seek: where the video is, in the middle of the picture — the same pill as
 * fullscreen media's seek bar shows, to the hundredth of a second while sliding slowly.
 */
@Composable
private fun BoxScope.SlideTimeLabel(target: () -> Long?, fine: () -> Boolean) {
    val position = target() ?: return
    Text(
        if (fine()) formatPreciseTime(position) else formatDuration(position),
        color = Color.White,
        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
        modifier = Modifier
            .align(Alignment.Center)
            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 6.dp),
    )
}

/** Play or pause, in a box in the middle, after a double tap there; fades away on its own. */
@Composable
internal fun BoxScope.PlayPauseSign(playing: Boolean, key: Int) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(key) {
        shown.snapTo(0f)
        shown.animateTo(1f, tween(120))
        delay(450)
        shown.animateTo(0f, tween(250))
    }
    Box(
        Modifier
            .align(Alignment.Center)
            .graphicsLayer {
                alpha = shown.value
                val scale = 0.85f + 0.15f * shown.value
                scaleX = scale
                scaleY = scale
            }
            .size(76.dp)
            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (playing) Icons.Filled.PlayArrow else Icons.Filled.Pause,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(40.dp),
        )
    }
}

/** After a pinch: whether the picture now fills the screen or fits it, at the top; fades away. */
@Composable
private fun BoxScope.ZoomSign(filling: Boolean, key: Int) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(key) {
        shown.snapTo(0f)
        shown.animateTo(1f, tween(120))
        delay(700)
        shown.animateTo(0f, tween(250))
    }
    Row(
        Modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .padding(top = 72.dp)
            .graphicsLayer { alpha = shown.value }
            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(if (filling) Icons.Outlined.AspectRatio else Icons.Outlined.FitScreen, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(
            if (filling) "Filling the screen" else "Fitted to the screen",
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** While held with x2 speed: "2×" with the direction, at the top of the picture. */
@Composable
private fun BoxScope.HoldSpeedLabel(forward: Boolean) {
    Row(
        Modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .padding(top = 72.dp)
            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!forward) Icon(Icons.Filled.FastRewind, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text("2×", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (forward) Icon(Icons.Filled.FastForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

private class MenuButton(
    val icon: ImageVector,
    val label: String,
    val on: Boolean? = null,
    val enabled: Boolean = true,
    /** Shown in the tile instead of [icon] (the skip seconds). */
    val text: String? = null,
    val onClick: () -> Unit,
)

private val MenuShape = RoundedCornerShape(16.dp)
private val TileShape = RoundedCornerShape(12.dp)

/** How the menu's grid is laid out: sideways, roomy; upright, as wide as fullscreen media's ⋮ menu. */
private class MenuSizes(
    val columns: Int,
    val tile: Dp,
    val cell: Dp,
    val gap: Dp,
    val padding: Dp,
    val icon: Dp,
    val tileShape: RoundedCornerShape,
)

/** Sideways: big boxy buttons with their names under them, five to a row (two rows). */
private val WideMenu = MenuSizes(columns = 5, tile = 60.dp, cell = 76.dp, gap = 6.dp, padding = 12.dp, icon = 28.dp, tileShape = TileShape)

/** Upright: 238dp wide in all (10 + 3 × 70 + 2 × 4 + 10), like fullscreen media's ⋮ menu. */
private val UprightMenu = MenuSizes(columns = 3, tile = 48.dp, cell = 70.dp, gap = 4.dp, padding = 10.dp, icon = 24.dp, tileShape = RoundedCornerShape(10.dp))

/**
 * The player's ⋮ menu: a grid of icon-only buttons on a blurred glass panel, boxy like the rest of
 * the app, opening from the ⋮ button's corner. Toggles are filled with the accent while on.
 */
@Composable
private fun BoxScope.PlayerMenu(
    visible: Boolean,
    /** The screen is upright: the smaller menu. */
    upright: Boolean,
    onDismiss: () -> Unit,
    hazeSource: dev.chrisbanes.haze.HazeState,
    buttons: List<MenuButton>,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    if (visible) {
        Box(
            Modifier
                .matchParentSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)) + scaleIn(tween(240, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)), initialScale = 0.6f, transformOrigin = TransformOrigin(1f, 0f)),
        exit = fadeOut(tween(140)) + scaleOut(tween(160), targetScale = 0.8f, transformOrigin = TransformOrigin(1f, 0f)),
        modifier = Modifier
            .align(Alignment.TopEnd)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End))
            .padding(top = 8.dp, end = 8.dp),
    ) {
        // The menu is always dark glass: a near-black accent (Graphite, light theme) turns white on it.
        val accent = MaterialTheme.colorScheme.accentOnDark
        val onAccent = if (accent.luminance() > 0.5f) Color(0xFF141414) else Color.White
        val sizes = if (upright) UprightMenu else WideMenu
        val tileShape = sizes.tileShape
        Column(
            Modifier
                .clip(MenuShape)
                .hazeBlur(HazeInput.Sources(hazeSource), HazeMaterials.thin(Color.Black), HazePerformanceMode.Balanced)
                .border(1.dp, Color.White.copy(alpha = 0.1f), MenuShape)
                // Swallows taps between the tiles so they don't close the menu.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(sizes.padding),
            verticalArrangement = Arrangement.spacedBy(sizes.gap),
        ) {
            buttons.chunked(sizes.columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(sizes.gap)) {
                    row.forEach { button ->
                        val on = button.on == true
                        val contentAlpha = if (button.enabled) 1f else 0.35f
                        Column(
                            Modifier
                                .width(sizes.cell)
                                .clip(tileShape)
                                .clickable(enabled = button.enabled, role = if (button.on != null) Role.Switch else Role.Button, onClick = button.onClick)
                                .semantics { contentDescription = button.label + if (button.on != null) (if (on) ", on" else ", off") else "" }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier
                                    .size(sizes.tile)
                                    .clip(tileShape)
                                    .background(if (on) accent else Color.White.copy(alpha = 0.1f))
                                    .border(1.dp, Color.White.copy(alpha = if (on) 0f else 0.1f), tileShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                val tileContent = (if (on) onAccent else Color.White).copy(alpha = contentAlpha)
                                if (button.text != null) {
                                    Text(
                                        button.text,
                                        color = tileContent,
                                        style = if (upright) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                } else {
                                    Icon(button.icon, contentDescription = null, tint = tileContent, modifier = Modifier.size(sizes.icon))
                                }
                            }
                            Text(
                                button.label,
                                color = Color.White.copy(alpha = contentAlpha),
                                style = if (upright) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                modifier = Modifier.padding(top = if (upright) 4.dp else 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeLabel(text: String) {
    Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(52.dp), maxLines = 1)
}

@Composable
private fun ControlButton(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Int = 32,
    /** Touch area around the icon, in dp. */
    pad: Int = 20,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier.size((size + pad).dp)) {
        Icon(
            icon,
            contentDescription = description,
            tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.size(size.dp),
        )
    }
}

/**
 * The progress bar: the app's own track (white played part, grey remainder, white thumb). A tap
 * jumps there; dragging scrubs, and letting go seeks exactly.
 */
@Composable
private fun ProgressBar(fraction: Float, onScrub: (Float) -> Unit, onScrubEnd: () -> Unit, modifier: Modifier) {
    Box(
        modifier
            .height(ProgressBarHeight)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    onScrub((down.position.x / size.width).coerceIn(0f, 1f))
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            onScrub((change.position.x / size.width).coerceIn(0f, 1f))
                        }
                    } finally {
                        onScrubEnd()
                    }
                }
            },
    ) {
        Track(fraction, Modifier.matchParentSize())
    }
}

/** Lays the video out at [aspect], fitted inside the screen at [fill] 0, covering it at 1. */
private fun Modifier.fitOrFill(aspect: () -> Float, fill: () -> Float): Modifier = layout { measurable, constraints ->
    val w = constraints.maxWidth.toFloat()
    val h = constraints.maxHeight.toFloat()
    val a = aspect().takeIf { it > 0f } ?: (16f / 9f)
    val fitScale = min(w / a, h)
    val fillScale = max(w / a, h)
    val height = fitScale + (fillScale - fitScale) * fill().coerceIn(0f, 1f)
    val width = (height * a).roundToInt().coerceAtLeast(1)
    val placeable = measurable.measure(Constraints.fixed(width, height.roundToInt().coerceAtLeast(1)))
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.place((constraints.maxWidth - width) / 2, (constraints.maxHeight - placeable.height) / 2)
    }
}

/**
 * Slide to seek: only a slide that starts out sideways (within about 35° of level) seeks. A swipe
 * that starts out up or down never does, however it carries on; once a slide has started, only
 * its sideways movement counts.
 */
private suspend fun PointerInputScope.detectSidewaysSlide(
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onHorizontalDrag: (change: PointerInputChange, dx: Float) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    var moved = androidx.compose.ui.geometry.Offset.Zero
    var start: PointerInputChange? = null
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
        if (!change.pressed || change.isConsumed) return@awaitEachGesture
        moved += change.positionChange()
        if (moved.getDistance() > viewConfiguration.touchSlop) {
            if (abs(moved.x) > abs(moved.y) * SIDEWAYS_RATIO) start = change
            break
        }
    }
    val first = start ?: return@awaitEachGesture
    first.consume()
    onDragStart()
    try {
        horizontalDrag(first.id) { change ->
            val dx = change.positionChange().x
            change.consume()
            onHorizontalDrag(change, dx)
        }
    } finally {
        // Let go, taken over, or the player changed under the finger: the seek lands either way.
        onDragEnd()
    }
}

/** How much more sideways than up or down a slide has to start (1.4: within about 35° of level). */
private const val SIDEWAYS_RATIO = 1.4f
