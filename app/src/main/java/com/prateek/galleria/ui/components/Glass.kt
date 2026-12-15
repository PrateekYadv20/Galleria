package com.prateek.galleria.ui.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials

/**
 * Frosted-glass background for a menu or dialog: the same blur as the top bar, so whatever is
 * behind shows through softly. Falls back to a translucent surface outside a [GlassScaffold].
 */
@Composable
fun Modifier.glassPanel(shape: Shape): Modifier {
    val haze = LocalGlassHaze.current
    val glass = HazeMaterials.thin(MaterialTheme.colorScheme.background)
    val outline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val base = this.clip(shape)
    val surface = if (haze != null) {
        base.hazeBlur(HazeInput.Sources(haze), glass, HazePerformanceMode.Balanced)
    } else {
        base.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
    }
    return surface.border(1.dp, outline, shape)
}

/** Text colour on glass panels: white in the dark theme, the normal text colour otherwise. */
@Composable
fun glassContentColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color.White else MaterialTheme.colorScheme.onSurface

/** One option in a [GlassMenu]; [icon] shows at its right end. */
data class GlassMenuItem(val label: String, val icon: ImageVector? = null, val onClick: () -> Unit)

/** Menu boxes: as wide as before, a little taller, with the search field's corners. */
private val MenuWidth = 238.dp
private val MenuItemHeight = 50.dp
private val MenuItemGap = 3.dp

/** The row of icon-only boxes at the bottom of a menu. */
private val MenuIconHeight = 46.dp
private val MenuItemShape = RoundedCornerShape(12.dp)

/** Each box starts this long after the one above it (and, closing, after the one below). */
private const val MENU_STAGGER_MS = 32
private const val MENU_OPEN_MS = 340
private const val MENU_CLOSE_MS = 210

/** Without High Performance Usage: the whole menu at once, quickly. */
private const val QUICK_OPEN_MS = 160
private const val QUICK_CLOSE_MS = 110

/** Opening and closing: decelerating, no slow start. */
private val MenuEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * The ⋮ menu, in the same place as before (under the button at the top right). Each option is
 * its own glass box; opening, the boxes fly out of the button one after another — small, faint
 * and blurred at first, sharpening as they settle into a column — and closing, they fly back into
 * it, the last one first. That's with "High Performance Usage"; without it, the same boxes come
 * and go together in one quick fade and zoom from the button — no staggering or blurring, so far
 * less work per frame. [cascade] off keeps the plain fade-and-zoom panel (fullscreen media).
 * Place it in [GlassScaffold]'s `overlay` slot.
 */
@Composable
fun BoxScope.GlassMenu(
    visible: Boolean,
    onDismiss: () -> Unit,
    items: List<GlassMenuItem>,
    /** Called once the menu has finished closing. */
    onHidden: () -> Unit = {},
    cascade: Boolean = true,
    /** Icon-only boxes in a row along the top (each item's label is read out, not shown). */
    iconRow: List<GlassMenuItem> = emptyList(),
) {
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = visible
    val hidden by rememberUpdatedState(onHidden)
    LaunchedEffect(visibility) {
        snapshotFlow { visibility.isIdle && !visibility.currentState }.collect { done -> if (done) hidden() }
    }
    BackHandler(enabled = visible, onBack = onDismiss)
    if (visible) {
        // Invisible catcher: tapping anywhere outside closes the menu.
        Box(
            Modifier
                .matchParentSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
    }
    val place = Modifier
        .align(Alignment.TopEnd)
        .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Top + WindowInsetsSides.End))
        .padding(top = 8.dp, end = 8.dp)
    if (!cascade) {
        PanelMenu(visibility, items, onDismiss, place)
        return
    }
    val choose = { item: GlassMenuItem ->
        onDismiss()
        item.onClick()
    }
    if (!LocalHighPerformance.current) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = fadeIn(tween(QUICK_OPEN_MS)) +
                scaleIn(tween(QUICK_OPEN_MS, easing = MenuEasing), initialScale = 0.92f, transformOrigin = TransformOrigin(1f, 0f)),
            exit = fadeOut(tween(QUICK_CLOSE_MS)) +
                scaleOut(tween(QUICK_CLOSE_MS), targetScale = 0.96f, transformOrigin = TransformOrigin(1f, 0f)),
            modifier = place,
        ) {
            MenuBoxes(items, iconRow, choose, Modifier) { _, _ -> Modifier }
        }
        return
    }
    // Shown while opening, open or closing; the last items are still flying back when idle-closed.
    if (visibility.isIdle && !visibility.currentState) return
    val transition = rememberTransition(visibility, label = "menu")
    // The icon row (at the top) flies out first, like one more option.
    val count = items.size + if (iconRow.isEmpty()) 0 else 1
    @Composable
    fun progressOf(i: Int): State<Float> = transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                tween(MENU_OPEN_MS, delayMillis = i * MENU_STAGGER_MS, easing = MenuEasing)
            } else {
                tween(MENU_CLOSE_MS, delayMillis = (count - 1 - i) * MENU_STAGGER_MS / 2, easing = MenuEasing)
            }
        },
        label = "menu-item",
    ) { open -> if (open) 1f else 0f }
    MenuBoxes(items, iconRow, choose, place) { i, top ->
        val progress by progressOf(i)
        Modifier.menuFly({ progress }, top = top)
    }
}

