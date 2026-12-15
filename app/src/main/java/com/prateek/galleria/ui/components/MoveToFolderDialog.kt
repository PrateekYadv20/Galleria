package com.prateek.galleria.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prateek.galleria.data.model.Album
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.theme.onStrongAccent
import com.prateek.galleria.ui.theme.strongAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where "Move to folder" will put the items: an album, an empty folder Galleria made, or a new one. */
private sealed interface MoveTarget {
    data class ToAlbum(val album: Album) : MoveTarget
    data class ToEmpty(val path: String) : MoveTarget
    data object ToNew : MoveTarget
}

/**
 * "Move to folder": the folders moved into lately as big cards first, then a search box and
 * every folder Galleria shows (except the one the items are in), "New folder" and Move at the
 * bottom. Pick one, then Move.
 */
@Composable
fun BoxScope.MoveToFolderDialog(actions: MediaActions) {
    val pending = actions.pendingMove
    val visible = pending != null
    // Keeps the list while the dialog fades out.
    val items = remember { arrayOfNulls<List<Media>>(1) }.also { if (pending != null) it[0] = pending }[0].orEmpty()
    val lists = LocalAppContainer.current.mediaLists
    val context = LocalContext.current
    // Only followed while the dialog is open.
    val albums by produceState<List<Album>?>(null, visible) {
        if (visible) lists.albums.collect { value = it }
    }
    var target by remember { mutableStateOf<MoveTarget?>(null) }
    var query by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    LaunchedEffect(visible) {
        if (visible) {
            target = null
            query = ""
            newName = ""
        }
    }
    val from = items.map { it.bucketId }.toSet()
    val folders = albums.orEmpty().filterNot { from.size == 1 && it.bucketId in from }
    // Looked up on a background thread (it checks the folders on disk).
    val empty by produceState(emptyList<String>(), albums, visible) {
        val known = albums
        value = if (visible && known != null) {
            withContext(Dispatchers.IO) { CreatedFolders.emptyOnes(context, known.mapTo(HashSet()) { it.relativePath }) }
        } else {
            emptyList()
        }
    }
    val recent = remember(folders, visible) {
        if (!visible) {
            emptyList()
        } else {
            RecentFolders.get(context).mapNotNull { path -> folders.firstOrNull { it.relativePath == path } }.take(3)
        }
    }
    val q = query.trim()
    val shownFolders = folders.filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) || it.relativePath.contains(q, ignoreCase = true) }
    val shownEmpty = empty.filter { q.isEmpty() || it.contains(q, ignoreCase = true) }
    val source = items.firstOrNull()?.takeIf { from.size == 1 }?.bucketName
    val count = items.size

    GlassDialog(
        visible = visible,
        onDismiss = actions::cancelMove,
        title = if (count == 1) "Move 1 item" else "Move $count items",
        titleAction = {
            IconButton(onClick = actions::cancelMove) { Icon(Icons.Filled.Close, contentDescription = "Close") }
        },
    ) {
        // The dialog's own text colour (light on dark glass, dark on light), not the screen's.
        val content = LocalContentColor.current
        if (source != null) {
            Text(
                "From $source",
                fontSize = 14.sp,
                color = content.copy(alpha = 0.6f),
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 6.dp),
            )
        }
        if (recent.isNotEmpty() && q.isEmpty()) {
            DialogSectionTitle("Recent")
            Row(
                Modifier
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                recent.forEach { album ->
                    val on = (target as? MoveTarget.ToAlbum)?.album?.bucketId == album.bucketId
                    RecentCard(album, on, Modifier.weight(1f)) { target = MoveTarget.ToAlbum(album) }
                }
                repeat(3 - recent.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(12.dp))
        }
        // Search, or (after New folder) the new folder's name.
        val naming = target == MoveTarget.ToNew
        val focus = remember { FocusRequester() }
        LaunchedEffect(naming) { if (naming) runCatching { focus.requestFocus() } }
        Row(
            Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(content.copy(alpha = 0.08f))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                if (naming) Icons.Outlined.CreateNewFolder else Icons.Outlined.Search,
                contentDescription = null,
                tint = content.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp),
            )
            Box(Modifier.weight(1f)) {
                val value = if (naming) newName else query
                if (value.isEmpty()) {
                    Text(if (naming) "New folder name (in Pictures)" else "Search folders", fontSize = 15.sp, color = content.copy(alpha = 0.5f), maxLines = 1)
                }
                BasicTextField(
                    value = value,
                    onValueChange = { if (naming) newName = it.replace("/", "").take(60) else query = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = content, fontSize = 15.sp),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.strongAccent),
                    keyboardOptions = KeyboardOptions(
                        capitalization = if (naming) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        if (albums != null && shownFolders.isEmpty() && shownEmpty.isEmpty() && !naming) {
            Text(
                if (q.isEmpty()) "There are no other folders yet" else "No folders match “$q”",
                fontSize = 15.sp,
                color = content.copy(alpha = 0.6f),
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }
        LazyColumn(Modifier.heightIn(max = 300.dp)) {
            items(shownEmpty, key = { "new:$it" }, contentType = { "folder" }) { path ->
                PickRow(
                    title = path.trimEnd('/').substringAfterLast('/'),
                    subtitle = "Empty · ${path.trimEnd('/')}",
                    cover = null,
                    selected = (target as? MoveTarget.ToEmpty)?.path == path,
                ) { target = MoveTarget.ToEmpty(path) }
            }
            items(shownFolders, key = { it.bucketId }, contentType = { "folder" }) { album ->
                val items = if (album.count == 1) "1 item" else "${album.count} items"
                PickRow(
                    title = album.name,
                    subtitle = "$items · ${album.relativePath.trimEnd('/')}",
                    cover = album.cover,
                    selected = (target as? MoveTarget.ToAlbum)?.album?.bucketId == album.bucketId,
                ) { target = MoveTarget.ToAlbum(album) }
            }
        }
        Row(
            Modifier
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 8.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val picked = target
            BoxyButton(
                text = "New folder",
                primary = false,
                // Alone, it takes the whole row; Move joins it once there's somewhere to move to.
                modifier = if (picked == null) Modifier.weight(1f) else Modifier,
            ) { target = MoveTarget.ToNew }
            val ready = when (picked) {
                null -> false
                MoveTarget.ToNew -> newName.isNotBlank()
                else -> true
            }
            val label = when (picked) {
                is MoveTarget.ToAlbum -> "Move to ${picked.album.name}"
                is MoveTarget.ToEmpty -> "Move to ${picked.path.trimEnd('/').substringAfterLast('/')}"
                MoveTarget.ToNew -> if (newName.isBlank()) "Name the folder" else "Move to ${newName.trim()}"
                null -> ""
            }
            if (picked != null) BoxyButton(text = label, primary = ready, modifier = Modifier.weight(1f)) {
                when (picked) {
                    is MoveTarget.ToAlbum -> actions.moveTo(picked.album)
                    is MoveTarget.ToEmpty -> actions.moveToFolder(picked.path)
                    MoveTarget.ToNew -> if (newName.isNotBlank()) actions.moveToNewFolder(newName)
                    null -> Unit
                }
            }
        }
    }
}

/** A folder moved into lately: its cover as a wide box, the name under it. */
@Composable
private fun RecentCard(album: Album, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val content = LocalContentColor.current
    val accent = MaterialTheme.colorScheme.strongAccent
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(content.copy(alpha = 0.08f))
            .border(2.dp, if (selected) accent else Color.Transparent, RoundedCornerShape(14.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.4f)
                .clip(RoundedCornerShape(9.dp)),
        ) {
            MediaThumbnail(album.cover, Modifier.fillMaxWidth(), badges = false)
        }
        Text(album.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** One folder in the list: cover (or a folder icon), name, the line under it, a check when picked. */
@Composable
private fun PickRow(title: String, subtitle: String, cover: Media?, selected: Boolean, onClick: () -> Unit) {
    val content = LocalContentColor.current
    val theme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) content.copy(alpha = 0.08f) else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (cover != null) {
            MediaThumbnail(cover, Modifier.size(46.dp), shape = RoundedCornerShape(12.dp), badges = false)
        } else {
            Box(
                Modifier
                    .size(46.dp)
                    .background(content.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(22.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 13.sp, lineHeight = 17.sp, color = content.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (selected) {
            Box(
                Modifier
                    .size(24.dp)
                    .background(theme.strongAccent, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = "Picked", tint = theme.onStrongAccent, modifier = Modifier.size(15.dp))
            }
        }
    }
}

/** The dialog's boxy buttons: filled in the palette's strong colour when [primary]. */
@Composable
private fun BoxyButton(text: String, primary: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val theme = MaterialTheme.colorScheme
    val content = LocalContentColor.current
    Box(
        modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (primary) theme.strongAccent else content.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (primary) theme.onStrongAccent else content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
