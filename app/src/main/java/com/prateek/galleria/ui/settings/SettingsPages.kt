package com.prateek.galleria.ui.settings

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The option pages behind the main Settings page, in the order of the "Settings Page Order" list,
 * with every option they hold in page order (for search).
 */
enum class SettingsPage(
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val options: List<String>,
) {
    APPEARANCE(
        title = "Appearance",
        summary = "Theme, background, font and icon",
        icon = Icons.Outlined.Palette,
        options = listOf(
            Labels.APP_THEME,
            Labels.MEDIA_BACKGROUND,
            Labels.MATERIAL_YOU,
            Labels.EXTRA_DARK,
            Labels.COLOR_PALETTE,
            Labels.APP_FONT,
            Labels.APP_ICON,
        ),
    ),
    CUSTOMIZATIONS(
        title = "Customizations",
        summary = "Top bar, albums and media",
        icon = Icons.Outlined.DashboardCustomize,
        options = listOf(
            Labels.HIDE_TOP_BAR,
            Labels.SHOW_TOP_BAR_COUNT,
            Labels.ANIMATED_TITLE,
            Labels.ALBUM_THUMBNAIL_STYLE,
            Labels.ITEM_SIZE,
            Labels.ANIMATE_GIFS,
            Labels.SHOW_ARTWORK,
            Labels.EXCLUDED_FOLDERS,
            Labels.HIGH_PERFORMANCE,
        ),
    ),
    FULLSCREEN(
        title = "Fullscreen Media",
        summary = "Gestures, rotation and buttons",
        icon = Icons.Outlined.Fullscreen,
        options = listOf(
            Labels.SIDE_TAPS,
            Labels.DOWN_TO_CLOSE,
            Labels.UP_FOR_INFO,
            Labels.ROTATE,
            Labels.ONE_TO_ONE,
            Labels.PULL_TO_REFRESH,
            Labels.AUTO_HIDE_UI,
            Labels.ROTATE_BY,
            Labels.KEEP_SCREEN_AWAKE,
            Labels.SHORTCUT_BUTTONS,
            Labels.SHORTCUT_ACTIONS,
            Labels.VIEWER_MENU_SETTINGS,
        ),
    ),
    VIDEOS(
        title = "Videos",
        summary = "Playback, ambient glow and tap action",
        icon = Icons.Outlined.PlayCircle,
        options = listOf(
            Labels.AUTOPLAY,
            Labels.REMEMBER_POSITION,
            Labels.LOOP,
            Labels.HIDE_PROGRESS_BAR,
            Labels.DOUBLE_TAP_SKIP,
            Labels.AMBIENT_GLOW,
            Labels.VIDEO_TAP,
            Labels.KEEP_SCREEN_AWAKE,
            Labels.AUTO_ROTATE,
        ),
    ),
    RECYCLE_BIN(
        title = "Recycle Bin",
        summary = "Deleting, albums page and cleanup",
        icon = Icons.Outlined.Delete,
        options = listOf(
            Labels.MOVE_TO_BIN,
            Labels.SKIP_CONFIRMATION,
            Labels.DELETE_EMPTY_FOLDERS,
            Labels.SHOW_BIN,
            Labels.BIN_LAST,
            Labels.EMPTY_BIN,
        ),
    ),
    ;

    /** The recycle bin is Android's own trash, available from Android 11. */
    val available: Boolean
        get() = this != RECYCLE_BIN || Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
}

/** Option labels, shared by the pages and the search. */
object Labels {
    const val DEFAULT_PHOTOS_APP = "Default App for Photos"
    const val DEFAULT_VIDEOS_APP = "Default App for Videos"
    const val APP_THEME = "App theme"
    const val MEDIA_BACKGROUND = "Media Background"
    const val MATERIAL_YOU = "Use system Material You"
    const val EXTRA_DARK = "Use extra dark colors"
    const val COLOR_PALETTE = "Color Palette"
    const val APP_FONT = "App Font"
    const val SELECT_FONT_FILE = "Select font file"
    const val APP_ICON = "App icon"
    const val HIDE_TOP_BAR = "Hide the top bar when scrolling"
    const val SHOW_TOP_BAR_COUNT = "Show the Count on Top Bar"
    const val ANIMATED_TITLE = "Animated Title"
    const val ALBUM_THUMBNAIL_STYLE = "Album Thumbnail Style"
    const val ITEM_SIZE = "Item Size"
    const val ANIMATE_GIFS = "Animate GIF Thumbnails"
    const val SHOW_ARTWORK = "Show the album artwork header"
    const val EXCLUDED_FOLDERS = "Excluded Folders"
    const val HIGH_PERFORMANCE = "High Performance Usage"
    const val AUTOPLAY = "Play videos automatically"
    const val REMEMBER_POSITION = "Remember last video playback position"
    const val LOOP = "Loop videos"
    const val HIDE_PROGRESS_BAR = "Completely Hide Progress Bar"
    const val DOUBLE_TAP_SKIP = "Double-tap to skip"
    const val AMBIENT_GLOW = "Ambient Glow"
    const val VIDEO_TAP = "On video tap"
    const val SIDE_TAPS = "Allow instantly changing media by clicking on screen sides"
    const val DOWN_TO_CLOSE = "Allow closing the fullscreen view with a down gesture"
    const val UP_FOR_INFO = "Swipe up to show info"
    const val ROTATE = "Allow rotating images with gestures"
    const val ONE_TO_ONE = "Allow 1:1 zooming in with double taps"
    const val PULL_TO_REFRESH = "Enable Pull-To-Refresh"
    const val AUTO_HIDE_UI = "Automatically hide UI"
    const val KEEP_SCREEN_AWAKE = "Keep Screen Awake"
    const val AUTO_ROTATE = "Auto Rotate"
    const val ROTATE_BY = "Rotate fullscreen media"
    const val SHORTCUT_BUTTONS = "Show shortcut buttons at the bottom"
    const val SHORTCUT_ACTIONS = "Visible button actions"
    const val VIEWER_MENU_SETTINGS = "Show Settings in Three Dots Menu"
    const val MOVE_TO_BIN = "Move deleted items to recycle bin"
    const val SKIP_CONFIRMATION = "Skip Confirmation Dialogs"
    const val DELETE_EMPTY_FOLDERS = "Delete Empty Folders after removing their media"
    const val SHOW_BIN = "Show the recycle bin on the albums page"
    const val BIN_LAST = "Show the recycle bin as the last album"
    const val EMPTY_BIN = "Empty Recycle Bin"
}
