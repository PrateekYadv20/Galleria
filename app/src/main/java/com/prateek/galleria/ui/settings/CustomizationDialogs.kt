package com.prateek.galleria.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prateek.galleria.R
import com.prateek.galleria.data.model.Album
import com.prateek.galleria.data.settings.AlbumCountStyle
import com.prateek.galleria.data.settings.HeaderTitleSize
import com.prateek.galleria.data.settings.NaturalOrder
import com.prateek.galleria.ui.components.AlbumLabel
import com.prateek.galleria.ui.components.AlbumTileStyle
import com.prateek.galleria.ui.components.CheckOption
import com.prateek.galleria.ui.components.DialogButtons
import com.prateek.galleria.ui.components.DialogSectionTitle
import com.prateek.galleria.ui.components.GlassDialog
import com.prateek.galleria.ui.components.RadioOption

/** Width of the album tile previewed at the top of "Album Thumbnail Style". */
private val PreviewWidth = 150.dp

private val PreviewShape = RoundedCornerShape(14.dp)

/** The example album the previews show. */
private const val EXAMPLE_NAME = "Scytherend, Sezario"
private const val EXAMPLE_COUNT = 18

/** Which of the two looks "Album Thumbnail Style" is showing. */
private enum class StyleTab { ALBUMS, HEADER }

/**
 * "Album Thumbnail Style": two boxy tabs, "Albums page" and "Artwork header", each with one big
 * preview made from the same example photo and only its own options under it — the tile's file
 * count and names, or the header's title size, lines and count. Changes apply on OK.
 */
