package com.prateek.galleria.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FolderDelete
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Gif
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LinearScale
import androidx.compose.material.icons.outlined.LowPriority
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Rotate90DegreesCcw
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.SmartButton
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.SwipeDown
import androidx.compose.material.icons.outlined.SwipeUp
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.WebAsset
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prateek.galleria.data.model.Album
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.settings.AppFont
import com.prateek.galleria.data.settings.AppIcons
import com.prateek.galleria.data.settings.FullscreenRotation
import com.prateek.galleria.data.settings.GallerySettings
import com.prateek.galleria.data.settings.NaturalOrder
import com.prateek.galleria.data.settings.ThemeMode
import com.prateek.galleria.data.settings.VideoTapAction
import com.prateek.galleria.data.settings.ViewerAction
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.appViewModel
import com.prateek.galleria.ui.components.AlbumTileStyle
import com.prateek.galleria.ui.components.CheckOption
import com.prateek.galleria.ui.components.DialogButtons
import com.prateek.galleria.ui.components.GlassDialog
import com.prateek.galleria.ui.components.RadioOption
import com.prateek.galleria.ui.components.rememberMediaActions
import com.prateek.galleria.ui.permission.SpecialAccess
import com.prateek.galleria.ui.permission.rememberMissingAccess
import com.prateek.galleria.ui.theme.CustomFonts
import com.prateek.galleria.ui.theme.isDarkTheme
import com.prateek.galleria.ui.theme.supportsDynamicColor
import com.prateek.galleria.ui.trash.EmptyRecycleBinDialog
import com.prateek.galleria.ui.trash.RecycleBinViewModel
import com.prateek.galleria.ui.viewer.label
import com.prateek.galleria.util.folderPathOf
import com.prateek.galleria.util.formatSize
import kotlinx.coroutines.launch

