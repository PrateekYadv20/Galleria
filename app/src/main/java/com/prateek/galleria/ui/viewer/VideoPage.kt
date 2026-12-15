package com.prateek.galleria.ui.viewer

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import coil3.compose.AsyncImage
import com.prateek.galleria.data.VideoPositions
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.image.previewRequest
import com.prateek.galleria.ui.components.systemBarsAndCutout
import com.prateek.galleria.ui.player.PlayPauseSign
import com.prateek.galleria.ui.player.SkipPill
import com.prateek.galleria.util.formatDuration
import com.prateek.galleria.util.formatPreciseTime
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.DecoderManager
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.ZoomLimit
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.ZoomableContentLocation
import me.saket.telephoto.zoomable.ZoomableState
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable

/** Height of the video controls (times + seek bar), above the viewer's bottom action bar. */
val VideoControlsHeight = 72.dp

/** With the controls showing, a playing video hides them (and the file name) after this long. */
private const val AUTO_HIDE_MS = 3000L

/** The controls slide between their two places with this easing (decelerating, like the reference). */
private val ControlsEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * Where the hidden seek bar's track sits, measured up from the bottom edge of the screen: just
 * above the edge, where it was marked on the screenshot.
 */
private val HiddenTrackAboveBottom = 20.dp

/** Height of the seek bar's touch area; the track runs through its middle. */
private val SeekTouchHeight = 44.dp

/** The part of the screen's bottom the hidden seek bar takes for touches (side taps leave it alone). */
val HiddenSeekBarTouchTop = HiddenTrackAboveBottom + SeekTouchHeight / 2


/** Sliding the finger this far above the seek bar switches to precise (second-by-second) seeking… */
private val PreciseSeekLift = 56.dp

/** …and this far, to frame-by-frame seeking. */
private val FrameSeekLift = 136.dp

/** In precise seeking, moving this far sideways moves the video by about one second. */
private val PreciseSecondWidth = 20.dp

/** In frame-by-frame seeking, moving this far sideways steps one frame. */
private val FrameStepWidth = 10.dp

/** Used when the video doesn't say its frame rate. */
private const val DEFAULT_FRAME_RATE = 30f

/** Precise and frame-by-frame seeks go out at most this often (ms). */
private const val PRECISE_SEEK_INTERVAL_MS = 16L

/** The scrubbing time label sits at least this far above the track, and this far above the finger. */
private val LabelAboveTrack = 52.dp
private val LabelAboveFinger = 56.dp

/** While scrubbing, the video seeks to the finger at most this often (ms). */
private const val SCRUB_SEEK_INTERVAL_MS = 60L

/** How a [ViewerVideoPlayer]'s sound gets along with other apps' audio. */
enum class VideoAudio {
    /** The video player: it takes the sound over — other apps' audio pauses while it plays. */
    TAKE,

    /**
     * Fullscreen media: other apps' audio comes first. A video that starts while another app is
     * playing stays silent until that stops, and one playing goes silent when another app starts.
     */
    YIELD,

    /** Silent previews: no audio at all. */
    NONE,
}

/**
 * The viewer's ExoPlayer, handed from page to page. Building and releasing a player for every
 * video page cost a few frames on the main thread right as a swipe settled.
 *
 * With High Performance Usage the viewer also keeps the videos either side of the playing one
 * ready in players of their own ([warm]): loaded and paused on their first frame, so switching
 * to one hands its player over ([activate]) and it plays at once, as in Google Photos. The page
 * left behind keeps its player, paused where it was, so going back is instant too.
 */
@OptIn(UnstableApi::class)
@Stable
class ViewerVideoPlayer(private val context: Context, private val audio: VideoAudio = VideoAudio.YIELD) {
    /** The one playing (or about to). */
    private var player: ExoPlayer? = null

    /** Players holding the pages either side of the playing one, by media id. */
    private val ready = HashMap<Long, ExoPlayer>()

    /** A player no page needs right now, kept for the next page that does. */
    private var spare: ExoPlayer? = null
    private val yielding = if (audio == VideoAudio.YIELD) YieldingAudio(context) else null

    /**
     * The video player's decoder choices (its ⋮ menu's Audio and Decoder): which kind of decoder
     * plays the picture and the sound. Elsewhere, the phone's own decoders, then FFmpeg's.
     */
    val decoders: DecoderManager? = if (audio == VideoAudio.TAKE) DecoderManager() else null

    /** The decoders playing the current video, by name ("c2.qti.hevc.decoder", "ffmpegtruehd"…). */
    var videoDecoderName by mutableStateOf<String?>(null)
        private set
    var audioDecoderName by mutableStateOf<String?>(null)
        private set

    /** Whether a video is playing right now (for "Keep Screen Awake" when it's off). */
    var playing by mutableStateOf(false)
        private set

    fun get(): ExoPlayer = player ?: newPlayer().also(::makeCurrent)

    /**
     * The page showing [mediaId] is the playing one now: the player that has it ready takes
     * over; the one playing until now stays with its own page, paused, ready for a way back.
     * Without one ready, the usual player, which the page then loads. Safe to call again.
     */
    fun activate(mediaId: Long): ExoPlayer {
        val current = player
        if (current != null && current.holds(mediaId)) return current
        val readyOne = ready.remove(mediaId) ?: return get()
        if (current != null) keepReady(current)
        makeCurrent(readyOne)
        return readyOne
    }

