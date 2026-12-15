package com.prateek.galleria.ui.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.key
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prateek.galleria.ui.components.rememberBounceOverscroll
import com.prateek.galleria.ui.components.systemBarsAndCutout
import com.prateek.galleria.ui.theme.LocalMonochrome
import com.prateek.galleria.ui.theme.onStrongAccent
import com.prateek.galleria.ui.theme.strongAccent
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable

// Measured from the reference recording (main page) and screenshots (option pages).
/** Gap between the screen edge and the cards. */
internal val CardMargin = 16.dp

/** The title, search field and section labels sit a little further in than the cards. */
internal val TextInset = 6.dp

private val MainCardShape = RoundedCornerShape(16.dp)
private val OptionCardShape = RoundedCornerShape(16.dp)

/**
 * A Settings page: big title, then its sections ([content], written like a lazy list's items),
 * scrolling under a frosted back button. The pages are short, so every section is laid out once
 * when the page opens and scrolling only moves what's already there: a flick glides all the way,
 * as smoothly as the photo grids, with nothing built mid-scroll.
 */
@Composable
fun SettingsFrame(
    title: String,
    onBack: () -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val scrollState = rememberScrollState()
    val insets = WindowInsets.systemBarsAndCutout()
    val bars = insets.asPaddingValues()
    val topInset = bars.calculateTopPadding()
    // While the keyboard is up the page ends above it, so every row can still be scrolled to.
    val bottomInset = insets.union(WindowInsets.ime).asPaddingValues().calculateBottomPadding()
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress) keyboard?.hide()
    }
    val overscroll = rememberBounceOverscroll()
    val scrollbarColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    // The back button is frosted glass over the page, like the app's other bars and buttons.
    val haze = rememberHazeState()
    val sections = SettingsSections().apply(content)
    val background = MaterialTheme.colorScheme.background

    Box(
        Modifier
            .fillMaxSize()
            .background(background),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .hazeSource(haze)
                .scrollIndicator(scrollState, scrollbarColor, topInset + 8.dp)
                .verticalScroll(scrollState, overscrollEffect = overscroll)
                .padding(start = CardMargin, end = CardMargin, top = topInset + 76.dp, bottom = bottomInset + 32.dp),
        ) {
            LargeTitle(title)
            sections.items.forEachIndexed { index, (itemKey, section) ->
                key(itemKey ?: index) { PlainItemScope.section() }
            }
        }
        // The page fades out under the status bar: a wash of the background colour over it
        // (the same look as fading the page itself, without drawing it twice every frame).
        Box(
            Modifier
                .fillMaxWidth()
                .height(topInset + 44.dp)
                .drawBehind {
                    val end = size.height
                    if (end <= 0f) return@drawBehind
                    val bar = (topInset.toPx() / end).coerceIn(0f, 0.95f)
                    drawRect(
                        Brush.verticalGradient(
                            0f to background,
                            bar * 0.6f to background.copy(alpha = 0.95f),
                            bar to background.copy(alpha = 0.7f),
                            (bar + 1f) / 2f to background.copy(alpha = 0.25f),
                            1f to background.copy(alpha = 0f),
                        ),
                    )
                },
        )
        BackCircle(
            onBack,
            haze,
            Modifier
                .windowInsetsPadding(insets.only(WindowInsetsSides.Top + WindowInsetsSides.Start))
                .padding(start = 14.dp, top = 8.dp),
        )
        overlay()
    }
}

/** A Settings page's sections in order, written as a lazy list's items (`item(key) { … }`). */
private class SettingsSections : LazyListScope {
    val items = ArrayList<Pair<Any?, @Composable LazyItemScope.() -> Unit>>()

    override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
        items += key to content
    }

    override fun items(
        count: Int,
        key: ((index: Int) -> Any)?,
        contentType: (index: Int) -> Any?,
        itemContent: @Composable LazyItemScope.(index: Int) -> Unit,
    ) {
        repeat(count) { i -> items += key?.invoke(i) to { itemContent(i) } }
    }
}

