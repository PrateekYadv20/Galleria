package com.prateek.galleria.data.locked

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.prateek.galleria.data.model.Media
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One file in a locked album, with what it needs to go back where it was. */
@Serializable
data class LockedEntry(
    /** The file's name inside the album's private folder. */
    val file: String,
    /** Its name before it was locked (it gets this name back). */
    val name: String,
    val mimeType: String,
    val size: Long,
    val dateTaken: Long,
    val dateModified: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long = 0,
    val favorite: Boolean = false,
    /** The folder it came from, like "DCIM/Camera/" (it goes back there); null: the album's own. */
    val relativePath: String? = null,
    /** That folder's name, for when it has to go back under Pictures instead. */
    val folderName: String? = null,
)

/** Which Lock Folder album the items moved in go to ("Add to"). */
sealed interface LockTarget {
    /** One album, "Default folder", for everything. */
    data object Default : LockTarget

    /** An album named like each item's folder now (DCIM/Camera → "Camera"), made or added to. */
    data object OwnFolders : LockTarget

    /** An album of this name, made or added to ("New folder", or one already there). */
    data class Named(val name: String) : LockTarget
}

/** A locked album as saved next to its files. */
@Serializable
data class LockedAlbumRecord(
    val id: String,
    val name: String,
    /** Where it was, like "DCIM/Camera/" (for items that don't say where they came from themselves). */
    val relativePath: String,
    val lockedAt: Long,
    val items: List<LockedEntry>,
)

/** A locked album, its items ready for the grids and the viewer (newest first). */
data class LockedAlbum(val record: LockedAlbumRecord, val media: List<Media>) {
    val id: String get() = record.id
    val name: String get() = record.name
    val count: Int get() = media.size
    val cover: Media? get() = media.firstOrNull()
}

/** How far a move into or out of the Lock Folder has got. */
data class LockProgress(val movingIn: Boolean, val done: Int, val total: Int)

/**
 * The Lock Folder's albums: whole folders moved out of shared storage into Galleria's own private
 * storage, where no other app, file manager or MediaStore scan can see them. Each album is a
 * folder of its files plus an `album.json` saying where they came from, so they can go back.
 *
 * Android deletes this storage when Galleria is uninstalled, and it is left out of backups.
 */
class LockedStore(private val context: Context) {
    private val root = File(context.filesDir, ROOT)
    private val mutex = Mutex()

    private val _albums = MutableStateFlow<List<LockedAlbum>?>(null)

    /** Newest locked first; null until first read. */
    val albums: StateFlow<List<LockedAlbum>?> = _albums.asStateFlow()

    private val _progress = MutableStateFlow<LockProgress?>(null)

    /** The move in or out that's running, if any. */
    val progress: StateFlow<LockProgress?> = _progress.asStateFlow()

    /** Reads every album again from disk. */
    suspend fun refresh() = withContext(Dispatchers.IO) {
        mutex.withLock { _albums.value = readAll() }
    }

    private fun readAll(): List<LockedAlbum> =
        root.listFiles { file -> file.isDirectory }.orEmpty()
            .mapNotNull { dir -> readRecord(dir)?.let { record -> LockedAlbum(record, mediaOf(record, dir)) } }
            .sortedByDescending { it.record.lockedAt }

    private fun readRecord(dir: File): LockedAlbumRecord? =
        runCatching { json.decodeFromString(LockedAlbumRecord.serializer(), File(dir, RECORD).readText()) }.getOrNull()

    private fun writeRecord(dir: File, record: LockedAlbumRecord) {
        // Written beside it and then swapped in, so a crash mid-write never loses the album.
        val temp = File(dir, "$RECORD.tmp")
        temp.writeText(json.encodeToString(LockedAlbumRecord.serializer(), record))
        check(temp.renameTo(File(dir, RECORD)))
    }