    /**
     * High Performance Usage, a page beside the playing one: a player of its own to hold its
     * video, paused on the first frame. The page just left keeps the player it played in.
     */
    fun warm(mediaId: Long): ExoPlayer {
        ready[mediaId]?.let { return it }
        val current = player
        if (current != null && current.holds(mediaId)) {
            ready[mediaId] = current
            player = null
            return current
        }
        return newPlayer().also { ready[mediaId] = it }
    }

    /** Whether [p] is holding [mediaId]'s page ready (rather than playing it, or another). */
    fun isReady(mediaId: Long, p: ExoPlayer): Boolean = ready[mediaId] === p

    /** A page that was kept ready isn't any more (it moved away from the playing one, or left). */
    fun unwarm(mediaId: Long, p: ExoPlayer) {
        if (ready[mediaId] !== p) return
        ready.remove(mediaId)
        retire(p)
    }

    private fun keepReady(p: ExoPlayer) {
        val id = p.currentMediaItem?.mediaId?.toLongOrNull()
        if (id != null && id !in ready) ready[id] = p else retire(p)
    }

    private fun makeCurrent(p: ExoPlayer) {
        player = p
        yielding?.follow(p)
        playing = p.isPlaying
    }

    private fun newPlayer(): ExoPlayer = spare?.also { spare = null } ?: build().also { p ->
        p.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (p === player) playing = isPlaying
                }
            },
        )
    }

    /** Frees its decoder; one is kept for the next page, any more are let go. */
    private fun retire(p: ExoPlayer) {
        p.stop()
        p.clearMediaItems()
        if (spare == null) spare = p else p.release()
    }

    /**
     * Hardware decoders first (falling back to the next decoder if one fails to start), fed
     * asynchronously, which keeps up better with rapid seeking.
     */
    @OptIn(UnstableApi::class)
    private fun build(): ExoPlayer {
        // FFmpeg's decoders (NextLib) come in when the phone has none for a format — TrueHD, DTS
        // and the like — or when the video player is told to use them.
        val factory = NextRenderersFactory(context)
        decoders?.let(factory::setDecoderManager)
        val renderers = factory
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
            .forceEnableMediaCodecAsynchronousQueueing()
        val player = ExoPlayer.Builder(context, renderers).build()
        decoders?.attach(player)
        player.addAnalyticsListener(
            object : AnalyticsListener {
                override fun onVideoDecoderInitialized(
                    eventTime: AnalyticsListener.EventTime,
                    decoderName: String,
                    initializedTimestampMs: Long,
                    initializationDurationMs: Long,
                ) {
                    videoDecoderName = decoderName
                }

                override fun onAudioDecoderInitialized(
                    eventTime: AnalyticsListener.EventTime,
                    decoderName: String,
                    initializedTimestampMs: Long,
                    initializationDurationMs: Long,
                ) {
                    audioDecoderName = decoderName
                }
            },
        )
        if (audio == VideoAudio.TAKE) {
            // Asks for the sound (other apps pause), and pauses for a call or another app's audio.
            val movie = androidx.media3.common.AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
            player.setAudioAttributes(movie, true)
        }
        // Headphones unplugged: pause rather than play out loud.
        if (audio != VideoAudio.NONE) player.setHandleAudioBecomingNoisy(true)
        return player
    }

    fun release() {
        yielding?.detach()
        decoders?.detach()
        player?.release()
        ready.values.forEach { it.release() }
        spare?.release()
        player = null
        ready.clear()
        spare = null
        playing = false
    }
}

private fun ExoPlayer.holds(mediaId: Long): Boolean = currentMediaItem?.mediaId == mediaId.toString()

/** Small enough (1080p or less) to keep ready beside the playing video; bigger ones load as you get to them. */
fun Media.canBeKeptReady(): Boolean {
    val long = maxOf(width, height)
    val short = minOf(width, height)
    return short > 0 && long <= 1920 && short <= 1088
}

/**
 * Fullscreen media's sound ([VideoAudio.YIELD]): a video starting while another app plays audio
 * stays silent (its audio switched off, so it can't be mistaken for that app's) and checks every
 * moment or so whether that app has stopped; then, or when nothing was playing to begin with, it
 * takes the audio focus. Losing it to another app's audio silences it again; a short loss (a
 * notification, a call) only lowers or mutes it until it's back.
 */
