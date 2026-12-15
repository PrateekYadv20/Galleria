package com.prateek.galleria.ui.player

import android.app.Activity
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/** Which of the player's two side sliders. */
internal enum class Level { BRIGHTNESS, VOLUME }

/**
 * The player's brightness and volume. Brightness is the player screen's own (the phone's setting
 * isn't changed: it comes back on leaving the player), starting from the phone's level; volume
 * is the phone's media volume itself, the same as its volume buttons change.
 */
@Stable
internal class PlayerLevels(private val activity: Activity?, private val audio: AudioManager?) {
    /** 0..1. */
    var brightness by mutableFloatStateOf(startBrightness())
        private set

    private var brightnessSet = false

    val maxVolume: Int = (audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0).coerceAtLeast(1)

    /** The phone's media volume, in its own steps (0..[maxVolume]). */
    var volume by mutableIntStateOf(audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0)
        private set

    val volumeLevel: Float get() = volume / maxVolume.toFloat()

    fun applyBrightness(value: Float) {
        val level = value.coerceIn(MIN_BRIGHTNESS, 1f)
        brightness = level
        val window = activity?.window ?: return
        window.attributes = window.attributes.apply { screenBrightness = level }
        brightnessSet = true
    }

    /** Back to the phone's own brightness (leaving the player). */
    fun restoreBrightness() {
        if (!brightnessSet) return
        val window = activity?.window ?: return
        window.attributes = window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
        brightnessSet = false
    }

    fun applyVolume(steps: Int) {
        val manager = audio ?: return
        val target = steps.coerceIn(0, maxVolume)
        if (target != manager.getStreamVolume(AudioManager.STREAM_MUSIC)) {
            // No flag: the phone's own volume panel stays away (the slider shows it instead).
            runCatching { manager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
        }
        volume = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
    }

    /**
     * The Louder / Quieter buttons: one step of the phone's own, as its volume keys take (the
     * loudness really changes). On a phone with very fine steps, where one is barely heard, a
     * press moves at least a fifteenth of the range.
     */
    fun stepVolume(up: Boolean) {
        val manager = audio ?: return
        val before = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
        runCatching {
            manager.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0)
        }
        val moved = abs(manager.getStreamVolume(AudioManager.STREAM_MUSIC) - before)
        val least = (maxVolume / AUDIBLE_STEPS).coerceAtLeast(1)
        if (moved < least) applyVolume(before + if (up) least else -least) else refreshVolume()
    }

    /** Picks up changes from the phone's volume buttons. */
    fun refreshVolume() {
        audio?.let { volume = it.getStreamVolume(AudioManager.STREAM_MUSIC) }
    }

    private fun startBrightness(): Float {
        val own = activity?.window?.attributes?.screenBrightness ?: -1f
        if (own >= 0f) return own
        val system = activity?.contentResolver?.let { runCatching { Settings.System.getInt(it, Settings.System.SCREEN_BRIGHTNESS) }.getOrNull() }
        return ((system ?: 128) / 255f).coerceIn(MIN_BRIGHTNESS, 1f)
    }

    companion object {
        /** The dimmest the slider goes (fully 0 can turn some screens black). */
        const val MIN_BRIGHTNESS = 0.01f

        /** One tap on a brightness button. */
        const val BRIGHTNESS_STEP = 0.1f

        /** At least this few button presses go from silent to full volume. */
        private const val AUDIBLE_STEPS = 15
    }
}

/**
 * A slider at the side of the player: a thin upright track, filled from the bottom to [level]
 * (0..1), with a button above it that turns it up and one below that turns it down. Sliding a
 * finger up or down on it (or just beside it) moves the level from where it is, the track's
 * height covering the whole range; nowhere else on the screen does. While [active] (being
 * changed) it thickens and shows [valueText] beside it, on the side towards the middle of the
 * screen ([textAfter]: to its right). [onPlaced] gets the area that takes the slide, in the
 * window, so the same spot still works while the slider is hidden.
 */