/**
 * The menu's boxes in their column: the icon row at the top (nearest the button), then the
 * options. [motion] moves box `index` (the icon row is 0 when there is one), [top] down the column.
 */
@Composable
private fun MenuBoxes(
    items: List<GlassMenuItem>,
    iconRow: List<GlassMenuItem>,
    choose: (GlassMenuItem) -> Unit,
    modifier: Modifier,
    motion: @Composable (index: Int, top: Dp) -> Modifier,
) {
    CompositionLocalProvider(LocalContentColor provides glassContentColor()) {
        Column(modifier.width(MenuWidth), verticalArrangement = Arrangement.spacedBy(MenuItemGap)) {
            val rowFirst = if (iconRow.isEmpty()) 0 else 1
            if (iconRow.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(MenuIconHeight)
                        .then(motion(0, 0.dp)),
                    horizontalArrangement = Arrangement.spacedBy(MenuItemGap),
                ) {
                    iconRow.forEach { item ->
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .glassPanel(MenuItemShape)
                                .clickable(onClickLabel = item.label) { choose(item) },
                            contentAlignment = Alignment.Center,
                        ) {
                            item.icon?.let { Icon(it, contentDescription = item.label, modifier = Modifier.size(20.dp)) }
                        }
                    }
                }
            }
            val firstItemTop = if (iconRow.isEmpty()) 0.dp else MenuIconHeight + MenuItemGap
            items.forEachIndexed { i, item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(MenuItemHeight)
                        .then(motion(i + rowFirst, firstItemTop + (MenuItemHeight + MenuItemGap) * i))
                        .glassPanel(MenuItemShape)
                        .clickable { choose(item) }
                        .padding(start = 16.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(item.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, modifier = Modifier.weight(1f))
                    if (item.icon != null) {
                        Icon(item.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

/**
 * A menu box on its way out of the ⋮ button (the column's top right corner) to its own place,
 * [top] down the column: small, faint and blurred at [progress] 0, itself at 1.
 */
private fun Modifier.menuFly(progress: () -> Float, top: Dp): Modifier = graphicsLayer {
    val p = progress()
    val fromX = size.width / 2f - 20.dp.toPx()
    val fromY = -(top.toPx() + size.height / 2f)
    translationX = fromX * (1f - p)
    translationY = fromY * (1f - p)
    val scale = 0.35f + 0.65f * p
    scaleX = scale
    scaleY = scale
    alpha = p.coerceIn(0f, 1f)
    val blur = (1f - p) * MenuBlur.toPx()
    renderEffect = if (blur > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) BlurEffect(blur, blur, TileMode.Decal) else null
}

/** How blurred a box is as it leaves the button. */
private val MenuBlur = 10.dp

/** The plain menu: one glass panel that fades and zooms from the button's corner. */
@Composable
private fun PanelMenu(visibility: MutableTransitionState<Boolean>, items: List<GlassMenuItem>, onDismiss: () -> Unit, modifier: Modifier) {
    AnimatedVisibility(
        visibleState = visibility,
        enter = fadeIn(tween(150)) + scaleIn(tween(180), initialScale = 0.85f, transformOrigin = TransformOrigin(1f, 0f)),
        exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.9f, transformOrigin = TransformOrigin(1f, 0f)),
        modifier = modifier,
    ) {
        // Sized like the reference menu: 238dp wide, 48dp rows, 16dp text inset, 8dp corners.
        val shape = RoundedCornerShape(8.dp)
        CompositionLocalProvider(LocalContentColor provides glassContentColor()) {
            Column(
                Modifier
                    .width(MenuWidth)
                    .glassPanel(shape),
            ) {
                items.forEach { item ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable {
                                onDismiss()
                                item.onClick()
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(item.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Centered dialog on frosted glass. Place it in [GlassScaffold]'s `overlay` slot. */
@Composable
fun BoxScope.GlassDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String,
    /** Optional button at the right end of the title (e.g. a ✓ that applies the changes). */
    titleAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    AnimatedVisibility(visible = visible, enter = fadeIn(tween(150)), exit = fadeOut(tween(150)), modifier = Modifier.matchParentSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.25f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + scaleIn(tween(200), initialScale = 0.9f),
        exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.95f),
        modifier = Modifier
            .align(Alignment.Center)
            .padding(24.dp),
    ) {
        val shape = RoundedCornerShape(28.dp)
        CompositionLocalProvider(LocalContentColor provides glassContentColor()) {
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .glassPanel(shape)
                    // Swallow taps so they don't reach the dismiss scrim.
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 20.dp),
            ) {
                if (titleAction == null) {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                } else {
                    Row(Modifier.padding(start = 24.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            title,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 8.dp),
                        )
                        titleAction()
                    }
                }
                content()
            }
        }
    }
}

/** A radio row for [GlassDialog] option lists. */
@Composable
fun RadioOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(8.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** A tick-box row for [GlassDialog] lists where several options can be on at once. */
@Composable
fun CheckOption(label: String, checked: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, onValueChange = { onClick() }, role = Role.Checkbox)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .alpha(if (enabled) 1f else 0.38f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled, modifier = Modifier.padding(8.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Cancel / OK style buttons along the bottom right of a [GlassDialog]. */
@Composable
fun DialogButtons(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        content = content,
    )
}

/** Small section title inside a [GlassDialog]. */
@Composable
fun DialogSectionTitle(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp),
    )
}

data class GlassDropdownOption(
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val onClick: () -> Unit,
)

/**
 * Drop-down under a top bar title (the reference's feed switcher): frosted glass, icon + label
 * rows, a check on the current one. Place it in [GlassScaffold]'s `overlay` slot.
 */
@Composable
fun BoxScope.GlassDropdown(
    visible: Boolean,
    onDismiss: () -> Unit,
    options: List<GlassDropdownOption>,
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
        enter = fadeIn(tween(140)) + scaleIn(tween(200), initialScale = 0.88f, transformOrigin = TransformOrigin(0.15f, 0f)),
        exit = fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.94f, transformOrigin = TransformOrigin(0.15f, 0f)),
        modifier = Modifier
            .align(Alignment.TopStart)
            .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Top + WindowInsetsSides.Start))
            .padding(start = 10.dp, top = GlassTopBarHeight - 14.dp),
    ) {
        val shape = RoundedCornerShape(12.dp)
        CompositionLocalProvider(LocalContentColor provides glassContentColor()) {
            Column(
                Modifier
                    .width(184.dp)
                    .glassPanel(shape)
                    .padding(vertical = 2.dp),
            ) {
                options.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .selectable(selected = option.selected, role = Role.RadioButton) {
                                onDismiss()
                                option.onClick()
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(option.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(
                            option.label,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp),
                        )
                        if (option.selected) {
                            Icon(Icons.Filled.Check, contentDescription = "Current", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
