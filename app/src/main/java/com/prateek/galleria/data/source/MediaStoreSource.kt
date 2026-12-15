package com.prateek.galleria.data.source

import android.content.ContentResolver
import android.os.Bundle
import androidx.annotation.RequiresApi
import android.database.Cursor
import android.os.Build
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import com.prateek.galleria.data.model.Media
import java.io.File

/**
 * Reads every image and video the app can see in one MediaStore query.
 * One query over the Files table is much faster than separate image + video queries.
 */
class MediaStoreSource(private val resolver: ContentResolver) {

    private val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
    } else {
        MediaStore.Files.getContentUri("external")
    }

    private val selection = "${FileColumns.MEDIA_TYPE} IN (?, ?)"
    private val selectionArgs = arrayOf(
        FileColumns.MEDIA_TYPE_IMAGE.toString(),
        FileColumns.MEDIA_TYPE_VIDEO.toString(),
    )

    fun queryAll(): List<Media> {
        val cursor = resolver.query(
            collection, projection(), selection, selectionArgs, "${FileColumns.DATE_MODIFIED} DESC",
        ) ?: return emptyList()

        val result = ArrayList<Media>(cursor.count)
        cursor.use { c -> c.readAll(result) }
        // Timeline order: newest capture first.
        result.sortWith(compareByDescending<Media> { it.dateTaken }.thenByDescending { it.id })
        return result
    }

    /** Items in the system trash (Android 11+), soonest-to-expire last. */
    @RequiresApi(Build.VERSION_CODES.R)
    fun queryTrashed(): List<Media> {
        val args = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${FileColumns.DATE_EXPIRES} DESC")
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
        }
        val cursor = resolver.query(collection, projection() + FileColumns.DATE_EXPIRES, args, null)
            ?: return emptyList()
        val result = ArrayList<Media>(cursor.count)
        cursor.use { c -> c.readAll(result) }
        return result
    }

    private fun projection(): Array<String> {
        return buildList {
            add(FileColumns._ID)
            add(FileColumns.DISPLAY_NAME)
            add(COL_BUCKET_ID)
            add(COL_BUCKET_NAME)
            add(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) FileColumns.RELATIVE_PATH else COL_DATA)
            add(FileColumns.MIME_TYPE)
            add(FileColumns.MEDIA_TYPE)
            add(FileColumns.SIZE)
            add(COL_DATE_TAKEN)
            add(FileColumns.DATE_MODIFIED)
            add(FileColumns.WIDTH)
            add(FileColumns.HEIGHT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(FileColumns.ORIENTATION)
            add(COL_DURATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) add(FileColumns.IS_FAVORITE)
        }.toTypedArray()
    }

    private fun Cursor.readAll(out: MutableList<Media>) {
        val idCol = getColumnIndexOrThrow(FileColumns._ID)
        val nameCol = getColumnIndexOrThrow(FileColumns.DISPLAY_NAME)
        val bucketIdCol = getColumnIndexOrThrow(COL_BUCKET_ID)
        val bucketNameCol = getColumnIndexOrThrow(COL_BUCKET_NAME)
        val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getColumnIndexOrThrow(FileColumns.RELATIVE_PATH)
        } else {
            getColumnIndexOrThrow(COL_DATA)
        }
        val mimeCol = getColumnIndexOrThrow(FileColumns.MIME_TYPE)
        val typeCol = getColumnIndexOrThrow(FileColumns.MEDIA_TYPE)
        val sizeCol = getColumnIndexOrThrow(FileColumns.SIZE)
        val takenCol = getColumnIndexOrThrow(COL_DATE_TAKEN)
        val modifiedCol = getColumnIndexOrThrow(FileColumns.DATE_MODIFIED)
        val widthCol = getColumnIndexOrThrow(FileColumns.WIDTH)
        val heightCol = getColumnIndexOrThrow(FileColumns.HEIGHT)
        val durationCol = getColumnIndexOrThrow(COL_DURATION)
        val orientationCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) getColumnIndex(FileColumns.ORIENTATION) else -1
        val favCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getColumnIndexOrThrow(FileColumns.IS_FAVORITE)
        } else {
            -1
        }
        val expiresCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getColumnIndex(FileColumns.DATE_EXPIRES)
        } else {
            -1
        }

        while (moveToNext()) {
            val id = getLong(idCol)
            val isVideo = getInt(typeCol) == FileColumns.MEDIA_TYPE_VIDEO
            val rawPath = getString(pathCol).orEmpty()
            val relativePath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                rawPath
            } else {
                File(rawPath).parent.orEmpty()
            }
            val modifiedMs = getLong(modifiedCol) * 1000L
            val takenMs = getLong(takenCol).takeIf { it > 0 } ?: modifiedMs
            // isVideo on Media derives from the MIME type, so make sure it agrees with MEDIA_TYPE.
            val mime = getString(mimeCol)
                ?.takeIf { it.startsWith("video/") == isVideo }
                ?: if (isVideo) "video/*" else "image/*"

            // Width and height as shown: a photo turned a quarter by its EXIF orientation (or a
            // video by its rotation) is stored sideways.
            val quarterTurned = orientationCol >= 0 && getInt(orientationCol) % 180 != 0
            val storedWidth = getInt(widthCol)
            val storedHeight = getInt(heightCol)

            out += Media(
                id = id,
                // Trashed files are renamed ".trashed-<expiry>-<name>" on disk.
                name = getString(nameCol).orEmpty().replace(TRASHED_PREFIX, ""),
                bucketId = getLong(bucketIdCol),
                bucketName = getString(bucketNameCol) ?: relativePath.trimEnd('/').substringAfterLast('/'),
                relativePath = relativePath,
                mimeType = mime,
                size = getLong(sizeCol),
                dateTaken = takenMs,
                dateModified = modifiedMs,
                width = if (quarterTurned) storedHeight else storedWidth,
                height = if (quarterTurned) storedWidth else storedHeight,
                durationMs = getLong(durationCol),
                isFavorite = favCol >= 0 && getInt(favCol) == 1,
                dateExpires = if (expiresCol >= 0) getLong(expiresCol) * 1000L else 0L,
            )
        }
    }

    private companion object {
        // String literals: these columns exist on every supported API level, but the
        // MediaColumns constants for them were only added in API 29.
        const val COL_BUCKET_ID = "bucket_id"
        const val COL_BUCKET_NAME = "bucket_display_name"
        const val COL_DATE_TAKEN = "datetaken"
        const val COL_DURATION = "duration"
        @Suppress("DEPRECATION")
        const val COL_DATA = MediaStore.MediaColumns.DATA
        val TRASHED_PREFIX = Regex("^\\.trashed-\\d+-")
    }
}
