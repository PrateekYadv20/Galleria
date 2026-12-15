package com.prateek.galleria.data.model

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import java.io.File

/** One photo or video row from MediaStore. Kept small: grids hold tens of thousands of these. */
@Immutable
data class Media(
    val id: Long,
    val name: String,
    val bucketId: Long,
    val bucketName: String,
    /** Folder path relative to the storage root, e.g. "DCIM/Camera/". */
    val relativePath: String,
    val mimeType: String,
    val size: Long,
    /** Capture time in ms; falls back to the modified time when the file has none. */
    val dateTaken: Long,
    val dateModified: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val isFavorite: Boolean,
    /** Recycle bin only: when Android deletes it for good (ms), else 0. */
    val dateExpires: Long = 0,
    /** Lock Folder only: the file inside Galleria's own storage; null for MediaStore items. */
    val localPath: String? = null,
) {
    val isVideo: Boolean get() = mimeType.startsWith("video/")

    /** In the Lock Folder: a private file, not a MediaStore item (nothing else on the phone sees it). */
    val isLocked: Boolean get() = localPath != null

    /**
     * Content Uri, built on demand instead of stored: saves one object per item on large
     * libraries and keeps this class free of Android types for plain JVM unit tests.
     */
    val uri: Uri
        get() = if (localPath != null) Uri.fromFile(File(localPath)) else ContentUris.withAppendedId(
            if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            id,
        )
    val isGif: Boolean get() = mimeType == "image/gif"
    val isSvg: Boolean get() = mimeType == "image/svg+xml"
    val isRaw: Boolean get() = mimeType in RAW_MIME_TYPES

    companion object {
        private val RAW_MIME_TYPES = setOf(
            "image/x-adobe-dng", "image/dng", "image/x-canon-cr2", "image/x-canon-cr3",
            "image/x-nikon-nef", "image/x-sony-arw", "image/x-fuji-raf", "image/x-olympus-orf",
            "image/x-panasonic-rw2", "image/x-pentax-pef", "image/x-samsung-srw",
        )
    }
}

/** A folder ("bucket") of media, as shown on the Albums tab. */
@Immutable
data class Album(
    val bucketId: Long,
    val name: String,
    val relativePath: String,
    val cover: Media,
    val count: Int,
    val latest: Long,
)

/** The kinds of item "Filter media" shows or hides. RAW and SVG files count as images. */
enum class MediaKind {
    IMAGES, VIDEOS, GIFS;

    companion object {
        fun of(media: Media): MediaKind = when {
            media.isVideo -> VIDEOS
            media.isGif -> GIFS
            else -> IMAGES
        }

        val ALL: Set<MediaKind> = entries.toSet()
    }
}

/** Only the items whose kind is in [kinds] (all of them when every kind is shown). */
fun List<Media>.ofKinds(kinds: Set<MediaKind>): List<Media> =
    if (kinds.containsAll(MediaKind.ALL)) this else filter { MediaKind.of(it) in kinds }

enum class MediaFilter {
    ALL, PHOTOS, VIDEOS, GIFS;

    fun matches(media: Media): Boolean = when (this) {
        ALL -> true
        PHOTOS -> !media.isVideo
        VIDEOS -> media.isVideo
        GIFS -> media.isGif
    }
}
