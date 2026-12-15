package com.prateek.galleria.ui.cleanup

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.image.preloadPreview
import com.prateek.galleria.image.previewRequest
import com.prateek.galleria.ui.appViewModel
import com.prateek.galleria.ui.components.GlassDialog
import com.prateek.galleria.ui.components.rememberMediaActions
import com.prateek.galleria.ui.components.systemBarsAndCutout
import com.prateek.galleria.ui.components.thumbnailCacheKey
import com.prateek.galleria.util.formatDuration
import com.prateek.galleria.util.formatSize
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Cleanup ("Cleanup" in a main page's ⋮ menu): the page's photos and videos one at a time, full
 * screen. Flick one up and it shrinks into the bin button at the top; swipe sideways to keep it
 * and move on. A filmstrip along the bottom shows where you are and what's in the bin. Nothing
 * is deleted until "Delete" in the bin's sheet, which deletes as Settings says (to the recycle
 * bin, or for good); anything can be taken back out of the bin before that.
 */
@Composable
fun CleanupScreen(onBack: () -> Unit) {
    val vm = appViewModel { c, handle -> CleanupViewModel(c.mediaLists, handle) }
    LightSystemBarIcons()
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            val items = vm.items
            when {
                items == null -> Unit
                items.isEmpty() -> NothingToClean(onBack)
                else -> CleanupContent(vm, items, onBack)
            }
        }
    }
}

/** Which way the finger is going: undecided until it has moved, then sideways or up and down. */
private enum class Drag { NONE, SIDEWAYS, UP }

