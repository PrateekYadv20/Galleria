package com.prateek.galleria.ui.components

import android.app.Activity
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.prateek.galleria.data.locked.LockSession
import com.prateek.galleria.data.locked.LockTarget
import com.prateek.galleria.data.locked.LockedStore
import com.prateek.galleria.data.model.Album
import com.prateek.galleria.data.model.Media
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.permission.SpecialAccess
import com.prateek.galleria.util.BatchRename
import com.prateek.galleria.util.ConvertFormat
import com.prateek.galleria.util.batchNames
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Share / favourite / trash / restore / delete / rename / rotate / move for one or many items.
 *
 * With "All files access" on, Galleria changes the files itself, straight after its own dialog.
 * Without it (or for any item it can't change), it asks Android through MediaStore's requests,
 * which "Media management" lets through without Android's confirmation. Results arrive through
 * the repository's ContentObserver; [onDone] reports whether the change went ahead.
 */
@Stable
class MediaActions internal constructor(
    private val context: Context,
    private val launcher: ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult>,
    private val useRecycleBin: () -> Boolean,
    /** Settings → "Skip Confirmation Dialogs". */
    private val skipConfirmation: () -> Boolean,
    /** Settings → "Delete Empty Folders after removing their media". */
    private val deleteEmptyFolders: () -> Boolean,
    private val session: DeleteSession,
    private val scope: CoroutineScope,
    private val onDone: (Boolean) -> Unit,
) {
    /** True when [delete] moves items to the recycle bin; false when it deletes them for good. */
    val deletesToRecycleBin: Boolean get() = useRecycleBin()

    /** Items waiting for the user's answer in [DeleteConfirmDialog]; `null` when none. */
    var pendingDelete: List<Media>? by mutableStateOf(null)
        private set

    /**
     * Delete as set in Settings → "Move deleted items to recycle bin", after Galleria's own
     * confirmation dialog. No dialog with Settings → "Skip Confirmation Dialogs" on, or once the
     * user ticks "Do not ask again in this session".
     */
    fun delete(items: List<Media>) {
        if (items.isEmpty()) return
        when {
            session.skipConfirmation -> perform(items, session.skipRecycleBin)
            skipConfirmation() -> perform(items, skipRecycleBin = false)
            else -> pendingDelete = items
        }
    }

    /**
     * Delete as set in Settings (recycle bin or for good) without Galleria's own dialog, for a
     * screen where the user has just said so already (Cleanup's "Delete").
     */
    fun deleteNow(items: List<Media>) {
        if (items.isNotEmpty()) perform(items, skipRecycleBin = false)
    }

    /** "Yes" in [DeleteConfirmDialog]. */
    fun confirmDelete(dontAskAgain: Boolean, skipRecycleBin: Boolean) {
        val items = pendingDelete ?: return
        pendingDelete = null
        if (dontAskAgain) {
            session.skipConfirmation = true
            session.skipRecycleBin = skipRecycleBin
        }
        perform(items, skipRecycleBin)
    }

    /** "No", back, or a tap outside [DeleteConfirmDialog]. */
    fun cancelDelete() {
        pendingDelete = null
    }

    private fun perform(items: List<Media>, skipRecycleBin: Boolean) {
        if (useRecycleBin() && !skipRecycleBin) trash(items) else deleteForever(items)
    }

    /** "New Folder" (an album's ⋮ menu) is waiting for a name inside [pendingNewFolder]; null when not. */
    var pendingNewFolder: String? by mutableStateOf(null)
        private set

    /**
     * "New Folder": asks for a name for a folder inside [relativePath] (the open album's folder,
     * like "DCIM/Camera/"). Android only lets an app make an empty folder with All files access;
     * without it, its settings page opens instead.
     */
    fun newFolder(relativePath: String) {
        if (!allFilesAccess) {
            Toast.makeText(context, "Creating folders needs All files access", Toast.LENGTH_LONG).show()
            SpecialAccess.ALL_FILES.openSystemPage(context)
            return
        }
        pendingNewFolder = relativePath
    }

    fun cancelNewFolder() {
        pendingNewFolder = null
    }

    /** Makes the folder [name] inside [pendingNewFolder]. */
    fun createFolder(name: String) {
        val parent = pendingNewFolder ?: return
        pendingNewFolder = null
        @Suppress("DEPRECATION") // with All files access, the storage root is the real path
        val folder = File(File(Environment.getExternalStorageDirectory(), parent), name.trim())
        scope.launch(Dispatchers.IO) {
            val made = !folder.exists() && folder.mkdirs()
            if (made) CreatedFolders.add(context, "$parent${folder.name}/")
            withContext(Dispatchers.Main) {
                val text = when {
                    made -> "Folder “${folder.name}” created. Use “Move to folder” to add photos to it."
                    folder.exists() -> "“${folder.name}” already exists here"
                    else -> "Couldn't create the folder"
                }
                Toast.makeText(context, text, Toast.LENGTH_LONG).show()
            }
        }
    }

    /** Favourite, trash, restore and permanent delete need Android 11+. */
    val canModify: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    fun share(items: List<Media>) {
        if (items.isEmpty()) return
        // A whole album can be thousands of files; Android can't hand that many to another app
        // in one go, so a very large share is limited to the first ones shown.
        if (items.size > MAX_SHARE) {
            Toast.makeText(context, "Sharing the first $MAX_SHARE items", Toast.LENGTH_SHORT).show()
            return share(items.take(MAX_SHARE))
        }
        val intent = if (items.size == 1) {
            Intent(Intent.ACTION_SEND)
                .setType(items[0].mimeType)
                .putExtra(Intent.EXTRA_STREAM, items[0].uri)
        } else {
            val mimes = items.map { it.mimeType.substringBefore('/') }.toSet()
            Intent(Intent.ACTION_SEND_MULTIPLE)
                .setType(if (mimes.size == 1) "${mimes.first()}/*" else "*/*")
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(items.map { it.uri }))
        }.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(Intent.createChooser(intent, null))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app can share this", Toast.LENGTH_SHORT).show()
        }
    }

    fun setFavorite(items: List<Media>, favorite: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || items.isEmpty()) return
        change(items, request = { MediaStore.createFavoriteRequest(resolver, it, favorite) }) { media ->
            updateColumn(media, MediaStore.MediaColumns.IS_FAVORITE, if (favorite) 1 else 0)
        }
    }

    fun trash(items: List<Media>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || items.isEmpty()) return
        change(items, request = { MediaStore.createTrashRequest(resolver, it, true) }) { media ->
            updateColumn(media, MediaStore.MediaColumns.IS_TRASHED, 1)
        }
    }

    fun restore(items: List<Media>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || items.isEmpty()) return
        change(items, request = { MediaStore.createTrashRequest(resolver, it, false) }) { media ->
            updateColumn(media, MediaStore.MediaColumns.IS_TRASHED, 0)
        }
    }

    fun deleteForever(items: List<Media>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || items.isEmpty()) return
        val request = { uris: List<Uri> -> MediaStore.createDeleteRequest(resolver, uris) }
        val direct = { media: Media -> resolver.delete(media.uri, includingTrashed()) > 0 }
        if (!deleteEmptyFolders()) {
            change(items, request, direct = direct)
            return
        }
        // Where the items are has to be read before they're gone.
        scope.launch(Dispatchers.IO) {
            val folders = foldersOf(items)
            withContext(Dispatchers.Main) { change(items, request, after = { removeEmptyFolders(folders) }, direct = direct) }
        }
    }

    /** Hands the item to an editor app. */
    fun edit(media: Media) {
        val intent = Intent(Intent.ACTION_EDIT)
            .setDataAndType(media.uri, media.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        startChooser(intent, "Edit with", "No app can edit this")
    }

    /** "Set as": wallpaper, contact photo and so on, offered by the apps that take images. */
    fun setAs(media: Media) {
        val intent = Intent(Intent.ACTION_ATTACH_DATA)
            .setDataAndType(media.uri, media.mimeType)
            .putExtra("mimeType", media.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startChooser(intent, "Set as", "No app can use this")
    }

    /** Renames the file, keeping its extension. */
    fun rename(media: Media, newBaseName: String) {
        val base = newBaseName.trim()
        if (base.isEmpty()) return
        val extension = media.name.substringAfterLast('.', "")
        renameFiles(mapOf(media to if (extension.isEmpty()) base else "$base.$extension"), "Couldn't rename")
    }

    /** Items waiting for new names in [RenameSelectionDialog]; `null` when none. */
    var pendingRename: List<Media>? by mutableStateOf(null)
        private set

    /** "Rename" for a selection: asks for the name(s) in [RenameSelectionDialog]. */
    fun rename(items: List<Media>) {
        if (items.isNotEmpty() && canModify) pendingRename = items
    }

    /** Cancel, back or a tap outside [RenameSelectionDialog]. */
    fun cancelRename() {
        pendingRename = null
    }

    /**
     * OK in [RenameSelectionDialog]: one item takes [text] as its name; several are renamed as
     * [mode] says, numbered in the order they're shown (top first).
     */
    fun renameTo(mode: BatchRename, text: String) {
        val items = pendingRename ?: return
        pendingRename = null
        val single = items.singleOrNull()
        if (single != null) {
            rename(single, text)
            return
        }
        if (text.isBlank()) return
        renameFiles(items.zip(batchNames(items.map { it.name }, mode, text)).toMap(), "Couldn't rename some items")
    }

    private fun renameFiles(names: Map<Media, String>, failure: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val changes = names.filter { (media, name) -> name != media.name }
        if (changes.isEmpty()) return
        val byId = changes.mapKeys { it.key.id }
        withWriteAccess(changes.keys.toList(), failure) {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, byId.getValue(it.id)) }
            check(resolver.update(it.uri, values, null, null) > 0)
        }
    }

    /** Photos and GIFs waiting for a format in [ConvertGifDialog]; `null` when none. */
    var pendingConvert: List<Media>? by mutableStateOf(null)
        private set

    /** "Convert": the photos and GIFs among [items], asked about in [ConvertGifDialog]. */
    fun convert(items: List<Media>) {
        val pictures = items.filter(::canConvert)
        if (pictures.isNotEmpty()) pendingConvert = pictures
    }

    /** Cancel, back or a tap outside [ConvertGifDialog]. */
    fun cancelConvert() {
        pendingConvert = null
    }

    /**
     * Convert in [ConvertGifDialog]: each item saved beside it as [format]; one already in that
     * format is left alone. A GIF gives its first frame, or with [everyFrame] all its frames in
     * a folder of their own beside it. The originals stay.
     */
    fun convertTo(format: ConvertFormat, everyFrame: Boolean) {
        val items = pendingConvert?.filter { ConvertFormat.of(it.mimeType) != format } ?: return
        pendingConvert = null
        if (items.isEmpty()) return
        Toast.makeText(context, if (items.size == 1) "Converting…" else "Converting ${items.size} items…", Toast.LENGTH_SHORT).show()
        scope.launch {
            var saved = 0
            var failed = 0
            withContext(Dispatchers.IO) {
                for (item in items) {
                    runCatching {
                        val file = if (allFilesAccess) runCatching { filePath(item.uri) }.getOrNull()?.let(::File) else null
                        if (item.isGif) {
                            MediaConverter.convertGif(context, item, file, format, everyFrame)
                        } else {
                            MediaConverter.convertImage(context, item, file, format)
                            1
                        }
                    }.onSuccess { saved += it }.onFailure { failed++ }
                }
            }
            withContext(Dispatchers.Main) {
                val images = "${format.label} ${if (saved == 1) "image" else "images"}"
                val message = when {
                    saved == 0 -> "Couldn't convert"
                    failed > 0 -> "Saved $saved $images; $failed couldn't be converted"
                    else -> "Saved $saved $images"
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                onDone(saved > 0)
            }
        }
    }

    /** Items waiting for a folder in [MoveToFolderDialog]; `null` when none. */
    var pendingMove: List<Media>? by mutableStateOf(null)
        private set

    /** "Move to folder": asks where, in [MoveToFolderDialog]. */
    fun move(items: List<Media>) {
        if (items.isNotEmpty() && canModify) pendingMove = items
    }

    /** Back, Cancel or a tap outside [MoveToFolderDialog]. */
    fun cancelMove() {
        pendingMove = null
    }

    /** A folder picked in [MoveToFolderDialog]: moves every item that isn't already there. */
    fun moveTo(album: Album) = moveTo(album.relativePath, album.bucketId) {
        filePath(album.cover.uri)?.let { File(it).parentFile }
    }

    /** An empty folder "New folder" made, picked in [MoveToFolderDialog] ([relativePath] like "Pictures/Trips/"). */
    fun moveToFolder(relativePath: String) = moveTo(relativePath, bucketId = null) {
        @Suppress("DEPRECATION") // with All files access, the storage root is the real path
        File(Environment.getExternalStorageDirectory(), relativePath)
    }

    /** "New folder" in [MoveToFolderDialog]: a new folder [name] inside Pictures, made by moving the items in. */
    fun moveToNewFolder(name: String) {
        val clean = name.trim().replace("/", "")
        if (clean.isEmpty()) return
        moveToFolder("Pictures/$clean/")
    }

    private fun moveTo(relativePath: String, bucketId: Long?, folder: () -> File?) {
        val items = pendingMove.orEmpty().filter { bucketId == null || it.bucketId != bucketId }
        pendingMove = null
        if (items.isEmpty()) return
        RecentFolders.add(context, relativePath)
        val failure = if (items.size == 1) "Couldn't move this item" else "Couldn't move some items"
        if (!deleteEmptyFolders()) {
            withWriteAccess(items, failure) { moveFile(it, relativePath, folder) }
            return
        }
        scope.launch(Dispatchers.IO) {
            val folders = foldersOf(items)
            withContext(Dispatchers.Main) {
                withWriteAccess(items, failure, after = { removeEmptyFolders(folders) }) { moveFile(it, relativePath, folder) }
            }
        }
    }

    /** The folders on disk that hold [items] (recycle bin items included), read while they're there. */
    private fun foldersOf(items: List<Media>): List<File> =
        items.distinctBy { it.bucketId }
            .mapNotNull { media -> runCatching { dataPath(media.uri) }.getOrNull()?.let { File(it).parentFile } }
            .distinct()

    private fun dataPath(uri: Uri): String? {
        val columns = arrayOf(MediaStore.MediaColumns.DATA)
        val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            resolver.query(uri, columns, includingTrashed(), null)
        } else {
            resolver.query(uri, columns, null, null, null)
        }
        return cursor?.use { if (it.moveToFirst()) it.getString(0) else null }
    }

    /**
     * "Delete Empty Folders after removing their media": each of [folders] left with nothing in
     * it at all (not even a recycle bin item, which still lives there) is deleted from the device,
     * without asking. A storage's own top-level folders (DCIM, Pictures…) always stay.
     */
    private fun removeEmptyFolders(folders: List<File>) {
        for (folder in folders) {
            val parent = folder.parentFile ?: continue
            if (isStorageRoot(folder) || isStorageRoot(parent)) continue
            if (folder.isDirectory && folder.list()?.isEmpty() == true && runCatching { folder.delete() }.getOrDefault(false)) {
                MediaScannerConnection.scanFile(context, arrayOf(folder.path), null, null)
            }
        }
    }

    private fun isStorageRoot(dir: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val volumes = context.getSystemService(StorageManager::class.java)?.storageVolumes.orEmpty()
            if (volumes.any { it.directory == dir }) return true
        }
        return dir == Environment.getExternalStorageDirectory() || dir.parentFile == null
    }

    /**
     * MediaStore moves the file when its folder changes, keeping favourites and the rest. It only
     * takes folders that suit the file (photos live under DCIM/ or Pictures/, for example), so with
     * "All files access" Galleria moves the file itself into any other folder and has Android
     * index it again.
     */
    private fun moveFile(media: Media, relativePath: String, folderOf: () -> File?) {
        val values = ContentValues().apply { put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath) }
        if (runCatching { resolver.update(media.uri, values, null, null) > 0 }.getOrDefault(false)) return
        check(allFilesAccess)
        val from = File(checkNotNull(filePath(media.uri)))
        val folder = checkNotNull(folderOf()).apply { if (!isDirectory) mkdirs() }
        val to = freeName(folder, from.name)
        check(from.renameTo(to))
        MediaScannerConnection.scanFile(context, arrayOf(from.path, to.path), null, null)
    }

    private fun filePath(uri: Uri): String? =
        resolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    private val resolver get() = context.contentResolver

    /** "All files access": Galleria may change any file itself, without asking Android. */
    private val allFilesAccess: Boolean get() = SpecialAccess.ALL_FILES.allowed(context)

    private fun updateColumn(media: Media, column: String, value: Int): Boolean {
        val values = ContentValues().apply { put(column, value) }
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            resolver.update(media.uri, values, includingTrashed()) > 0
    }

    /** Lets an update or delete reach items in the recycle bin too. */
    @RequiresApi(Build.VERSION_CODES.R)
    private fun includingTrashed() = Bundle().apply {
        putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_INCLUDE)
    }

    /**
     * With "All files access", runs [direct] on each item itself; whatever it can't change (or
     * everything, without that access) goes to Android's [request] instead.
     */
    private fun change(
        items: List<Media>,
        request: (List<Uri>) -> PendingIntent,
        /** Runs (in the background) once the change has gone through, either way. */
        after: (() -> Unit)? = null,
        direct: (Media) -> Boolean,
    ) {
        if (!allFilesAccess) {
            afterRequest = after
            launch(request(items.uris()))
            return
        }
        scope.launch(Dispatchers.IO) {
            val failed = items.filterNot { runCatching { direct(it) }.getOrDefault(false) }
            if (failed.size < items.size) after?.let { runCatching(it) }
            withContext(Dispatchers.Main) {
                if (failed.isEmpty()) {
                    onDone(true)
                } else {
                    afterRequest = after
                    launch(request(failed.uris()))
                }
            }
        }
    }

    /** What to do once Android's confirmation for the last [change] comes back with a yes. */
    private var afterRequest: (() -> Unit)? = null

    /**
     * "Move to Lock Folder" for a selection: Lock Folder opens (asking for its password) and asks
     * where they go, then [moveToLockFolder] moves them.
     */
    fun askLockFolder(items: List<Media>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || items.isEmpty()) return
        (context.applicationContext as com.prateek.galleria.GalleriaApp).container.lockRequests.ask(items.map { it.id }, fromAlbums = false)
        onDone(true)
    }

    /**
     * "Move to Lock Folder": copies [items] file by file into the Lock Folder album(s) [target]
     * picks, then deletes the originals, so nothing else on the phone can see them any more, and
     * removes folders left empty. Copies whose original can't be deleted (or when the user says no
     * to Android's question) are taken back out again, so nothing is doubled.
     */
    fun moveToLockFolder(items: List<Media>, store: LockedStore, target: LockTarget) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || items.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            val folders = foldersOf(items)
            val staged = store.stage(items, target)
            val copied = items.filter { it.id in staged.placed }
            suspend fun finish(failed: List<Media>) {
                if (failed.isNotEmpty()) store.drop(failed.mapNotNull { staged.placed[it.id] })
                if (failed.size < copied.size) runCatching { removeEmptyFolders(folders) }
                withContext(Dispatchers.Main) {
                    val moved = copied.size - failed.size
                    val text = when {
                        failed.isEmpty() -> if (moved == 1) "Moved to Lock Folder" else "Moved $moved items to Lock Folder"
                        moved > 0 -> "${failed.size} items couldn't be moved"
                        else -> "Couldn't move to Lock Folder"
                    }
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                    onDone(moved > 0)
                }
            }
            when {
                staged.noSpace || copied.isEmpty() -> withContext(Dispatchers.Main) {
                    val text = if (staged.noSpace) "Not enough free space to move this" else "Couldn't move to Lock Folder"
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                    onDone(false)
                }
                allFilesAccess -> finish(deleteAll(copied))
                else -> withContext(Dispatchers.Main) {
                    val copies = staged.placed.values.toList()
                    pendingLock = PendingLock(onGranted = { finish(emptyList()) }, onDenied = { store.drop(copies) })
                    LockSession.awaitingSystemDialog = true
                    if (!launch(MediaStore.createDeleteRequest(resolver, copied.uris()))) {
                        LockSession.awaitingSystemDialog = false
                        pendingLock = null
                        scope.launch(Dispatchers.IO) { store.drop(copies) }
                    }
                }
            }
        }
    }

    /**
     * With All files access: deletes [items] a few hundred per call (one call each per item was
     * the slow part of a big move), then one by one whatever is still there. Returns what stayed.
     */
    @RequiresApi(Build.VERSION_CODES.R)
    private fun deleteAll(items: List<Media>): List<Media> {
        val files = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        for (chunk in items.chunked(DELETE_CHUNK)) {
            runCatching { resolver.delete(files, "${MediaStore.MediaColumns._ID} IN (${chunk.joinToString(",") { it.id.toString() }})", null) }
        }
        val left = HashSet<Long>()
        for (chunk in items.chunked(DELETE_CHUNK)) {
            runCatching {
                resolver.query(
                    files,
                    arrayOf(MediaStore.MediaColumns._ID),
                    "${MediaStore.MediaColumns._ID} IN (${chunk.joinToString(",") { it.id.toString() }})",
                    null,
                    null,
                )?.use { c -> while (c.moveToNext()) left += c.getLong(0) }
            }
        }
        return items.filter { it.id in left }
            .filterNot { runCatching { resolver.delete(it.uri, null, null) > 0 }.getOrDefault(false) }
    }

    private class PendingLock(val onGranted: suspend () -> Unit, val onDenied: suspend () -> Unit)

    /** A [moveToLockFolder] waiting for Android's answer about deleting the originals. */
    private var pendingLock: PendingLock? = null

    /** The answer to a change request Android asked the user about. */
    internal fun onChangeResult(granted: Boolean) {
        pendingLock?.let { lock ->
            LockSession.awaitingSystemDialog = false
            pendingLock = null
            scope.launch(Dispatchers.IO) { if (granted) lock.onGranted() else lock.onDenied() }
            return
        }
        val after = afterRequest ?: return
        afterRequest = null
        if (granted) scope.launch(Dispatchers.IO) { runCatching(after) }
    }

    private var pendingWrite: PendingWrite? = null

    private class PendingWrite(val items: List<Media>, val failure: String, val after: (() -> Unit)?, val write: (Media) -> Unit)

    /**
     * Runs [write] on each item: straight away with "All files access", otherwise once Android
     * grants write access ("Media management" lets that through without asking).
     */
    private fun withWriteAccess(items: List<Media>, failure: String, after: (() -> Unit)? = null, write: (Media) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        if (!allFilesAccess) {
            requestWrite(PendingWrite(items, failure, after, write))
            return
        }
        scope.launch(Dispatchers.IO) {
            val failed = items.filterNot { runCatching { write(it) }.isSuccess }
            if (failed.size < items.size) after?.let { runCatching(it) }
            withContext(Dispatchers.Main) {
                if (failed.isEmpty()) onDone(true) else requestWrite(PendingWrite(failed, failure, after, write))
            }
        }
    }

    private fun requestWrite(pending: PendingWrite) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        pendingWrite = pending
        launch(MediaStore.createWriteRequest(resolver, pending.items.uris()))
    }

    /** The answer to a write request; false when the result was for another kind of request. */
    internal fun onWriteResult(granted: Boolean): Boolean {
        val pending = pendingWrite ?: return false
        pendingWrite = null
        if (granted) {
            scope.launch(Dispatchers.IO) {
                val failed = pending.items.count { runCatching { pending.write(it) }.isFailure }
                if (failed < pending.items.size) pending.after?.let { runCatching(it) }
                withContext(Dispatchers.Main) {
                    if (failed > 0) Toast.makeText(context, pending.failure, Toast.LENGTH_SHORT).show()
                    onDone(failed < pending.items.size)
                }
            }
        }
        return true
    }

    private fun startChooser(intent: Intent, title: String, noApp: String) {
        try {
            context.startActivity(Intent.createChooser(intent, title))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, noApp, Toast.LENGTH_SHORT).show()
        }
    }

    private fun List<Media>.uris(): List<Uri> = map { it.uri }

    /** False when it couldn't be shown (the screen may have closed while a change was running). */
    private fun launch(pending: PendingIntent): Boolean =
        runCatching { launcher.launch(IntentSenderRequest.Builder(pending.intentSender).build()) }.isSuccess
}