    /**
     * Copies [items] into the Lock Folder, into the album(s) [target] says (made, or added to when
     * one of that name is there already). The originals stay until the caller has deleted them;
     * [drop] takes back the copies whose originals couldn't be. A few files copy at once, each
     * straight from file to file inside the kernel, so it goes as fast as the storage allows.
     * Returns where each copied item went.
     */
    suspend fun stage(items: List<Media>, target: LockTarget): Staged = withContext(Dispatchers.IO) {
        mutex.withLock {
            root.mkdirs()
            val needed = items.sumOf { it.size }
            if (root.usableSpace < needed + SPACE_MARGIN) return@withContext Staged(emptyMap(), noSpace = true)
            val existing = readAll()
            val groups = when (target) {
                LockTarget.Default -> mapOf(DEFAULT_ALBUM to items)
                LockTarget.OwnFolders -> items.groupBy { folderNameOf(it) }
                is LockTarget.Named -> mapOf(target.name.trim().ifEmpty { DEFAULT_ALBUM } to items)
            }
            val placed = java.util.concurrent.ConcurrentHashMap<Long, Pair<String, String>>()
            val done = java.util.concurrent.atomic.AtomicInteger()
            val total = items.size
            _progress.value = LockProgress(movingIn = true, done = 0, total = total)
            try {
                for ((name, groupItems) in groups) {
                    val album = existing.firstOrNull { it.name.equals(name, ignoreCase = true) }?.record
                    val id = album?.id ?: UUID.randomUUID().toString()
                    val dir = File(root, id).apply { mkdirs() }
                    // Names are handed out first, so the copies running at once never pick the same one.
                    val taken = HashSet<String>(dir.list().orEmpty().map { it.lowercase() })
                    val jobs = groupItems.map { media -> media to freeName(taken, media.name.ifBlank { "item-${media.id}" }) }
                    val gate = Semaphore(PARALLEL_COPIES)
                    val entries = coroutineScope {
                        jobs.map { (media, fileName) ->
                            async {
                                gate.withPermit {
                                    val entry = copyIn(media, File(dir, fileName))
                                    if (entry != null) placed[media.id] = id to entry.file
                                    _progress.value = LockProgress(movingIn = true, done = done.incrementAndGet(), total = total)
                                    entry
                                }
                            }
                        }.awaitAll().filterNotNull()
                    }
                    when {
                        album != null -> if (entries.isNotEmpty()) {
                            writeRecord(dir, album.copy(items = album.items + entries, lockedAt = System.currentTimeMillis()))
                        }
                        entries.isEmpty() -> dir.deleteRecursively()
                        else -> {
                            val origins = groupItems.map { it.relativePath }.distinct()
                            writeRecord(
                                dir,
                                LockedAlbumRecord(
                                    id = id,
                                    name = name,
                                    relativePath = origins.singleOrNull().orEmpty(),
                                    lockedAt = System.currentTimeMillis(),
                                    items = entries,
                                ),
                            )
                        }
                    }
                }
            } finally {
                _progress.value = null
            }
            _albums.value = readAll()
            Staged(HashMap(placed), noSpace = false)
        }
    }

    class Staged(
        /** Each copied item's id → (album id, file name). */
        val placed: Map<Long, Pair<String, String>>,
        val noSpace: Boolean,
    )

    private fun copyIn(media: Media, target: File): LockedEntry? {
        val copied = runCatching {
            context.contentResolver.openFileDescriptor(media.uri, "r")!!.use { source ->
                val length = copyFile(source.fileDescriptor, target)
                // A short copy (storage removed, file still being written) isn't a copy.
                check(target.length() == length)
            }
            target.setLastModified(media.dateModified)
        }.isSuccess
        if (!copied) {
            target.delete()
            return null
        }
        return LockedEntry(
            file = target.name,
            name = media.name,
            mimeType = media.mimeType,
            size = target.length(),
            dateTaken = media.dateTaken,
            dateModified = media.dateModified,
            width = media.width,
            height = media.height,
            durationMs = media.durationMs,
            favorite = media.isFavorite,
            relativePath = media.relativePath,
            folderName = folderNameOf(media),
        )
    }

    /**
     * Copies [source] into [target], returning how many bytes it holds: inside the kernel when it
     * can (no trip through the app for every block), otherwise through a large buffer.
     */
    private fun copyFile(source: java.io.FileDescriptor, target: File): Long =
        java.io.FileInputStream(source).channel.use { input ->
            java.io.FileOutputStream(target).channel.use { output ->
                val size = runCatching { input.size() }.getOrDefault(-1L)
                if (size >= 0) {
                    var at = 0L
                    while (at < size) {
                        val moved = input.transferTo(at, size - at, output)
                        if (moved <= 0) break
                        at += moved
                    }
                    if (at == size) return@use size
                    // Didn't finish that way: start over the plain way.
                    output.truncate(0)
                    input.position(0)
                }
                val buffer = java.nio.ByteBuffer.allocateDirect(BUFFER)
                var total = 0L
                while (true) {
                    buffer.clear()
                    val read = input.read(buffer)
                    if (read < 0) break
                    buffer.flip()
                    while (buffer.hasRemaining()) output.write(buffer)
                    total += read
                }
                total
            }
        }