@Composable
internal fun SideSlider(
    level: Float,
    upIcon: ImageVector,
    upLabel: String,
    downIcon: ImageVector,
    downLabel: String,
    active: Boolean,
    valueText: String,
    textAfter: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onSlideStart: () -> Unit,
    /** How far the finger moved since the last call, as a share of the range (up is positive). */
    onSlide: (Float) -> Unit,
    onSlideEnd: () -> Unit,
    onPlaced: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    /** The track's height: shorter sideways, to stay clear of the top and bottom controls. */
    trackHeight: Dp = 140.dp,
) {
    val thickness by animateDpAsState(if (active) 5.dp else 3.dp, tween(160), label = "slider-thickness")
    val textAlpha by animateFloatAsState(if (active) 1f else 0f, tween(160), label = "slider-text")
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        val text: @Composable () -> Unit = {
            Text(
                valueText,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .graphicsLayer { alpha = textAlpha }
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        if (!textAfter) text()
        val trackPx = with(LocalDensity.current) { trackHeight.toPx() }
        Column(
            Modifier
                .onGloballyPositioned { onPlaced(it.boundsInWindow()) }
                .pointerInput(trackPx) {
                    detectVerticalDragGestures(
                        onDragStart = { onSlideStart() },
                        onDragEnd = onSlideEnd,
                        onDragCancel = onSlideEnd,
                    ) { change, dy ->
                        change.consume()
                        onSlide(-dy / trackPx)
                    }
                }
                // The little room beside the bar that takes a slide too.
                .padding(horizontal = SlideMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconButton(onClick = onUp, modifier = Modifier.size(44.dp)) {
                Icon(upIcon, contentDescription = upLabel, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Box(
                Modifier
                    .width(24.dp)
                    .height(trackHeight),
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val x = size.width / 2f
                    val width = thickness.toPx()
                    val top = width / 2f
                    val bottom = size.height - width / 2f
                    drawLine(Color.White.copy(alpha = 0.32f), Offset(x, top), Offset(x, bottom), width, StrokeCap.Round)
                    val filledTop = bottom - (bottom - top) * level.coerceIn(0f, 1f)
                    drawLine(Color.White, Offset(x, filledTop), Offset(x, bottom), width, StrokeCap.Round)
                }
            }
            IconButton(onClick = onDown, modifier = Modifier.size(44.dp)) {
                Icon(downIcon, contentDescription = downLabel, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        if (textAfter) text()
    }
}

/** Room on either side of a slider's bar that takes a slide too. */
private val SlideMargin = 10.dp

/**
 * Slide up or down where a hidden slider sits, to change it (and bring it back): only a touch
 * that [accepts] where it came down, starting out up or down (within about 35° of upright), with
 * one finger (two are a pinch). [onStart] gets where it came down; [onSlide] the movement since
 * the last event (up is negative).
 */
internal suspend fun PointerInputScope.detectUpDownSlide(
    accepts: (Offset) -> Boolean,
    onStart: (Offset) -> Unit,
    onSlide: (dy: Float) -> Unit,
    onEnd: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    if (down.isConsumed || !accepts(down.position)) return@awaitEachGesture
    var moved = Offset.Zero
    var start: PointerInputChange? = null
    while (true) {
        val event = awaitPointerEvent()
        if (event.changes.count { it.pressed } > 1) return@awaitEachGesture
        val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
        if (!change.pressed || change.isConsumed) return@awaitEachGesture
        moved += change.positionChange()
        if (moved.getDistance() > viewConfiguration.touchSlop) {
            if (abs(moved.y) > abs(moved.x) * UPRIGHT_RATIO) start = change
            break
        }
    }
    val first = start ?: return@awaitEachGesture
    first.consume()
    onStart(down.position)
    try {
        verticalDrag(first.id) { change ->
            val dy = change.positionChange().y
            change.consume()
            onSlide(dy)
        }
    } finally {
        onEnd()
    }
}

/** How much more up-and-down than sideways a slide has to start. */
private const val UPRIGHT_RATIO = 1.4f

/**
 * Two fingers spread or pinched, YouTube-style: [onPinch] gets how far apart they are now against
 * when the second came down (1 = the same), as they move; [onPinchEnd] once they lift. Seen
 * before the other gestures, which a two-finger touch then never reaches (no tap, seek or slide).
 */
internal suspend fun PointerInputScope.detectTwoFingerPinch(
    onPinchStart: () -> Unit,
    onPinch: (ratio: Float) -> Unit,
    onPinchEnd: () -> Unit,
) = awaitEachGesture {
    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    var startSpan = 0f
    var pinching = false
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val pressed = event.changes.filter { it.pressed }
        if (pressed.isEmpty()) break
        if (pressed.size >= 2) {
            val span = (pressed[0].position - pressed[1].position).getDistance()
            if (!pinching) {
                pinching = true
                startSpan = span
                onPinchStart()
            } else if (startSpan > 0f) {
                onPinch(span / startSpan)
            }
        }
        // From the second finger on, the whole touch is the pinch's (the finger left after the
        // other lifts doesn't start a seek or a slide).
        if (pinching) event.changes.forEach { it.consume() }
    }
    if (pinching) onPinchEnd()
}

/** Turns a 0..1 [level] into "60%". */
internal fun percent(level: Float): String = "${(level.coerceIn(0f, 1f) * 100).roundToInt()}%"
