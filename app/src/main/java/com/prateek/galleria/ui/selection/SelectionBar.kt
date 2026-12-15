package com.prateek.galleria.ui.selection

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.HeartBroken
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.components.GlassMenu
import com.prateek.galleria.ui.components.GlassMenuItem
import com.prateek.galleria.ui.components.GlassTopBar
import com.prateek.galleria.ui.components.MediaActions
import com.prateek.galleria.ui.components.canConvert

/** How long the normal and selection top bars take to cross-fade (from the reference recording). */
const val SELECTION_BAR_FADE_MS = 220

/**
 * Cross-fades between a screen's normal top bar and its selection bar, as in the reference:
 * the icons of one fade out while the other's fade in, in place.
 */
@Composable
fun SelectionBarSwitcher(
    selecting: Boolean,
    selectionBar: @Composable () -> Unit,
    normalBar: @Composable () -> Unit,
) {
    Crossfade(targetState = selecting, animationSpec = tween(SELECTION_BAR_FADE_MS), label = "top-bar") { active ->
        if (active) selectionBar() else normalBar()
    }
}

/**
 * Top bar while items are selected: back arrow, "selected / total", the screen's actions and a
 * ⋮ menu (see [SelectionMenu]). Back exits selection.
 */
@Composable
fun SelectionTopBar(
    selection: SelectionState,
    total: Int,
    actions: @Composable RowScope.() -> Unit,
) {
    BackHandler(enabled = selection.isActive) { selection.clear() }
    // Keep showing the last count while the bar fades out after the selection is cleared.
    val shown = remember { mutableIntStateOf(1) }
    if (selection.count > 0) shown.intValue = selection.count
    GlassTopBar(
        title = "${shown.intValue} / $total",
        navigationIcon = {
            IconButton(onClick = selection::clear) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Clear selection")
            }
        },
        actions = {
            actions()
            IconButton(onClick = { selection.menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "More options")
            }
        },
    )
}

/**
 * The selection bar's ⋮ menu: "Select all" plus [extra] items (built when the menu opens, so
 * they can depend on what is selected). Place it in the screen's overlay.
 */
@Composable
fun BoxScope.SelectionMenu(
    selection: SelectionState,
    allIds: () -> Set<Long>,
    extra: () -> List<GlassMenuItem> = { emptyList() },
) {
    val visible = selection.menuOpen && selection.isActive
    // Built once per opening and kept while the menu fades out, so it doesn't change size.
    val items = remember { mutableStateOf(emptyList<GlassMenuItem>()) }
    if (visible && items.value.isEmpty()) {
        items.value = listOf(GlassMenuItem("Select all", Icons.Outlined.SelectAll) { selection.set(allIds()) }) + extra()
    }
    GlassMenu(
        visible = visible,
        onDismiss = { selection.menuOpen = false },
        items = items.value,
        onHidden = { items.value = emptyList() },
    )
}

/** Delete and share for the current selection, in the reference's order. */
@Composable
fun RowScope.StandardSelectionActions(
    selected: () -> List<Media>,
    actions: MediaActions,
) {
    if (actions.canModify) {
        IconButton(onClick = { actions.delete(selected()) }) {
            Icon(
                Icons.Outlined.Delete,
                contentDescription = if (actions.deletesToRecycleBin) "Move to recycle bin" else "Delete",
            )
        }
    }
    IconButton(onClick = { actions.share(selected()) }) {
        Icon(Icons.Outlined.Share, contentDescription = "Share")
    }
}

/**
 * ⋮ menu items for a normal selection: add to (or, if all are already, remove from) favourites,
 * move to another folder, move to Lock Folder, and rename (one item, or several at once).
 */
fun selectionMenuItems(selected: () -> List<Media>, actions: MediaActions): List<GlassMenuItem> {
    if (!actions.canModify) return emptyList()
    val items = selected()
    val allFavorite = items.isNotEmpty() && items.all { it.isFavorite }
    return listOfNotNull(
        GlassMenuItem(
            if (allFavorite) "Remove from favorites" else "Add to favorites",
            if (allFavorite) Icons.Outlined.HeartBroken else Icons.Outlined.FavoriteBorder,
        ) {
            actions.setFavorite(selected(), favorite = !allFavorite)
        },
        GlassMenuItem("Move to folder", Icons.AutoMirrored.Outlined.DriveFileMove) { actions.move(selected()) },
        GlassMenuItem("Move to Lock Folder", Icons.Outlined.Lock) { actions.askLockFolder(selected()) },
        GlassMenuItem("Rename", Icons.Outlined.DriveFileRenameOutline) { actions.rename(selected()) },
        // Only with photos or GIFs picked (so never on the Videos pages): saved as PNG, JPG or GIF.
        if (items.any(::canConvert)) {
            GlassMenuItem("Convert", Icons.Outlined.Transform) { actions.convert(selected()) }
        } else {
            null
        },
    )
}
