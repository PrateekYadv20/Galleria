package com.prateek.galleria.data.settings

import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.model.MediaKind
import com.prateek.galleria.data.model.MediaSource

enum class SortBy { DATE_TAKEN, DATE_MODIFIED, NAME, SIZE }

data class SortOrder(val by: SortBy = SortBy.DATE_TAKEN, val descending: Boolean = true) {
    val isDate: Boolean get() = by == SortBy.DATE_TAKEN || by == SortBy.DATE_MODIFIED

    fun comparator(): Comparator<Media> {
        val base: Comparator<Media> = when (by) {
            SortBy.DATE_TAKEN -> compareBy<Media> { it.dateTaken }.thenBy { it.id }
            SortBy.DATE_MODIFIED -> compareBy<Media> { it.dateModified }.thenBy { it.id }
            SortBy.NAME -> Comparator<Media> { a, b -> NaturalOrder.compare(a.name, b.name) }.thenBy { it.id }
            SortBy.SIZE -> compareBy<Media> { it.size }.thenBy { it.id }
        }
        return if (descending) base.reversed() else base
    }

    /** The timestamp date-based groups are built from. */
    fun dateOf(media: Media): Long = if (by == SortBy.DATE_MODIFIED) media.dateModified else media.dateTaken
}

enum class Grouping { NONE, DAY, MONTH, YEAR, FILE_TYPE, EXTENSION, FOLDER }

enum class AlbumSort { LATEST, NAME, COUNT }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** "Color Palette": Galleria's own colour sets, used while Material You is off. Graphite first. */
enum class ThemePalette { GRAPHITE, OCEAN, FOREST, SUNSET, LAVENDER, ROSE }

/** "App Font": the bundled Inter (the default), the phone's own font, or a font file the user picked. */
enum class AppFont { SYSTEM, INTER, CUSTOM }

/** "Title Size": how big an album's name is over its artwork header. */
enum class HeaderTitleSize { SMALL, MEDIUM, LARGE }

/** "Album Thumbnail Style": how an album tile shows its item count. */
enum class AlbumCountStyle {
    /** "Camera", then "18 items" underneath. */
    SEPARATE_LINE,

    /** "Camera (18)". */
    BRACKETS,

    /** "Camera". */
    HIDDEN,
}

/** "Media Background": what fills the screen around fullscreen media. */
/** "Media Background": plain black, or [BLUR], the media's colours as a soft top-to-bottom gradient. */
enum class MediaBackground { DEFAULT, BLUR }

enum class VideoTapAction { IN_APP_PLAYER, DEFAULT_PLAYER_APP }

/** "Rotate fullscreen media by": what decides the screen's orientation in the viewer. */
enum class FullscreenRotation {
    /** The phone's own auto-rotate setting. */
    SYSTEM,

    /** The phone's sensor, even with auto-rotate off. */
    DEVICE_ROTATION,

    /** The media on screen: landscape for wide media, portrait for tall (or square) media. */
    ASPECT_RATIO,
}

/**
 * What "Excluded Folders" hides: folders by id (ticked in earlier versions), and folders picked
 * from the system's file picker by path, with every folder inside them.
 */
data class Exclusion(val buckets: Set<Long>, val paths: Set<String>) {
    val isEmpty: Boolean get() = buckets.isEmpty() && paths.isEmpty()

    fun hides(media: Media): Boolean =
        media.bucketId in buckets || paths.any { media.relativePath.startsWith(it, ignoreCase = true) }
}

/** How a grid is arranged: "Media Order" (order and sort by) and "Group by". */
data class MediaView(val sort: SortOrder, val grouping: Grouping)

