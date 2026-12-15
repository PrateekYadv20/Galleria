package com.prateek.galleria.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.prateek.galleria.data.model.MediaKind
import com.prateek.galleria.data.settings.AlbumSort
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.data.settings.Grouping
import com.prateek.galleria.data.settings.MediaView
import com.prateek.galleria.data.settings.SortBy
import com.prateek.galleria.ui.theme.onStrongAccent
import com.prateek.galleria.ui.theme.strongAccent

private typealias SettingsChange = ((GallerySettings) -> GallerySettings) -> Unit

/**
 * "Media Order" for photo grids: the order, then "Sort by" and "Group by" as drop-downs, and
 * (for a folder) "This Folder Only". Changes apply immediately.
 *
 * @param thisFolderOnly `null` hides the tick box (grids that aren't one folder).
 */
@Composable
fun BoxScope.MediaOrderDialog(
    visible: Boolean,
    view: MediaView,
    /** The ✓: the order chosen, and whether "This Album Only" is ticked (false without the option). */
    onApply: (view: MediaView, albumOnly: Boolean) -> Unit,
    onDismiss: () -> Unit,
    /** The "Group by" choices; none leaves "Group by" out (and the grouping as it is). */
    groupings: List<Grouping> = Grouping.entries,
    /** "This Album Only", ticked or not; null leaves the option out (the Galleria page). */
    albumOnly: Boolean? = null,
) {
    // Which drop-down is open; each opening of the dialog starts with both closed.
    var open by remember { mutableStateOf<String?>(null) }
    // Choices are only tried out here; the ✓ at the top right applies them, closing without it
    // leaves the page as it was. Each opening starts from what is saved.
    var pending by remember { mutableStateOf(view) }
    var pendingOwn by remember { mutableStateOf(albumOnly) }
    LaunchedEffect(visible) {
        if (visible) {
            open = null
            pending = view
            pendingOwn = albumOnly
        }
    }
    val apply = {
        onApply(pending, pendingOwn == true)
        onDismiss()
    }
    GlassDialog(
        visible = visible,
        onDismiss = onDismiss,
        title = "Media Order",
        titleAction = { ApplyButton(onClick = apply) },
    ) {
        val (desc, asc) = pending.sort.by.orderLabels
        RadioOption(desc, pending.sort.descending) { pending = pending.copy(sort = pending.sort.copy(descending = true)) }
        RadioOption(asc, !pending.sort.descending) { pending = pending.copy(sort = pending.sort.copy(descending = false)) }
        DialogSectionTitle("Sort by")
        DropdownField(
            value = pending.sort.by,
            options = SortBy.entries,
            label = { it.label },
            expanded = open == SORT,
            onExpandedChange = { open = if (it) SORT else null },
            onSelect = { by -> pending = pending.copy(sort = pending.sort.copy(by = by)) },
        )
        if (groupings.isNotEmpty()) {
            DialogSectionTitle("Group by")
            DropdownField(
                value = pending.grouping,
                options = groupings,
                label = { it.label },
                expanded = open == GROUP,
                onExpandedChange = { open = if (it) GROUP else null },
                onSelect = { g -> pending = pending.copy(grouping = g) },
            )
        }
        val own = pendingOwn
        if (own != null) {
            // Same row as the order choices above (same insets, same 20dp mark), so the box
            // lines up exactly under their circles.
            Spacer(Modifier.height(12.dp))
            CheckOption("This Album Only", own) { pendingOwn = !own }
        }
    }
}

/** The ✓ in a dialog's title: a round accent button that applies what was chosen. */
@Composable
fun ApplyButton(onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.strongAccent
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(accent)
            .clickable(onClickLabel = "Apply", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Check, contentDescription = "Apply", tint = MaterialTheme.colorScheme.onStrongAccent, modifier = Modifier.size(22.dp))
    }
}

private const val SORT = "sort"
private const val GROUP = "group"

/**
 * A drop-down inside a [GlassDialog]: the current choice with an arrow; tapping it unfolds the
 * choices right below (pushing the rest down), and picking one folds it back up.
 */