/** What a section sees as its "item scope" when laid out in a plain column. */
private object PlainItemScope : LazyItemScope {
    override fun Modifier.fillParentMaxSize(fraction: Float): Modifier = fillMaxWidth(fraction)
    override fun Modifier.fillParentMaxWidth(fraction: Float): Modifier = fillMaxWidth(fraction)
    override fun Modifier.fillParentMaxHeight(fraction: Float): Modifier = this
}

/** A thin indicator on the right that shows while the page moves, then fades away. */
@Composable
private fun Modifier.scrollIndicator(state: ScrollState, color: Color, top: Dp): Modifier {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(state.isScrollInProgress) {
        if (state.isScrollInProgress) visible = true else {
            delay(900)
            visible = false
        }
    }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(if (visible) 120 else 400), label = "scrollbar")
    return drawWithContent {
        drawContent()
        val max = state.maxValue
        if (alpha <= 0f || max <= 0 || max == Int.MAX_VALUE) return@drawWithContent
        val viewport = size.height
        val fraction = (viewport / (viewport + max)).coerceIn(0.08f, 1f)
        val progress = (state.value.toFloat() / max).coerceIn(0f, 1f)
        val width = 3.dp.toPx()
        val start = top.toPx()
        val track = size.height - start - 24.dp.toPx()
        val thumb = track * fraction
        drawRoundRect(
            color = color.copy(alpha = color.alpha * alpha),
            topLeft = Offset(size.width - width - 3.dp.toPx(), start + (track - thumb) * progress),
            size = Size(width, thumb),
            cornerRadius = CornerRadius(width / 2f),
        )
    }
}

@Composable
private fun BackCircle(onBack: () -> Unit, haze: HazeState, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "back")
    Box(
        modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .hazeBlur(HazeInput.Sources(haze), HazeMaterials.thin(MaterialTheme.colorScheme.background))
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onBack),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.AutoMirrored.Filled.ArrowBackIos,
            contentDescription = "Back",
            tint = MaterialTheme.colorScheme.onSurface,
            // The iOS-style chevron sits visually left of centre; nudge it back.
            modifier = Modifier
                .offset(x = 3.dp)
                .size(20.dp),
        )
    }
}

@Composable
private fun LargeTitle(title: String) {
    Text(
        title,
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = TextInset, end = TextInset, bottom = 6.dp),
    )
}

@Composable
fun SettingsSearchField(query: String, onQueryChange: (String) -> Unit) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val hint = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .padding(start = TextInset, end = TextInset, top = 6.dp)
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = hint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text("Search settings", color = hint, fontSize = 16.sp, maxLines = 1)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Clear", tint = hint, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** Small grey caps label above a card on the main page ("AUDIO QUALITY" in the reference). */
@Composable
fun MainSectionLabel(text: String) = SectionLabel(text, first = false)

/**
 * Grey caps label above a card, lined up with the card's edge, as in the reference: about 24dp
 * under the card above it and 7dp over its own card. [first] sits right under the page title.
 */
@Composable
private fun SectionLabel(text: String, first: Boolean) {
    Text(
        text.uppercase(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.3.sp,
        modifier = Modifier.padding(start = SectionLabelInset, top = if (first) 0.dp else 24.dp, bottom = 7.dp),
    )
}

/** Section labels start just inside the card's rounded corner. */
private val SectionLabelInset = 4.dp

/** A rounded group of rows on the main page. */
@Composable
fun MainCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(MainCardShape)
            .background(MaterialTheme.colorScheme.surfaceContainer),
        content = content,
    )
}

/** Where a row's icon starts inside its card (and where content under a row lines up). */
private val RowInset = 16.dp

/** Rows' icons; every row has one, so the titles all start at [RowTextStart]. */
private val RowIconSize = 24.dp

/** Where rows' text, and the hairlines between rows, start inside the card. */
private val RowTextStart = RowInset + RowIconSize + 12.dp

/** Main page rows line up with the option pages' rows. */
private val NavTextStart = RowTextStart

/** Main-page row: icon, title (and a grey line under it), chevron. Opens an options page. */
@Composable
fun NavRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    divider: Boolean,
) {
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onClick)
                .padding(start = RowInset, end = 12.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(RowIconSize))
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = NavTextStart - RowInset - RowIconSize, end = 8.dp),
            ) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, lineHeight = 20.sp)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
        if (divider) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = NavTextStart),
            )
        }
    }
}