data class GallerySettings(
    val sort: SortOrder = SortOrder(),
    val grouping: Grouping = Grouping.DAY,
    /** "This Folder Only": folders (by bucket id) arranged their own way instead of [sort]/[grouping]. */
    val folderViews: Map<Long, MediaView> = emptyMap(),
    /** "Media Order" every album (and Favorites) follows unless it has its own ("This Album Only"). */
    val albumsView: MediaView = MediaView(SortOrder(), Grouping.DAY),
    /** "Media Order" of the Videos page, its own like the Galleria page's. */
    val videosView: MediaView = MediaView(SortOrder(), Grouping.DAY),
    /**
     * "Media Order" of the Videos page's Folders tab: the folders there, and the videos inside each
     * one; apart from the All tab's [videosView]. By name (A to Z), like a file manager.
     */
    val videoFoldersView: MediaView = MediaView(SortOrder(SortBy.NAME, descending = false), Grouping.NONE),
    /**
     * "Media Order" of search results, its own: any sort, and grouped by folder or not at all
     * ([SEARCH_GROUPINGS]); closest matches still come first within it.
     */
    val searchView: MediaView = MediaView(SortOrder(), Grouping.NONE),
    /** "Change View Type" inside a Videos page folder: a list (name, date, size) or a grid. */
    val videoFolderList: Boolean = true,
    /** "Change View Type" on the Videos page's Folders tab: a grid of covers instead of the list. */
    val videoFoldersGrid: Boolean = false,
    /** "Change View Type" on the Albums page: a list (cover, name, count) instead of the grid. */
    val albumsList: Boolean = false,
    /** "Item Size" (Customizations): how big folder and album rows are in list view, 0 (smallest) up. */
    val listItemSize: Int = 0,
    val albumSort: AlbumSort = AlbumSort.LATEST,
    /** Galleria page thumbnail columns on a ~360dp-wide phone; wider screens scale up proportionally. */
    val photoColumns: Int = 4,
    /** Videos page thumbnail columns, like [photoColumns]. */
    val videoColumns: Int = 3,
    /** Albums page tile columns. */
    val albumColumns: Int = 2,
    /** Columns inside every album (and Favorites) without a count of its own; "Apply to all" sets it. */
    val collectionColumns: Int = 4,
    /** Albums (and Favorites) with their own column count, by [columnsKey]. */
    val ownColumns: Map<String, Int> = emptyMap(),
    /** "Filter media": the kinds of item every grid (and the viewer) shows. Never empty. */
    val shownKinds: Set<MediaKind> = MediaKind.ALL,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val mediaBackground: MediaBackground = MediaBackground.DEFAULT,
    val appFont: AppFont = AppFont.INTER,
    /** "Select font file": the picked font's file name in the app's font folder ([AppFont.CUSTOM]). */
    val customFontFile: String = "",
    /** The picked font's own file name, as shown in Settings. */
    val customFontName: String = "",
    /** Material You: colours from the wallpaper (Android 12+); off on a fresh install (Graphite). */
    val dynamicColor: Boolean = false,
    /** "Color Palette": the app's colours while Material You is off; Graphite on a fresh install. */
    val palette: ThemePalette = ThemePalette.GRAPHITE,
    /** Pure black backgrounds and darker surfaces in the dark theme. */
    val extraDark: Boolean = true,
    /** The top bar slides away while scrolling down a grid and returns only back at the top. */
    val hideTopBarOnScroll: Boolean = false,
    /**
     * "Animated Title": the Galleria / Albums title's letters rise in when the app opens, and a
     * wave runs along them while pulling to refresh and refreshing, in place of the spinner.
     * Only with "High Performance Usage" on.
     */
    val animatedTitle: Boolean = true,
    /** "Show the Count on Top Bar": "1,234 items" under Galleria, "26 albums" under Albums. */
    val showTopBarCount: Boolean = true,
    /** The large artwork header at the top of album and Favorites pages. */
    val showAlbumArtwork: Boolean = true,
    /** "Album Thumbnail Style": the item count under, beside or off each album tile. */
    val albumCountStyle: AlbumCountStyle = AlbumCountStyle.SEPARATE_LINE,
    /** "Limit long folder titles to 1 line". */
    val albumTitleOneLine: Boolean = true,
    /** "Limit album names to 1 line": the big name over an album's artwork stays on one line. */
    val albumNameOneLine: Boolean = true,
    /** Off with "Don't Show Album Name": tiles show the cover (and count) only. */
    val showAlbumName: Boolean = true,
    /** "Album Thumbnail Style → Artwork header → Title size". */
    val headerTitleSize: HeaderTitleSize = HeaderTitleSize.MEDIUM,
    /** "Album Thumbnail Style → Artwork header → Show the file count" under the name. */
    val headerShowCount: Boolean = true,
    /** Lock Folder albums: the artwork header (their newest item) at the top, from their ⋮ menu. */
    val lockedArtworkHeader: Boolean = false,
    /** "Animate GIF Thumbnails": GIFs play in the grids and album tiles. */
    val animateGifThumbnails: Boolean = false,
    /** "Excluded Folders": folders (by bucket id) whose media Galleria doesn't show anywhere. */
    val excludedFolders: Set<Long> = emptySet(),
    /**
     * Folders added to "Excluded Folders" from the system's file picker, as paths from the
     * storage's top ("DCIM/Camera/"): they and every folder inside them are hidden.
     */
    val excludedPaths: Set<String> = emptySet(),
    /**
     * "High Performance Usage": the richer, heavier effects — media growing out of and shrinking
     * back into its grid tile, and the video in the middle of a grid playing in its thumbnail.
     * Off: the lighter zoom-and-fade and still thumbnails, easier on the battery and heat.
     */
    val highPerformance: Boolean = false,

    // Videos
    val playVideosAutomatically: Boolean = true,
    val rememberVideoPosition: Boolean = false,
    val loopVideos: Boolean = false,
    val videoTapAction: VideoTapAction = VideoTapAction.IN_APP_PLAYER,
    /** "Double-tap to skip": seconds a double-tap on a video's side jumps (only with side taps off). */
    val doubleTapSkipSeconds: Int = 5,
    /** "Ambient Glow": videos glow with their own colours (YouTube style) instead of the Media Background. */
    val ambientGlow: Boolean = true,
    /** "Completely Hide Progress Bar": a tap that hides the controls hides the seek bar too, instead of lowering it. */
    val hideProgressBar: Boolean = false,
    /**
     * Video player "x2 speed" (its ⋮ menu): touching and holding the right half plays at double
     * speed, the left half rewinds at double speed, in place of double-tap to skip.
     */
    val playerHoldSpeed: Boolean = false,
    /** The video player's buttons under the progress bar hidden, the bar lowered to the bottom edge. */
    val playerCompactControls: Boolean = false,
    /** The video player's ⋮ "Auto Next": the next video starts when one ends. */
    val playerAutoNext: Boolean = false,
    /** Videos → "Auto Rotate": the video player turns to suit each video; off, it stays upright. */
    val videoAutoRotate: Boolean = true,

    // Fullscreen media
    val tapSidesToChangeMedia: Boolean = true,
    val rotateWithGestures: Boolean = true,
    val oneToOneDoubleTap: Boolean = true,
    /** "Allow closing the fullscreen view with a down gesture". */
    val closeWithDownGesture: Boolean = true,
    /** "Swipe up to show info": swiping fullscreen media up slides its details up from the bottom. */
    val swipeUpForInfo: Boolean = true,
    /** "Rotate fullscreen media by". */
    val fullscreenRotation: FullscreenRotation = FullscreenRotation.SYSTEM,
    /** "Enable Pull-To-Refresh": pulling down on the Galleria and Albums pages reloads the media. */
    val pullToRefresh: Boolean = true,
    /** "Automatically hide UI": each item hides the bars 2 s after it is first shown. */
    val autoHideSystemUi: Boolean = false,
    /** Fullscreen Media → "Keep Screen Awake": the screen never sleeps while a photo is shown. */
    val keepAwakeImages: Boolean = true,
    /**
     * Videos → "Keep Screen Awake": the screen never sleeps on a video (in the video player and
     * on fullscreen media), playing or paused. Off, it stays awake only while one plays.
     */
    val keepAwakeVideos: Boolean = true,
    /** "Show shortcut buttons at the bottom" of the viewer. */
    val showShortcutButtons: Boolean = true,
    /** "Visible button actions": at most [ViewerAction.MAX_SHOWN]; none removes the bottom bar. */
    val shortcutActions: Set<ViewerAction> = ViewerAction.DEFAULT,
    /** "Show Settings in Three Dots Menu": a Settings item in the viewer's ⋮ menu. */
    val showSettingsInViewerMenu: Boolean = true,

    // Recycle bin
    /** Off: deleting removes items for good instead of moving them to the recycle bin. */
    val moveToRecycleBin: Boolean = true,
    /** "Skip Confirmation Dialogs": deleting (or moving to the recycle bin) goes ahead without Galleria's dialog. */
    val skipDeleteConfirmation: Boolean = false,
    /** "Delete Empty Folders after removing their media": a folder left empty is deleted too. */
    val deleteEmptyFolders: Boolean = false,
    /** Shows the recycle bin as an album on the Albums page. */
    val showRecycleBinInAlbums: Boolean = false,
    /** "Show the recycle bin as the last album": pinned last; off, it's sorted like the albums. */
    val recycleBinLast: Boolean = true,
) {
    /** The app-wide "Media Order" and "Group by". */
    val view: MediaView get() = MediaView(sort, grouping)

    /**
     * How the album [bucketId] (or Favorites, [FAVORITES_KEY]) is arranged: its own way if it has
     * one, else the albums' shared way; null is the Galleria page's.
     */
    /** Everything "Excluded Folders" hides. */
    val exclusion: Exclusion get() = Exclusion(excludedFolders, excludedPaths)

    fun viewOf(bucketId: Long?): MediaView = if (bucketId == null) view else folderViews[bucketId] ?: albumsView

    /** A "Media Order" change: to the album's own arrangement if it has one, else the albums' (or the Galleria page's for null). */
    fun changeView(bucketId: Long?, change: (MediaView) -> MediaView): GallerySettings {
        if (bucketId != null) {
            val own = folderViews[bucketId]
            if (own != null) return copy(folderViews = folderViews + (bucketId to change(own)))
            return copy(albumsView = change(albumsView))
        }
        val changed = change(view)
        return copy(sort = changed.sort, grouping = changed.grouping)
    }

    /** Column count inside the album (or Favorites) [key]: its own if it has one, else the shared one. */
    fun columnsOf(key: String?): Int = key?.let { ownColumns[it] } ?: collectionColumns

    /**
     * "Column count" inside an album: [n] for that album only, or, with "Apply to all", for every
     * album and Favorites (each one's own count is dropped so they all follow it).
     */
    fun withColumns(key: String?, n: Int, applyToAll: Boolean): GallerySettings =
        if (applyToAll || key == null) {
            copy(collectionColumns = n, ownColumns = emptyMap())
        } else {
            copy(ownColumns = ownColumns + (key to n))
        }

    /**
     * "This Folder Only": on, the folder keeps its own arrangement, starting from the app's
     * current one; off, it follows the app's again.
     */
    /**
     * "Media Order" applied from a page whose own arrangement is kept under [key] (an album, or
     * Favorites under [FAVORITES_KEY]; null for the Galleria page):
     * - [albumOnly] ("This Album Only" ticked): [chosen] for that page alone;
     * - otherwise, from an album, [chosen] for every album and Favorites (including ones that
     *   had their own order); from the Galleria page, for that page alone.
     * The pages never share an order: Galleria, Videos and the albums each keep their own.
     */
    fun applyView(key: Long?, chosen: MediaView, albumOnly: Boolean): GallerySettings = when {
        key != null && albumOnly -> copy(folderViews = folderViews + (key to chosen))
        key != null -> copy(albumsView = chosen, folderViews = emptyMap())
        else -> copy(sort = chosen.sort, grouping = chosen.grouping)
    }

    /** "Media Order" on the Videos page: that page alone. */
    fun applyVideosView(chosen: MediaView): GallerySettings = copy(videosView = chosen)

    /** "Media Order" on the Videos page's Folders tab (or inside one of its folders): those alone. */
    fun applyVideoFoldersView(chosen: MediaView): GallerySettings = copy(videoFoldersView = chosen)

    fun applySearchView(chosen: MediaView): GallerySettings =
        copy(searchView = chosen.copy(grouping = chosen.grouping.takeIf { it in SEARCH_GROUPINGS } ?: Grouping.NONE))

    fun withOwnView(bucketId: Long, own: Boolean): GallerySettings = when {
        !own -> copy(folderViews = folderViews - bucketId)
        bucketId in folderViews -> this
        else -> copy(folderViews = folderViews + (bucketId to albumsView))
    }

    companion object {
        /**
         * Stands in for an album id where Favorites keeps its own things (arrangement,
         * artwork). Real bucket ids are hashes in Int range, so this one can't clash.
         */
        const val FAVORITES_KEY: Long = Long.MIN_VALUE

        /** "Double-tap to skip" choices, in seconds. */
        val SKIP_CHOICES = listOf(2, 5, 10, 30)
        const val MIN_COLUMNS = 2
        const val MAX_COLUMNS = 8

        /** Albums page tile columns. */
        /** The Albums page: two to four columns (one album to a row was too big to be useful). */
        val ALBUM_COLUMN_RANGE = 2..4

        /** "Item Size" steps: 0 is the size of a folder's own media list rows. */
        val LIST_ITEM_SIZES = 0..4

        /** Search results group by folder or not at all ("Group by" in their Media Order). */
        val SEARCH_GROUPINGS = listOf(Grouping.NONE, Grouping.FOLDER)
    }
}

