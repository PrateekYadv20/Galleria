package com.prateek.galleria.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prateek.galleria.data.settings.ThemePalette
import com.prateek.galleria.ui.theme.colors
import com.prateek.galleria.ui.theme.strongAccent
import com.prateek.galleria.ui.theme.title

private val TileShape = RoundedCornerShape(14.dp)
private val BandShape = RoundedCornerShape(10.dp)
private const val COLUMNS = 3

/**
 * "Color Palette": every palette as a box of its own colour bands (accent, a softer tone, the
 * box colour) in the current light or dark theme, three to a row, with its name. The chosen one
 * has a border and a tick, and the app takes it at once. Off while Material You is on.
 */
@Composable
fun PaletteGrid(
    selected: ThemePalette,
    /** False while Material You decides the colours. */
    enabled: Boolean,
    dark: Boolean,
    onSelect: (ThemePalette) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            // The row around it already insets it from the card's edges.
            .padding(top = 4.dp)
            .alpha(if (enabled) 1f else 0.45f),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ThemePalette.entries.chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { palette ->
                    PaletteTile(
                        palette = palette,
                        selected = palette == selected,
                        enabled = enabled,
                        dark = dark,
                        onClick = { onSelect(palette) },
                        modifier = Modifier.weight(1f),
                    )
                }
                // Keeps a short last row's boxes the same width as the rest.
                repeat(COLUMNS - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun PaletteTile(
    palette: ThemePalette,
    selected: Boolean,
    enabled: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val own = palette.colors(dark)
    val theme = MaterialTheme.colorScheme
    val border by animateColorAsState(
        if (selected) theme.strongAccent else Color.Transparent,
        tween(200),
        label = "palette-border",
    )
    Box(
        modifier
            .clip(TileShape)
            .background(theme.background)
            .border(2.dp, border, TileShape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
    ) {
        Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .clip(BandShape),
            ) {
                Box(Modifier.fillMaxWidth().weight(3f).background(own.strongAccent))
                Box(Modifier.fillMaxWidth().weight(2f).background(own.secondaryContainer))
                Box(Modifier.fillMaxWidth().weight(1f).background(own.surfaceContainer))
            }
            Text(
                palette.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = theme.onSurface,
                maxLines = 1,
                modifier = Modifier.padding(start = 2.dp, bottom = 2.dp),
            )
        }
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(11.dp)
                    .size(22.dp)
                    .background(theme.onSurface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = theme.surface, modifier = Modifier.size(14.dp))
            }
        }
    }
}
