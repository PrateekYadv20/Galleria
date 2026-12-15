package com.prateek.galleria.ui.viewer

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.components.systemBarsAndCutout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage

/** A photo or video another app asked Galleria to open ("Default App for Photos" / "for Videos"). */
data class ExternalOpen(val uri: Uri, val mimeType: String?, val newIntent: Boolean = false) {
    val isVideo: Boolean get() = mimeType?.startsWith("video/") == true

    companion object {
        /** The file an ACTION_VIEW intent asks to open, or null for any other intent. */
        fun from(intent: Intent?, newIntent: Boolean = false): ExternalOpen? {
            val data = intent?.data
            if (intent?.action != Intent.ACTION_VIEW || data == null) return null
            return ExternalOpen(data, intent.type, newIntent)
        }
    }
}

/**
 * The item in Galleria's own library that [open] points at, so it can be shown in its album with
 * everything the viewer offers: by its MediaStore id when the link is MediaStore's (or a document
 * MediaStore can translate), else by file name and size. Null when the library doesn't have it.
 */
suspend fun locateExternal(context: Context, open: ExternalOpen, library: List<Media>): Media? = withContext(Dispatchers.IO) {
    val uri = open.uri
    fun byId(id: Long?) = id?.let { wanted -> library.firstOrNull { it.id == wanted } }
    if (uri.authority == MediaStore.AUTHORITY) {
        byId(runCatching { ContentUris.parseId(uri) }.getOrNull())?.let { return@withContext it }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val media = runCatching { MediaStore.getMediaUri(context, uri) }.getOrNull()
        byId(media?.let { runCatching { ContentUris.parseId(it) }.getOrNull() })?.let { return@withContext it }
    }
    val (name, size) = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (!c.moveToFirst()) return@use null
            val name = c.getString(0)
            val size = if (c.isNull(1)) -1L else c.getLong(1)
            name to size
        }
    }.getOrNull() ?: return@withContext null
    if (name.isNullOrEmpty()) return@withContext null
    val named = library.filter { it.name == name }
    named.firstOrNull { size >= 0 && it.size == size } ?: named.singleOrNull()
}

/**
 * A file Galleria's library doesn't have (an attachment in another app's storage, say), shown on
 * its own: photos zoom like in the viewer, videos play with a tap to pause.
 */
@Composable
fun ExternalViewerScreen(open: ExternalOpen, onBack: () -> Unit) {
    val context = LocalContext.current
    var chrome by remember { mutableStateOf(true) }
    val name by produceState<String?>(null, open.uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.query(open.uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull()
        } ?: open.uri.lastPathSegment?.substringAfterLast('/')
    }
    ViewerSystemBars(visible = chrome)
    // "Keep Screen Awake", as in the viewer.
    val settings by LocalAppContainer.current.settings.state.collectAsStateWithLifecycle()
    if (!open.isVideo) KeepScreenAwake { settings.keepAwakeImages }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (open.isVideo) {
            ExternalVideo(open.uri, keepAwake = settings.keepAwakeVideos, onTap = { chrome = !chrome })
        } else {
            ZoomableAsyncImage(
                model = open.uri,
                contentDescription = name,
                modifier = Modifier.fillMaxSize(),
                onClick = { chrome = !chrome },
            )
        }
        AnimatedVisibility(
            visible = chrome,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                    .windowInsetsPadding(WindowInsets.systemBarsAndCutout().only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text(
                    name.orEmpty(),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp, end = 16.dp),
                )
            }
        }
    }
}

/** The video at [uri], playing at once and looping; a tap pauses (and shows the controls). */
@Composable
private fun ExternalVideo(uri: Uri, keepAwake: Boolean, onTap: () -> Unit) {
    val holder = rememberViewerVideoPlayer()
    val player = remember { holder.get() }
    var playing by remember { mutableStateOf(true) }
    val keep by rememberUpdatedState(keepAwake)
    KeepScreenAwake { keep || playing }
    var size by remember { mutableStateOf<Size?>(null) }
    DisposableEffect(player, uri) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                displaySize(videoSize)?.let { size = it }
            }
        }
        player.addListener(listener)
        player.setMediaItem(MediaItem.fromUri(uri))
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.prepare()
        player.play()
        onDispose { player.removeListener(listener) }
    }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { onTap() } },
    ) {
        // Sized to the video's shape, so the picture isn't stretched to the screen.
        VideoSurface(
            player,
            onView = {},
            modifier = Modifier
                .align(Alignment.Center)
                .then(size?.let { Modifier.aspectRatio(it.width / it.height) } ?: Modifier.fillMaxSize()),
        )
        IconButton(
            onClick = { if (player.isPlaying) player.pause() else player.play() },
            modifier = Modifier
                .align(Alignment.Center)
                .size(64.dp)
                .background(Color.Black.copy(alpha = 0.35f), CircleShape),
        ) {
            Icon(
                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (playing) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(36.dp),
            )
        }
    }
}
