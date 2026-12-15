package com.prateek.galleria.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prateek.galleria.data.settings.AlbumCountStyle
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.data.settings.HeaderTitleSize

/** "Album Thumbnail Style": what an album tile writes under its cover. */
@Immutable
data class AlbumTileStyle(
    val count: AlbumCountStyle = AlbumCountStyle.SEPARATE_LINE,
    /** "Limit long folder titles to 1 line". */
    val oneLine: Boolean = true,
    /** Off with "Don't Show Album Name". */
    val showName: Boolean = true,
    /** "Limit album names to 1 line": the name over an album page's artwork. */
    val nameOneLine: Boolean = true,
    /** "Title size" of that name. */
    val headerSize: HeaderTitleSize = HeaderTitleSize.MEDIUM,
    /** "Show the file count" under that name. */
    val headerCount: Boolean = true,
) {
    companion object {
        fun of(settings: GallerySettings) = AlbumTileStyle(
            settings.albumCountStyle,
            settings.albumTitleOneLine,
            settings.showAlbumName,
            settings.albumNameOneLine,
            settings.headerTitleSize,
            settings.headerShowCount,
        )
    }
}

/** Most lines a long album name wraps to when it isn't limited to one. */
private const val LONG_TITLE_LINES = 3

private fun itemCount(count: Int) = if (count == 1) "1 item" else "$count items"

/** The title and the line under it for an album tile (either can be missing). */
internal fun albumLabelLines(name: String, count: Int, style: AlbumTileStyle): Pair<String?, String?> {
    val title = when {
        !style.showName -> null
        style.count == AlbumCountStyle.BRACKETS -> "$name ($count)"
        else -> name
    }
    val subtitle = when {
        style.count == AlbumCountStyle.HIDDEN -> null
        // Without the name the count stands alone, written out, whichever count style is chosen.
        !style.showName || style.count == AlbumCountStyle.SEPARATE_LINE -> itemCount(count)
        else -> null
    }
    return title to subtitle
}

/**
 * The text under an album tile's cover, as [style] says: "Camera" over "18 items", "Camera (18)"
 * or just "Camera"; without the name, only the count ("18 items"), or nothing.
 */
@Composable
fun AlbumLabel(name: String, count: Int, style: AlbumTileStyle, modifier: Modifier = Modifier) {
    val (title, subtitle) = albumLabelLines(name, count, style)
    if (title == null && subtitle == null) return
    // Spaced like the reference: the name sits close under the cover and the count close under
    // the name (tighter line heights than the styles' own).
    Column(modifier.padding(top = 5.5.dp, start = 2.dp)) {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall.copy(lineHeight = 16.sp),
                maxLines = if (style.oneLine) 1 else LONG_TITLE_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium.copy(lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
