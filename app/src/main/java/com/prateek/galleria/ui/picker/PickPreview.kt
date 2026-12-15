package com.prateek.galleria.ui.picker

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import coil3.toBitmap
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.image.previewRequest
import com.prateek.galleria.ui.components.systemBarsAndCutout
import com.prateek.galleria.ui.theme.accentOnDark
import com.prateek.galleria.util.formatDateTime
import com.prateek.galleria.util.formatDuration
import com.prateek.galleria.util.formatSize
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val ButtonShape = RoundedCornerShape(14.dp)
private val ButtonHeight = 52.dp

/**
 * The item just tapped, full screen on black, before it goes to the other app: Choose another
 * goes back to the grid, Crop (photos) trims it first, Send hands it over as it is.
 */
@Composable
fun PickPreviewScreen(
    media: Media,
    /** "Send to WhatsApp", or just "Send". */
    sendLabel: String,
    /** Crop is offered (a photo the other app can take cropped). */
    canCrop: Boolean,
    onBack: () -> Unit,
    onCrop: () -> Unit,
    onSend: () -> Unit,
) {
    val context = LocalContext.current
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AsyncImage(
            model = remember(media.id, media.dateModified) { previewRequest(context, media) },
            contentDescription = media.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBarsAndCutout()),
        ) {
            DarkTopBar(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                iconLabel = "Choose another",
                onIcon = onBack,
                title = media.name,
                subtitle = remember(media) {
                    listOfNotNull(
                        formatDateTime(media.dateTaken),
                        if (media.isVideo) formatDuration(media.durationMs) else null,
                        if (media.width > 0 && media.height > 0) "${media.width} × ${media.height}" else null,
                        formatSize(media.size),
                    ).joinToString("  ·  ")
                },
                modifier = Modifier.background(Color.Black.copy(alpha = 0.45f)),
            )
            Box(Modifier.weight(1f))
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuietButton("Choose another", null, onBack, Modifier.weight(1f))
                    if (canCrop) QuietButton("Crop", Icons.Outlined.Crop, onCrop, Modifier.weight(1f))
                }
                AccentButton(sendLabel, onClick = onSend)
            }
        }
    }
}

/** The shapes the crop frame can keep. */
private enum class CropShape(val label: String, val ratio: Float?) {
    FREE("Free", null),
    ORIGINAL("Original", null),
    SQUARE("Square", 1f),
    FOUR_THREE("4:3", 4f / 3f),
    THREE_FOUR("3:4", 3f / 4f),
    WIDE("16:9", 16f / 9f),
    TALL("9:16", 9f / 16f),
}

/**
 * Crops [media] for the other app: drag the frame's corners and sides, or its middle to move
 * it; pick a shape along the bottom; turn the photo a quarter with the button at the top.
 * [lockedAspect] is the shape the other app asked for (width / height), which then can't change.
 */