@Composable
fun rememberMediaActions(onDone: (confirmed: Boolean) -> Unit = {}): MediaActions {
    val context = LocalContext.current
    val container = LocalAppContainer.current
    val settings = container.settings
    val session = container.deleteSession
    val callback by rememberUpdatedState(onDone)
    val created = remember { arrayOfNulls<MediaActions>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        val ok = it.resultCode == Activity.RESULT_OK
        if (created[0]?.onWriteResult(ok) != true) {
            created[0]?.onChangeResult(ok)
            callback(ok)
        }
    }
    return remember(context, launcher, settings, session) {
        MediaActions(
            context,
            launcher,
            useRecycleBin = { settings.state.value.moveToRecycleBin },
            skipConfirmation = { settings.state.value.skipDeleteConfirmation },
            deleteEmptyFolders = { settings.state.value.deleteEmptyFolders },
            session = session,
            scope = container.appScope,
        ) {
            callback(it)
        }.also { created[0] = it }
    }
}


/** [name] in [folder], or "name (1).ext", "name (2).ext"… when that is taken. */
internal fun freeName(folder: File, name: String): File {
    val base = name.substringBeforeLast('.')
    val extension = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
    var file = File(folder, name)
    var n = 1
    while (file.exists()) file = File(folder, "$base (${n++})$extension")
    return file
}

