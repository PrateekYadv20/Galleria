package com.prateek.galleria.ui.viewer

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.ui.graphics.vector.ImageVector
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.settings.ViewerAction
import com.prateek.galleria.ui.components.MediaActions
import com.prateek.galleria.ui.components.canConvert
import com.prateek.galleria.ui.components.GalleriaIcons

/** The action's name, as in Settings → "Visible button actions" and the viewer's ⋮ menu. */
val ViewerAction.label: String
    get() = when (this) {
        ViewerAction.SHARE -> "Share"
        ViewerAction.FAVORITE -> "Toggle favorite"
        ViewerAction.PROPERTIES -> "Properties"
        ViewerAction.DELETE -> "Delete"
        ViewerAction.EDIT -> "Edit"
        ViewerAction.ROTATE -> "Rotate"
        ViewerAction.RENAME -> "Rename"
        ViewerAction.MOVE -> "Move to folder"
        ViewerAction.CONVERT -> "Convert"
        ViewerAction.SET_AS -> "Set as"
        ViewerAction.SCREENSHOT -> "Screenshot"
    }

/** Icon for the shortcut button (the favourite button draws its own animated heart). */
internal val ViewerAction.icon: ImageVector?
    get() = when (this) {
        ViewerAction.SHARE -> Icons.Outlined.Share
        ViewerAction.FAVORITE -> null
        ViewerAction.PROPERTIES -> Icons.Outlined.Info
        ViewerAction.DELETE -> Icons.Outlined.Delete
        ViewerAction.EDIT -> Icons.Outlined.Edit
        ViewerAction.ROTATE -> Icons.AutoMirrored.Outlined.RotateRight
        ViewerAction.RENAME -> Icons.Outlined.DriveFileRenameOutline
        ViewerAction.MOVE -> Icons.AutoMirrored.Outlined.DriveFileMove
        ViewerAction.CONVERT -> Icons.Outlined.Transform
        ViewerAction.SET_AS -> Icons.Outlined.Wallpaper
        ViewerAction.SCREENSHOT -> GalleriaIcons.FrameCapture
    }

/** Whether [action] can be used on [media] (on this Android version). */
internal fun ViewerAction.worksOn(media: Media, actions: MediaActions): Boolean = when {
    // Lock Folder items are private files: nothing may hand them to other apps or MediaStore.
    media.isLocked -> this == ViewerAction.PROPERTIES || (this == ViewerAction.ROTATE && !media.isVideo)
    else -> worksOnLibrary(media, actions)
}

private fun ViewerAction.worksOnLibrary(media: Media, actions: MediaActions): Boolean = when (this) {
    ViewerAction.FAVORITE, ViewerAction.DELETE, ViewerAction.RENAME, ViewerAction.MOVE -> actions.canModify
    // Turns the photo on screen (a quarter turn clockwise per tap), like twisting it with two fingers.
    ViewerAction.ROTATE -> !media.isVideo
    ViewerAction.SET_AS -> !media.isVideo
    // Photos and GIFs (not videos or vector drawings): saves a copy as PNG, JPG or GIF.
    ViewerAction.CONVERT -> canConvert(media)
    ViewerAction.SCREENSHOT -> media.isVideo && canScreenshotVideos
    else -> true
}

/** The label for this item in the ⋮ menu, where it reads as a command. */
internal fun ViewerAction.menuLabel(media: Media, actions: MediaActions): String = when (this) {
    ViewerAction.FAVORITE -> if (media.isFavorite) "Remove from favorites" else "Add to favorites"
    ViewerAction.DELETE -> if (actions.deletesToRecycleBin) "Move to recycle bin" else "Delete"
    else -> label
}
