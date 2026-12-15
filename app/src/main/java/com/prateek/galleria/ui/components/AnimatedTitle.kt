package com.prateek.galleria.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlin.math.exp

/** How much each letter's entrance overlaps the next one's (the higher, the smoother the run). */
private const val LETTER_OVERLAP = 0.7f

/** Letters come in from this far below their place… */
private val RiseDistance = 10.dp

/** …and lift this high as the wave passes over them. */
private val WaveLift = 5.dp

/** Width of the wave's crest, as a share of the word. */
private const val WAVE_WIDTH = 0.16f

/** Letters under the wave's crest dim this much. */
private const val WAVE_DIM = 0.35f

/**
 * The top bar title in the app's own font (Inter), animated letter by letter:
 * - [reveal] 0 → 1: the letters rise into place and fade in one after another, overlapping, so the
 *   word comes in as one smooth run (used when the app opens);
 * - [waveAmount] above 0: a soft wave runs along the word — each letter lifts and dims a little as
 *   the crest, at [wavePhase] (0 → 1 is one pass), goes over it (used while pulling to refresh
 *   and while refreshing).
 * At rest (fully revealed, no wave) it is exactly plain [Text], laid out the same, so nothing
 * shifts when the animation starts or stops. Everything happens while drawing: no recomposition.
 */
@Composable
fun AnimatedTitle(
    text: String,
    style: TextStyle,
    reveal: () -> Float,
    waveAmount: () -> Float,
    wavePhase: () -> Float,
    modifier: Modifier = Modifier,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text,
        style = style,
        maxLines = 1,
        softWrap = false,
        onTextLayout = { layout = it },
        modifier = modifier.drawWithContent {
            val t = reveal().coerceIn(0f, 1f)
            val amount = waveAmount().coerceIn(0f, 1f)
            // Only this text's own layout (right after the text changes it is still the old one's).
            val current = layout?.takeIf { it.layoutInput.text.text == text }
            if ((t >= 1f && amount <= 0.001f) || current == null || text.isEmpty()) {
                drawContent()
                return@drawWithContent
            }
            val n = text.length
            val turn = 1f / (n - (n - 1) * LETTER_OVERLAP)
            val step = turn * (1f - LETTER_OVERLAP)
            val phase = wavePhase()
            val rise = RiseDistance.toPx()
            val lift = WaveLift.toPx()
            val edge = 6.dp.toPx()
            for (i in 0 until n) {
                if (text[i].isWhitespace()) continue
                // This letter's slice of the word (its advance), a little wider at the ends.
                val left = if (i == 0) -edge else current.getBoundingBox(i).left
                val right = if (i == n - 1) size.width + edge else current.getBoundingBox(i + 1).left
                val u = FastOutSlowInEasing.transform(((t - i * step) / turn).coerceIn(0f, 1f))
                if (u <= 0f) continue
                val crest = amount * crest(phase, (i + 0.5f) / n)
                val alpha = u * (1f - WAVE_DIM * crest)
                val dy = (1f - u) * rise - crest * lift
                val grow = 0.92f + 0.08f * u
                clipRect(left, -size.height, right, size.height * 2f) {
                    translate(top = dy) {
                        scale(grow, pivot = Offset((left + right) / 2f, size.height)) {
                            if (alpha >= 0.999f) {
                                this@drawWithContent.drawContent()
                            } else {
                                drawIntoCanvas { canvas ->
                                    val layer = canvas.nativeCanvas.saveLayerAlpha(left - edge, -size.height, right + edge, size.height * 2f, (alpha * 255).toInt())
                                    this@drawWithContent.drawContent()
                                    canvas.nativeCanvas.restoreToCount(layer)
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

/**
 * How much of the wave's crest is over the letter at [position] (0 left end … 1 right end) at
 * [phase] of a pass: 1 right under the crest. Each pass the crest comes in from beyond the left
 * end and leaves past the right one, so a new pass starts with the word at rest.
 */
private fun crest(phase: Float, position: Float): Float {
    val at = (phase % 1f) * (1f + 4f * WAVE_WIDTH) - 2f * WAVE_WIDTH
    val d = (at - position) / WAVE_WIDTH
    return exp(-d * d)
}
