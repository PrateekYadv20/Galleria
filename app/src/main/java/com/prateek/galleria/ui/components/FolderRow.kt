package com.prateek.galleria.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prateek.galleria.ui.theme.onStrongAccent
import com.prateek.galleria.ui.theme.strongAccent

/**
 * "Item Size": how big a folder or album row is in list view. Step 0 is a folder's own media
 * list (44dp thumbnail, 16sp name); each step up adds a little to the picture, the text and the
 * space around them, to a still comfortable largest size at step 4.
 */
@Immutable
data class ListItemMetrics(val thumb: Dp, val title: TextUnit, val subtitle: TextUnit, val padding: Dp) {
    companion object {
        fun of(level: Int): ListItemMetrics {
            val step = level.coerceIn(0, 4)
            return ListItemMetrics(
                thumb = (44 + step * 10).dp,
                title = (16f + step * 1.5f).sp,
                subtitle = (12f + step).sp,
                padding = (10 + step * 2).dp,
            )
        }
    }
}

/**
 * A folder or album in a list, as a file manager lists them: [leading] (a cover or folder icon,
 * at the thumbnail size), the name, a grey line, and a chevron — or, while picking, a ring that
 * fills with a check.
 */
@Composable
fun FolderRow(
    title: String,
    subtitle: String?,
    metrics: ListItemMetrics,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    /** null outside picking; otherwise whether this one is picked. */
    selected: Boolean? = null,
    leading: @Composable (Modifier) -> Unit,
) {
    val theme = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .then(if (selected == true) Modifier.background(theme.strongAccent.copy(alpha = 0.14f)) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 20.dp, end = 12.dp, top = metrics.padding, bottom = metrics.padding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading(Modifier.size(metrics.thumb))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = metrics.title,
                lineHeight = metrics.title * 1.3f,
                fontWeight = FontWeight.Medium,
                color = theme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    fontSize = metrics.subtitle,
                    lineHeight = metrics.subtitle * 1.35f,
                    color = theme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        when (selected) {
            null -> Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = theme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp).size(24.dp),
            )
            true -> Box(
                Modifier
                    .padding(start = 8.dp)
                    .size(24.dp)
                    .background(theme.strongAccent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = theme.onStrongAccent, modifier = Modifier.size(16.dp))
            }
            false -> Box(
                Modifier
                    .padding(start = 8.dp)
                    .size(24.dp)
                    .border(1.5.dp, theme.outline, CircleShape)
                    .background(Color.Transparent),
            )
        }
    }
}
