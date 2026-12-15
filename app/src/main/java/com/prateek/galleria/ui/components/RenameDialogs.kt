package com.prateek.galleria.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.util.BatchRename
import com.prateek.galleria.util.isValidNameText

/**
 * "Rename" for a selection in a grid: one item gets the usual [RenameDialog], several get
 * [BatchRenameDialog]. Opened by [MediaActions.rename].
 */
@Composable
fun BoxScope.RenameSelectionDialog(actions: MediaActions) {
    val items = actions.pendingRename
    RenameDialog(
        media = items?.singleOrNull(),
        onRename = { name -> actions.renameTo(BatchRename.NUMBERED, name) },
        onDismiss = actions::cancelRename,
    )
    BatchRenameDialog(
        count = items?.takeIf { it.size > 1 }?.size ?: 0,
        onRename = actions::renameTo,
        onDismiss = actions::cancelRename,
    )
}

/** "Rename": the file name only; its extension isn't shown and is kept as it is. */
@Composable
fun BoxScope.RenameDialog(media: Media?, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(TextFieldValue()) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(media?.id) {
        if (media == null) return@LaunchedEffect
        val base = media.name.substringBeforeLast('.')
        text = TextFieldValue(base, TextRange(0, base.length))
        focus.requestFocus()
    }
    val valid = isValidNameText(text.text)
    val confirm = {
        if (valid) {
            onRename(text.text)
            onDismiss()
        }
    }
    GlassDialog(visible = media != null, onDismiss = onDismiss, title = "Rename") {
        NameField(
            value = text,
            onValueChange = { text = it },
            onDone = confirm,
            focus = focus,
        )
        DialogButtons {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            TextButton(onClick = confirm, enabled = valid) { Text("OK") }
        }
    }
}

/** "New Folder" (an album's ⋮ menu): a name for a folder inside the open album's folder. */
@Composable
fun BoxScope.NewFolderDialog(actions: MediaActions) {
    val visible = actions.pendingNewFolder != null
    var text by remember { mutableStateOf(TextFieldValue()) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        text = TextFieldValue()
        focus.requestFocus()
    }
    val valid = isValidNameText(text.text)
    val confirm = {
        if (valid) actions.createFolder(text.text)
    }
    GlassDialog(visible = visible, onDismiss = actions::cancelNewFolder, title = "New folder") {
        NameField(
            value = text,
            onValueChange = { text = it },
            onDone = confirm,
            focus = focus,
            placeholder = "Folder name",
        )
        DialogButtons {
            TextButton(onClick = actions::cancelNewFolder) { Text("Cancel") }
            TextButton(onClick = confirm, enabled = valid) { Text("Create") }
        }
    }
}

/**
 * "Rename" for several items: a full rename, numbered from the top item down ("Name (1)",
 * "Name (2)"…), or text added after or before each file name. Extensions are always kept.
 * Shown while [count] > 0.
 */
@Composable
fun BoxScope.BatchRenameDialog(count: Int, onRename: (BatchRename, String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(TextFieldValue()) }
    var mode by remember { mutableStateOf(BatchRename.NUMBERED) }
    val focus = remember { FocusRequester() }
    val visible = count > 0
    // Keeps the title's count while the dialog animates away.
    var shownCount by remember { mutableIntStateOf(count) }
    if (visible) shownCount = count
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        text = TextFieldValue()
        mode = BatchRename.NUMBERED
        focus.requestFocus()
    }
    val valid = isValidNameText(text.text)
    val confirm = {
        if (valid) {
            onRename(mode, text.text)
            onDismiss()
        }
    }
    GlassDialog(visible = visible, onDismiss = onDismiss, title = "Rename $shownCount items") {
        NameField(
            value = text,
            onValueChange = { text = it },
            onDone = confirm,
            focus = focus,
            placeholder = if (mode == BatchRename.NUMBERED) "New name" else "Text to add",
        )
        Spacer(Modifier.height(8.dp))
        RadioOption("Full Rename", mode == BatchRename.NUMBERED) { mode = BatchRename.NUMBERED }
        RadioOption("Add text after filenames", mode == BatchRename.ADD_AFTER) { mode = BatchRename.ADD_AFTER }
        RadioOption("Add text before filenames", mode == BatchRename.ADD_BEFORE) { mode = BatchRename.ADD_BEFORE }
        DialogButtons {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            TextButton(onClick = confirm, enabled = valid) { Text("OK") }
        }
    }
}

/** The name box of the rename dialogs. */
@Composable
private fun NameField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onDone: () -> Unit,
    focus: FocusRequester,
    placeholder: String? = null,
) {
    Row(
        Modifier
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (placeholder != null && value.text.isEmpty()) {
                Text(
                    placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = LocalContentColor.current.copy(alpha = 0.5f),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = LocalContentColor.current),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus),
            )
        }
    }
}
