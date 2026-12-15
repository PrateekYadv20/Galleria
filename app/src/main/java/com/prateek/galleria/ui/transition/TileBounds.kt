package com.prateek.galleria.ui.transition

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.toSize

/**
 * Where each grid tile is on screen (window coordinates, by media id), so the viewer can grow
 * out of the tile that was tapped and shrink back into the tile of the item it closes on.
 *
 * A plain map of each tile's layout coordinates, not snapshot state: grids re-place tiles on
 * every scroll frame, which costs only a reference update here, and the window position is
 * worked out only when the viewer asks — while its open/close animation redraws every frame anyway.
 */
@Stable
class TileBounds {
    private val tiles = HashMap<Long, LayoutCoordinates>()

    /** The tile the viewer is flying into or out of; the grid leaves it blank meanwhile. */
    var hiddenId by mutableStateOf<Long?>(null)

    fun put(id: Long, coordinates: LayoutCoordinates) {
        tiles[id] = coordinates
    }

    fun remove(id: Long, coordinates: LayoutCoordinates? = null) {
        if (coordinates == null || tiles[id] === coordinates) tiles.remove(id)
    }

    /** The tile of [id] in window coordinates while it's laid out; null when it isn't. */
    fun get(id: Long): Rect? {
        val coordinates = tiles[id]?.takeIf { it.isAttached } ?: return null
        return Rect(coordinates.positionInWindow(), coordinates.size.toSize())
    }
}

val LocalTileBounds = staticCompositionLocalOf { TileBounds() }

/**
 * Reports this tile's place to [LocalTileBounds] (unclipped, so a tile half under a bar still
 * reports its full square) and blanks it while the viewer animates into or out of it.
 */
@Composable
fun Modifier.trackTileBounds(id: Long): Modifier {
    val bounds = LocalTileBounds.current
    DisposableEffect(bounds, id) { onDispose { bounds.remove(id) } }
    return this
        .onPlaced { bounds.put(id, it) }
        // Skips drawing rather than adding a layer to every tile.
        .drawWithContent { if (bounds.hiddenId != id) drawContent() }
}