@OptIn(UnstableApi::class)
private class YieldingAudio(context: Context) : Player.Listener, AudioManager.OnAudioFocusChangeListener {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MOVIE)
                .build(),
        )
        .setOnAudioFocusChangeListener(this, handler)
        .build()
    private var player: ExoPlayer? = null
    private var hasFocus = false

    /** Another app's audio is playing: ours is off until it stops. */
    private var silenced = false

    private val check = object : Runnable {
        override fun run() {
            val p = player ?: return
            if (!silenced) return
            if (manager.isMusicActive) {
                handler.postDelayed(this, OTHER_AUDIO_CHECK_MS)
                return
            }
            silenced = false
            sound(p, on = true)
            if (p.playWhenReady) takeFocus(p)
        }
    }

    /** Listens to [p] from now on (the viewer hands playing over between its players). */
    fun follow(p: ExoPlayer) {
        if (player === p) return
        player?.removeListener(this)
        player = p
        p.addListener(this)
        // Silenced for another app's audio: whichever player plays next stays silent too.
        sound(p, on = !silenced)
    }

    fun detach() {
        handler.removeCallbacksAndMessages(null)
        player?.removeListener(this)
        player = null
        if (hasFocus) manager.abandonAudioFocusRequest(request)
        hasFocus = false
        silenced = false
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        val p = player ?: return
        // Already ours, or waiting for the other app to stop.
        if (!playWhenReady || hasFocus || silenced) return
        // Nothing of ours is playing yet, so anything playing is another app's.
        if (manager.isMusicActive) silence(p) else takeFocus(p)
    }

    private fun takeFocus(p: ExoPlayer) {
        if (manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            hasFocus = true
            p.volume = 1f
        } else {
            silence(p)
        }
    }

    private fun silence(p: ExoPlayer) {
        silenced = true
        sound(p, on = false)
        handler.removeCallbacks(check)
        handler.postDelayed(check, OTHER_AUDIO_CHECK_MS)
    }

    private fun sound(p: ExoPlayer, on: Boolean) {
        p.volume = if (on) 1f else 0f
        val params = p.trackSelectionParameters
        if (C.TRACK_TYPE_AUDIO in params.disabledTrackTypes == !on) return
        p.trackSelectionParameters = params.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, !on).build()
    }

    override fun onAudioFocusChange(change: Int) {
        val p = player ?: return
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> if (!silenced) p.volume = 1f
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> p.volume = DUCKED_VOLUME
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> p.volume = 0f
            AudioManager.AUDIOFOCUS_LOSS -> {
                // Another app's audio took over: it plays, ours goes silent until it stops.
                hasFocus = false
                manager.abandonAudioFocusRequest(request)
                silence(p)
            }
        }
    }
}

/** While another app plays, how often a silenced video checks whether it has stopped. */
private const val OTHER_AUDIO_CHECK_MS = 1_500L

/** A notification or the like sounding over a video: the video's volume meanwhile. */
private const val DUCKED_VOLUME = 0.2f

@Composable
fun rememberViewerVideoPlayer(audio: VideoAudio = VideoAudio.YIELD): ViewerVideoPlayer {
    val context = LocalContext.current.applicationContext
    val holder = remember { ViewerVideoPlayer(context, audio) }
    DisposableEffect(holder) { onDispose { holder.release() } }
    return holder
}

/** What one video page knows about its video; outlives the page being the active one. */
@Stable
private class VideoPageState(media: Media) {
    var isPlaying by mutableStateOf(false)
    var duration by mutableLongStateOf(media.durationMs)
    var position by mutableLongStateOf(0L)
    var scrubbing by mutableStateOf<Float?>(null)

    /** How finely the user is scrubbing (the finger slid up off the bar for the finer ones). */
    var seekMode by mutableStateOf(SeekMode.NORMAL)

    /** Whether the video was playing when scrubbing began (it pauses meanwhile, then carries on). */
    var playingBeforeScrub = false

    /** Display size of the video in pixels (rotation applied); MediaStore's until the player knows. */
    var videoSize by mutableStateOf(
        if (media.width > 0 && media.height > 0) Size(media.width.toFloat(), media.height.toFloat()) else null,
    )

    /** The player drew a frame into this page's surface (set by the player's listener). */
    var frameRendered by mutableStateOf(false)

    /** The surface holds a frame and has been laid out with it, so the thumbnail can go. */
    var showsVideo by mutableStateOf(false)

    /** This page's video surface, for "Ambient Glow" to sample. */
    var surface: TextureView? = null
}

/**
 * A video page. Only the page the user has settled on (or is flinging to) plays, through the
 * viewer's single [ViewerVideoPlayer]. Every page keeps its video surface; the thumbnail stays
 * on top of it until the first frame is really on screen, so there is no black flash or
 * stretched frame while the video starts. A page swiped away keeps showing its last frame.
 *
 * [onPlayExternally] is set when "On video tap" is "Open default player app": the play button
 * then hands the video to that app instead of playing it here.
 * [positions] is set when "Remember last video playback position" is on.
 */
