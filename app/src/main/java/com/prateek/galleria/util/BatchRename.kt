package com.prateek.galleria.util

/** How "Rename" changes several files at once. */
enum class BatchRename {
    /** "Full rename": every file gets the new name, numbered from the top: "Name (1).jpg", "Name (2).png"… */
    NUMBERED,

    /** "Add text after filenames": "IMG_0001.jpg" → "IMG_0001 text.jpg" (with whatever was typed). */
    ADD_AFTER,

    /** "Add text before filenames". */
    ADD_BEFORE,
}

/** Characters a file name can't hold. */
const val INVALID_NAME_CHARS = "/\\:*?\"<>|"

/** Whether [text] can go into a file name (and isn't only spaces). */
fun isValidNameText(text: String): Boolean = text.isNotBlank() && text.none { it in INVALID_NAME_CHARS }

/**
 * The new names for [names] (in the order shown, top first), keeping each file's extension.
 * The numbering of [BatchRename.NUMBERED] follows that order.
 */
fun batchNames(names: List<String>, mode: BatchRename, text: String): List<String> =
    names.mapIndexed { i, name ->
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val extension = if (dot > 0) name.substring(dot) else ""
        when (mode) {
            BatchRename.NUMBERED -> "${text.trim()} (${i + 1})$extension"
            BatchRename.ADD_AFTER -> "$base$text$extension"
            BatchRename.ADD_BEFORE -> "$text$base$extension"
        }
    }
