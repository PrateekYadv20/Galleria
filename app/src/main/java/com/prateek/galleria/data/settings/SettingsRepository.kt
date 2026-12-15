package com.prateek.galleria.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.prateek.galleria.data.model.MediaKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsRepository(context: Context, private val scope: CoroutineScope) {

    private val store: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        scope = scope,
        produceFile = { context.applicationContext.preferencesDataStoreFile("settings") },
    )

    /** Emits only after the file is read, so lists are never arranged with defaults first. */
    val flow: Flow<GallerySettings> = store.data.map(::read).distinctUntilChanged()

    /** For UI that needs a value immediately (column count, theme). */
    val state: StateFlow<GallerySettings> = flow.stateIn(scope, SharingStarted.Eagerly, GallerySettings())

    fun update(transform: (GallerySettings) -> GallerySettings) {
        scope.launch {
            store.edit { prefs -> write(prefs, transform(read(prefs))) }
        }
    }

    private fun read(p: Preferences): GallerySettings {
        val d = GallerySettings()
        val sort = SortOrder(
            by = p[SORT_BY].toEnum(d.sort.by),
            descending = p[SORT_DESC] ?: d.sort.descending,
        )
        val grouping = p[GROUPING].toEnum(d.grouping)
        // Albums and the Videos page used to follow the Galleria page's order: until they get
        // their own, they start from it, so nothing moves on updating.
        val shared = MediaView(sort, grouping)
        return GallerySettings(
            sort = sort,
            grouping = grouping,
            folderViews = p[FOLDER_VIEWS].orEmpty().mapNotNull(::decodeFolderView).toMap(),
            albumsView = p[ALBUMS_VIEW]?.let(::decodeView) ?: shared,
            videosView = p[VIDEOS_VIEW]?.let(::decodeView) ?: shared,
            videoFoldersView = p[VIDEO_FOLDERS_VIEW]?.let(::decodeView) ?: d.videoFoldersView,
            searchView = p[SEARCH_VIEW]?.let(::decodeView) ?: d.searchView,
            videoFolderList = p[VIDEO_FOLDER_LIST] ?: d.videoFolderList,
            videoFoldersGrid = p[VIDEO_FOLDERS_GRID] ?: d.videoFoldersGrid,
            albumsList = p[ALBUMS_LIST] ?: d.albumsList,
            listItemSize = (p[LIST_ITEM_SIZE] ?: d.listItemSize).coerceIn(GallerySettings.LIST_ITEM_SIZES),
            albumSort = p[ALBUM_SORT].toEnum(d.albumSort),
            photoColumns = (p[PHOTO_COLUMNS] ?: d.photoColumns)
                .coerceIn(GallerySettings.MIN_COLUMNS, GallerySettings.MAX_COLUMNS),
            videoColumns = (p[VIDEO_COLUMNS] ?: d.videoColumns)
                .coerceIn(GallerySettings.MIN_COLUMNS, GallerySettings.MAX_COLUMNS),
            albumColumns = (p[ALBUM_COLUMNS] ?: d.albumColumns)
                .coerceIn(GallerySettings.ALBUM_COLUMN_RANGE.first, GallerySettings.ALBUM_COLUMN_RANGE.last),
            // Albums used to share the Galleria page's count, so they start from it.
            collectionColumns = (p[COLLECTION_COLUMNS] ?: p[PHOTO_COLUMNS] ?: d.collectionColumns)
                .coerceIn(GallerySettings.MIN_COLUMNS, GallerySettings.MAX_COLUMNS),
            ownColumns = p[OWN_COLUMNS].orEmpty().mapNotNull(::decodeOwnColumns).toMap(),
            shownKinds = p[SHOWN_KINDS]
                ?.mapNotNullTo(HashSet()) { name -> MediaKind.entries.firstOrNull { it.name == name } }
                ?.takeIf { it.isNotEmpty() }
                ?: d.shownKinds,
            themeMode = p[THEME].toEnum(d.themeMode),
            // "GRADIENT_BLUR" was the gradient before it took the name Blur.
            mediaBackground = p[MEDIA_BACKGROUND].let { if (it == "GRADIENT_BLUR") MediaBackground.BLUR.name else it }.toEnum(d.mediaBackground),
            appFont = p[APP_FONT].toEnum(d.appFont),
            customFontFile = p[CUSTOM_FONT_FILE] ?: d.customFontFile,
            customFontName = p[CUSTOM_FONT_NAME] ?: d.customFontName,
            dynamicColor = p[DYNAMIC_COLOR] ?: d.dynamicColor,
            palette = p[PALETTE].toEnum(d.palette),
            extraDark = p[EXTRA_DARK] ?: d.extraDark,
            hideTopBarOnScroll = p[HIDE_TOP_BAR] ?: d.hideTopBarOnScroll,
            showTopBarCount = p[SHOW_TOP_BAR_COUNT] ?: d.showTopBarCount,
            animatedTitle = p[ANIMATED_TITLE] ?: d.animatedTitle,
            showAlbumArtwork = p[SHOW_ALBUM_ARTWORK] ?: d.showAlbumArtwork,
            albumCountStyle = p[ALBUM_COUNT_STYLE].toEnum(d.albumCountStyle),
            albumTitleOneLine = p[ALBUM_TITLE_ONE_LINE] ?: d.albumTitleOneLine,
            albumNameOneLine = p[ALBUM_NAME_ONE_LINE] ?: d.albumNameOneLine,
            showAlbumName = p[SHOW_ALBUM_NAME] ?: d.showAlbumName,
            headerTitleSize = p[HEADER_TITLE_SIZE].toEnum(d.headerTitleSize),
            headerShowCount = p[HEADER_SHOW_COUNT] ?: d.headerShowCount,
            lockedArtworkHeader = p[LOCKED_ARTWORK_HEADER] ?: d.lockedArtworkHeader,
            animateGifThumbnails = p[ANIMATE_GIFS] ?: d.animateGifThumbnails,
            excludedFolders = p[EXCLUDED_FOLDERS].orEmpty().mapNotNullTo(HashSet()) { it.toLongOrNull() },
            excludedPaths = p[EXCLUDED_PATHS].orEmpty(),
            highPerformance = p[HIGH_PERFORMANCE] ?: d.highPerformance,
            playVideosAutomatically = p[VIDEO_AUTOPLAY] ?: d.playVideosAutomatically,
            rememberVideoPosition = p[VIDEO_REMEMBER] ?: d.rememberVideoPosition,
            loopVideos = p[VIDEO_LOOP] ?: d.loopVideos,
            doubleTapSkipSeconds = (p[DOUBLE_TAP_SKIP] ?: d.doubleTapSkipSeconds)
                .takeIf { it in GallerySettings.SKIP_CHOICES } ?: d.doubleTapSkipSeconds,
            ambientGlow = p[AMBIENT_GLOW] ?: d.ambientGlow,
            hideProgressBar = p[HIDE_PROGRESS_BAR] ?: d.hideProgressBar,
            playerHoldSpeed = p[PLAYER_HOLD_SPEED] ?: d.playerHoldSpeed,
            playerCompactControls = p[PLAYER_COMPACT_CONTROLS] ?: d.playerCompactControls,
            playerAutoNext = p[PLAYER_AUTO_NEXT] ?: d.playerAutoNext,
            videoAutoRotate = p[VIDEO_AUTO_ROTATE] ?: d.videoAutoRotate,
            videoTapAction = p[VIDEO_TAP].toEnum(d.videoTapAction),
            tapSidesToChangeMedia = p[TAP_SIDES] ?: d.tapSidesToChangeMedia,
            rotateWithGestures = p[ROTATE_GESTURE] ?: d.rotateWithGestures,
            oneToOneDoubleTap = p[ONE_TO_ONE] ?: d.oneToOneDoubleTap,
            closeWithDownGesture = p[DOWN_TO_CLOSE] ?: d.closeWithDownGesture,
            swipeUpForInfo = p[UP_FOR_INFO] ?: d.swipeUpForInfo,
            fullscreenRotation = p[FULLSCREEN_ROTATION].toEnum(d.fullscreenRotation),
            pullToRefresh = p[PULL_TO_REFRESH] ?: d.pullToRefresh,
            autoHideSystemUi = p[AUTO_HIDE_UI] ?: d.autoHideSystemUi,
            keepAwakeImages = p[KEEP_AWAKE_IMAGES] ?: d.keepAwakeImages,
            keepAwakeVideos = p[KEEP_AWAKE_VIDEOS] ?: d.keepAwakeVideos,
            showShortcutButtons = p[SHORTCUTS_ON] ?: d.showShortcutButtons,
            // An empty set is a real choice (no buttons); only a missing key means the default.
            shortcutActions = p[SHORTCUT_ACTIONS]
                ?.let { names -> ViewerAction.entries.filter { it.name in names }.take(ViewerAction.MAX_SHOWN).toSet() }
                ?: d.shortcutActions,
            showSettingsInViewerMenu = p[VIEWER_MENU_SETTINGS] ?: d.showSettingsInViewerMenu,
            moveToRecycleBin = p[MOVE_TO_BIN] ?: d.moveToRecycleBin,
            skipDeleteConfirmation = p[SKIP_DELETE_CONFIRM] ?: d.skipDeleteConfirmation,
            deleteEmptyFolders = p[DELETE_EMPTY_FOLDERS] ?: d.deleteEmptyFolders,
            showRecycleBinInAlbums = p[SHOW_BIN] ?: d.showRecycleBinInAlbums,
            recycleBinLast = p[BIN_LAST] ?: d.recycleBinLast,
        )
    }

    private fun write(p: androidx.datastore.preferences.core.MutablePreferences, s: GallerySettings) {
        // The removed video "Enhance" (Sharpen, Upscale): its old choices are cleared on the next save.
        p.remove(REMOVED_VIDEO_SHARPEN)
        p.remove(REMOVED_VIDEO_UPSCALE)
        p[SORT_BY] = s.sort.by.name
        p[SORT_DESC] = s.sort.descending
        p[GROUPING] = s.grouping.name
        p[FOLDER_VIEWS] = s.folderViews.mapTo(HashSet()) { (id, v) -> "$id|${encodeView(v)}" }
        p[ALBUMS_VIEW] = encodeView(s.albumsView)
        p[VIDEOS_VIEW] = encodeView(s.videosView)
        p[VIDEO_FOLDERS_VIEW] = encodeView(s.videoFoldersView)
        p[SEARCH_VIEW] = encodeView(s.searchView)
        p[VIDEO_FOLDER_LIST] = s.videoFolderList
        p[VIDEO_FOLDERS_GRID] = s.videoFoldersGrid
        p[ALBUMS_LIST] = s.albumsList
        p[LIST_ITEM_SIZE] = s.listItemSize
        p[ALBUM_SORT] = s.albumSort.name
        p[PHOTO_COLUMNS] = s.photoColumns
        p[VIDEO_COLUMNS] = s.videoColumns
        p[ALBUM_COLUMNS] = s.albumColumns
        p[COLLECTION_COLUMNS] = s.collectionColumns
        p[OWN_COLUMNS] = s.ownColumns.mapTo(HashSet()) { (key, n) -> "$key|$n" }
        p[SHOWN_KINDS] = s.shownKinds.mapTo(HashSet()) { it.name }
        p[THEME] = s.themeMode.name
        p[MEDIA_BACKGROUND] = s.mediaBackground.name
        p[APP_FONT] = s.appFont.name
        p[CUSTOM_FONT_FILE] = s.customFontFile
        p[CUSTOM_FONT_NAME] = s.customFontName
        p[DYNAMIC_COLOR] = s.dynamicColor
        p[PALETTE] = s.palette.name
        p[EXTRA_DARK] = s.extraDark
        p[HIDE_TOP_BAR] = s.hideTopBarOnScroll
        p[SHOW_TOP_BAR_COUNT] = s.showTopBarCount
        p[ANIMATED_TITLE] = s.animatedTitle
        p[SHOW_ALBUM_ARTWORK] = s.showAlbumArtwork
        p[ALBUM_COUNT_STYLE] = s.albumCountStyle.name
        p[ALBUM_TITLE_ONE_LINE] = s.albumTitleOneLine
        p[ALBUM_NAME_ONE_LINE] = s.albumNameOneLine
        p[SHOW_ALBUM_NAME] = s.showAlbumName
        p[HEADER_TITLE_SIZE] = s.headerTitleSize.name
        p[HEADER_SHOW_COUNT] = s.headerShowCount
        p[LOCKED_ARTWORK_HEADER] = s.lockedArtworkHeader
        p[ANIMATE_GIFS] = s.animateGifThumbnails
        p[EXCLUDED_FOLDERS] = s.excludedFolders.mapTo(HashSet()) { it.toString() }
        p[EXCLUDED_PATHS] = s.excludedPaths
        p[HIGH_PERFORMANCE] = s.highPerformance
        p[VIDEO_AUTOPLAY] = s.playVideosAutomatically
        p[VIDEO_REMEMBER] = s.rememberVideoPosition
        p[VIDEO_LOOP] = s.loopVideos
        p[DOUBLE_TAP_SKIP] = s.doubleTapSkipSeconds
        p[AMBIENT_GLOW] = s.ambientGlow
        p[HIDE_PROGRESS_BAR] = s.hideProgressBar
        p[PLAYER_HOLD_SPEED] = s.playerHoldSpeed
        p[PLAYER_COMPACT_CONTROLS] = s.playerCompactControls
        p[PLAYER_AUTO_NEXT] = s.playerAutoNext
        p[VIDEO_AUTO_ROTATE] = s.videoAutoRotate
        p[VIDEO_TAP] = s.videoTapAction.name
        p[TAP_SIDES] = s.tapSidesToChangeMedia
        p[ROTATE_GESTURE] = s.rotateWithGestures
        p[ONE_TO_ONE] = s.oneToOneDoubleTap
        p[DOWN_TO_CLOSE] = s.closeWithDownGesture
        p[UP_FOR_INFO] = s.swipeUpForInfo
        p[FULLSCREEN_ROTATION] = s.fullscreenRotation.name
        p[PULL_TO_REFRESH] = s.pullToRefresh
        p[AUTO_HIDE_UI] = s.autoHideSystemUi
        p[KEEP_AWAKE_IMAGES] = s.keepAwakeImages
        p[KEEP_AWAKE_VIDEOS] = s.keepAwakeVideos
        p[SHORTCUTS_ON] = s.showShortcutButtons
        p[SHORTCUT_ACTIONS] = s.shortcutActions.mapTo(HashSet()) { it.name }
        p[VIEWER_MENU_SETTINGS] = s.showSettingsInViewerMenu
        p[MOVE_TO_BIN] = s.moveToRecycleBin
        p[SKIP_DELETE_CONFIRM] = s.skipDeleteConfirmation
        p[DELETE_EMPTY_FOLDERS] = s.deleteEmptyFolders
        p[SHOW_BIN] = s.showRecycleBinInAlbums
        p[BIN_LAST] = s.recycleBinLast
    }

    /** "bucketId|SORT_BY|descending|GROUPING", as written above; null if it can't be read. */
    private fun encodeView(v: MediaView): String = "${v.sort.by.name}|${v.sort.descending}|${v.grouping.name}"

    private fun decodeView(entry: String): MediaView? {
        val parts = entry.split('|')
        if (parts.size != 3) return null
        val by = SortBy.entries.firstOrNull { it.name == parts[0] } ?: return null
        val grouping = Grouping.entries.firstOrNull { it.name == parts[2] } ?: return null
        return MediaView(SortOrder(by, parts[1].toBoolean()), grouping)
    }

    private fun decodeFolderView(entry: String): Pair<Long, MediaView>? {
        val parts = entry.split('|')
        if (parts.size != 4) return null
        val id = parts[0].toLongOrNull() ?: return null
        val by = SortBy.entries.firstOrNull { it.name == parts[1] } ?: return null
        val grouping = Grouping.entries.firstOrNull { it.name == parts[3] } ?: return null
        return id to MediaView(SortOrder(by, parts[2].toBoolean()), grouping)
    }

    /** "key|columns", as written above; null if it can't be read. */
    private fun decodeOwnColumns(entry: String): Pair<String, Int>? {
        val split = entry.lastIndexOf('|')
        if (split <= 0) return null
        val n = entry.substring(split + 1).toIntOrNull() ?: return null
        return entry.substring(0, split) to n.coerceIn(GallerySettings.MIN_COLUMNS, GallerySettings.MAX_COLUMNS)
    }

    private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
        this?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default

    private companion object {
        val SORT_BY = stringPreferencesKey("sort_by")
        val SORT_DESC = booleanPreferencesKey("sort_desc")
        val GROUPING = stringPreferencesKey("grouping")
        val FOLDER_VIEWS = stringSetPreferencesKey("folder_views")
        val ALBUMS_VIEW = stringPreferencesKey("albums_view")
        val VIDEOS_VIEW = stringPreferencesKey("videos_view")
        val VIDEO_FOLDERS_VIEW = stringPreferencesKey("video_folders_view")
        val SEARCH_VIEW = stringPreferencesKey("search_view")
        val VIDEO_FOLDER_LIST = booleanPreferencesKey("video_folder_list")
        val VIDEO_FOLDERS_GRID = booleanPreferencesKey("video_folders_grid")
        val ALBUMS_LIST = booleanPreferencesKey("albums_list")
        val LIST_ITEM_SIZE = intPreferencesKey("list_item_size")
        val ALBUM_SORT = stringPreferencesKey("album_sort")
        val PHOTO_COLUMNS = intPreferencesKey("photo_columns")
        val VIDEO_COLUMNS = intPreferencesKey("video_columns")
        val ALBUM_COLUMNS = intPreferencesKey("album_columns")
        val COLLECTION_COLUMNS = intPreferencesKey("collection_columns")
        val OWN_COLUMNS = stringSetPreferencesKey("own_columns")
        val SHOWN_KINDS = stringSetPreferencesKey("shown_media_kinds")
        val THEME = stringPreferencesKey("theme")
        val MEDIA_BACKGROUND = stringPreferencesKey("media_background")
        // "_v2": Inter became the default; the old key (always written, so usually "SYSTEM") is left behind.
        val APP_FONT = stringPreferencesKey("app_font_v2")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val PALETTE = stringPreferencesKey("theme_palette")
        val EXTRA_DARK = booleanPreferencesKey("extra_dark")
        val HIDE_TOP_BAR = booleanPreferencesKey("hide_top_bar_on_scroll")
        val SHOW_TOP_BAR_COUNT = booleanPreferencesKey("show_top_bar_count")
        val ANIMATED_TITLE = booleanPreferencesKey("writing_title")
        val SHOW_ALBUM_ARTWORK = booleanPreferencesKey("show_album_artwork")
        val VIDEO_AUTOPLAY = booleanPreferencesKey("video_autoplay")
        val VIDEO_REMEMBER = booleanPreferencesKey("video_remember_position")
        val VIDEO_LOOP = booleanPreferencesKey("video_loop")
        val DOUBLE_TAP_SKIP = intPreferencesKey("double_tap_skip_seconds")
        val AMBIENT_GLOW = booleanPreferencesKey("ambient_glow")
        val VIDEO_TAP = stringPreferencesKey("video_tap_action")
        val TAP_SIDES = booleanPreferencesKey("tap_sides_to_change")
        val ROTATE_GESTURE = booleanPreferencesKey("rotate_with_gestures")
        val ONE_TO_ONE = booleanPreferencesKey("one_to_one_double_tap")
        val DOWN_TO_CLOSE = booleanPreferencesKey("close_with_down_gesture")
        val UP_FOR_INFO = booleanPreferencesKey("swipe_up_for_info")
        val HIDE_PROGRESS_BAR = booleanPreferencesKey("hide_progress_bar")
        val PLAYER_HOLD_SPEED = booleanPreferencesKey("player_hold_speed")
        val PLAYER_COMPACT_CONTROLS = booleanPreferencesKey("player_compact_controls")
        val PLAYER_AUTO_NEXT = booleanPreferencesKey("player_auto_next")
        val VIDEO_AUTO_ROTATE = booleanPreferencesKey("video_auto_rotate")
        val REMOVED_VIDEO_SHARPEN = stringPreferencesKey("video_sharpen")
        val REMOVED_VIDEO_UPSCALE = booleanPreferencesKey("video_upscale")
        val HIGH_PERFORMANCE = booleanPreferencesKey("high_performance_usage")
        val FULLSCREEN_ROTATION = stringPreferencesKey("fullscreen_rotation")
        val AUTO_HIDE_UI = booleanPreferencesKey("auto_hide_system_ui")
        val KEEP_AWAKE_IMAGES = booleanPreferencesKey("keep_awake_images")
        val KEEP_AWAKE_VIDEOS = booleanPreferencesKey("keep_awake_videos")
        val EXCLUDED_PATHS = stringSetPreferencesKey("excluded_paths")
        val SHORTCUTS_ON = booleanPreferencesKey("show_shortcut_buttons")
        val SHORTCUT_ACTIONS = stringSetPreferencesKey("shortcut_actions")
        val MOVE_TO_BIN = booleanPreferencesKey("move_to_recycle_bin")
        val SKIP_DELETE_CONFIRM = booleanPreferencesKey("skip_delete_confirmation")
        val SHOW_BIN = booleanPreferencesKey("show_recycle_bin_in_albums")
        val CUSTOM_FONT_FILE = stringPreferencesKey("custom_font_file")
        val CUSTOM_FONT_NAME = stringPreferencesKey("custom_font_name")
        val ALBUM_COUNT_STYLE = stringPreferencesKey("album_count_style")
        val ALBUM_TITLE_ONE_LINE = booleanPreferencesKey("album_title_one_line")
        val ALBUM_NAME_ONE_LINE = booleanPreferencesKey("album_name_one_line")
        val SHOW_ALBUM_NAME = booleanPreferencesKey("show_album_name")
        val HEADER_TITLE_SIZE = stringPreferencesKey("header_title_size")
        val HEADER_SHOW_COUNT = booleanPreferencesKey("header_show_count")
        val LOCKED_ARTWORK_HEADER = booleanPreferencesKey("locked_artwork_header")
        val ANIMATE_GIFS = booleanPreferencesKey("animate_gif_thumbnails")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val PULL_TO_REFRESH = booleanPreferencesKey("pull_to_refresh")
        val VIEWER_MENU_SETTINGS = booleanPreferencesKey("viewer_menu_settings")
        val DELETE_EMPTY_FOLDERS = booleanPreferencesKey("delete_empty_folders")
        val BIN_LAST = booleanPreferencesKey("recycle_bin_last")
    }
}