@kotlin.OptIn(ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
fun VideoPage(
    media: Media,
    active: Boolean,
    videoPlayer: ViewerVideoPlayer,
    chromeVisible: Boolean,
    onTap: () -> Unit,
    onHideChrome: () -> Unit,
    onPlayExternally: (() -> Unit)?,
    bottomInset: Dp,
    autoplay: Boolean,
    loop: Boolean,
    positions: VideoPositions?,
    oneToOneZoom: Boolean,
    /** Double-tap either side to go back or ahead this far ("Double-tap to skip"); null when side taps change media. */
    doubleTapSkipMs: Long?,
    /** "Ambient Glow": the picture's colours glow softly around it. */
    ambientGlow: Boolean,
    /** "Completely Hide Progress Bar": hiding the controls hides the seek bar too, instead of lowering it. */
    hideProgressBar: Boolean = false,
    /** The details panel is (partly) up: the progress bar hides. */
    infoShown: Boolean = false,
    /** High Performance Usage, beside the playing page: kept ready in its own player, paused on its first frame. */
    keepReady: Boolean = false,
) {
    val state = remember(media.id) { VideoPageState(media) }
    val context = LocalContext.current
    val player = if (active) videoPlayer.activate(media.id) else null
    val readyPlayer = if (!active && keepReady) videoPlayer.warm(media.id) else null
    if (player != null) {
        PlayerConnection(media, player, state, autoplay, loop, positions, staysReady = { videoPlayer.isReady(media.id, player) })
    }
    if (readyPlayer != null) {
        ReadyConnection(media, readyPlayer, state, positions, onLeave = { videoPlayer.unwarm(media.id, readyPlayer) })
    }

    // Give the player's view one more frame to lay out at the video's size before it shows.
    LaunchedEffect(state.frameRendered) {
        if (state.frameRendered && !state.showsVideo) {
            withFrameNanos { }
            withFrameNanos { }
            state.showsVideo = true
        }
    }

    // Pinch and double-tap zoom, like photos: fitted → 2× → 1:1 (video pixels) → fitted.
    val window = LocalWindowInfo.current.containerSize
    val size = state.videoSize
    val zoomSpec = remember(size, window) {
        ZoomSpec(ZoomLimit(maxZoomFor(size?.width?.toInt() ?: 0, size?.height?.toInt() ?: 0, window.width, window.height)))
    }
    val zoomState = rememberZoomableState(zoomSpec)
    // The video's shape once the player has decoded it (rotation applied), not MediaStore's guess.
    ReportPageInfo(media.id, zoomState) {
        val known = state.videoSize?.takeIf { state.frameRendered }
        if (known != null && known.width > 0f && known.height > 0f) known.width / known.height else null
    }
    var skipped by remember { mutableStateOf<Skipped?>(null) }
    val skip by rememberUpdatedState(
        if (doubleTapSkipMs != null && player != null) {
            { forward: Boolean ->
                val end = player.duration.takeIf { it > 0 } ?: state.duration
                val target = (player.currentPosition + if (forward) doubleTapSkipMs else -doubleTapSkipMs)
                    .coerceIn(0L, end.coerceAtLeast(0L))
                player.seekTo(target)
                state.position = target
                val seconds = (doubleTapSkipMs / 1000).toInt()
                val now = System.currentTimeMillis()
                val last = skipped
                // Taps in a row on the same side add up ("+10 s", "+15 s"…).
                val chained = last != null && last.forward == forward && now - last.at < SKIP_CHAIN_MS
                skipped = Skipped(forward, if (chained) last.total + seconds else seconds, (last?.count ?: 0) + 1, now)
            }
        } else {
            null
        },
    )
    // Double-tap right in the middle: play or pause, as in the video player. With the controls
    // hidden, a sign shows which (with them, the play button in the middle already does).
    var toggled by remember { mutableStateOf<Pair<Boolean, Int>?>(null) }
    val chromeShown by rememberUpdatedState(chromeVisible)
    val togglePlay by rememberUpdatedState(
        if (player != null) {
            {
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
                if (!chromeShown) toggled = nowPlaying to ((toggled?.second ?: 0) + 1)
            }
        } else {
            null
        },
    )
    val doubleTap = remember(oneToOneZoom) {
        VideoDoubleTap(GalleriaDoubleTap(oneToOneZoom), togglePlay = { togglePlay }, skip = { skip })
    }
    LaunchedEffect(zoomState, size) {
        // "Fit" (not "Inside"): the player scales small videos up to fill the screen too.
        @Suppress("DEPRECATION")
        if (size != null) zoomState.setContentLocation(ZoomableContentLocation.scaledToFitAndCenterAligned(size))
    }
    val tap by rememberUpdatedState(onTap)
    val thumbnailAlpha by animateFloatAsState(
        if (state.showsVideo) 0f else 1f,
        if (state.showsVideo) tween(160) else snap(),
        label = "video-thumbnail",
    )

    // "Ambient Glow": while this page's video is on screen, its colours are sampled every
    // half second or so (less often while paused and still) and glow around it.
    val glow = remember(media.id) { AmbientGlowState() }
    if (ambientGlow) {
        LaunchedEffect(active, state.showsVideo) {
            if (!active || !state.showsVideo) return@LaunchedEffect
            var sampledAt = -1L
            while (true) {
                val view = state.surface
                val shape = state.videoSize
                if (view != null && shape != null && (state.isPlaying || state.position != sampledAt)) {
                    sampledAt = state.position
                    glow.sample(view, shape.width / shape.height)
                }
                delay(if (state.isPlaying) GLOW_SAMPLE_MS else GLOW_PAUSED_SAMPLE_MS)
            }
        }
    }

    // Sideways screen: a two-finger pinch snaps the video to fill the screen, or back to fitting.
    val landscape = window.width > window.height
    val scope = rememberCoroutineScope()

    // Clipped to the page, so the glow (wider than the picture) never spills onto the next
    // photo or video while swiping or jumping between them.
    Box(Modifier.fillMaxSize().clipToBounds()) {
        if (ambientGlow) AmbientGlow(glow, size?.let { it.width / it.height })
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (player != null) {
                        Modifier
                            .then(if (landscape) Modifier.pinchToFill(zoomState, scope) else Modifier)
                            .zoomable(state = zoomState, onClick = { tap() }, onDoubleClick = doubleTap)
                    } else {
                        Modifier.pointerInput(Unit) { detectTapGestures { tap() } }
                    },
                ),
        ) {
            // Sized to this video by the page itself (not by what the shared player last
            // reported, which can be another video's size, or none while it switches), so the
            // picture, and the last frame a page keeps, can never show stretched.
            VideoSurface(
                player = player ?: readyPlayer,
                onView = { state.surface = it },
                modifier = Modifier
                    .align(Alignment.Center)
                    .then(if (size != null) Modifier.aspectRatio(size.width / size.height) else Modifier.fillMaxSize()),
            )
            if (thumbnailAlpha > 0f) {
                AsyncImage(
                    // Its screen-sized preview (usually preloaded, see Preload.kt), with the grid's
                    // thumbnail at once if not, so the opening animation always has a picture.
                    model = remember(media.id, media.dateModified) { previewRequest(context, media) },
                    contentDescription = media.name,
                    // Laid out exactly where the video will be and filling that shape: the
                    // system's thumbnail can be another shape than the video (black bars baked
                    // into its sides, on some phones), which showed as a small picture in a black
                    // band until the first frame snapped to full size. Cropped to the video's
                    // shape, the bars are cut away and the picture is already in its place.
                    contentScale = if (size != null) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .then(if (size != null) Modifier.aspectRatio(size.width / size.height) else Modifier.fillMaxSize())
                        .graphicsLayer { alpha = thumbnailAlpha },
                )
            }
        }

        skipped?.let { SkipIndicator(it) }
        toggled?.let { (nowPlaying, key) -> PlayPauseSign(nowPlaying, key) }

        val playing = player != null && state.isPlaying
        // Goes with the rest of the controls when a tap hides them, paused or not; the seek bar stays.
        CenterPlayButton(
            visible = chromeVisible,
            playing = playing,
            onClick = when {
                player != null -> {
                    { if (player.isPlaying) player.pause() else player.play() }
                }
                else -> onPlayExternally
            },
            modifier = Modifier.align(Alignment.Center),
        )

        if (player != null) {
            // While playing, the name and buttons get out of the way after a moment; the seek bar
            // stays, moved down to where the reference keeps it. Any tap or scrub restarts the wait.
            val hideChrome by rememberUpdatedState(onHideChrome)
            val scrubbingNow = state.scrubbing != null
            LaunchedEffect(chromeVisible, state.isPlaying, scrubbingNow) {
                if (chromeVisible && state.isPlaying && !scrubbingNow) {
                    delay(AUTO_HIDE_MS)
                    hideChrome()
                }
            }

            // Scrubbing shows the frame under the finger as it moves: quick key-frame seeks while
            // dragging (at most every SCRUB_SEEK_INTERVAL_MS), then an exact one on release.
            LaunchedEffect(player) {
                snapshotFlow { state.scrubbing }
                    .filterNotNull()
                    .conflate()
                    .collect { fraction ->
                        player.seekTo((fraction * state.duration.coerceAtLeast(1L)).toLong())
                        // Sweeping: at most every few frames. Precise: every step (the player
                        // itself drops a seek that a newer one overtakes).
                        delay(if (state.seekMode == SeekMode.NORMAL) SCRUB_SEEK_INTERVAL_MS else PRECISE_SEEK_INTERVAL_MS)
                    }
            }

            // Controls showing: the seek bar sits above the action bar with the times over it.
            // Hidden: the times fade out and the bar slides down to just above the screen's edge.
            // "Completely Hide Progress Bar": hidden, the bar fades out where it is instead.
            val navBottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
            // With the details swiped up, the bar gets out of the way altogether.
            val barShown = (chromeVisible || !hideProgressBar) && !infoShown
            val barAlpha by animateFloatAsState(
                if (barShown) 1f else 0f,
                tween(if (barShown) 260 else 160),
                label = "seek-bar",
            )
            val lift by animateDpAsState(
                if (chromeVisible || hideProgressBar) navBottom + bottomInset else HiddenTrackAboveBottom - SeekTouchHeight / 2,
                tween(420, easing = ControlsEasing),
                label = "seek-lift",
            )
            val timesAlpha by animateFloatAsState(
                if (chromeVisible) 1f else 0f,
                tween(if (chromeVisible) 260 else 140),
                label = "seek-times",
            )
            val total = state.duration.coerceAtLeast(1L)
            if (barShown || barAlpha > 0f) SeekBar(
                position = state.scrubbing?.let { (it * total).toLong() } ?: state.position,
                duration = total,
                fraction = state.scrubbing ?: (state.position.toFloat() / total).coerceIn(0f, 1f),
                timesAlpha = { timesAlpha },
                frameRate = { player.videoFormat?.frameRate?.takeIf { it > 1f } ?: DEFAULT_FRAME_RATE },
                onScrub = { fraction, mode ->
                    if (state.scrubbing == null) {
                        // The player's scrubbing mode: it keeps only the newest seek, skips the
                        // audio and runs the decoder flat out, so frames follow the finger.
                        state.playingBeforeScrub = player.isPlaying
                        player.pause()
                        player.setScrubbingModeEnabled(true)
                    }
                    // Quick key-frame seeks while sweeping; exact frames when seeking precisely.
                    if (state.scrubbing == null || mode != state.seekMode) {
                        player.setSeekParameters(if (mode == SeekMode.NORMAL) SeekParameters.CLOSEST_SYNC else SeekParameters.EXACT)
                    }
                    state.seekMode = mode
                    state.scrubbing = fraction
                },
                onScrubEnd = {
                    player.setScrubbingModeEnabled(false)
                    player.setSeekParameters(SeekParameters.EXACT)
                    state.scrubbing?.let { player.seekTo((it * total).toLong()) }
                    state.position = player.currentPosition
                    state.scrubbing = null
                    state.seekMode = SeekMode.NORMAL
                    if (state.playingBeforeScrub) player.play()
                },
                // A tap on the bar jumps there, whether the bar is up with the controls or
                // lowered to the bottom edge (it stays lowered).
                onTap = { fraction ->
                    player.seekTo((fraction * total).toLong())
                    state.position = player.currentPosition
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Horizontal))
                    .offset { IntOffset(0, -lift.roundToPx()) }
                    .graphicsLayer { alpha = barAlpha },
            )
        }
    }
}

