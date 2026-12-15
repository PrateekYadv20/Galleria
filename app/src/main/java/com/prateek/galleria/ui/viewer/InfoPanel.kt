package com.prateek.galleria.ui.viewer

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.components.systemBarsAndCutout
import com.prateek.galleria.util.formatDateTime
import com.prateek.galleria.util.formatDuration
import com.prateek.galleria.util.formatSize
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The panel takes at most this much of the screen's height; longer details scroll inside it. */
private const val MAX_PANEL_FRACTION = 0.62f

/** A flick at least this fast (dp per second) opens or closes the panel whatever its position. */
private val InfoFlingVelocity = 900.dp

private val PanelColor = Color(0xFF16181D)
private val PanelShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val SecondaryText = Color.White.copy(alpha = 0.66f)

/**
 * "Swipe up to show info": how far the details panel has slid up from the bottom edge.
 * The finger moves it directly ([dragBy]); letting go springs it fully open or shut ([settle]).
 */
@Stable
internal class InfoPanelState {
    /** Pixels of the panel above the bottom edge (0 = hidden, [height] = fully open). */
    var shown by mutableFloatStateOf(0f)
        private set

    /** The panel's measured height. */
    var height by mutableFloatStateOf(0f)
        private set

    /** Where the panel is heading: open, or (also while hidden) shut. */
    var isOpen by mutableStateOf(false)
        private set

    private var settleJob: Job? = null

    /** 0 hidden → 1 fully open. */
    val progress: Float get() = if (height > 0f) (shown / height).coerceIn(0f, 1f) else 0f

    /** Any part of it is on screen. */
    val isShown: Boolean get() = shown > 0.5f

    fun measured(newHeight: Float) {
        // Open on another item (different details, different height): stays fully open.
        val full = height > 0f && shown >= height - 0.5f
        height = newHeight
        shown = if (full) newHeight else shown.coerceAtMost(newHeight)
    }

    fun startDrag() {
        settleJob?.cancel()
    }

    /** The finger moved [dy] pixels (down positive); returns how much of it the panel took. */
    fun dragBy(dy: Float): Float {
        val before = shown
        shown = (shown - dy).coerceIn(0f, height)
        return before - shown
    }

    /** Let go with [velocityY] (pixels per second, down positive): springs open or shut. */
    fun settle(scope: CoroutineScope, velocityY: Float, flingPx: Float) {
        val open = when {
            velocityY < -flingPx -> true
            velocityY > flingPx -> false
            else -> progress > 0.5f
        }
        animateTo(scope, open, -velocityY)
    }

    fun open(scope: CoroutineScope) = animateTo(scope, true, 0f)

    fun close(scope: CoroutineScope) = animateTo(scope, false, 0f)

    private fun animateTo(scope: CoroutineScope, open: Boolean, velocity: Float) {
        isOpen = open
        settleJob?.cancel()
        settleJob = scope.launch {
            // Before the first measure there's nothing to slide yet; a moment later there is.
            val target = if (open) height.takeIf { it > 0f } ?: return@launch else 0f
            animate(
                initialValue = shown,
                targetValue = target,
                initialVelocity = velocity,
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 420f),
            ) { value, _ -> shown = value.coerceIn(0f, height.coerceAtLeast(value)) }
        }
    }

    /**
     * How far up the media moves as the panel opens: just enough to stand above the panel when it
     * fits there (centred in the space left), else so its bottom edge meets the panel's top.
     * [fitted] is where the media is drawn at rest, in a [screenHeight]-tall viewer.
     */
    fun mediaShift(fitted: Rect?, screenHeight: Float): Float {
        if (shown <= 0f) return 0f
        val above = screenHeight - height
        val full = if (fitted == null) {
            height / 2f
        } else {
            val targetCenter = if (fitted.height <= above) above / 2f else above - fitted.height / 2f
            (fitted.center.y - targetCenter).coerceIn(0f, height)
        }
        return full * progress
    }
}

