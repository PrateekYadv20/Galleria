package com.prateek.galleria.ui.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.prateek.galleria.ui.theme.onStrongAccent
import com.prateek.galleria.ui.theme.strongAccent

/** One tile of a [GridMenu]: an icon box with its name under it. [highlight] fills it with the accent. */
data class GridMenuTile(
    val label: String,
    val icon: ImageVector,
    val highlight: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * The main pages' ⋮ menu: a glass panel of icon tiles, four to a row, just under the ⋮ button,
 * which stays in sight (turned into a ×, see [MenuDotsIcon]). Opening, the panel starts as a
 * small blurred box at the button, squeezes out and springs open while its blur clears, then the
 * tiles sharpen in one after another; closing plays it back into the button. That's with "High
 * Performance Usage"; without it, a quick fade and zoom with no blurring. Place it in
 * [GlassScaffold]'s `overlay` slot.
 */
@Composable
fun BoxScope.GridMenu(
    visible: Boolean,
    onDismiss: () -> Unit,
    tiles: List<GridMenuTile>,
) {
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = visible
    BackHandler(enabled = visible, onBack = onDismiss)
    if (visible) {
        // Invisible catcher: tapping anywhere outside closes the menu.
        Box(
            Modifier
                .matchParentSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
    }
    if (visibility.isIdle && !visibility.currentState) return
    val rich = LocalHighPerformance.current
    val transition = rememberTransition(visibility, label = "grid-menu")
    val panel by transition.animateFloat(
        transitionSpec = {
            when {
                !rich -> tween(if (targetState) 170 else 120, easing = GridEasing)
                targetState -> spring(dampingRatio = 0.72f, stiffness = 420f)
                else -> tween(GRID_CLOSE_MS, easing = CloseEasing)
            }
        },
        label = "grid-panel",
    ) { open -> if (open) 1f else 0f }
    val choose = { tile: GridMenuTile ->
        onDismiss()
        tile.onClick()
    }
    CompositionLocalProvider(LocalContentColor provides glassContentColor()) {
        Column(
            Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Top + WindowInsetsSides.End))
                .padding(top = GlassTopBarHeight - 6.dp, end = 10.dp)
                .width(GridMenuWidth)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.92f, 0f)
                    if (rich) morph(panel) else fadeZoom(panel)
                }
                .glassPanel(GridPanelShape)
                // Swallow taps between the tiles so they don't close the menu.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(horizontal = 6.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            tiles.chunked(COLUMNS).forEachIndexed { row, rowTiles ->
                Row(Modifier.width(GridMenuWidth - 12.dp)) {
                    rowTiles.forEachIndexed { column, tile ->
                        val index = row * COLUMNS + column
                        val appear by transition.animateFloat(
                            transitionSpec = {
                                if (targetState && rich) {
                                    tween(380, delayMillis = TILE_DELAY_MS + index * TILE_STAGGER_MS, easing = TileEasing)
                                } else {
                                    tween(0)
                                }
                            },
                            label = "grid-tile",
                        ) { open -> if (open) 1f else 0f }
                        GridTile(
                            tile = tile,
                            onClick = { choose(tile) },
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer {
                                    // Closing, the panel takes the tiles with it; they don't fade on their own.
                                    if (rich && visibility.targetState) tileIn(appear)
                                },
                        )
                    }
                    repeat(COLUMNS - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun GridTile(tile: GridMenuTile, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.88f else 1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium), label = "tile-press")
    val content = LocalContentColor.current
    val accent = MaterialTheme.colorScheme.strongAccent
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(TileSize)
                .graphicsLayer {
                    scaleX = press
                    scaleY = press
                }
                .clip(TileShape)
                .background(if (tile.highlight) accent else content.copy(alpha = if (pressed) 0.16f else 0.09f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                tile.icon,
                contentDescription = null,
                tint = if (tile.highlight) MaterialTheme.colorScheme.onStrongAccent else content,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            tile.label,
            fontSize = 11.5.sp,
            fontWeight = if (tile.highlight) FontWeight.Bold else FontWeight.Medium,
            color = if (tile.highlight) content else content.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The panel at [p] (0 closed, 1 open, a little over 1 while the spring overshoots): a small,
 * faint, blurred box at the button that squeezes out to a taller box, then grows to its full
 * size as the blur clears.
 */
private fun GraphicsLayerScope.morph(p: Float) {
    val squeeze = (p / SQUEEZE_AT).coerceIn(0f, 1f)
    val grow = ((p - SQUEEZE_AT) / (1f - SQUEEZE_AT)).coerceAtLeast(0f)
    scaleX = if (p < SQUEEZE_AT) lerp(0.24f, 0.42f, squeeze) else lerp(0.42f, 1f, grow)
    scaleY = if (p < SQUEEZE_AT) lerp(0.28f, 0.54f, squeeze) else lerp(0.54f, 1f, grow)
    alpha = squeeze
    val blur = if (p < SQUEEZE_AT) lerp(PanelBlur.toPx(), PanelBlur.toPx() * 0.7f, squeeze) else PanelBlur.toPx() * 0.7f * (1f - grow).coerceAtLeast(0f)
    renderEffect = blurOf(blur)
}

/** Without High Performance Usage: a quick fade and zoom from the button's corner. */
private fun GraphicsLayerScope.fadeZoom(p: Float) {
    val scale = lerp(0.9f, 1f, p)
    scaleX = scale
    scaleY = scale
    alpha = p
}

/** A tile at [p]: small, faint and blurred at 0, itself at 1 (a little bigger while it overshoots). */
private fun GraphicsLayerScope.tileIn(p: Float) {
    val scale = lerp(0.55f, 1f, p)
    scaleX = scale
    scaleY = scale
    alpha = p.coerceIn(0f, 1f)
    renderEffect = blurOf((1f - p).coerceAtLeast(0f) * TileBlur.toPx())
}

private fun blurOf(radius: Float) =
    if (radius > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) BlurEffect(radius, radius, TileMode.Decal) else null

/**
 * The ⋮ button's three dots, which turn into a × while [open]: the outer two stretch into the
 * cross's bars as they meet in the middle, the middle one shrinks away, and the whole icon spins
 * a quarter turn.
 */
@Composable
fun MenuDotsIcon(open: Boolean, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) {
    val m by animateFloatAsState(
        if (open) 1f else 0f,
        spring(dampingRatio = 0.62f, stiffness = 380f),
        label = "menu-dots",
    )
    Canvas(modifier.size(24.dp)) {
        val c = center
        val dot = 4.dp.toPx()
        val gap = 6.5.dp.toPx()
        val bar = 18.dp.toPx()
        val thick = 2.4.dp.toPx()
        val t = m.coerceIn(0f, 1.15f)
        rotate(90f * t, c) {
            listOf(-1f, 1f).forEach { side ->
                val length = lerp(dot, bar, t)
                val width = lerp(dot, thick, t.coerceAtMost(1f))
                val y = c.y + side * gap * (1f - t.coerceAtMost(1f))
                rotate(side * -45f * t, Offset(c.x, y)) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(c.x - length / 2f, y - width / 2f),
                        size = Size(length, width),
                        cornerRadius = CornerRadius(width / 2f),
                    )
                }
            }
            val middle = (1f - t).coerceIn(0f, 1f)
            if (middle > 0f) drawCircle(color, radius = dot / 2f * middle, center = c, alpha = middle)
        }
    }
}

/**
 * The ⋮ button of a page whose menu is a [GridMenu]: it stays in sight while the menu is open,
 * turned into a × on an accent-filled circle, and closes the menu again.
 */
@Composable
fun MenuDotsButton(open: Boolean, onClick: () -> Unit) {
    val fill by animateFloatAsState(if (open) 1f else 0f, tween(220), label = "menu-button")
    val accent = MaterialTheme.colorScheme.strongAccent
    val content = LocalContentColor.current
    val iconColor = lerpColor(content, MaterialTheme.colorScheme.onStrongAccent, fill)
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = if (open) "Close menu" else "More options", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .graphicsLayer {
                    alpha = fill
                    scaleX = lerp(0.6f, 1f, fill)
                    scaleY = lerp(0.6f, 1f, fill)
                }
                .clip(CircleShape)
                .background(accent),
        )
        MenuDotsIcon(open, color = iconColor)
    }
}

private const val COLUMNS = 4
private const val SQUEEZE_AT = 0.28f
private const val GRID_CLOSE_MS = 300
private const val TILE_DELAY_MS = 110
private const val TILE_STAGGER_MS = 30
private val GridMenuWidth: Dp = 312.dp
private val TileSize = 54.dp
private val TileShape = RoundedCornerShape(17.dp)
private val GridPanelShape = RoundedCornerShape(26.dp)
private val PanelBlur = 14.dp
private val TileBlur = 6.dp
private val GridEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val CloseEasing = CubicBezierEasing(0.45f, 0f, 0.6f, 1f)

/** Tiles land with a small overshoot. */
private val TileEasing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1.25f)