/**
 * The video picture: a plain TextureView (it can be zoomed and animated like any view) that the
 * shared player draws into while [player] is set. Handing the player to another page leaves this
 * one showing its last frame.
 */
@Composable
internal fun VideoSurface(player: ExoPlayer?, onView: (TextureView) -> Unit, modifier: Modifier) {
    AndroidView(
        factory = { VideoTextureView(it).also(onView) },
        update = { it.attach(player) },
        onRelease = { it.attach(null) },
        modifier = modifier,
    )
}

private class VideoTextureView(context: Context) : TextureView(context) {
    private var player: ExoPlayer? = null

    fun attach(next: ExoPlayer?) {
        if (next === player) return
        // Only clears the player's output if it is still this view (not if another page took it).
        player?.clearVideoTextureView(this)
        player = next
        next?.setVideoTextureView(this)
    }
}

/**
 * Points the shared [player] at this page's video while the page is active, and mirrors its
 * state into [state]. Leaving stops playback (freeing the decoder) unless another page has
 * already taken the player over.
 */
@OptIn(UnstableApi::class)
@Composable
private fun PlayerConnection(
    media: Media,
    player: ExoPlayer,
    state: VideoPageState,
    autoplay: Boolean,
    loop: Boolean,
    positions: VideoPositions?,
    /** Leaving, the page keeps this player, paused where it is, to go back to (High Performance Usage). */
    staysReady: () -> Boolean,
) {
    val mediaId = media.id.toString()
    val isMine = { player.currentMediaItem?.mediaId == mediaId }
    val savePosition = {
        if (isMine()) positions?.save(media.id, player.currentPosition, player.duration.takeIf { it > 0 } ?: media.durationMs)
    }

    DisposableEffect(player, media.id) {
        if (isMine()) {
            // Kept ready beside the last page: already loaded and on its frame, it just plays.
            player.playWhenReady = autoplay
            state.position = player.currentPosition
            if (player.duration > 0) state.duration = player.duration
        } else {
            val start = positions?.get(media.id)?.takeIf { it > 0 } ?: 0L
            player.setMediaItem(MediaItem.Builder().setUri(media.uri).setMediaId(mediaId).build(), start)
            player.playWhenReady = autoplay
            player.prepare()
            state.position = start
        }
        state.isPlaying = autoplay
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                if (isMine()) state.isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (!isMine()) return
                if (player.duration > 0) state.duration = player.duration
                if (playbackState == Player.STATE_ENDED) {
                    player.seekTo(0)
                    player.pause()
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                // Switching videos reports "no size" first; the page keeps the size it knows.
                if (isMine()) displaySize(videoSize)?.let { state.videoSize = it }
            }

            override fun onRenderedFirstFrame() {
                if (isMine()) state.frameRendered = true
            }
        }
        player.addListener(listener)
        onDispose {
            savePosition()
            player.removeListener(listener)
            if (isMine()) {
                // Staying ready for a way back (High Performance Usage), or freeing the decoder.
                if (staysReady()) player.pause() else player.stop()
            }
            state.isPlaying = false
        }
    }
    LaunchedEffect(player, loop) {
        player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }
    // Pauses only once Galleria is out of sight (not for another app's floating window or
    // bubble over it, which keeps the video going), and carries on when it's back.
    val resumeOnStart = remember { booleanArrayOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (isMine()) {
            resumeOnStart[0] = player.playWhenReady
            player.pause()
            savePosition()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (isMine() && resumeOnStart[0]) player.play()
        resumeOnStart[0] = false
    }
    LaunchedEffect(player, state.isPlaying) {
        while (state.isPlaying) {
            if (isMine()) state.position = player.currentPosition
            delay(250)
        }
        if (isMine()) state.position = player.currentPosition
    }
}

