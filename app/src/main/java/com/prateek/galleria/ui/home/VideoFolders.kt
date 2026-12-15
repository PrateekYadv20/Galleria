package com.prateek.galleria.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalLayoutDirection
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.ui.components.AlbumLabel
import com.prateek.galleria.ui.components.AlbumTileStyle
import com.prateek.galleria.ui.components.FolderRow
import com.prateek.galleria.ui.components.ListItemMetrics
import com.prateek.galleria.ui.components.MediaThumbnail
import com.prateek.galleria.ui.selection.pinchColumns
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.settings.NaturalOrder
import com.prateek.galleria.data.settings.SortBy
import com.prateek.galleria.data.settings.SortOrder
import com.prateek.galleria.ui.theme.strongAccent
import com.prateek.galleria.util.formatLongDateTime

/** One folder on the Videos page's Folders tab: the videos in it, and when it last changed. */
@Immutable
data class VideoFolder(
    val bucketId: Long,
    val name: String,
    val count: Int,
    /** The newest video's date (ms): taken, or modified when the order goes by that. */
    val latest: Long,
    /** All its videos together (bytes). */
    val size: Long,
    /** Its newest video (in the tab's order), for the grid's cover. */
    val cover: Media? = null,
)

/**
 * The folders [videos] are in, in the Folders tab's [sort]: by name (natural order: "Clip 2"
 * before "Clip 10"), by their newest video's date, or by how much they hold.
 */
fun videoFoldersOf(videos: List<Media>, sort: SortOrder): List<VideoFolder> {
    val folders = videos.groupBy { it.bucketId }.map { (bucketId, items) ->
        VideoFolder(
            bucketId = bucketId,
            name = items.first().bucketName.ifBlank { "Internal storage" },
            count = items.size,
            latest = items.maxOf { sort.dateOf(it) },
            size = items.sumOf { it.size },
            cover = items.maxByOrNull { sort.dateOf(it) },
        )
    }
    val byName = compareBy(NaturalOrder) { folder: VideoFolder -> folder.name.lowercase() }
    val base = when (sort.by) {
        SortBy.NAME -> byName
        SortBy.SIZE -> compareBy { it.size }
        SortBy.DATE_TAKEN, SortBy.DATE_MODIFIED -> compareBy<VideoFolder> { it.latest }
    }
    return folders.sortedWith((if (sort.descending) base.reversed() else base).then(byName))
}

/** "November 6, 2026 at 8:09 AM – 3 items" (the date as the full screen viewer's top bar shows it). */
private fun folderSubtitle(folder: VideoFolder): String {
    val items = if (folder.count == 1) "1 item" else "${folder.count} items"
    return "${formatLongDateTime(folder.latest)} – $items"
}

/**
 * The Videos page's Folders tab: every folder with videos in it, as a file manager lists them —
 * a folder icon, the name, when it last changed and how many videos it holds, and a chevron.
 * A one-column grid, so the top bar hides with it on scroll just as with the video grid.
 */
@Composable
fun VideoFolderList(
    folders: List<VideoFolder>,
    state: LazyGridState,
    contentPadding: PaddingValues,
    /** "Item Size" (Customizations). */
    itemSize: Int,
    onOpen: (VideoFolder) -> Unit,
) {
    val metrics = ListItemMetrics.of(itemSize)
    LazyVerticalGrid(
        columns = GridCells.Fixed(1),
        state = state,
        contentPadding = contentPadding,
        modifier = Modifier.fillMaxSize(),
    ) {
        items(folders, key = { it.bucketId }, contentType = { "folder" }) { folder ->
            FolderRow(
                title = folder.name,
                subtitle = folderSubtitle(folder),
                metrics = metrics,
                onClick = { onOpen(folder) },
            ) { iconModifier -> FolderIcon(iconModifier) }
        }
    }
}

/**
 * The Folders tab with "Change View Type" set to grid: each folder as a cover (its newest video)
 * with its name and count under it, like the Albums page, in its column count (pinch too).
 */
@Composable
fun VideoFolderGrid(
    folders: List<VideoFolder>,
    state: LazyGridState,
    contentPadding: PaddingValues,
    columns: Int,
    style: AlbumTileStyle,
    onColumnsChange: (Int) -> Unit,
    onOpen: (VideoFolder) -> Unit,
) {
    val direction = LocalLayoutDirection.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = state,
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(direction) + 12.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            end = contentPadding.calculateEndPadding(direction) + 12.dp,
            bottom = contentPadding.calculateBottomPadding(),
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .pinchColumns(columns, GallerySettings.ALBUM_COLUMN_RANGE, onColumnsChange),
    ) {
        items(folders, key = { it.bucketId }, contentType = { "folder" }) { folder ->
            Column(Modifier.clickable { onOpen(folder) }) {
                val cover = folder.cover
                if (cover != null) {
                    MediaThumbnail(cover, shape = RoundedCornerShape(14.dp), badges = false)
                } else {
                    FolderIcon(Modifier.fillMaxWidth().aspectRatio(1f))
                }
                AlbumLabel(folder.name, folder.count, style)
            }
        }
    }
}

/**
 * A rounded folder: a darker back with its tab, and the front over it. Grey from the theme's
 * outline colour, so it takes on the Material You tint along with the rest of the app.
 */
@Composable
fun FolderIcon(modifier: Modifier = Modifier) {
    // Grey with a touch of the palette's (or Material You's) accent, so it matches the app.
    val colors = MaterialTheme.colorScheme
    val front = lerp(colors.outline, colors.strongAccent, 0.3f)
    val back = lerp(front, Color.Black, 0.28f)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // The folder is a little wider than tall, centred in the box.
        val top = h * 0.12f
        val bottom = h * 0.88f
        val r = CornerRadius(w * 0.09f)
        // Back, with the tab sticking up at its top left.
        drawRoundRect(back, topLeft = Offset(0f, top), size = Size(w * 0.44f, h * 0.22f), cornerRadius = r)
        drawRoundRect(back, topLeft = Offset(0f, top + h * 0.08f), size = Size(w, bottom - top - h * 0.08f), cornerRadius = r)
        // Front.
        drawRoundRect(front, topLeft = Offset(0f, top + h * 0.2f), size = Size(w, bottom - top - h * 0.2f), cornerRadius = r)
    }
}
