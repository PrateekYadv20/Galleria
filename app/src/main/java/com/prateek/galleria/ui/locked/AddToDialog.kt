package com.prateek.galleria.ui.locked

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prateek.galleria.data.locked.LockTarget
import com.prateek.galleria.data.locked.LockedAlbum
import com.prateek.galleria.data.locked.LockedStore
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.components.GlassDialog
import com.prateek.galleria.ui.theme.onStrongAccent
import com.prateek.galleria.ui.theme.strongAccent

/** What "Add to" has picked: one of the fixed choices, an album already in Lock Folder, or a new one. */
private sealed interface Choice {
    data object Default : Choice
    data object Own : Choice
    data class Album(val name: String) : Choice
    data object New : Choice
}

/**
 * "Add to": where in Lock Folder the [items] go. Default folder (all in one album), Own folder
 * (an album named like each item's folder now; picked for whole albums), any album already here,
 * or a new one named on the spot. OK moves them.
 */
@Composable
fun BoxScope.AddToDialog(
    visible: Boolean,
    items: List<Media>,
    fromAlbums: Boolean,
    albums: List<LockedAlbum>,
    onDismiss: () -> Unit,
    onConfirm: (LockTarget) -> Unit,
) {
    var choice by remember { mutableStateOf<Choice>(Choice.Default) }
    var newName by remember { mutableStateOf("") }
    LaunchedEffect(visible) {
        if (visible) {
            choice = if (fromAlbums) Choice.Own else Choice.Default
            newName = ""
        }
    }
    val folders = remember(items) { items.map(LockedStore::folderNameOf).distinct() }
    val others = albums.filterNot { it.name.equals(LockedStore.DEFAULT_ALBUM, ignoreCase = true) }

    GlassDialog(
        visible = visible,
        onDismiss = onDismiss,
        title = "Add to",
        titleAction = {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Close")
            }
        },
    ) {
        Text(
            "${countOf(items)} · hidden from other apps and your file manager",
            fontSize = 14.sp,
            color = LocalContentColor.current.copy(alpha = 0.6f),
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        )
        Column(
            Modifier
                .heightIn(max = 300.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            ChoiceRow("Default folder", subtitle = null, selected = choice == Choice.Default) { choice = Choice.Default }
            ChoiceRow("Own folder", subtitle = folderSummary(folders), selected = choice == Choice.Own) { choice = Choice.Own }
            others.forEach { album ->
                val mine = Choice.Album(album.name)
                ChoiceRow(album.name, subtitle = countOf(album.media), selected = choice == mine) { choice = mine }
            }
        }
        HorizontalDivider(
            color = LocalContentColor.current.copy(alpha = 0.1f),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        NewFolderRow(
            editing = choice == Choice.New,
            name = newName,
            onNameChange = { newName = it },
            onStart = { choice = Choice.New },
        )
        val ready = choice != Choice.New || newName.isNotBlank()
        Button(
            onClick = {
                onConfirm(
                    when (val picked = choice) {
                        Choice.Default -> LockTarget.Default
                        Choice.Own -> LockTarget.OwnFolders
                        is Choice.Album -> LockTarget.Named(picked.name)
                        Choice.New -> LockTarget.Named(newName.trim())
                    },
                )
            },
            enabled = ready,
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.strongAccent,
                contentColor = MaterialTheme.colorScheme.onStrongAccent,
            ),
            modifier = Modifier
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 8.dp)
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text("OK", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** "Camera", "Camera, Screenshots" or "Camera, Screenshots and 3 more". */
private fun folderSummary(folders: List<String>): String? = when (folders.size) {
    0 -> null
    1, 2 -> folders.joinToString(", ")
    else -> "${folders.take(2).joinToString(", ")} and ${folders.size - 2} more"
}

@Composable
private fun ChoiceRow(label: String, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.strongAccent
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = accent),
            modifier = Modifier.padding(8.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                label,
                fontSize = 17.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) accent else LocalContentColor.current,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    fontSize = 13.sp,
                    color = LocalContentColor.current.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** "+ New folder"; tapped, it becomes the place to type the new album's name. */
@Composable
private fun NewFolderRow(editing: Boolean, name: String, onNameChange: (String) -> Unit, onStart: () -> Unit) {
    val content = LocalContentColor.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(editing) { if (editing) runCatching { focus.requestFocus() } }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = !editing, onClick = onStart)
            .padding(horizontal = 24.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .background(content.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = content.copy(alpha = 0.7f))
        }
        if (!editing) {
            Text("New folder", fontSize = 17.sp)
        } else {
            Box(
                Modifier
                    .weight(1f)
                    .background(content.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                if (name.isEmpty()) Text("Folder name", fontSize = 17.sp, color = content.copy(alpha = 0.5f))
                BasicTextField(
                    value = name,
                    onValueChange = { onNameChange(it.replace("/", "").take(MAX_NAME)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = content, fontSize = 17.sp),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.strongAccent),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus),
                )
            }
        }
    }
}

/** Longest name a new Lock Folder album takes. */
private const val MAX_NAME = 60