/**
 * A page kept ready beside the playing one (High Performance Usage): its own player loads its
 * video and sits paused on the first frame, which this page shows in place of the thumbnail.
 */
@OptIn(UnstableApi::class)
@Composable
private fun ReadyConnection(
    media: Media,
    player: ExoPlayer,
    state: VideoPageState,
    positions: VideoPositions?,
    onLeave: () -> Unit,
) {
    val mediaId = media.id.toString()
    DisposableEffect(player, media.id) {
        val isMine = { player.currentMediaItem?.mediaId == mediaId }
        if (!isMine()) {
            val start = positions?.get(media.id)?.takeIf { it > 0 } ?: 0L
            player.setMediaItem(MediaItem.Builder().setUri(media.uri).setMediaId(mediaId).build(), start)
            player.prepare()
            state.position = start
        }
        player.playWhenReady = false
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (isMine()) displaySize(videoSize)?.let { state.videoSize = it }
            }

            override fun onRenderedFirstFrame() {
                if (isMine()) state.frameRendered = true
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (isMine() && player.duration > 0) state.duration = player.duration
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            onLeave()
        }
    }
}

/** A double-tap skip: which way, and how many so far (each one replays the indicator). */
private data class Skipped(val forward: Boolean, val total: Int, val count: Int, val at: Long)