/** One option page; rows look like the reference "Appearance" screenshot (icon, title, grey line, control). */
@Composable
fun SettingsPageScreen(page: SettingsPage, onBack: () -> Unit) {
    val repo = LocalAppContainer.current.settings
    val settings by repo.state.collectAsStateWithLifecycle()
    var videoTapDialog by rememberSaveable { mutableStateOf(false) }
    var shortcutsDialog by rememberSaveable { mutableStateOf(false) }
    var rotationDialog by rememberSaveable { mutableStateOf(false) }
    var fontDialog by rememberSaveable { mutableStateOf(false) }
    var emptyBinDialog by rememberSaveable { mutableStateOf(false) }
    var iconDialog by rememberSaveable { mutableStateOf(false) }
    var skipDialog by rememberSaveable { mutableStateOf(false) }
    var thumbnailStyleDialog by rememberSaveable { mutableStateOf(false) }
    var excludedDialog by rememberSaveable { mutableStateOf(false) }
    // The launcher entry that's enabled is the source of truth for the app icon.
    val context = LocalContext.current
    var appIcon by remember { mutableStateOf(AppIcons.current(context)) }
    fun update(change: (GallerySettings) -> GallerySettings) = repo.update(change)
    // Only the recycle bin page looks into the bin (for "Empty Recycle Bin").
    val binItems: List<Media>? = if (page == SettingsPage.RECYCLE_BIN) {
        val bin = appViewModel { c, _ -> RecycleBinViewModel(c.mediaRepository) }
        bin.items.collectAsStateWithLifecycle().value
    } else {
        null
    }
    val actions = rememberMediaActions()
    val container = LocalAppContainer.current
    // Every folder with media (excluded ones too), for Album Thumbnail Style and Excluded Folders.
    val folders: List<Album>? = if (page == SettingsPage.CUSTOMIZATIONS) {
        val all by container.mediaRepository.albums.collectAsStateWithLifecycle()
        remember(all) { all?.sortedWith { a, b -> NaturalOrder.compare(a.name, b.name) } }
    } else {
        null
    }
    // "Delete Empty Folders" removes folders itself, which takes All files access.
    val allFilesAccess = page != SettingsPage.RECYCLE_BIN || SpecialAccess.ALL_FILES !in rememberMissingAccess()
    val scope = rememberCoroutineScope()
    // "Select font file": any file (font files often have no font type); checked on import.
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val imported = CustomFonts.import(context, uri)
            if (imported == null) {
                Toast.makeText(context, "That file isn't a font Galleria can use", Toast.LENGTH_SHORT).show()
            } else {
                update { it.copy(appFont = AppFont.CUSTOM, customFontFile = imported.file, customFontName = imported.name) }
            }
        }
    }

    // "Excluded Folders": a folder picked in the system's file picker.
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree == null) return@rememberLauncherForActivityResult
        when (val path = folderPathOf(tree)) {
            null -> Toast.makeText(context, "Pick a folder on the phone's storage", Toast.LENGTH_SHORT).show()
            "" -> Toast.makeText(context, "Pick a folder, not the whole storage", Toast.LENGTH_SHORT).show()
            else -> update { s ->
                // Already hidden by a folder it's inside: nothing to add.
                if (s.excludedPaths.any { path.startsWith(it, ignoreCase = true) }) {
                    s
                } else {
                    // A folder inside it that was added before is covered by it now.
                    s.copy(excludedPaths = s.excludedPaths.filterNotTo(HashSet()) { it.startsWith(path, ignoreCase = true) } + path)
                }
            }
        }
    }

    SettingsFrame(
        title = page.title,
        onBack = onBack,
        overlay = {
            GlassDialog(visible = videoTapDialog, onDismiss = { videoTapDialog = false }, title = Labels.VIDEO_TAP) {
                VideoTapAction.entries.forEach { action ->
                    RadioOption(action.label, settings.videoTapAction == action) {
                        update { it.copy(videoTapAction = action) }
                        videoTapDialog = false
                    }
                }
            }
            GlassDialog(visible = fontDialog, onDismiss = { fontDialog = false }, title = Labels.APP_FONT) {
                listOf(AppFont.INTER, AppFont.SYSTEM).forEach { font ->
                    RadioOption(font.label, settings.appFont == font) {
                        update { it.copy(appFont = font) }
                        fontDialog = false
                    }
                }
                // The font picked earlier stays a choice until another file replaces it.
                if (CustomFonts.file(context, settings.customFontFile) != null) {
                    RadioOption(settings.customFontName.ifEmpty { AppFont.CUSTOM.label }, settings.appFont == AppFont.CUSTOM) {
                        update { it.copy(appFont = AppFont.CUSTOM) }
                        fontDialog = false
                    }
                }
                // With the same round mark as the fonts above; it picks a file rather than a font.
                RadioOption(Labels.SELECT_FONT_FILE, selected = false) {
                    fontDialog = false
                    fontPicker.launch(arrayOf("*/*"))
                }
            }
            AlbumThumbnailStyleDialog(
                visible = thumbnailStyleDialog,
                style = AlbumTileStyle.of(settings),
                onApply = { style ->
                    update {
                        it.copy(
                            albumCountStyle = style.count,
                            albumTitleOneLine = style.oneLine,
                            showAlbumName = style.showName,
                            albumNameOneLine = style.nameOneLine,
                            headerTitleSize = style.headerSize,
                            headerShowCount = style.headerCount,
                        )
                    }
                },
                onDismiss = { thumbnailStyleDialog = false },
            )
            ExcludedFoldersDialog(
                visible = excludedDialog,
                folders = folders,
                excluded = settings.excludedFolders,
                excludedPaths = settings.excludedPaths,
                onAdd = { folderPicker.launch(null) },
                onRemoveFolder = { id -> update { it.copy(excludedFolders = it.excludedFolders - id) } },
                onRemovePath = { path -> update { it.copy(excludedPaths = it.excludedPaths - path) } },
                onDismiss = { excludedDialog = false },
            )
            GlassDialog(visible = skipDialog, onDismiss = { skipDialog = false }, title = Labels.DOUBLE_TAP_SKIP) {
                GallerySettings.SKIP_CHOICES.forEach { seconds ->
                    RadioOption("$seconds seconds", settings.doubleTapSkipSeconds == seconds) {
                        update { it.copy(doubleTapSkipSeconds = seconds) }
                        skipDialog = false
                    }
                }
            }
            AppIconDialog(
                visible = iconDialog,
                current = appIcon,
                onSelect = { icon ->
                    AppIcons.set(context, icon)
                    appIcon = icon
                    iconDialog = false
                },
                onDismiss = { iconDialog = false },
            )
            EmptyRecycleBinDialog(
                visible = emptyBinDialog && !binItems.isNullOrEmpty(),
                items = binItems.orEmpty(),
                onDismiss = { emptyBinDialog = false },
                onConfirm = {
                    emptyBinDialog = false
                    actions.deleteForever(binItems.orEmpty())
                },
            )
            GlassDialog(visible = rotationDialog, onDismiss = { rotationDialog = false }, title = Labels.ROTATE_BY) {
                FullscreenRotation.entries.forEach { rotation ->
                    RadioOption(rotation.label, settings.fullscreenRotation == rotation) {
                        update { it.copy(fullscreenRotation = rotation) }
                        rotationDialog = false
                    }
                }
            }
            ShortcutActionsDialog(
                visible = shortcutsDialog,
                chosen = settings.shortcutActions,
                onApply = { chosen -> update { it.copy(shortcutActions = chosen) } },
                onDismiss = { shortcutsDialog = false },
            )
        },
    ) {
        when (page) {
            SettingsPage.APPEARANCE -> {
                item(key = "themes") {
                    OptionSectionHeader("Themes & UI", first = true)
                    OptionCard {
                        ChoiceRow(Icons.Outlined.BrightnessMedium, Labels.APP_THEME, "Light, dark or system default.") {
                            SegmentedChoice(
                                options = listOf(
                                    ThemeMode.LIGHT to "Light",
                                    ThemeMode.DARK to "Dark",
                                    ThemeMode.SYSTEM to "System",
                                ),
                                selected = settings.themeMode,
                                onSelect = { mode -> update { it.copy(themeMode = mode) } },
                                // A sun, a moon and a half-lit circle over the names.
                                icons = listOf(Icons.Outlined.LightMode, Icons.Outlined.DarkMode, Icons.Outlined.Contrast),
                            )
                        }
                        OptionDivider()
                        ChoiceRow(Icons.Outlined.Wallpaper, Labels.MEDIA_BACKGROUND, "Backdrop behind fullscreen media.") {
                            // A picture of each: a photo on plain black, and on its own blurred colours.
                            MediaBackgroundCards(
                                selected = settings.mediaBackground,
                                onSelect = { background -> update { it.copy(mediaBackground = background) } },
                            )
                        }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.ColorLens,
                            Labels.MATERIAL_YOU,
                            checked = settings.dynamicColor && supportsDynamicColor,
                            subtitle = if (supportsDynamicColor) {
                                "Colors from your wallpaper."
                            } else {
                                "Requires Android 12 or later."
                            },
                            enabled = supportsDynamicColor,
                        ) { v -> update { it.copy(dynamicColor = v) } }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.DarkMode,
                            Labels.EXTRA_DARK,
                            checked = settings.extraDark,
                            subtitle = "True Black backgrounds.",
                        ) { v -> update { it.copy(extraDark = v) } }
                        OptionDivider()
                        ValueRow(
                            Icons.Outlined.FontDownload,
                            Labels.APP_FONT,
                            value = fontValue(settings),
                            subtitle = "Changes entire app font style",
                        ) { fontDialog = true }
                        OptionDivider()
                        ValueRow(
                            Icons.Outlined.Apps,
                            Labels.APP_ICON,
                            value = appIcon.label,
                            subtitle = "Home screen icon.",
                        ) { iconDialog = true }
                    }
                }
                // "Color Palette": Galleria's own colour sets, one box each, three to a row.
                item(key = "palette") {
                    val materialYou = settings.dynamicColor && supportsDynamicColor
                    OptionSectionHeader(Labels.COLOR_PALETTE)
                    OptionCard {
                        ChoiceRow(
                            Icons.Outlined.Palette,
                            Labels.COLOR_PALETTE,
                            if (materialYou) "Turn off Material You to choose one." else "Accent and surface colors across the app.",
                        ) {
                            PaletteGrid(
                                selected = settings.palette,
                                enabled = !materialYou,
                                dark = isDarkTheme(settings.themeMode),
                                onSelect = { palette -> update { it.copy(palette = palette) } },
                            )
                        }
                    }
                }
            }
            SettingsPage.CUSTOMIZATIONS -> {
                item(key = "top-bar") {
                    OptionSectionHeader("Top bar", first = true)
                    OptionCard {
                        SwitchRow(
                            Icons.Outlined.WebAsset,
                            Labels.HIDE_TOP_BAR,
                            checked = settings.hideTopBarOnScroll,
                        ) { v -> update { it.copy(hideTopBarOnScroll = v) } }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.Numbers,
                            Labels.SHOW_TOP_BAR_COUNT,
                            checked = settings.showTopBarCount,
                        ) { v -> update { it.copy(showTopBarCount = v) } }
                        OptionDivider()
                        // Part of the heavier effects: only with High Performance Usage on.
                        SwitchRow(
                            Icons.Outlined.Animation,
                            Labels.ANIMATED_TITLE,
                            checked = settings.animatedTitle && settings.highPerformance,
                            subtitle = if (settings.highPerformance) {
                                "Animates the page title when the app opens and while refreshing"
                            } else {
                                "Needs High Performance Usage"
                            },
                            enabled = settings.highPerformance,
                        ) { v -> update { it.copy(animatedTitle = v) } }
                    }
                }
                item(key = "albums-media") {
                    OptionSectionHeader("Albums & Media")
                    OptionCard {
                        ChevronRow(
                            Icons.Outlined.Style,
                            Labels.ALBUM_THUMBNAIL_STYLE,
                        ) { thumbnailStyleDialog = true }
                        OptionDivider()
                        // Album and folder rows in list view: picture and text together.
                        StepperRow(
                            Icons.Outlined.FormatSize,
                            Labels.ITEM_SIZE,
                            subtitle = "Albums, folders and their media in list view",
                            value = settings.listItemSize,
                            range = GallerySettings.LIST_ITEM_SIZES,
                            label = "${settings.listItemSize + 1}",
                        ) { n -> update { it.copy(listItemSize = n.coerceIn(GallerySettings.LIST_ITEM_SIZES)) } }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.Gif,
                            Labels.ANIMATE_GIFS,
                            checked = settings.animateGifThumbnails,
                        ) { v -> update { it.copy(animateGifThumbnails = v) } }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.Image,
                            Labels.SHOW_ARTWORK,
                            checked = settings.showAlbumArtwork,
                        ) { v -> update { it.copy(showAlbumArtwork = v) } }
                        OptionDivider()
                        val excludedCount = settings.excludedFolders.size + settings.excludedPaths.size
                        ValueRow(
                            Icons.Outlined.FolderOff,
                            Labels.EXCLUDED_FOLDERS,
                            value = when (excludedCount) {
                                0 -> "None"
                                1 -> "1 folder"
                                else -> "$excludedCount folders"
                            },
                        ) { excludedDialog = true }
                    }
                }
                item(key = "performance") {
                    OptionSectionHeader("Performance")
                    OptionCard {
                        SwitchRow(
                            Icons.Outlined.Speed,
                            Labels.HIGH_PERFORMANCE,
                            checked = settings.highPerformance,
                            subtitle = "Lets app go to its full extent in terms of animation, previews and more",
                        ) { v -> update { it.copy(highPerformance = v) } }
                    }
                }
            }
            SettingsPage.FULLSCREEN -> {
                item(key = "gestures") {
                    OptionSectionHeader("Gestures", first = true)
                    OptionCard {
                        SwitchRow(Icons.Outlined.TouchApp, Labels.SIDE_TAPS, settings.tapSidesToChangeMedia) { v ->
                            update { it.copy(tapSidesToChangeMedia = v) }
                        }
                        OptionDivider()
                        SwitchRow(Icons.Outlined.SwipeDown, Labels.DOWN_TO_CLOSE, settings.closeWithDownGesture) { v ->
                            update { it.copy(closeWithDownGesture = v) }
                        }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.SwipeUp,
                            Labels.UP_FOR_INFO,
                            checked = settings.swipeUpForInfo,
                        ) { v -> update { it.copy(swipeUpForInfo = v) } }
                        OptionDivider()
                        SwitchRow(Icons.Outlined.Rotate90DegreesCcw, Labels.ROTATE, settings.rotateWithGestures) { v ->
                            update { it.copy(rotateWithGestures = v) }
                        }
                        OptionDivider()
                        SwitchRow(Icons.Outlined.ZoomIn, Labels.ONE_TO_ONE, settings.oneToOneDoubleTap) { v ->
                            update { it.copy(oneToOneDoubleTap = v) }
                        }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.Refresh,
                            Labels.PULL_TO_REFRESH,
                            checked = settings.pullToRefresh,
                        ) { v -> update { it.copy(pullToRefresh = v) } }
                    }
                }
                item(key = "system") {
                    OptionSectionHeader("System")
                    OptionCard {
                        SwitchRow(
                            Icons.Outlined.VisibilityOff,
                            Labels.AUTO_HIDE_UI,
                            checked = settings.autoHideSystemUi,
                            subtitle = "Hides the UI after 2 seconds",
                        ) { v -> update { it.copy(autoHideSystemUi = v) } }
                        OptionDivider()
                        ValueRow(Icons.Outlined.ScreenRotation, Labels.ROTATE_BY, settings.fullscreenRotation.label) {
                            rotationDialog = true
                        }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.Coffee,
                            Labels.KEEP_SCREEN_AWAKE,
                            checked = settings.keepAwakeImages,
                            subtitle = "Doesn't let Device Sleep while a Media is Open",
                        ) { v -> update { it.copy(keepAwakeImages = v) } }
                    }
                }
                item(key = "shortcuts") {
                    OptionSectionHeader("Shortcut buttons")
                    OptionCard {
                        SwitchRow(Icons.Outlined.SmartButton, Labels.SHORTCUT_BUTTONS, settings.showShortcutButtons) { v ->
                            update { it.copy(showShortcutButtons = v) }
                        }
                        // Only while the buttons are on, like the reference: slides open below the switch.
                        AnimatedVisibility(
                            visible = settings.showShortcutButtons,
                            enter = fadeIn(tween(200)) + expandVertically(tween(250)),
                            exit = fadeOut(tween(150)) + shrinkVertically(tween(250)),
                        ) {
                            Column {
                                OptionDivider()
                                ChevronRow(Icons.Outlined.Tune, Labels.SHORTCUT_ACTIONS) { shortcutsDialog = true }
                            }
                        }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.MoreVert,
                            Labels.VIEWER_MENU_SETTINGS,
                            checked = settings.showSettingsInViewerMenu,
                        ) { v -> update { it.copy(showSettingsInViewerMenu = v) } }
                    }
                }
            }
            SettingsPage.VIDEOS -> {
                item(key = "playback") {
                    OptionSectionHeader("Playback", first = true)
                    OptionCard {
                        SwitchRow(Icons.Outlined.PlayCircle, Labels.AUTOPLAY, settings.playVideosAutomatically) { v ->
                            update { it.copy(playVideosAutomatically = v) }
                        }
                        OptionDivider()
                        SwitchRow(Icons.Outlined.Restore, Labels.REMEMBER_POSITION, settings.rememberVideoPosition) { v ->
                            update { it.copy(rememberVideoPosition = v) }
                        }
                        OptionDivider()
                        SwitchRow(Icons.Outlined.Repeat, Labels.LOOP, settings.loopVideos) { v ->
                            update { it.copy(loopVideos = v) }
                        }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.LinearScale,
                            Labels.HIDE_PROGRESS_BAR,
                            checked = settings.hideProgressBar,
                        ) { v -> update { it.copy(hideProgressBar = v) } }
                        OptionDivider()
                        // Double-taps on the sides change media while side taps are on.
                        ValueRow(
                            Icons.Outlined.FastForward,
                            Labels.DOUBLE_TAP_SKIP,
                            value = "${settings.doubleTapSkipSeconds} s",
                            subtitle = if (settings.tapSidesToChangeMedia) {
                                "Requires side taps off in Fullscreen Media."
                            } else {
                                "Double-tap a side of the video."
                            },
                            enabled = !settings.tapSidesToChangeMedia,
                        ) { skipDialog = true }
                    }
                }
                item(key = "background") {
                    OptionSectionHeader("Background")
                    OptionCard {
                        SwitchRow(
                            Icons.Outlined.BlurOn,
                            Labels.AMBIENT_GLOW,
                            checked = settings.ambientGlow,
                            subtitle = "Video colors glow around the picture. Replaces Media Background for videos.",
                        ) { v -> update { it.copy(ambientGlow = v) } }
                    }
                }
                item(key = "system") {
                    OptionSectionHeader("System")
                    OptionCard {
                        ValueRow(Icons.AutoMirrored.Outlined.OpenInNew, Labels.VIDEO_TAP, settings.videoTapAction.label) { videoTapDialog = true }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.Coffee,
                            Labels.KEEP_SCREEN_AWAKE,
                            checked = settings.keepAwakeVideos,
                            subtitle = "Doesn't let Device Sleep while a Video is Open",
                        ) { v -> update { it.copy(keepAwakeVideos = v) } }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.ScreenRotation,
                            Labels.AUTO_ROTATE,
                            checked = settings.videoAutoRotate,
                            subtitle = "Rotates Videos Automatically according to their Aspect Ratio",
                        ) { v -> update { it.copy(videoAutoRotate = v) } }
                    }
                }
            }
            SettingsPage.RECYCLE_BIN -> {
                item(key = "deleting") {
                    OptionSectionHeader("Deleting", first = true)
                    OptionCard {
                        SwitchRow(Icons.Outlined.Delete, Labels.MOVE_TO_BIN, settings.moveToRecycleBin) { v ->
                            update { it.copy(moveToRecycleBin = v) }
                        }
                        OptionDivider()
                        SwitchRow(Icons.Outlined.Bolt, Labels.SKIP_CONFIRMATION, settings.skipDeleteConfirmation) { v ->
                            update { it.copy(skipDeleteConfirmation = v) }
                        }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.FolderDelete,
                            Labels.DELETE_EMPTY_FOLDERS,
                            checked = settings.deleteEmptyFolders,
                            subtitle = if (allFilesAccess) {
                                "Removes the folder from the system when the last item is removed"
                            } else {
                                "Requires All files access (Settings › Permissions)."
                            },
                        ) { v -> update { it.copy(deleteEmptyFolders = v) } }
                    }
                }
                item(key = "albums") {
                    OptionSectionHeader("Albums page")
                    OptionCard {
                        SwitchRow(Icons.Outlined.AutoDelete, Labels.SHOW_BIN, settings.showRecycleBinInAlbums) { v ->
                            update { it.copy(showRecycleBinInAlbums = v) }
                        }
                        OptionDivider()
                        SwitchRow(
                            Icons.Outlined.LowPriority,
                            Labels.BIN_LAST,
                            checked = settings.recycleBinLast,
                            enabled = settings.showRecycleBinInAlbums,
                        ) { v -> update { it.copy(recycleBinLast = v) } }
                    }
                }
                item(key = "empty") {
                    val trashed = binItems.orEmpty()
                    OptionSectionHeader("Clean up")
                    OptionCard {
                        ActionRow(
                            Icons.Outlined.DeleteForever,
                            Labels.EMPTY_BIN,
                            subtitle = when {
                                binItems == null -> "Counting…"
                                trashed.isEmpty() -> "Recycle bin is empty."
                                else -> {
                                    val count = if (trashed.size == 1) "1 item" else "${trashed.size} items"
                                    "$count · ${formatSize(trashed.sumOf { it.size })}"
                                }
                            },
                            enabled = trashed.isNotEmpty(),
                        ) { emptyBinDialog = true }
                    }
                }
            }
        }
    }
}

