package com.prateek.galleria.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.util.formatSize
import com.prateek.galleria.util.shortName

/**
 * Galleria's delete confirmation, on frosted glass: the question with the file name (or count)
 * and size, "Do not ask again in this session", "Skip the Recycle Bin, Permanently Delete"
 * (only when deleting goes to the recycle bin), and No / Yes. Place it in an overlay that fills
 * the screen; it shows while [MediaActions.pendingDelete] is set.
 */
@Composable
fun BoxScope.DeleteConfirmDialog(actions: MediaActions) {
    val pending = actions.pendingDelete
    val visible = pending != null
    // Keep showing the last request while the dialog fades out.
    val lastItems = remember { arrayOfNulls<List<Media>>(1) }
    if (pending != null) lastItems[0] = pending
    val items = lastItems[0].orEmpty()
    val toRecycleBin = actions.deletesToRecycleBin
    // Keyed on the request (not on visibility) so the ticks don't flip back while fading out.
    var dontAskAgain by remember(items) { mutableStateOf(false) }
    var skipRecycleBin by remember(items) { mutableStateOf(false) }

    BackHandler(enabled = visible) { actions.cancelDelete() }
    AnimatedVisibility(visible = visible, enter = fadeIn(tween(150)), exit = fadeOut(tween(150)), modifier = Modifier.matchParentSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.25f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { actions.cancelDelete() },
        )
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + scaleIn(tween(200), initialScale = 0.9f),
        exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.95f),
        modifier = Modifier
            .align(Alignment.Center)
            .padding(horizontal = 10.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides glassContentColor()) {
            Column(
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .glassPanel(RoundedCornerShape(24.dp))
                    // Swallow taps so they don't reach the dismiss scrim.
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(top = 24.dp, bottom = 4.dp),
            ) {
                Text(
                    deleteQuestion(items, toRecycleBin),
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 20.sp),
                    modifier = Modifier.padding(horizontal = 28.dp),
                )
                Spacer(Modifier.height(16.dp))
                CheckRow("Do not ask again in this session", dontAskAgain) { dontAskAgain = it }
                if (toRecycleBin) {
                    CheckRow("Skip the Recycle Bin, Permanently Delete", skipRecycleBin) { skipRecycleBin = it }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                ) {
                    TextButton(onClick = { actions.cancelDelete() }) {
                        Text("No", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                    }
                    // Same colours as every delete dialog: blue to back out, red to delete.
                    TextButton(onClick = { actions.confirmDelete(dontAskAgain, toRecycleBin && skipRecycleBin) }) {
                        Text("Yes", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

private fun deleteQuestion(items: List<Media>, toRecycleBin: Boolean): String {
    val size = formatSize(items.sumOf { it.size })
    val what = if (items.size == 1) "\"${shortName(items[0].name)}\" ($size)" else "${items.size} items ($size)"
    return if (toRecycleBin) {
        "Are you sure you want to move $what into the Recycle Bin?"
    } else {
        "Are you sure you want to permanently delete $what?"
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(start = 28.dp, end = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
