package com.prateek.galleria.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Movie
import android.graphics.PorterDuff
import android.media.MediaScannerConnection
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prateek.galleria.ui.theme.onStrongAccent
import com.prateek.galleria.ui.theme.strongAccent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.util.ConvertFormat
import com.prateek.galleria.util.GifEncoder
import com.prateek.galleria.util.gifFrameDelays
import com.prateek.galleria.util.gifFrameTimes
import java.io.File
import java.io.OutputStream

/**
 * "Convert" (a selection's ⋮ menu, when it holds photos or GIFs): a box each for PNG, JPG and
 * GIF (one every item already is can't be picked), for GIFs a switch for the first frame only
 * or every frame, then Cancel and Convert. Opened by [MediaActions.convert].
 */
@Composable
fun BoxScope.ConvertGifDialog(actions: MediaActions) {
    val pending = actions.pendingConvert
    val visible = pending != null
    // Keeps what was shown while the dialog animates away.
    var items by remember { mutableStateOf(emptyList<Media>()) }
    if (pending != null) items = pending
    val shownCount = items.size
    val choices = remember(items) { ConvertFormat.choicesFor(items.map { it.mimeType }) }
    var format by remember { mutableStateOf(ConvertFormat.PNG) }
    var everyFrame by remember { mutableStateOf(false) }
    LaunchedEffect(visible, choices) {
        if (visible) {
            everyFrame = false
            if (format !in choices) format = choices.firstOrNull() ?: ConvertFormat.PNG
        }
    }
    // Items already in the format picked are left alone.
    val already = items.count { ConvertFormat.of(it.mimeType) == format }
    val gifs = items.count { it.isGif }
    val framesShown = gifs > 0 && format != ConvertFormat.GIF
    GlassDialog(
        visible = visible,
        onDismiss = actions::cancelConvert,
        title = if (shownCount <= 1) "Convert" else "Convert $shownCount items",
    ) {
        val content = LocalContentColor.current
        val accent = MaterialTheme.colorScheme.strongAccent
        val onAccent = MaterialTheme.colorScheme.onStrongAccent
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BoxyLabel("Save as")
            // Two big boxes: the one picked is outlined in the accent.
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ConvertFormat.entries.forEach { option ->
                    val offered = option in choices
                    val on = option == format && offered
                    Box(
                        Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clip(TileShape)
                            .background(content.copy(alpha = if (on) 0.12f else 0.05f))
                            .border(if (on) 2.dp else 1.dp, if (on) accent else content.copy(alpha = 0.12f), TileShape)
                            .alpha(if (offered) 1f else 0.3f)
                            .selectable(selected = on, enabled = offered, role = Role.RadioButton) { format = option },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(option.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (framesShown) {
                Spacer(Modifier.height(6.dp))
                BoxyLabel("Frames")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(content.copy(alpha = 0.07f), RoundedCornerShape(12.dp))
                        .padding(4.dp),
                ) {
                    listOf(false to "First frame", true to "Every frame").forEach { (every, label) ->
                        val on = every == everyFrame
                        Box(
                            Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (on) accent else androidx.compose.ui.graphics.Color.Transparent)
                                .selectable(selected = on, role = Role.RadioButton) { everyFrame = every },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                color = if (on) onAccent else content.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
            Text(
                when {
                    already > 0 && already < shownCount -> "$already already ${format.label}: left as ${if (already == 1) "it is" else "they are"}"
                    framesShown && everyFrame -> "Each GIF's frames go in a new folder beside it"
                    else -> "Saved beside the original"
                },
                style = MaterialTheme.typography.labelMedium,
                color = content.copy(alpha = 0.7f),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(ButtonShape)
                        .border(1.dp, content.copy(alpha = 0.14f), ButtonShape)
                        .clickable(role = Role.Button, onClick = actions::cancelConvert),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(ButtonShape)
                        .background(accent)
                        .clickable(role = Role.Button) { actions.convertTo(format, everyFrame) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Convert", color = onAccent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private val TileShape = RoundedCornerShape(16.dp)
private val ButtonShape = RoundedCornerShape(14.dp)

@Composable
private fun BoxyLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = LocalContentColor.current.copy(alpha = 0.7f),
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/** Saves photos and GIFs in another format. The originals are left as they are. */
internal object MediaConverter {
    /**
     * Saves the photo [media] beside it as [format] ("name.png"). As a GIF it is made smaller
     * first if it is very big (GIFs hold a byte per pixel), and reduced to 256 colours.
     */
    suspend fun convertImage(context: Context, media: Media, mediaFile: File?, format: ConvertFormat) {
        val request = ImageRequest.Builder(context)
            .data(media.uri)
            .size(Size.ORIGINAL)
            .allowHardware(false)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .build()
        var bitmap = checkNotNull(SingletonImageLoader.get(context).execute(request).image).toBitmap()
        if (format != ConvertFormat.GIF) {
            bitmap = bitmap.solid()
        } else {
            if (bitmap.config != Bitmap.Config.ARGB_8888) bitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false)
            val longest = maxOf(bitmap.width, bitmap.height)
            if (longest > GIF_LONGEST_SIDE) {
                val scale = GIF_LONGEST_SIDE.toFloat() / longest
                bitmap = Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
            }
        }
        val picture = bitmap
        val name = "${media.name.substringBeforeLast('.').ifEmpty { "image" }}.${format.extension}"
        write(context, media, mediaFile, null, name, format) { out -> compress(picture, format, out) }
    }

    /**
     * The picture with a solid background, for PNG and JPG: a photo keeps exactly the pixels it
     * had (a JPG has no see-through parts), and any see-through parts (a GIF's or a sticker's)
     * turn white instead of staying empty. Marked opaque, so the PNG is saved without an alpha
     * channel at all and no app shows it see-through.
     */
    private fun Bitmap.solid(): Bitmap {
        if (config == Bitmap.Config.ARGB_8888 && !hasAlpha()) return this
        val solid = if (isMutable && config == Bitmap.Config.ARGB_8888) this else copy(Bitmap.Config.ARGB_8888, true)
        // White goes only underneath: opaque pixels stay as they are.
        Canvas(solid).drawColor(Color.WHITE, PorterDuff.Mode.DST_OVER)
        solid.setHasAlpha(false)
        return solid
    }

    private fun compress(bitmap: Bitmap, format: ConvertFormat, out: OutputStream) {
        when (format) {
            ConvertFormat.PNG -> check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
            ConvertFormat.JPG -> check(bitmap.compress(Bitmap.CompressFormat.JPEG, JPG_QUALITY, out))
            ConvertFormat.GIF -> {
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                out.buffered().let { buffered ->
                    GifEncoder.encode(pixels, bitmap.width, bitmap.height, buffered)
                    buffered.flush()
                }
            }
        }
    }

    /** As a GIF, a photo's longer side is at most this (bigger ones are made smaller). */
    private const val GIF_LONGEST_SIDE = 2048

    /**
     * Saves [gif]'s first frame beside it ("name.png"), or with [everyFrame] each frame into a
     * folder of its own beside it ("name/name_001.png"…). [gifFile] is the GIF on disk, when
     * Galleria may write files itself ("All files access"); without it the pictures go in through
     * MediaStore. Returns how many pictures were saved.
     */
    fun convertGif(context: Context, gif: Media, gifFile: File?, format: ConvertFormat, everyFrame: Boolean): Int {
        val bytes = checkNotNull(context.contentResolver.openInputStream(gif.uri)).use { it.readBytes() }
        @Suppress("DEPRECATION") // Movie: the one decoder that can be stopped on any frame
        val movie = checkNotNull(Movie.decodeByteArray(bytes, 0, bytes.size))
        check(movie.width() > 0 && movie.height() > 0)
        val times = if (everyFrame) gifFrameTimes(gifFrameDelays(bytes), movie.duration()) else listOf(0)
        val base = gif.name.substringBeforeLast('.').ifEmpty { "gif" }
        val several = times.size > 1
        val bitmap = Bitmap.createBitmap(movie.width(), movie.height(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        var saved = 0
        try {
            times.forEachIndexed { index, time ->
                // PNG and JPG come out solid: a GIF's see-through parts turn white.
                bitmap.setHasAlpha(true)
                canvas.drawColor(Color.WHITE)
                movie.setTime(time)
                movie.draw(canvas, 0f, 0f)
                bitmap.setHasAlpha(false)
                val name = if (several) "${base}_%03d.${format.extension}".format(index + 1) else "$base.${format.extension}"
                val subfolder = if (several) base else null
                write(context, gif, gifFile, subfolder, name, format) { out ->
                    compress(bitmap, format, out)
                }
                saved++
            }
        } finally {
            bitmap.recycle()
        }
        return saved
    }

    private fun write(
        context: Context,
        gif: Media,
        gifFile: File?,
        subfolder: String?,
        name: String,
        format: ConvertFormat,
        save: (OutputStream) -> Unit,
    ) {
        val parent = gifFile?.parentFile
        if (parent != null) {
            val folder = (if (subfolder != null) File(parent, subfolder) else parent).apply { if (!isDirectory) mkdirs() }
            val file = freeName(folder, name)
            val written = runCatching { file.outputStream().use(save) }
            if (written.isSuccess) {
                MediaScannerConnection.scanFile(context, arrayOf(file.path), arrayOf(format.mimeType), null)
                return
            }
            file.delete()
        }
        // Through MediaStore: the GIF's own folder if Android takes pictures there, else Pictures.
        val resolver = context.contentResolver
        val paths = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            listOf(gif.relativePath, "Pictures/Galleria/").distinct().map { it + (subfolder?.let { s -> "$s/" } ?: "") }
        } else {
            listOf(null)
        }
        var failure: Throwable? = null
        for (path in paths) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, format.mimeType)
                if (path != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) put(MediaStore.MediaColumns.RELATIVE_PATH, path)
            }
            val attempt = runCatching {
                val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
                runCatching { checkNotNull(resolver.openOutputStream(uri)).use(save) }
                    .onFailure { resolver.delete(uri, null, null) }
                    .getOrThrow()
            }
            if (attempt.isSuccess) return
            failure = attempt.exceptionOrNull()
        }
        throw failure ?: IllegalStateException()
    }

    private const val JPG_QUALITY = 95
}