/** What the App Font row shows on its right ("Inter ›", or the imported font's name). */
private fun fontValue(settings: GallerySettings): String = when (settings.appFont) {
    AppFont.SYSTEM -> "System"
    AppFont.INTER -> "Inter"
    AppFont.CUSTOM -> settings.customFontName.ifEmpty { "Custom" }
}

/** App Font's built-in choices in its dialog, Inter (the default) first. */
private val AppFont.label: String
    get() = when (this) {
        AppFont.SYSTEM -> "Default System"
        AppFont.INTER -> "Inter"
        AppFont.CUSTOM -> "Custom font"
    }

private val FullscreenRotation.label: String
    get() = when (this) {
        FullscreenRotation.SYSTEM -> "System setting"
        FullscreenRotation.DEVICE_ROTATION -> "Device rotation"
        FullscreenRotation.ASPECT_RATIO -> "Aspect ratio"
    }

private val VideoTapAction.label: String
    get() = when (this) {
        VideoTapAction.IN_APP_PLAYER -> "Open in-app player"
        VideoTapAction.DEFAULT_PLAYER_APP -> "Open default player app"
    }

/** "Visible button actions": tick up to [ViewerAction.MAX_SHOWN]; none removes the bottom bar. */
@Composable
private fun BoxScope.ShortcutActionsDialog(
    visible: Boolean,
    chosen: Set<ViewerAction>,
    onApply: (Set<ViewerAction>) -> Unit,
    onDismiss: () -> Unit,
) {
    var pending by remember { mutableStateOf(chosen) }
    // Each opening starts from the saved choice (a cancelled change is forgotten).
    LaunchedEffect(visible) {
        if (visible) pending = chosen
    }
    val full = pending.size >= ViewerAction.MAX_SHOWN
    GlassDialog(visible = visible, onDismiss = onDismiss, title = Labels.SHORTCUT_ACTIONS) {
        Text(
            "Select up to ${ViewerAction.MAX_SHOWN}. Select none to hide the bottom bar.",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalContentColor.current.copy(alpha = 0.7f),
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        )
        ViewerAction.entries.forEach { action ->
            val on = action in pending
            CheckOption(action.label, on, enabled = on || !full) {
                pending = if (on) pending - action else pending + action
            }
        }
        DialogButtons {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            TextButton(onClick = {
                onApply(pending)
                onDismiss()
            }) { Text("OK") }
        }
    }
}
