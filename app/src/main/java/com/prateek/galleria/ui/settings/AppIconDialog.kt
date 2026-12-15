package com.prateek.galleria.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prateek.galleria.R
import com.prateek.galleria.data.settings.AppIcon
import com.prateek.galleria.ui.components.GlassDialog

/** "App icon": Dark, Blue and White side by side as the launcher shows them; tapping one switches to it. */
@Composable
fun BoxScope.AppIconDialog(
    visible: Boolean,
    current: AppIcon,
    onSelect: (AppIcon) -> Unit,
    onDismiss: () -> Unit,
) {
    GlassDialog(visible = visible, onDismiss = onDismiss, title = Labels.APP_ICON) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            AppIcon.entries.forEach { icon ->
                IconChoice(icon, selected = icon == current) { onSelect(icon) }
            }
        }
        Text(
            "The home screen may take a few seconds to update.",
            style = MaterialTheme.typography.bodySmall,
            color = LocalContentColor.current.copy(alpha = 0.65f),
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp),
        )
    }
}

@Composable
private fun IconChoice(icon: AppIcon, selected: Boolean, onClick: () -> Unit) {
    val background = icon.background
    Column(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .border(2.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, IconShape)
                .padding(5.dp)
                .size(PreviewSize)
                .clip(PreviewShape),
            contentAlignment = Alignment.Center,
        ) {
            // The launcher shows the middle 72 of the layer's 108dp (the artwork is all in it).
            val layerSize = PreviewSize * 108 / 72
            Image(painterResource(background), null, Modifier.requiredSize(layerSize), contentScale = ContentScale.FillBounds)
        }
        Text(
            icon.label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

private val PreviewSize = 58.dp
private val PreviewShape = RoundedCornerShape(16.dp)
private val IconShape = RoundedCornerShape(21.dp)

private val AppIcon.background: Int
    get() = when (this) {
        AppIcon.DARK -> R.mipmap.ic_launcher_background
        AppIcon.BLUE -> R.mipmap.ic_launcher_blue_background
        AppIcon.WHITE -> R.mipmap.ic_launcher_white_background
    }