/** Double taps this close together on the same side add up. */
private const val SKIP_CHAIN_MS = 800L

/** "+10 s" / "−10 s" on the side that was double-tapped, like the video player's; fades away on its own. */
@Composable
private fun BoxScope.SkipIndicator(skipped: Skipped) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(skipped) {
        alpha.animateTo(1f, tween(90))
        delay(500)
        alpha.animateTo(0f, tween(250))
    }
    SkipPill(skipped.forward, skipped.total, Modifier.graphicsLayer { this.alpha = alpha.value })
}

@Composable
private fun CenterPlayButton(visible: Boolean, playing: Boolean, onClick: (() -> Unit)?, modifier: Modifier) {
    // A double-tap on the button counts once (like a double-tap in the middle), rather than
    // playing and pausing straight away.
    var lastClick by remember { mutableLongStateOf(0L) }
    val doubleTapMs = LocalViewConfiguration.current.doubleTapTimeoutMillis
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Box(
            Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.4f))
                .then(
                    if (onClick != null) {
                        Modifier.clickable {
                            val now = SystemClock.uptimeMillis()
                            if (now - lastClick > doubleTapMs) onClick()
                            lastClick = now
                        }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(playing, animationSpec = tween(150), label = "play-pause") { isPlaying ->
                Icon(
                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
    }
}

/** The video's on-screen size in pixels, with rotation and non-square pixels applied. */
@OptIn(UnstableApi::class)
@Suppress("DEPRECATION") // unappliedRotationDegrees: still reported for TextureView output
internal fun displaySize(size: VideoSize): Size? {
    if (size.width <= 0 || size.height <= 0) return null
    val width = size.width * size.pixelWidthHeightRatio
    val height = size.height.toFloat()
    return if (size.unappliedRotationDegrees % 180 != 0) Size(height, width) else Size(width, height)
}

/**
 * Seek bar: elapsed and total time on top, then a thin rounded track (white played part, grey
 * remainder) with a round white thumb. It looks the same whether the controls show or not, and
 * it can be dragged in both states; its touch area is taller than the track so it's easy to grab.
 */
@Composable
private fun SeekBar(
    position: Long,
    duration: Long,
    fraction: Float,
    timesAlpha: () -> Float,
    frameRate: () -> Float,
    onScrub: (fraction: Float, mode: SeekMode) -> Unit,
    onScrubEnd: () -> Unit,
    onTap: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeStyle = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
    Column(
        modifier
            .fillMaxWidth()
            .height(VideoControlsHeight)
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = timesAlpha() },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatDuration(position), color = Color.White.copy(alpha = 0.75f), style = timeStyle)
            Text(formatDuration(duration), color = Color.White.copy(alpha = 0.75f), style = timeStyle)
        }
        SeekTrack(
            fraction = fraction,
            position = position,
            duration = duration,
            frameRate = frameRate,
            onScrub = onScrub,
            onScrubEnd = onScrubEnd,
            onTap = onTap,
            modifier = Modifier
                .fillMaxWidth()
                .height(SeekTouchHeight),
        )
    }
}

