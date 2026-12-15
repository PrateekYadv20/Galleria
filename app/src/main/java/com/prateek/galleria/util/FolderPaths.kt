package com.prateek.galleria.util

import android.net.Uri
import android.provider.DocumentsContract

private const val EXTERNAL_STORAGE = "com.android.externalstorage.documents"
private const val DOWNLOADS = "com.android.providers.downloads.documents"

/**
 * The folder a tree picked in the system's file picker points at, as a path from the top of its
 * storage like MediaStore's relative paths ("DCIM/Camera/"); "" for a whole storage; null for a
 * place that isn't a folder on the phone's storage (a cloud drive, say).
 */
fun folderPathOf(tree: Uri): String? {
    val documentId = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: return null
    return folderPathOf(tree.authority, documentId)
}

/** [folderPathOf] for a document provider's [authority] and a folder's [documentId]. */
fun folderPathOf(authority: String?, documentId: String): String? {
    val path = when (authority) {
        // "primary:DCIM/Camera", or "1234-ABCD:Movies" on a memory card.
        EXTERNAL_STORAGE -> if (':' in documentId) documentId.substringAfter(':') else return null
        DOWNLOADS -> when {
            documentId == "downloads" -> "Download"
            documentId.startsWith("raw:") -> storageRelative(documentId.removePrefix("raw:")) ?: return null
            else -> return null
        }
        else -> return null
    }
    val clean = path.trim('/')
    return if (clean.isEmpty()) "" else "$clean/"
}

/** "/storage/emulated/0/Download/x" → "Download/x" (and the same on a memory card). */
private fun storageRelative(absolute: String): String? {
    val parts = absolute.trim('/').split('/')
    if (parts.firstOrNull() != "storage") return null
    // storage/emulated/<user>/… or storage/<card>/…
    val skip = if (parts.getOrNull(1) == "emulated") 3 else 2
    if (parts.size < skip) return null
    return parts.drop(skip).joinToString("/")
}
