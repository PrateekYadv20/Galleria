package com.prateek.galleria.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.prateek.galleria.R
import com.prateek.galleria.data.settings.MediaBackground
import com.prateek.galleria.ui.theme.strongAccent
import com.prateek.galleria.ui.viewer.GradientBackdrop

private val PreviewShape = RoundedCornerShape(12.dp)

/** Tall enough that the square sample photo leaves room above and below it, where the background shows. */
private val PreviewHeight = 236.dp

/**
 * "Media Background" as two pictures side by side: the same photo on plain black (Default) and
 * over its own colours (Blur), the Blur one drawn exactly as fullscreen media draws it. The photo
 * is a colourful sample bundled with the app, so the difference always shows. The chosen one has
 * a border and a tick.
 */
@Composable
fun MediaBackgroundCards(selected: MediaBackground, onSelect: (MediaBackground) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(MediaBackground.DEFAULT to "Default", MediaBackground.BLUR to "Blur").forEach { (style, label) ->
            BackgroundCard(
                style = style,
                label = label,
                selected = style == selected,
                onClick = { onSelect(style) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BackgroundCard(
    style: MediaBackground,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = MaterialTheme.colorScheme
    val border by animateColorAsState(
        if (selected) theme.strongAccent else theme.outlineVariant.copy(alpha = 0.5f),
        tween(200),
        label = "background-border",
    )
    Column(
        modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(PreviewHeight)
                .clip(PreviewShape)
                .background(Color.Black)
                .border(2.dp, border, PreviewShape),
            contentAlignment = Alignment.Center,
        ) {
            if (style == MediaBackground.BLUR) {
                GradientBackdrop(R.drawable.media_background_sample, key = R.drawable.media_background_sample)
            }
            Image(
                painterResource(R.drawable.media_background_sample),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            )
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(22.dp)
                        .background(theme.onSurface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = theme.surface, modifier = Modifier.size(14.dp))
                }
            }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = theme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