@Composable
private fun BoxScope.CleanupContent(vm: CleanupViewModel, items: List<Media>, onBack: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val last = items.lastIndex
    val index = vm.index.coerceIn(0, last)
    val current = items[index]
    val binIds by remember { derivedStateOf { vm.bin.toHashSet() } }

    // Plain states (not Animatables), so handing over from one photo to the next happens in a
    // single frame. [pos] is in photos (3.4 = between the 4th and 5th), [lift] in pixels (up is
    // negative), [fly] 0..1 on the way into the bin.
    var pos by remember { mutableFloatStateOf(index.toFloat()) }
    var lift by remember { mutableFloatStateOf(0f) }
    var fly by remember { mutableFloatStateOf(0f) }
    var drag by remember { mutableStateOf(Drag.NONE) }
    var busy by remember { mutableStateOf(false) }
    var settle by remember { mutableStateOf<Job?>(null) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var acted by rememberSaveable { mutableStateOf(vm.bin.isNotEmpty()) }
    var deleting by remember { mutableIntStateOf(0) }
    var deletingToRecycleBin by remember { mutableStateOf(true) }
    var stage by remember { mutableStateOf(Rect.Zero) }
    var chip by remember { mutableStateOf(Offset.Zero) }
    val bump = remember { Animatable(1f) }
    val gap = with(density) { PageGap.toPx() }

    val actions = rememberMediaActions { done ->
        if (done && deleting > 0) {
            val text = if (deletingToRecycleBin) "$deleting moved to the recycle bin" else "$deleting deleted"
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            deleting = 0
            onBack()
        } else {
            deleting = 0
        }
    }

    /** How far up the photo has been pulled: 0 resting, 1 far enough to go into the bin. */
    fun lifted(): Float = if (stage.height <= 0f) 0f else (-lift / (stage.height * BIN_DISTANCE)).coerceIn(0f, 1f)

    /** The first item after [from] that isn't in the bin, or -1. */
    fun nextFree(from: Int): Int {
        for (k in from + 1..last) if (items[k].id !in vm.bin) return k
        return -1
    }

    suspend fun intoBin() {
        val i = vm.index
        busy = true
        vm.putInBin(items[i].id)
        acted = true
        val next = nextFree(i)
        animate(0f, 1f, animationSpec = tween(BIN_FLY_MS, easing = FlyEasing)) { value, _ -> fly = value }
        scope.launch {
            bump.animateTo(1f, keyframes { durationMillis = 420; 1.32f at 120; 0.94f at 260 })
        }
        if (next >= 0) {
            vm.index = next
            pos = next.toFloat()
        } else {
            sheetOpen = true
        }
        lift = 0f
        fly = 0f
        busy = false
    }

    suspend fun release(velocity: Velocity) {
        val mode = drag
        drag = Drag.NONE
        when (mode) {
            Drag.SIDEWAYS -> {
                val from = vm.index
                val target = when {
                    pos > from + PAGE_TURN || velocity.x < -FLING_SPEED -> from + 1
                    pos < from - PAGE_TURN || velocity.x > FLING_SPEED -> from - 1
                    else -> from
                }
                // Pulled past the last one: that's all of them.
                if (target > last) sheetOpen = true
                val to = target.coerceIn(0, last)
                animate(pos, to.toFloat(), animationSpec = spring(dampingRatio = 1f, stiffness = 520f)) { value, _ -> pos = value }
                vm.index = to
                if (to != from) acted = true
            }
            Drag.UP -> {
                val far = lift < -stage.height * BIN_DISTANCE || (velocity.y < -FLICK_SPEED && lift < -stage.height * 0.04f)
                if (far && items[vm.index].id !in vm.bin) {
                    intoBin()
                } else {
                    animate(lift, 0f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f)) { value, _ -> lift = value }
                }
            }
            Drag.NONE -> Unit
        }
    }

    fun undo() {
        if (busy || vm.bin.isEmpty()) return
        val id = vm.bin.last()
        val i = items.indexOfFirst { it.id == id }
        vm.takeOut(id)
        if (i < 0) return
        settle?.cancel()
        busy = true
        scope.launch {
            // It comes back out of the bin button to the middle.
            vm.index = i
            pos = i.toFloat()
            lift = 0f
            fly = 1f
            animate(1f, 0f, animationSpec = spring(dampingRatio = 0.82f, stiffness = 300f)) { value, _ -> fly = value.coerceAtLeast(0f) }
            fly = 0f
            busy = false
        }
    }

    fun requestLeave() {
        if (vm.bin.isEmpty()) onBack() else leaving = true
    }

    LaunchedEffect(index) {
        listOf(index + 1, index - 1, index + 2).forEach { k -> items.getOrNull(k)?.let { preloadPreview(context, it) } }
    }

    // The photos: while one is pulled up, it alone with the next free one waiting underneath;
    // otherwise the ones in view side by side.
    val vertical = drag == Drag.UP || fly > 0f || lift != 0f
    val under = if (vertical) nextFree(index) else -1
    val pages = if (vertical) {
        listOfNotNull(under.takeIf { it >= 0 }, index)
    } else {
        val base = floor(pos).toInt()
        (base - 1..base + 2).filter { it in 0..last && abs(it - pos) < 1.3f }
    }
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { stage = it.boundsInRoot() }
            .pointerInput(items) {
                val tracker = VelocityTracker()
                detectDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        drag = Drag.NONE
                        // A new swipe takes over from one still settling (not from one going
                        // into the bin or coming back out: those finish first).
                        if (!busy && settle?.isActive == true) {
                            settle?.cancel()
                            vm.index = pos.roundToInt().coerceIn(0, last)
                            // Caught on its way back down: the finger carries on holding it.
                            if (lift != 0f) drag = Drag.UP
                        }
                    },
                    onDragEnd = {
                        val velocity = tracker.calculateVelocity()
                        settle = scope.launch { release(velocity) }
                    },
                    onDragCancel = { settle = scope.launch { release(Velocity.Zero) } },
                ) { change, amount ->
                    if (busy || sheetOpen) return@detectDragGestures
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    if (drag == Drag.NONE) drag = if (abs(amount.x) >= abs(amount.y)) Drag.SIDEWAYS else Drag.UP
                    when (drag) {
                        Drag.SIDEWAYS -> {
                            val stride = size.width + gap
                            val pastEnd = (pos <= 0f && amount.x > 0f) || (pos >= last && amount.x < 0f)
                            pos = (pos - amount.x / stride * if (pastEnd) 0.35f else 1f).coerceIn(-0.4f, last + 0.4f)
                        }
                        // Pulled down it gives a little, then springs back.
                        Drag.UP -> lift += if (lift + amount.y > 0f) amount.y * 0.3f else amount.y
                        Drag.NONE -> Unit
                    }
                }
            },
    ) {
        pages.forEach { i ->
            val media = items[i]
            val isCurrent = i == index
            key(media.id) {
                CleanupPage(
                    media = media,
                    corner = {
                        with(density) {
                            when {
                                vertical && isCurrent -> max(lifted() * 36.dp.toPx(), fly * 80.dp.toPx())
                                vertical -> lerp(28.dp.toPx(), 0f, max(lifted(), fly))
                                else -> 0f
                            }
                        }
                    },
                    tint = { if (vertical && isCurrent) max(lifted(), fly) else 0f },
                    modifier = Modifier.graphicsLayer {
                        when {
                            vertical && isCurrent -> {
                                val f = fly
                                val target = chip - stage.center
                                translationX = target.x * f
                                translationY = lerp(lift, target.y, f)
                                val scale = lerp(1f - 0.3f * lifted(), 0.05f, f)
                                scaleX = scale
                                scaleY = scale
                                alpha = lerp(1f, 0.25f, f)
                            }
                            vertical -> {
                                val up = max(lifted(), fly)
                                val scale = 0.88f + 0.12f * up
                                scaleX = scale
                                scaleY = scale
                                alpha = up
                            }
                            else -> translationX = (i - pos) * (size.width + gap)
                        }
                    },
                )
            }
        }
    }

    // Top: close, the photo's date and details, Undo and the bin.
    Box(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent))),
    )
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 4.dp, end = 12.dp, top = 6.dp)
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = ::requestLeave) { Icon(Icons.Rounded.Close, contentDescription = "Close Cleanup") }
        Column(
            Modifier
                .weight(1f)
                .padding(start = 2.dp, end = 8.dp),
        ) {
            Text(
                remember(current.id) {
                    DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault())
                        .format(Instant.ofEpochMilli(current.dateTaken).atZone(ZoneId.systemDefault()))
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                "${index + 1} of ${items.size} · ${current.name} · ${formatSize(current.size)}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
                .clickable(enabled = vm.bin.isNotEmpty() && !busy, onClickLabel = "Undo") { undo() }
                .graphicsLayer { alpha = if (vm.bin.isEmpty()) 0.35f else 1f },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Take the last one out of the bin", modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        val count = vm.bin.size
        val hot = count > 0 || lifted() > 0.2f || fly > 0f
        Row(
            Modifier
                .graphicsLayer {
                    val scale = bump.value * (1f + 0.25f * lifted())
                    scaleX = scale
                    scaleY = scale
                }
                .onGloballyPositioned { chip = it.boundsInRoot().center }
                .height(40.dp)
                .clip(CircleShape)
                .background(if (hot) BinRed else Color.White.copy(alpha = 0.12f))
                .clickable(onClickLabel = "Open the bin") { sheetOpen = true }
                .padding(start = 11.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
            Text("$count", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        }
    }

    // Bottom: the hint (until the first swipe), "In the bin" for a binned photo, the filmstrip.
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(230.dp)
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)))),
    )
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            current.id in binIds && !vertical -> InTheBin { vm.takeOut(current.id) }
            !acted -> SwipeHint()
            else -> Spacer(Modifier.height(44.dp))
        }
        Spacer(Modifier.height(14.dp))
        Filmstrip(items, index, binIds) { i ->
            if (!busy) {
                settle?.cancel()
                vm.index = i
                pos = i.toFloat()
            }
        }
    }

    // The bin: what's in it (tap one to keep it after all), "Keep going" and "Delete".
    AnimatedVisibility(visible = sheetOpen, enter = fadeIn(tween(200)), exit = fadeOut(tween(200)), modifier = Modifier.matchParentSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { sheetOpen = false },
        )
    }
    AnimatedVisibility(
        visible = sheetOpen,
        enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = 420f)) { it },
        exit = slideOutVertically(tween(220)) { it },
        modifier = Modifier.align(Alignment.BottomCenter),
    ) {
        val binned = remember(vm.bin.toList()) { vm.bin.mapNotNull { id -> items.firstOrNull { it.id == id } } }
        BinSheet(
            binned = binned,
            toRecycleBin = actions.deletesToRecycleBin,
            atEnd = nextFree(index) < 0,
            onTakeOut = { vm.takeOut(it.id) },
            onKeepGoing = { sheetOpen = false },
            onDelete = {
                deleting = binned.size
                deletingToRecycleBin = actions.deletesToRecycleBin
                actions.deleteNow(binned)
            },
            onDone = onBack,
        )
    }
    BackHandler(enabled = sheetOpen) { sheetOpen = false }
    BackHandler(enabled = !sheetOpen && vm.bin.isNotEmpty()) { leaving = true }
    GlassDialog(visible = leaving, onDismiss = { leaving = false }, title = "Leave Cleanup?") {
        val count = vm.bin.size
        Text(
            if (count == 1) "The one in the bin won't be deleted." else "The $count in the bin won't be deleted.",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = { leaving = false }) { Text("Stay") }
            TextButton(onClick = {
                leaving = false
                onBack()
            }) { Text("Leave") }
        }
    }
}