/** Answers from the delete dialog that last until the app is closed ("in this session"). */
class DeleteSession {
    var skipConfirmation: Boolean = false
    var skipRecycleBin: Boolean = false
}

/** "On video tap → Open default player app": hands the video to the system's video player. */
fun openInExternalPlayer(context: Context, media: Media) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(media.uri, media.mimeType)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No video player app found", Toast.LENGTH_SHORT).show()
    }
}

/** Items deleted per call when moving into Lock Folder (well under SQLite's limit on terms). */
private const val DELETE_CHUNK = 400

/** Most files handed to another app in one share. */
private const val MAX_SHARE = 500

/**
 * Folders "New folder" made, which stay empty (so out of MediaStore and the Albums page) until
 * something is moved in: "Move to folder" lists them too, so they can be filled.
 */
object CreatedFolders {
    private const val PREFS = "created_folders"
    private const val KEY = "paths"

    fun add(context: Context, relativePath: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY, prefs.getStringSet(KEY, emptySet()).orEmpty() + relativePath).apply()
    }

    /** The ones still on the device and not yet an album of [albumPaths] (each like "Pictures/Trips/"). */
    fun emptyOnes(context: Context, albumPaths: Set<String>): List<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = prefs.getStringSet(KEY, emptySet()).orEmpty()
        @Suppress("DEPRECATION") // with All files access, the storage root is the real path
        val root = Environment.getExternalStorageDirectory()
        val (kept, gone) = saved.partition { path -> path !in albumPaths && File(root, path).isDirectory }
        // Filled (now an album) or deleted: no longer needs listing.
        if (gone.isNotEmpty()) prefs.edit().putStringSet(KEY, kept.toSet()).apply()
        return kept.sorted()
    }
}

/** The folders "Move to folder" moved into lately, newest first: its Recent row. */
object RecentFolders {
    private const val PREFS = "recent_move_folders"
    private const val KEY = "paths"
    private const val KEEP = 8

    fun add(context: Context, relativePath: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val list = listOf(relativePath) + get(context).filter { it != relativePath }
        prefs.edit().putString(KEY, list.take(KEEP).joinToString("\n")).apply()
    }

    fun get(context: Context): List<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
}

/** Whether "Convert" takes [media]: photos and GIFs, not videos, vector drawings or Lock Folder items. */
fun canConvert(media: Media): Boolean = !media.isVideo && !media.isSvg && !media.isLocked && media.mimeType.startsWith("image/")