@Composable
private fun <T> DropdownField(
    value: T,
    options: List<T>,
    label: (T) -> String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (T) -> Unit,
) {
    val arrow by animateFloatAsState(if (expanded) 180f else 0f, tween(200), label = "dropdown-arrow")
    val field = LocalContentColor.current.copy(alpha = 0.08f)
    Column(Modifier.padding(horizontal = 24.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(field)
                .clickable { onExpandedChange(!expanded) }
                .padding(start = 14.dp, end = 8.dp)
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label(value), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = if (expanded) "Close" else "Open",
                modifier = Modifier.graphicsLayer { rotationZ = arrow },
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(200), expandFrom = Alignment.Top) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(160), shrinkTowards = Alignment.Top) + fadeOut(tween(120)),
        ) {
            Column(
                Modifier
                    .padding(top = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(field)
                    .padding(vertical = 4.dp),
            ) {
                options.forEach { option ->
                    val selected = option == value
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = selected, role = Role.RadioButton) {
                                onSelect(option)
                                onExpandedChange(false)
                            }
                            .padding(horizontal = 14.dp)
                            .height(44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label(option), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        if (selected) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = "Current",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** "Sort by" for the Albums page. */
@Composable
fun BoxScope.AlbumSortDialog(
    visible: Boolean,
    settings: GallerySettings,
    onChange: SettingsChange,
    onDismiss: () -> Unit,
) {
    GlassDialog(visible = visible, onDismiss = onDismiss, title = "Sort albums by") {
        AlbumSort.entries.forEach { sort ->
            RadioOption(sort.label, settings.albumSort == sort) {
                onChange { it.copy(albumSort = sort) }
                onDismiss()
            }
        }
    }
}

/**
 * "Filter media": tick the kinds of item to show (at least one). The ticks apply on OK, to every
 * grid and the viewer.
 */
@Composable
fun BoxScope.FilterMediaDialog(
    visible: Boolean,
    shown: Set<MediaKind>,
    onApply: (Set<MediaKind>) -> Unit,
    onDismiss: () -> Unit,
) {
    var pending by remember { mutableStateOf(shown) }
    // Each opening starts from what is shown now (a cancelled change is forgotten).
    LaunchedEffect(visible) {
        if (visible) pending = shown
    }
    GlassDialog(visible = visible, onDismiss = onDismiss, title = "Filter media") {
        MediaKind.entries.forEach { kind ->
            CheckOption(kind.label, kind in pending) {
                pending = if (kind in pending) pending - kind else pending + kind
            }
        }
        DialogButtons {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            TextButton(
                onClick = {
                    onApply(pending)
                    onDismiss()
                },
                enabled = pending.isNotEmpty(),
            ) { Text("OK") }
        }
    }
}

/** "Group by" on the Videos page's All tab: anything but by file type (they're all videos). */
val VideoGroupings: List<Grouping> = Grouping.entries - Grouping.FILE_TYPE

/** "Group by" on the Videos page's Folders tab and inside its folders: by date at most. */
val VideoFolderGroupings: List<Grouping> = listOf(Grouping.NONE, Grouping.DAY, Grouping.MONTH, Grouping.YEAR)

/**
 * "Change View Type" inside a Videos page folder: a list (thumbnail, name, date and size) or the
 * grid (with the artwork header, as Settings shows album artwork).
 */
@Composable
fun BoxScope.ViewTypeDialog(
    visible: Boolean,
    list: Boolean,
    onSelect: (list: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    GlassDialog(visible = visible, onDismiss = onDismiss, title = "Change View Type") {
        RadioOption("List", list) {
            onSelect(true)
            onDismiss()
        }
        RadioOption("Grid", !list) {
            onSelect(false)
            onDismiss()
        }
    }
}

/** "Album artwork": the default (the album's top item) or one picked from the album. */
@Composable
fun BoxScope.AlbumArtworkDialog(
    visible: Boolean,
    chosen: Boolean,
    onUseDefault: () -> Unit,
    onSelect: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlassDialog(visible = visible, onDismiss = onDismiss, title = "Album artwork") {
        RadioOption("Default artwork", !chosen) {
            onUseDefault()
            onDismiss()
        }
        RadioOption("Select artwork", chosen) {
            onDismiss()
            onSelect()
        }
    }
}

/**
 * "Column count": picks a value from [range] and closes. With [onSelectForAll] (inside an album)
 * an "Apply to all" box sits at the bottom; ticked, the pick goes to every album instead of just
 * this one.
 */
@Composable
fun BoxScope.ColumnCountDialog(
    visible: Boolean,
    current: Int,
    range: IntRange,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    onSelectForAll: ((Int) -> Unit)? = null,
) {
    var applyToAll by remember { mutableStateOf(false) }
    // Each opening starts unticked, so a count only spreads to every album when asked to.
    LaunchedEffect(visible) {
        if (visible) applyToAll = false
    }
    GlassDialog(visible = visible, onDismiss = onDismiss, title = "Column count") {
        range.forEach { n ->
            RadioOption(if (n == 1) "1 column" else "$n columns", current == n) {
                if (applyToAll && onSelectForAll != null) onSelectForAll(n) else onSelect(n)
                onDismiss()
            }
        }
        if (onSelectForAll != null) {
            // Same row insets as the counts above, so the box lines up under their circles.
            Spacer(Modifier.height(12.dp))
            CheckOption("Apply to all", applyToAll) { applyToAll = !applyToAll }
        }
    }
}

private val SortBy.label: String
    get() = when (this) {
        SortBy.DATE_TAKEN -> "Date taken"
        SortBy.DATE_MODIFIED -> "Date modified"
        SortBy.NAME -> "Name"
        SortBy.SIZE -> "Size"
    }

private val SortBy.orderLabels: Pair<String, String>
    get() = when (this) {
        SortBy.DATE_TAKEN, SortBy.DATE_MODIFIED -> "Newest first" to "Oldest first"
        SortBy.NAME -> "Z to A" to "A to Z"
        SortBy.SIZE -> "Largest first" to "Smallest first"
    }

private val Grouping.label: String
    get() = when (this) {
        Grouping.NONE -> "None"
        Grouping.DAY -> "Day"
        Grouping.MONTH -> "Month"
        Grouping.YEAR -> "Year"
        Grouping.FILE_TYPE -> "File type"
        Grouping.EXTENSION -> "Extension"
        Grouping.FOLDER -> "Folder"
    }

private val MediaKind.label: String
    get() = when (this) {
        MediaKind.IMAGES -> "Images"
        MediaKind.VIDEOS -> "Videos"
        MediaKind.GIFS -> "GIFs"
    }

private val AlbumSort.label: String
    get() = when (this) {
        AlbumSort.LATEST -> "Recent"
        AlbumSort.NAME -> "Name"
        AlbumSort.COUNT -> "Item count"
    }