@Composable
fun CropScreen(
    media: Media,
    sendLabel: String,
    lockedAspect: Float?,
    onBack: () -> Unit,
    onDone: (Bitmap) -> Unit,
) {
    val context = LocalContext.current
    var bitmap by remember(media.id) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(media.id) { mutableStateOf(false) }
    LaunchedEffect(media.id) {
        val loaded = withContext(Dispatchers.IO) {
            val request = ImageRequest.Builder(context)
                .data(media.uri)
                .size(CROP_SOURCE_PX, CROP_SOURCE_PX)
                .scale(Scale.FIT)
                .precision(Precision.INEXACT)
                .allowHardware(false)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
            runCatching { SingletonImageLoader.get(context).execute(request).image?.toBitmap() }.getOrNull()
        }
        if (loaded == null) failed = true else bitmap = loaded
    }

    var shape by rememberSaveable { mutableStateOf(if (lockedAspect != null) CropShape.FREE else CropShape.SQUARE) }
    val bmp = bitmap
    val aspect = lockedAspect ?: when (shape) {
        CropShape.ORIGINAL -> bmp?.let { it.width.toFloat() / it.height }
        else -> shape.ratio
    }
    var rect by remember { mutableStateOf<CropRect?>(null) }
    // A new shape (or the photo turned): the biggest frame of that shape, centred.
    LaunchedEffect(bmp, aspect) {
        rect = bmp?.let { CropMath.full(it.width.toFloat(), it.height.toFloat(), aspect) }
    }
    val accent = MaterialTheme.colorScheme.accentOnDark

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.systemBarsAndCutout()),
    ) {
        DarkTopBar(
            icon = Icons.Filled.Close,
            iconLabel = "Cancel crop",
            onIcon = onBack,
            title = "Crop",
            subtitle = rect?.let { "${it.width.roundToInt()} × ${it.height.roundToInt()}" } ?: media.name,
        ) {
            IconButton(
                enabled = bmp != null,
                onClick = {
                    val source = bitmap ?: return@IconButton
                    val turn = Matrix().apply { postRotate(90f) }
                    bitmap = Bitmap.createBitmap(source, 0, 0, source.width, source.height, turn, true)
                },
            ) {
                Icon(Icons.AutoMirrored.Outlined.RotateRight, contentDescription = "Turn right", tint = Color.White)
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                failed -> Text("This photo can't be cropped", color = Color.White.copy(alpha = 0.7f))
                bmp == null -> CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                else -> CropCanvas(bmp, rect, aspect, accent) { rect = it }
            }
        }

        if (lockedAspect == null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CropShape.entries.forEach { option ->
                    val on = option == shape
                    Box(
                        Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) Color.White else Color.White.copy(alpha = 0.1f))
                            .clickable { shape = option }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            option.label,
                            color = if (on) Color(0xFF141414) else Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
        Box(Modifier.padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 12.dp)) {
            AccentButton(sendLabel, enabled = bmp != null && rect != null) {
                val source = bitmap ?: return@AccentButton
                val r = rect ?: return@AccentButton
                val left = r.left.roundToInt().coerceIn(0, source.width - 1)
                val top = r.top.roundToInt().coerceIn(0, source.height - 1)
                val width = r.width.roundToInt().coerceIn(1, source.width - left)
                val height = r.height.roundToInt().coerceIn(1, source.height - top)
                onDone(Bitmap.createBitmap(source, left, top, width, height))
            }
        }
    }
}