/** Small centred line at the bottom of the main page. */
@Composable
fun SettingsFooter(text: String, byline: String? = null) {
    // One column: a lazy list item would lay its children over each other.
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
        // The maker's name, small and lighter just under it.
        if (byline != null) {
            Text(
                byline,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

// ---- Option pages (reference: the "Appearance" screenshot) ----

/** Grey caps label above an option card. [first] sits close under the page title. */
@Composable
fun OptionSectionHeader(text: String, first: Boolean = false) = SectionLabel(text, first)

/** A rounded group of option rows; put an [OptionDivider] between rows. */
@Composable
fun OptionCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(OptionCardShape)
            .background(MaterialTheme.colorScheme.surfaceContainer),
        content = content,
    )
}

/** Hairline between option rows: from where the text starts to the card's edge, like the reference. */
@Composable
fun OptionDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
        modifier = Modifier.padding(start = RowTextStart),
    )
}

/**
 * One option row as in the reference: an icon, the title with an optional grey line under it,
 * whatever belongs on the right ([trailing]), and optionally something full width below
 * ([below], e.g. a segmented choice).
 */
@Composable
private fun OptionRowLayout(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    modifier: Modifier,
    enabled: Boolean = true,
    below: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(start = RowInset, end = RowInset, top = 14.dp, bottom = 14.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f },
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(RowIconSize))
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = RowTextStart - RowInset - RowIconSize, end = 12.dp),
            ) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, lineHeight = 20.sp)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            trailing?.invoke(this)
        }
        if (below != null) {
            Spacer(Modifier.height(14.dp))
            below()
        }
    }
}

/**
 * A value stepped down and up with boxy − and + buttons on the right ("Item Size"): [value] of
 * [range], shown between them as [label].
 */
@Composable
fun StepperRow(icon: ImageVector, title: String, subtitle: String?, value: Int, range: IntRange, label: String, onChange: (Int) -> Unit) {
    val theme = MaterialTheme.colorScheme
    OptionRowLayout(icon = icon, title = title, subtitle = subtitle, modifier = Modifier) {
        @Composable
        fun StepButton(text: String, enabled: Boolean, description: String, onClick: () -> Unit) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(theme.onSurface.copy(alpha = if (enabled) 0.1f else 0.04f))
                    .clickable(enabled = enabled, onClickLabel = description, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Text(text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = theme.onSurface.copy(alpha = if (enabled) 1f else 0.35f))
            }
        }
        StepButton("−", value > range.first, "Smaller") { onChange(value - 1) }
        Text(
            label,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = theme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(30.dp),
        )
        StepButton("+", value < range.last, "Bigger") { onChange(value + 1) }
    }
}

/**
 * A permission: icon, title and grey line, and a switch showing whether it's on. Off, a tap asks
 * for it ([onRequest]); on, the switch stays on and the row can't be tapped — Galleria doesn't
 * hand a permission back from here.
 */
@Composable
fun PermissionRow(icon: ImageVector, title: String, subtitle: String, granted: Boolean, onRequest: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    OptionRowLayout(
        icon = icon,
        title = title,
        subtitle = subtitle,
        modifier = Modifier.toggleable(
            value = granted,
            enabled = !granted,
            role = Role.Switch,
            interactionSource = interaction,
            indication = ripple(),
            onValueChange = { onRequest() },
        ),
    ) {
        GalleriaSwitch(granted, pressed = pressed)
    }
}

/** Icon, label (and grey line), switch on the right; the whole row toggles. */
@Composable
fun SwitchRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    subtitle: String? = null,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    OptionRowLayout(
        icon = icon,
        title = label,
        subtitle = subtitle,
        enabled = enabled,
        modifier = Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            interactionSource = interaction,
            indication = ripple(),
            onValueChange = onChange,
        ),
    ) {
        GalleriaSwitch(checked, pressed = pressed)
    }
}

