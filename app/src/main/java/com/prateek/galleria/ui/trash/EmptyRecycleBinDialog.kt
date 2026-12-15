package com.prateek.galleria.ui.trash

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.components.DialogButtons
import com.prateek.galleria.ui.components.GlassDialog
import com.prateek.galleria.util.formatSize

/**
 * "Empty Recycle Bin": asks before everything in the bin is deleted for good. Always asks (also
 * with "Skip Confirmation Dialogs" on), since it can't be undone. Used by the recycle bin's
 * "Empty" button and by Settings → Recycle bin.
 */
@Composable
fun BoxScope.EmptyRecycleBinDialog(
    visible: Boolean,
    items: List<Media>,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    // Keep the last count while the dialog fades out (the bin empties underneath it).
    val shown = remember { arrayOfNulls<List<Media>>(1) }
    if (visible) shown[0] = items
    val what = shown[0].orEmpty()
    GlassDialog(visible = visible, onDismiss = onDismiss, title = "Empty Recycle Bin?") {
        Text(
            emptyBinQuestion(what),
            style = MaterialTheme.typography.bodyMedium,
            color = LocalContentColor.current.copy(alpha = 0.8f),
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 4.dp),
        )
        DialogButtons {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            TextButton(onClick = onConfirm) {
                Text("Delete forever", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
            }
        }
    }
}

private fun emptyBinQuestion(items: List<Media>): String {
    val count = if (items.size == 1) "1 item" else "${items.size} items"
    return "$count (${formatSize(items.sumOf { it.size })}) will be permanently deleted. This can't be undone."
}