/** The key an album or Favorites keeps its own column count under; null for other grids. */
val MediaSource.columnsKey: String?
    get() = when (this) {
        is MediaSource.Album -> "album:$bucketId"
        MediaSource.Favorites -> "favorites"
        is MediaSource.FolderVideos -> "videos:$bucketId"
        else -> null
    }

/** What the viewer's shortcut buttons can do, in the order the buttons appear. */
enum class ViewerAction {
    SHARE,
    FAVORITE,
    PROPERTIES,
    DELETE,
    EDIT,
    ROTATE,
    RENAME,
    MOVE,
    CONVERT,
    SET_AS,
    SCREENSHOT,
    ;

    companion object {
        const val MAX_SHOWN = 5
        val DEFAULT: Set<ViewerAction> = setOf(SHARE, FAVORITE, PROPERTIES, DELETE)
    }
}

/** "IMG_2" before "IMG_10"; case-insensitive. */
object NaturalOrder : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                val si = i
                val sj = j
                while (i < a.length && a[i].isDigit()) i++
                while (j < b.length && b[j].isDigit()) j++
                val na = a.substring(si, i).trimStart('0')
                val nb = b.substring(sj, j).trimStart('0')
                if (na.length != nb.length) return na.length - nb.length
                val cmp = na.compareTo(nb)
                if (cmp != 0) return cmp
            } else {
                val cmp = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                if (cmp != 0) return cmp
                i++
                j++
            }
        }
        return (a.length - i) - (b.length - j)
    }
}