/** Icon, label (and grey line), then the current value in grey and a chevron on the right ("Default ›"). */
@Composable
fun ValueRow(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    OptionRowLayout(
        icon = icon,
        title = label,
        subtitle = subtitle,
        enabled = enabled,
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
    ) {
        Text(
            value,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 15.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(max = 150.dp),
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(start = 2.dp)
                .size(24.dp)
                .offset(x = 4.dp),
        )
    }
}

/** Icon, label, a chevron on the right: opens a picker. */
@Composable
fun ChevronRow(icon: ImageVector, label: String, subtitle: String? = null, onClick: () -> Unit) {
    OptionRowLayout(icon = icon, title = label, subtitle = subtitle, modifier = Modifier.clickable(onClick = onClick)) {
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(24.dp)
                .offset(x = 4.dp),
        )
    }
}

/** Icon, label and grey line; the whole row does something (no control on the right). */
@Composable
fun ActionRow(icon: ImageVector, label: String, subtitle: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    OptionRowLayout(
        icon = icon,
        title = label,
        subtitle = subtitle,
        enabled = enabled,
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
    )
}

/** Icon, title and grey explanation, with a choice laid out full width underneath (the reference's "Theme"). */
@Composable
fun ChoiceRow(icon: ImageVector, title: String, subtitle: String?, choice: @Composable () -> Unit) {
    OptionRowLayout(icon = icon, title = title, subtitle = subtitle, modifier = Modifier, below = choice)
}

/**
 * Galleria's switch, animated like the reference clip: at rest a large white knob (with a soft
 * shadow) nearly fills the pill. Pressing or toggling first shrinks the knob, then the small knob
 * slides across with a slight overshoot while the track fades between grey and the accent, and
 * finally it grows back to full size at its new end. It only draws; the row around it handles
 * the toggle.
 */
@Composable
fun GalleriaSwitch(checked: Boolean, modifier: Modifier = Modifier, pressed: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val onColor = colors.strongAccent
    val offColor = colors.onSurface.copy(alpha = 0.2f)
    // Graphite: the knob takes the opposite grey to its track (light on dark, dark on light);
    // the colour palettes keep a white knob.
    val monochrome = LocalMonochrome.current
    val dark = colors.background.luminance() < 0.5f
    val knobOff = when {
        !monochrome -> Color.White
        dark -> Color(0xFFC8C8C8)
        else -> Color(0xFF444444)
    }
    val knobOn = if (monochrome) colors.onStrongAccent else Color.White
    // 0 = off end, 1 = on end (overshoots a little on the way).
    val position = remember { Animatable(if (checked) 1f else 0f) }
    // 0 = grey track, 1 = accent track.
    val fill = remember { Animatable(if (checked) 1f else 0f) }
    // 1 = resting (large) knob, 0 = small knob while pressed or moving.
    val knob = remember { Animatable(1f) }
    val moving = remember { BooleanArray(1) }
    val isPressed by rememberUpdatedState(pressed)

    LaunchedEffect(checked) {
        val target = if (checked) 1f else 0f
        if (position.value == target && !position.isRunning) return@LaunchedEffect
        moving[0] = true
        try {
            coroutineScope {
                launch { knob.animateTo(0f, tween(SwitchShrinkMs, easing = FastOutSlowInEasing)) }
                launch { fill.animateTo(target, tween(SwitchFillMs, delayMillis = SwitchSlideDelayMs, easing = FastOutSlowInEasing)) }
                launch {
                    delay(SwitchSlideDelayMs.toLong())
                    position.animateTo(target, spring(dampingRatio = 0.58f, stiffness = 420f))
                }
                launch {
                    delay(SwitchGrowDelayMs)
                    if (!isPressed) knob.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 650f))
                }
            }
        } finally {
            moving[0] = false
        }
    }
    LaunchedEffect(pressed) {
        when {
            pressed -> knob.animateTo(0f, tween(SwitchShrinkMs, easing = FastOutSlowInEasing))
            !moving[0] -> knob.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 650f))
        }
    }

    // Rounded like the cards, segmented bars and search field rather than a pill; the knob is a
    // rounded square whose corners sit concentric inside the track's.
    Canvas(modifier.size(SwitchWidth, SwitchHeight)) {
        val h = size.height
        val w = size.width
        val trackCorner = SwitchCorner.toPx()
        drawRoundRect(lerp(offColor, onColor, fill.value), cornerRadius = CornerRadius(trackCorner))
        val grow = knob.value
        val side = h * (SmallKnob + (LargeKnob - SmallKnob) * grow)
        val center = Offset(h / 2f + (w - h) * position.value, h / 2f)
        val knobCorner = CornerRadius((trackCorner - (h - side) / 2f).coerceAtLeast(2.dp.toPx()))
        val topLeft = center - Offset(side / 2f, side / 2f)
        // A soft shadow under the resting knob, gone while it's small and moving.
        if (grow > 0f) {
            val spread = 0.5.dp.toPx()
            drawRoundRect(
                Color.Black.copy(alpha = 0.22f * grow.coerceIn(0f, 1f)),
                topLeft = topLeft + Offset(-spread, 1.2.dp.toPx() * grow - spread),
                size = Size(side + spread * 2, side + spread * 2),
                cornerRadius = knobCorner,
            )
        }
        drawRoundRect(lerp(knobOff, knobOn, fill.value), topLeft = topLeft, size = Size(side, side), cornerRadius = knobCorner)
    }
}