/**
 * One photo or video, fitted to the screen in a box of its own shape (so [corner] rounds the
 * picture itself, not empty space around it), with a red wash of [tint] on its way to the bin.
 */
@Composable
private fun CleanupPage(media: Media, corner: () -> Float, tint: () -> Float, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val request = remember(media.id, media.dateModified) { previewRequest(context, media) }
    var aspect by remember(media.id) {
        mutableFloatStateOf(if (media.width > 0 && media.height > 0) media.width.toFloat() / media.height else 0f)
    }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val boxAspect = constraints.maxWidth.toFloat() / constraints.maxHeight.coerceAtLeast(1)
        val fitted = if (aspect > 0f) {
            Modifier.aspectRatio(aspect, matchHeightConstraintsFirst = aspect < boxAspect)
        } else {
            Modifier.fillMaxSize()
        }
        Box(
            fitted.graphicsLayer {
                shape = RoundedCornerShape(corner())
                clip = true
            },
        ) {
            AsyncImage(
                model = request,
                contentDescription = media.name,
                contentScale = ContentScale.Fit,
                // The decoded picture has the real shape (turned the right way up).
                onSuccess = { state ->
                    val size = state.painter.intrinsicSize
                    if (size.width > 0f && size.height > 0f) aspect = size.width / size.height
                },
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = tint() }
                    .background(BinRed.copy(alpha = 0.5f)),
            )
            if (media.isVideo) {
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(34.dp))
                }
                Text(
                    formatDuration(media.durationMs),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

/** "Flick up to bin · swipe sideways to keep", with an arrow nudging upwards. */
@Composable
private fun SwipeHint() {
    val nudge by rememberInfiniteTransition(label = "hint").animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 2200
                0f at 0
                -7f at 600
                0f at 1200
            },
            RepeatMode.Restart,
        ),
        label = "hint-nudge",
    )
    Column(
        Modifier
            .height(44.dp)
            .graphicsLayer { translationY = nudge * density },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(24.dp))
        Text("Flick up to bin · swipe sideways to keep", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** Shown over a photo that's already in the bin, with a way to take it back out. */
@Composable
private fun InTheBin(onTakeOut: () -> Unit) {
    Row(
        Modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(BinRed.copy(alpha = 0.9f))
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("In the bin", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        TextButton(onClick = onTakeOut) { Text("Take out", color = Color.White, fontWeight = FontWeight.Bold) }
    }
}

/** Every item as a small picture, the one on screen outlined and in the middle; binned ones dimmed. */
@Composable
private fun Filmstrip(items: List<Media>, index: Int, bin: Set<Long>, onPick: (Int) -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = index)
    LaunchedEffect(index) { state.animateScrollToItem(index) }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(StripHeight + 6.dp),
    ) {
        val side = (maxWidth - StripWidth) / 2
        LazyRow(
            state = state,
            contentPadding = PaddingValues(horizontal = side),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(items, key = { _, media -> media.id }) { i, media ->
                StripThumb(media, current = i == index, binned = media.id in bin) { onPick(i) }
            }
        }
    }
}