    /** "Delete" in Lock Folder: removes whole albums for good (nothing else has a copy). */
    suspend fun deleteAlbums(albumIds: Collection<String>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            albumIds.forEach { File(root, it).deleteRecursively() }
            _albums.value = readAll()
        }
    }

    /** "Delete" inside a Lock Folder album: removes [items] for good; an album left empty goes too. */
    suspend fun deleteItems(albumId: String, items: Collection<Media>) =
        drop(items.mapNotNull { media -> media.localPath?.let { albumId to File(it).name } })

    /** Takes the copies of [placed] items back out (their originals couldn't be deleted). */
    suspend fun drop(placed: Collection<Pair<String, String>>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            for ((albumId, files) in placed.groupBy({ it.first }, { it.second })) {
                val dir = File(root, albumId)
                val record = readRecord(dir) ?: continue
                files.forEach { File(dir, it).delete() }
                val left = record.items.filterNot { it.file in files }
                if (left.isEmpty()) dir.deleteRecursively() else writeRecord(dir, record.copy(items = left))
            }
            _albums.value = readAll()
        }
    }

    /**
     * "Move out": puts every item of [albumIds] back in the folder it came from, under its own
     * name (or "name (1)" beside a newer file of that name), then removes it from here. Folders
     * Android only lets an app write to with All files access ([allFilesAccess] false) get the
     * album back under Pictures instead. Returns how many items couldn't be moved (they stay).
     */
    @RequiresApi(Build.VERSION_CODES.R)
    suspend fun restore(
        albumIds: Collection<String>,
        allFilesAccess: Boolean,
        /** Only these files (names in the album's folder); null moves out everything. */
        only: Set<String>? = null,
    ): Int = withContext(Dispatchers.IO) {
        mutex.withLock {
            val records = albumIds.mapNotNull { id -> readRecord(File(root, id))?.let { id to it } }
            fun LockedAlbumRecord.moving() = if (only == null) items else items.filter { it.file in only }
            val total = records.sumOf { it.second.moving().size }
            val done = java.util.concurrent.atomic.AtomicInteger()
            var failed = 0
            _progress.value = LockProgress(movingIn = false, done = 0, total = total)
            try {
                for ((id, record) in records) {
                    val dir = File(root, id)
                    val gate = Semaphore(PARALLEL_COPIES)
                    val staying = record.items - record.moving().toSet()
                    val left = staying + coroutineScope {
                        record.moving().map { entry ->
                            async {
                                gate.withPermit {
                                    val ok = runCatching { putBack(record, entry, File(dir, entry.file), allFilesAccess) }.getOrDefault(false)
                                    if (ok) File(dir, entry.file).delete()
                                    _progress.value = LockProgress(movingIn = false, done = done.incrementAndGet(), total = total)
                                    entry.takeUnless { ok }
                                }
                            }
                        }.awaitAll().filterNotNull()
                    }
                    failed += left.size - staying.size
                    if (left.isEmpty()) dir.deleteRecursively() else writeRecord(dir, record.copy(items = left))
                }
            } finally {
                _progress.value = null
            }
            _albums.value = readAll()
            failed
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private suspend fun putBack(record: LockedAlbumRecord, entry: LockedEntry, file: File, allFilesAccess: Boolean): Boolean {
        val isVideo = entry.mimeType.startsWith("video/")
        val origin = entry.relativePath ?: record.relativePath
        val folder = restoreFolder(origin, entry.folderName ?: record.name, isVideo)
        if (folder != origin && allFilesAccess && origin.isNotEmpty()) return putBackAsFile(origin, entry, file)
        val resolver = context.contentResolver
        val collection = if (isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, entry.name)
            put(MediaStore.MediaColumns.MIME_TYPE, entry.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.DATE_TAKEN, entry.dateTaken)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            if (entry.favorite) put(MediaStore.MediaColumns.IS_FAVORITE, 1)
        }
        val uri = resolver.insert(collection, values) ?: return false
        val written = runCatching {
            resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out, BUFFER) } }
        }.isSuccess
        if (!written) {
            runCatching { resolver.delete(uri, null, null) }
            return false
        }
        resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        return true
    }

    /** With All files access: the file goes back to exactly where it was, then Android indexes it. */
    @RequiresApi(Build.VERSION_CODES.R)
    private suspend fun putBackAsFile(relativePath: String, entry: LockedEntry, file: File): Boolean {
        @Suppress("DEPRECATION") // with All files access, the storage root is the real path
        val folder = File(Environment.getExternalStorageDirectory(), relativePath)
        if (!folder.isDirectory && !folder.mkdirs()) return false
        // Several go back at once: the free name is taken under a lock.
        val target = synchronized(this) { freeFile(folder, entry.name).also { it.createNewFile() } }
        file.copyTo(target, overwrite = true)
        target.setLastModified(entry.dateModified)
        val uri = scan(target)
        if (entry.favorite && uri != null) {
            runCatching {
                context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_FAVORITE, 1) }, null, null)
            }
        }
        return true
    }

    private suspend fun scan(file: File): Uri? = withTimeoutOrNull(SCAN_TIMEOUT_MS) {
        suspendCancellableCoroutine { done ->
            MediaScannerConnection.scanFile(context, arrayOf(file.path), null) { _, uri -> if (done.isActive) done.resume(uri) }
        }
    }

    private fun mediaOf(record: LockedAlbumRecord, dir: File): List<Media> {
        val bucket = lockedId(record.id)
        return record.items.map { entry ->
            val file = File(dir, entry.file)
            Media(
                id = lockedId("${record.id}/${entry.file}"),
                name = entry.name,
                bucketId = bucket,
                bucketName = record.name,
                relativePath = entry.relativePath ?: record.relativePath,
                mimeType = entry.mimeType,
                size = entry.size,
                dateTaken = entry.dateTaken,
                dateModified = entry.dateModified,
                width = entry.width,
                height = entry.height,
                durationMs = entry.durationMs,
                isFavorite = false,
                localPath = file.path,
            )
        }.sortedByDescending { it.dateTaken }
    }

    companion object {
        private const val ROOT = "locked"

        /** The album "Add to → Default folder" moves items into. */
        const val DEFAULT_ALBUM = "Default folder"

        /** Files copied at once: enough to keep fast storage busy without fighting over it. */
        private const val PARALLEL_COPIES = 3
        private const val RECORD = "album.json"
        private const val BUFFER = 1 shl 16
        private const val SCAN_TIMEOUT_MS = 10_000L

        /** Room left over after a move in, so the phone never fills up completely. */
        private const val SPACE_MARGIN = 200L * 1024 * 1024

        private val json = Json { ignoreUnknownKeys = true }

        /**
         * A stable id for a locked item (or album) from [key]: a 64-bit FNV-1a hash with the top bit
         * set, so it is negative and never the same as a MediaStore id.
         */
        fun lockedId(key: String): Long {
            var hash = -0x340d631b7bdddcdbL // FNV offset basis
            for (ch in key) {
                hash = hash xor ch.code.toLong()
                hash *= 0x100000001b3L
            }
            return hash or Long.MIN_VALUE
        }

        /**
         * Where an album moved out goes, given where it was ([relativePath]). Android only lets an
         * app add photos under DCIM or Pictures (videos also under Movies); anywhere else it goes
         * under Pictures, in a folder of its own name.
         */
        fun restoreFolder(relativePath: String, albumName: String, isVideo: Boolean): String {
            val top = relativePath.substringBefore('/')
            val allowed = if (isVideo) setOf("DCIM", "Pictures", "Movies") else setOf("DCIM", "Pictures")
            if (top in allowed && relativePath.endsWith("/")) return relativePath
            val name = albumName.ifBlank { relativePath.trimEnd('/').substringAfterLast('/') }.ifBlank { "Restored" }
            return "Pictures/$name/"
        }

        /** The name of the folder [media] is in now: "Camera" for DCIM/Camera. */
        fun folderNameOf(media: Media): String =
            media.bucketName.ifBlank { media.relativePath.trimEnd('/').substringAfterLast('/') }.ifBlank { DEFAULT_ALBUM }

        /** [name], or "name (1).ext"… when [taken] (lower-case names) has it; the one picked is added. */
        fun freeName(taken: MutableSet<String>, name: String): String {
            val base = name.substringBeforeLast('.')
            val extension = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
            var candidate = name
            var n = 1
            while (candidate.lowercase() in taken) candidate = "$base (${n++})$extension"
            taken += candidate.lowercase()
            return candidate
        }

        /** [name] in [folder], or "name (1).ext", "name (2).ext"… when that is taken. */
        fun freeFile(folder: File, name: String): File {
            val base = name.substringBeforeLast('.')
            val extension = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
            var file = File(folder, name)
            var n = 1
            while (file.exists()) file = File(folder, "$base (${n++})$extension")
            return file
        }
    }
}

/** Items waiting to go into Lock Folder: [mediaIds], picked one by one or as whole albums. */
data class LockRequest(val mediaIds: Set<Long>, val fromAlbums: Boolean)

/**
 * "Move to Lock Folder" from anywhere (a selection of items, or albums): the request waits here
 * while Lock Folder opens (and asks for its password), which then asks where they go ("Add to").
 */
class LockRequests {
    private val _pending = MutableStateFlow<LockRequest?>(null)
    val pending: StateFlow<LockRequest?> = _pending.asStateFlow()

    private val _opens = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Each one opens Lock Folder (the nav host follows this). */
    val opens: kotlinx.coroutines.flow.SharedFlow<Unit> = _opens

    fun ask(mediaIds: Collection<Long>, fromAlbums: Boolean) {
        if (mediaIds.isEmpty()) return
        _pending.value = LockRequest(mediaIds.toSet(), fromAlbums)
        _opens.tryEmit(Unit)
    }

    /** Done with, or given up (Lock Folder left without an answer). */
    fun clear() {
        _pending.value = null
    }
}