/**
 * The details panel, sliding up from the bottom edge as far as [state] says. Dragging it down
 * (once its content is scrolled to the top) slides it back down with the finger.
 */
@Composable
internal fun InfoPanel(state: InfoPanelState, media: Media?, modifier: Modifier = Modifier, haze: HazeState? = null) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val flingPx = with(density) { InfoFlingVelocity.toPx() }
    val maxHeight = with(density) { (LocalWindowInfo.current.containerSize.height * MAX_PANEL_FRACTION).toDp() }
    val connection = remember(state, flingPx) {
        object : NestedScrollConnection {
            // Panel pulled part way down: scrolling up lifts it back before scrolling the details.
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y >= 0f || state.shown >= state.height) return Offset.Zero
                state.startDrag()
                return Offset(0f, -state.dragBy(available.y))
            }

            // Details at the top already: what's left of a downward drag moves the panel down.
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                state.startDrag()
                return Offset(0f, -state.dragBy(available.y))
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (state.shown >= state.height - 0.5f) return Velocity.Zero
                state.settle(scope, available.y, flingPx)
                return available
            }
        }
    }

    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .onSizeChanged { state.measured(it.height.toFloat()) }
                // Placed (not drawn) lower, so touches only reach the part that's on screen.
                .offset { IntOffset(0, (state.height - state.shown).roundToInt().coerceAtLeast(0)) }
                // Frosted glass over the media, like the rest of the app's panels.
                .clip(PanelShape)
                .then(
                    if (haze != null) {
                        Modifier.hazeBlur(HazeInput.Sources(haze), HazeMaterials.thin(Color.Black), HazePerformanceMode.Balanced)
                    } else {
                        Modifier.background(PanelColor)
                    },
                )
                .nestedScroll(connection)
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
        ) {
            // Grab handle.
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .background(Color.White.copy(alpha = 0.3f), RoundedCornerShape(2.dp)),
            )
            if (media != null) MediaDetails(media)
        }
    }
}

private val headerFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy  •  h:mm a", Locale.US)

/** The properties of [media]: when it was taken, then the file's details. */
@Composable
internal fun MediaDetails(media: Media) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            Instant.ofEpochMilli(media.dateTaken).atZone(ZoneId.systemDefault()).format(headerFormatter),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
        )
        Text("Details", color = Color.White, style = MaterialTheme.typography.titleSmall)

        // Plain rows, like the rest: the file, its size and shape, where it is and when it changed.
        DetailRow(if (media.isVideo) Icons.Outlined.Videocam else Icons.Outlined.Image, "Name", media.name)
        if (media.width > 0 && media.height > 0) {
            val megapixels = if (media.isVideo) "" else "  ·  %.1f MP".format(media.width.toLong() * media.height / 1_000_000.0)
            DetailRow(Icons.Outlined.AspectRatio, "Resolution", "${media.width} × ${media.height}$megapixels")
        }
        DetailRow(Icons.Outlined.SdStorage, "Size", formatSize(media.size))
        DetailRow(Icons.Outlined.Folder, "Folder", media.relativePath.ifEmpty { media.bucketName })
        DetailRow(Icons.Outlined.CalendarToday, "Modified", formatDateTime(media.dateModified))
        if (media.isVideo) DetailRow(Icons.Outlined.Timer, "Duration", formatDuration(media.durationMs))
        DetailRow(Icons.Outlined.Description, "Type", media.mimeType)
    }
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = SecondaryText, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(16.dp))
        Column {
            Text(label, color = SecondaryText, style = MaterialTheme.typography.labelMedium)
            Text(value, color = Color.White, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Where media of [aspect] (width / height) is drawn when fitted, centred, in a [width] × [height] viewer. */
internal fun fittedRect(aspect: Float, width: Float, height: Float): Rect {
    val w: Float
    val h: Float
    if (aspect > width / height) {
        w = width
        h = width / aspect
    } else {
        h = height
        w = height * aspect
    }
    return Rect(Offset((width - w) / 2f, (height - h) / 2f), Size(max(w, 1f), max(h, 1f)))
}