@Composable
private fun StripThumb(media: Media, current: Boolean, binned: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        Modifier
            .size(StripWidth, StripHeight)
            .clip(shape)
            .then(if (current) Modifier.border(2.dp, Color.White, shape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Thumb(
            media,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (binned) 0.45f else if (current) 1f else 0.8f },
            gray = binned,
        )
        if (binned) {
            Box(
                Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(BinRed),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = "In the bin", modifier = Modifier.size(11.dp))
            }
        }
    }
}

/** The grid's thumbnail of [media] (usually already in memory). */
@Composable
private fun Thumb(media: Media, modifier: Modifier = Modifier, gray: Boolean = false) {
    val context = LocalContext.current
    val request = remember(media.id, media.dateModified) {
        ImageRequest.Builder(context).data(media).memoryCacheKey(thumbnailCacheKey(media)).build()
    }
    AsyncImage(
        model = request,
        contentDescription = media.name,
        contentScale = ContentScale.Crop,
        colorFilter = if (gray) GrayFilter else null,
        modifier = modifier,
    )
}

@Composable
private fun BinSheet(
    binned: List<Media>,
    toRecycleBin: Boolean,
    atEnd: Boolean,
    onTakeOut: (Media) -> Unit,
    onKeepGoing: () -> Unit,
    onDelete: () -> Unit,
    onDone: () -> Unit,
) {
    val count = binned.size
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(SheetColor)
            // Taps on the sheet stay on it.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(horizontal = 18.dp)
            .padding(top = 10.dp, bottom = 16.dp),
    ) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .size(40.dp, 4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f)),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            when {
                count > 0 -> "In the bin · $count"
                atEnd -> "That's all of them"
                else -> "The bin is empty"
            },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            if (count > 0) "${formatSize(binned.sumOf { it.size })} · tap one to keep it" else "Flick a photo up to put it here",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.68f),
            modifier = Modifier.padding(top = 4.dp),
        )
        if (count > 0) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .padding(top = 16.dp)
                    .heightIn(max = 300.dp),
            ) {
                items(binned, key = { it.id }) { media ->
                    Box(
                        Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClickLabel = "Keep this one") { onTakeOut(media) },
                    ) {
                        Thumb(media, Modifier.fillMaxSize())
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(5.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!(atEnd && count == 0)) {
                SheetButton("Keep going", filled = null, modifier = Modifier.weight(1f), onClick = onKeepGoing)
            }
            if (count > 0) {
                SheetButton("Delete $count", filled = BinRed, modifier = Modifier.weight(1.3f), onClick = onDelete)
            } else {
                SheetButton("Done", filled = Color.White, modifier = Modifier.weight(1.3f), onClick = onDone)
            }
        }
        if (count > 0) {
            Text(
                if (toRecycleBin) "They go to the recycle bin, where they can be restored" else "They're deleted for good",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.55f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            )
        }
    }
}