@Composable
private fun SeekTrack(
    fraction: Float,
    position: Long,
    duration: Long,
    frameRate: () -> Float,
    onScrub: (fraction: Float, mode: SeekMode) -> Unit,
    onScrubEnd: () -> Unit,
    onTap: (Float) -> Unit,
    modifier: Modifier,
) {
    val scrub by rememberUpdatedState(onScrub)
    val scrubEnd by rememberUpdatedState(onScrubEnd)
    val tap by rememberUpdatedState(onTap)
    val length by rememberUpdatedState(duration)
    val fps by rememberUpdatedState(frameRate)
    // While dragging: how far the finger is above the track (px), and how finely it scrubs.
    var dragging by remember { mutableStateOf(false) }
    var lift by remember { mutableFloatStateOf(0f) }
    var mode by remember { mutableStateOf(SeekMode.NORMAL) }
    // The time shown while seeking precisely (frame by frame: the frame's own time).
    var preciseMs by remember { mutableLongStateOf(0L) }
    Box(
        modifier
            // The bar's ends lie in the system back-gesture strips; drags that start on the bar
            // scrub the video instead of going back.
            .systemGestureExclusion()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    val center = size.height / 2f
                    fun at(x: Float) = (x / width).coerceIn(0f, 1f)
                    // Sideways movement scrubs (and keeps the pager from turning the page).
                    val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                    if (start != null) {
                        val scrubber = Scrubber(
                            durationMs = length.coerceAtLeast(1L),
                            widthPx = width,
                            secondPx = PreciseSecondWidth.toPx(),
                            framePx = FrameStepWidth.toPx(),
                            frameRate = fps(),
                            startFraction = at(start.position.x),
                        )
                        dragging = true
                        lift = center - start.position.y
                        mode = SeekMode.NORMAL
                        scrub(scrubber.fraction, mode)
                        var lastX = start.position.x
                        drag(start.id) { change ->
                            val x = change.position.x
                            lift = center - change.position.y
                            mode = when {
                                lift >= FrameSeekLift.toPx() -> SeekMode.FRAMES
                                lift >= PreciseSeekLift.toPx() -> SeekMode.PRECISE
                                else -> SeekMode.NORMAL
                            }
                            scrubber.move(x, x - lastX, mode)
                            preciseMs = scrubber.shownMs
                            lastX = x
                            scrub(scrubber.fraction, mode)
                            change.consume()
                        }
                        dragging = false
                        mode = SeekMode.NORMAL
                        scrubEnd()
                    } else {
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (up != null && !up.pressed && !up.isConsumed &&
                            (up.position - down.position).getDistance() < viewConfiguration.touchSlop
                        ) {
                            up.consume()
                            tap(at(up.position.x))
                        }
                    }
                }
            },
    ) {
        Track(fraction, Modifier.matchParentSize())
        if (dragging) {
            SeekTimeLabel(if (mode == SeekMode.NORMAL) position else preciseMs, fraction, mode, lift = { lift })
        }
    }
}

/**
 * While scrubbing: the time under the thumb in a small pill, above the finger so it isn't
 * covered, with a hint for the finer modes (or which one is on).
 */
@Composable
private fun SeekTimeLabel(position: Long, fraction: Float, mode: SeekMode, lift: () -> Float) {
    Column(
        Modifier.layout { measurable, constraints ->
            // Its own size: it reaches up out of the bar.
            val label = measurable.measure(Constraints())
            layout(constraints.maxWidth, constraints.maxHeight) {
                // Centred over the thumb, kept within the bar (plus its side margins).
                val margin = 24.dp.roundToPx()
                val x = (fraction * constraints.maxWidth - label.width / 2f).toInt()
                    .coerceIn(-margin, constraints.maxWidth + margin - label.width)
                val center = constraints.maxHeight / 2f
                val above = maxOf(LabelAboveTrack.toPx(), lift() + LabelAboveFinger.toPx())
                label.place(x, (center - above - label.height).toInt())
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            when (mode) {
                SeekMode.NORMAL -> "Slide up for precise seeking"
                SeekMode.PRECISE -> "Precise seeking · slide higher for frames"
                SeekMode.FRAMES -> "Frame by frame"
            },
            color = Color.White,
            style = MaterialTheme.typography.labelMedium.copy(
                shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 6f),
            ),
        )
        Text(
            if (mode == SeekMode.NORMAL) formatDuration(position) else formatPreciseTime(position),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            modifier = Modifier
                .padding(top = 6.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

/** The track itself: played part, remainder and the round thumb. */
@Composable
internal fun Track(fraction: Float, modifier: Modifier) {
    Canvas(modifier) {
        val y = size.height / 2
        val stroke = 4.dp.toPx()
        val played = fraction.coerceIn(0f, 1f) * size.width
        // A faint dark edge keeps the bar visible over bright video.
        drawLine(Color.Black.copy(alpha = 0.18f), Offset(0f, y), Offset(size.width, y), stroke + 2.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), stroke, StrokeCap.Round)
        if (played > 0f) drawLine(Color.White, Offset(0f, y), Offset(played, y), stroke, StrokeCap.Round)
        val thumb = 7.dp.toPx()
        drawCircle(Color.Black.copy(alpha = 0.22f), radius = thumb + 1.dp.toPx(), center = Offset(played, y + 0.5.dp.toPx()))
        drawCircle(Color.White, radius = thumb, center = Offset(played, y))
    }
}

/**
 * Watches (never consumes) two-finger gestures on a video while the screen is sideways, and once
 * the fingers lift after a pinch, snaps the zoom to fill the screen or back to fitting
 * ([snapVideoPinch]).
 */
private fun Modifier.pinchToFill(zoomState: ZoomableState, scope: CoroutineScope): Modifier =
    pointerInput(zoomState) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var startZoom: Float? = null
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (startZoom == null && event.changes.count { it.pressed } >= 2) startZoom = zoomState.userZoom()
            } while (event.changes.any { it.pressed })
            val from = startZoom ?: return@awaitEachGesture
            scope.launch { snapVideoPinch(zoomState, from) }
        }
    }