private val SwitchWidth = 52.dp
private val SwitchHeight = 28.dp

/** The track's corners: the 12dp of the search field and segmented bars, scaled to the switch's height. */
private val SwitchCorner = 8.dp

/** Knob diameter as a share of the track's height: resting, and while pressed or moving. */
private const val LargeKnob = 0.82f
private const val SmallKnob = 0.62f

private const val SwitchShrinkMs = 120
private const val SwitchSlideDelayMs = 70
private const val SwitchFillMs = 260
private const val SwitchGrowDelayMs = 300L

/** Segmented bars share the search field's corners; the chosen segment's sit concentric inside. */
private val SegmentPadding = 4.dp
private val SegmentShape = RoundedCornerShape(12.dp)
private val SegmentThumbShape = RoundedCornerShape(12.dp - SegmentPadding)

/** Single choice ("Light / Dark / System"); the accent-filled highlight slides to the picked option. */
@Composable
fun <T> SegmentedChoice(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    /** An icon over each label (App theme's sun, moon and half circle); taller segments then. */
    icons: List<ImageVector>? = null,
) {
    val index = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val position by animateFloatAsState(
        index.toFloat(),
        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "segment",
    )
    val density = LocalDensity.current
    var widthPx by remember { mutableStateOf(0) }
    val colors = MaterialTheme.colorScheme
    // Graphite: a plain grey highlight with the usual text colour; the colour palettes fill it
    // with their accent.
    val monochrome = LocalMonochrome.current
    val dark = colors.background.luminance() < 0.5f
    val accent = when {
        !monochrome -> colors.strongAccent
        dark -> Color(0xFF444444)
        else -> Color(0xFFD6D6D6)
    }
    val chosenText = if (monochrome) colors.onSurface else colors.onStrongAccent
    Box(
        Modifier
            .fillMaxWidth()
            .height(if (icons != null) 68.dp else 48.dp)
            // Rounded like the search field and cards around it, tinted with the accent.
            .clip(SegmentShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .background(accent.copy(alpha = 0.1f))
            .padding(SegmentPadding)
            .onSizeChanged { widthPx = it.width },
    ) {
        val segment = if (options.isEmpty()) 0.dp else with(density) { (widthPx / options.size).toDp() }
        // The chosen option: filled with the accent (the switches' colour), white text on it.
        Box(
            Modifier
                .offset(x = segment * position)
                .width(segment)
                .fillMaxHeight()
                .clip(SegmentThumbShape)
                .background(accent),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, (value, label) ->
                val isSelected = i == index
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(SegmentThumbShape)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(value) },
                    contentAlignment = Alignment.Center,
                ) {
                    val textColor = if (isSelected) chosenText else MaterialTheme.colorScheme.onSurface
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        icons?.getOrNull(i)?.let { icon ->
                            Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.padding(bottom = 4.dp).size(22.dp))
                        }
                        Text(
                            label,
                            color = textColor,
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1,
                            // 16sp (14 under an icon), shrinking a little only when a label is too long.
                            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = if (icons != null) 14.sp else 16.sp),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