@Composable
private fun SheetButton(label: String, filled: Color?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(17.dp)
    Box(
        modifier
            .height(54.dp)
            .clip(shape)
            .then(
                if (filled != null) Modifier.background(filled) else Modifier.border(1.dp, Color.White.copy(alpha = 0.2f), shape),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (filled == Color.White) Color(0xFF111111) else Color.White,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (filled != null) FontWeight.Bold else FontWeight.SemiBold,
        )
    }
}

@Composable
private fun NothingToClean(onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(16.dp))
        Text("Nothing to go through here", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "This page has no photos or videos.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(24.dp))
        SheetButton("Back", filled = Color.White, modifier = Modifier.width(200.dp), onClick = onBack)
    }
}

/** White status and navigation bar icons over the black screen, back to the theme's on leaving. */
@Composable
private fun LightSystemBarIcons() {
    val window = LocalActivity.current?.window ?: return
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, view)
        val status = controller.isAppearanceLightStatusBars
        val navigation = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = status
            controller.isAppearanceLightNavigationBars = navigation
        }
    }
}

private val BinRed = Color(0xFFFF5A5F)
private val SheetColor = Color(0xFF151515)
private val PageGap = 16.dp
private val StripWidth = 38.dp
private val StripHeight = 50.dp
private val GrayFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** Pulled up this much of the screen's height, a photo goes into the bin when let go. */
private const val BIN_DISTANCE = 0.18f

/** Past this much of a photo sideways, letting go moves on to the next. */
private const val PAGE_TURN = 0.22f

/** Flicks faster than these (px/s) count even if short. */
private const val FLING_SPEED = 900f
private const val FLICK_SPEED = 1400f

private const val BIN_FLY_MS = 420
private val FlyEasing = CubicBezierEasing(0.5f, 0f, 0.75f, 0.35f)