/** The photo fitted to the space, dimmed outside the frame, with the frame's lines and corners. */
@Composable
private fun CropCanvas(bitmap: Bitmap, rect: CropRect?, aspect: Float?, accent: Color, onRect: (CropRect) -> Unit) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val w = bitmap.width.toFloat()
    val h = bitmap.height.toFloat()
    val current by rememberUpdatedState(rect)
    val change by rememberUpdatedState(onRect)
    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(bitmap, aspect) {
                val inset = CropInset.toPx()
                val reach = HandleReach.toPx()
                val smallest = SmallestFrame.toPx()
                var handle: CropHandle? = null
                detectDragGestures(
                    onDragStart = { at ->
                        val scale = min((size.width - inset * 2) / w, (size.height - inset * 2) / h)
                        val ox = (size.width - w * scale) / 2f
                        val oy = (size.height - h * scale) / 2f
                        handle = current?.let { CropMath.handleAt(it, (at.x - ox) / scale, (at.y - oy) / scale, reach / scale) }
                    },
                    onDragEnd = { handle = null },
                    onDragCancel = { handle = null },
                ) { input, drag ->
                    val held = handle ?: return@detectDragGestures
                    val from = current ?: return@detectDragGestures
                    input.consume()
                    val scale = min((size.width - inset * 2) / w, (size.height - inset * 2) / h)
                    change(CropMath.resize(from, held, drag.x / scale, drag.y / scale, w, h, aspect, smallest / scale))
                }
            },
    ) {
        val inset = CropInset.toPx()
        val scale = min((size.width - inset * 2) / w, (size.height - inset * 2) / h)
        if (scale <= 0f) return@Canvas
        val ox = (size.width - w * scale) / 2f
        val oy = (size.height - h * scale) / 2f
        drawImage(
            image,
            dstOffset = IntOffset(ox.roundToInt(), oy.roundToInt()),
            dstSize = IntSize((w * scale).roundToInt(), (h * scale).roundToInt()),
        )
        val r = rect ?: return@Canvas
        val l = ox + r.left * scale
        val t = oy + r.top * scale
        val rw = r.width * scale
        val rh = r.height * scale
        val dim = Color.Black.copy(alpha = 0.62f)
        drawRect(dim, Offset(0f, 0f), Size(size.width, t))
        drawRect(dim, Offset(0f, t + rh), Size(size.width, size.height - t - rh))
        drawRect(dim, Offset(0f, t), Size(l, rh))
        drawRect(dim, Offset(l + rw, t), Size(size.width - l - rw, rh))
        // Thirds, then the frame.
        val line = Color.White.copy(alpha = 0.35f)
        for (i in 1..2) {
            drawLine(line, Offset(l + rw * i / 3f, t), Offset(l + rw * i / 3f, t + rh), 1.dp.toPx())
            drawLine(line, Offset(l, t + rh * i / 3f), Offset(l + rw, t + rh * i / 3f), 1.dp.toPx())
        }
        drawRect(Color.White, Offset(l, t), Size(rw, rh), style = Stroke(1.5.dp.toPx()))
        // Boxy corners to hold it by.
        val arm = min(22.dp.toPx(), min(rw, rh) / 3f)
        val thick = 4.dp.toPx()
        for (cx in listOf(0, 1)) for (cy in listOf(0, 1)) {
            val x = l + rw * cx
            val y = t + rh * cy
            val dx = if (cx == 0) 1f else -1f
            val dy = if (cy == 0) 1f else -1f
            drawLine(accent, Offset(x - dx * thick / 2f, y), Offset(x + dx * arm, y), thick)
            drawLine(accent, Offset(x, y - dy * thick / 2f), Offset(x, y + dy * arm), thick)
        }
    }
}

/** The always-dark top row of the preview and crop pages. */
@Composable
private fun DarkTopBar(
    icon: ImageVector,
    iconLabel: String,
    onIcon: () -> Unit,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onIcon) { Icon(icon, contentDescription = iconLabel, tint = Color.White) }
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        actions()
    }
}

@Composable
private fun QuietButton(label: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .height(ButtonHeight)
            .clip(ButtonShape)
            .background(Color(0xFF262626).copy(alpha = 0.82f))
            .border(1.dp, Color.White.copy(alpha = 0.14f), ButtonShape)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.padding(end = 8.dp).size(20.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AccentButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.accentOnDark
    // Dark words on a light accent, white on a deep one.
    val onAccent = if (accent.red * 0.299f + accent.green * 0.587f + accent.blue * 0.114f > 0.6f) Color(0xFF141414) else Color.White
    Row(
        Modifier
            .fillMaxWidth()
            .height(ButtonHeight)
            .clip(ButtonShape)
            .background(if (enabled) accent else accent.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Check, contentDescription = null, tint = onAccent, modifier = Modifier.padding(end = 8.dp).size(20.dp))
        Text(label, color = onAccent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** The photo is cropped from a copy about this big on its longer side (never the tiny preview). */
private const val CROP_SOURCE_PX = 2560

/** Room around the photo, so a frame at its very edge can still be taken hold of. */
private val CropInset = 24.dp

/** How near a side or corner a finger has to land to take it. */
private val HandleReach = 28.dp

/** The frame never gets smaller than this on screen. */
private val SmallestFrame = 56.dp