@Composable
fun BoxScope.AlbumThumbnailStyleDialog(
    visible: Boolean,
    style: AlbumTileStyle,
    onApply: (AlbumTileStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    var pending by remember { mutableStateOf(style) }
    var tab by remember { mutableStateOf(StyleTab.ALBUMS) }
    // Each opening starts from the saved style (a cancelled change is forgotten).
    LaunchedEffect(visible) {
        if (visible) {
            pending = style
            tab = StyleTab.ALBUMS
        }
    }
    val example = painterResource(R.drawable.album_style_example)
    GlassDialog(visible = visible, onDismiss = onDismiss, title = Labels.ALBUM_THUMBNAIL_STYLE) {
        Box(Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
            SegmentedChoice(
                options = listOf(StyleTab.ALBUMS to "Albums page", StyleTab.HEADER to "Artwork header"),
                selected = tab,
                onSelect = { tab = it },
            )
        }
        // The preview, in a box of its own.
        Box(
            Modifier
                .padding(horizontal = 24.dp, vertical = 10.dp)
                .fillMaxWidth()
                .clip(PreviewBoxShape)
                .background(LocalContentColor.current.copy(alpha = 0.06f))
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            when (tab) {
                StyleTab.ALBUMS -> Column(Modifier.width(PreviewWidth)) {
                    Image(
                        example,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(PreviewWidth)
                            .clip(PreviewShape),
                    )
                    AlbumLabel(EXAMPLE_NAME, EXAMPLE_COUNT, pending)
                }
                StyleTab.HEADER -> Box(
                    Modifier
                        .fillMaxWidth()
                        .height(HeaderPreviewHeight)
                        .clip(PreviewShape),
                ) {
                    Image(example, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(Brush.verticalGradient(0.3f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))),
                    )
                    Column(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp),
                    ) {
                        Text(
                            EXAMPLE_NAME,
                            color = Color.White,
                            style = when (pending.headerSize) {
                                HeaderTitleSize.SMALL -> MaterialTheme.typography.titleLarge
                                HeaderTitleSize.MEDIUM -> MaterialTheme.typography.headlineSmall
                                HeaderTitleSize.LARGE -> MaterialTheme.typography.headlineLarge
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = if (pending.nameOneLine) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (pending.headerCount) {
                            Text("$EXAMPLE_COUNT items", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        when (tab) {
            StyleTab.ALBUMS -> {
                DialogSectionTitle("File count")
                Box(Modifier.padding(horizontal = 24.dp)) {
                    SegmentedChoice(
                        options = listOf(
                            AlbumCountStyle.SEPARATE_LINE to "Own line",
                            AlbumCountStyle.BRACKETS to "Brackets",
                            AlbumCountStyle.HIDDEN to "Hidden",
                        ),
                        selected = pending.count,
                        onSelect = { pending = pending.copy(count = it) },
                    )
                }
                DialogSectionTitle("Names")
                CheckOption("Limit long folder titles to 1 line", pending.oneLine, enabled = pending.showName) {
                    pending = pending.copy(oneLine = !pending.oneLine)
                }
                CheckOption("Don't Show Album Name", !pending.showName) {
                    pending = pending.copy(showName = !pending.showName)
                }
            }
            StyleTab.HEADER -> {
                DialogSectionTitle("Title size")
                Box(Modifier.padding(horizontal = 24.dp)) {
                    SegmentedChoice(
                        options = listOf(
                            HeaderTitleSize.SMALL to "Small",
                            HeaderTitleSize.MEDIUM to "Medium",
                            HeaderTitleSize.LARGE to "Large",
                        ),
                        selected = pending.headerSize,
                        onSelect = { pending = pending.copy(headerSize = it) },
                    )
                }
                DialogSectionTitle("Title")
                CheckOption("Limit album names to 1 line", pending.nameOneLine) {
                    pending = pending.copy(nameOneLine = !pending.nameOneLine)
                }
                CheckOption("Show the file count", pending.headerCount) {
                    pending = pending.copy(headerCount = !pending.headerCount)
                }
            }
        }
        DialogButtons {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            TextButton(onClick = {
                onApply(pending)
                onDismiss()
            }) { Text("OK") }
        }
    }
}

/** The box the preview sits in, and the artwork header preview's height. */
private val PreviewBoxShape = RoundedCornerShape(16.dp)
private val HeaderPreviewHeight = 150.dp

/**
 * "Excluded Folders": the folders hidden everywhere in Galleria (every page, album, search and
 * the viewer), each with a button to bring it back. The folder button at the top opens the
 * system's file picker to add one; a folder added there is hidden with every folder inside it.
 * Changes apply at once.
 */
@Composable
fun BoxScope.ExcludedFoldersDialog(
    visible: Boolean,
    /** Every folder with media, for the names of folders excluded by id. */
    folders: List<Album>?,
    excluded: Set<Long>,
    excludedPaths: Set<String>,
    onAdd: () -> Unit,
    onRemoveFolder: (Long) -> Unit,
    onRemovePath: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    GlassDialog(
        visible = visible,
        onDismiss = onDismiss,
        title = Labels.EXCLUDED_FOLDERS,
        titleAction = {
            IconButton(onClick = onAdd) {
                Icon(Icons.Outlined.CreateNewFolder, contentDescription = "Add a folder")
            }
        },
    ) {
        val empty = excluded.isEmpty() && excludedPaths.isEmpty()
        Text(
            if (empty) {
                "No folders are excluded. Add one with the folder button: it and the folders inside it are hidden everywhere in Galleria."
            } else {
                "Hidden everywhere in Galleria, with the folders inside them."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = LocalContentColor.current.copy(alpha = 0.7f),
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        )
        excludedPaths.sortedWith { a, b -> NaturalOrder.compare(a.lowercase(), b.lowercase()) }.forEach { path ->
            val trimmed = path.trimEnd('/')
            ExcludedFolderRow(name = trimmed.substringAfterLast('/'), path = trimmed) { onRemovePath(path) }
        }
        excluded.forEach { id ->
            val folder = folders?.firstOrNull { it.bucketId == id }
            ExcludedFolderRow(
                name = folder?.name ?: "Folder",
                path = folder?.relativePath?.trimEnd('/') ?: "No longer has photos or videos",
            ) { onRemoveFolder(id) }
        }
        DialogButtons {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    }
}

/** An excluded folder: a folder icon, its name and where it is, and a button to stop hiding it. */
@Composable
private fun ExcludedFolderRow(name: String, path: String, onRemove: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 12.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.FolderOff,
            contentDescription = null,
            tint = LocalContentColor.current.copy(alpha = 0.7f),
            modifier = Modifier.size(22.dp),
        )
        Column(
            Modifier
                .weight(1f)
                .padding(start = 16.dp, end = 8.dp),
        ) {
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                path,
                style = MaterialTheme.typography.bodySmall,
                color = LocalContentColor.current.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Close, contentDescription = "Stop excluding $name", modifier = Modifier.size(20.dp))
        }
    }
}
