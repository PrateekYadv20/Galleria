package com.prateek.galleria.ui.picker

/**
 * What another app asked Galleria to pick ("Choose a photo" for a profile picture, an attachment…):
 * which kinds of media it takes, and whether it takes more than one.
 *
 * [mimeTypes] are the types it takes ("image/\*", "image/jpeg", "video/\*", "\*\/\*").
 */
data class PickRequest(
    val mimeTypes: List<String>,
    val multiple: Boolean,
) {
    val photos: Boolean get() = mimeTypes.any { it.kindMatches("image") }
    val videos: Boolean get() = mimeTypes.any { it.kindMatches("video") }

    /** Whether an item of this MIME type can go back to the app. */
    fun accepts(mimeType: String): Boolean = mimeTypes.any { mimeMatches(it, mimeType) }

    /**
     * The type a cropped photo goes back as: JPEG, or PNG when that is all the app takes (or
     * the photo has see-through parts and the app takes PNG); null when it takes neither.
     */
    fun croppedMimeType(hasAlpha: Boolean): String? {
        val jpeg = accepts("image/jpeg")
        val png = accepts("image/png")
        return when {
            png && (hasAlpha || !jpeg) -> "image/png"
            jpeg -> "image/jpeg"
            else -> null
        }
    }

    /** Whether Crop is offered for an item of [mimeType]: still photos, not GIFs, vectors or videos. */
    fun canCrop(mimeType: String): Boolean =
        mimeType.startsWith("image/") && mimeType != "image/gif" && mimeType != "image/svg+xml" &&
            croppedMimeType(hasAlpha = false) != null

    /** The page's title: "Choose a photo", "Choose videos", "Choose a photo or video"… */
    val title: String
        get() {
            val noun = when {
                photos && videos -> if (multiple) "photos or videos" else "photo or video"
                videos -> if (multiple) "videos" else "video"
                else -> if (multiple) "photos" else "photo"
            }
            return if (multiple) "Choose $noun" else "Choose a $noun"
        }

    companion object {
        /**
         * From the pieces of a PICK or GET_CONTENT intent: its [type], the
         * EXTRA_MIME_TYPES list, the [data] Uri (a PICK aimed at MediaStore's images or videos)
         * and EXTRA_ALLOW_MULTIPLE.
         */
        fun of(type: String?, extraMimeTypes: List<String>?, data: String?, allowMultiple: Boolean): PickRequest {
            val listed = extraMimeTypes.orEmpty().map(::normalize).filter { it.isNotEmpty() }
            val types = when {
                listed.isNotEmpty() -> listed
                type != null && normalize(type).isNotEmpty() -> listOf(normalize(type))
                data != null && "/video" in data -> listOf("video/*")
                data != null && "/images" in data -> listOf("image/*")
                // Nothing said: any photo or video.
                else -> listOf("image/*", "video/*")
            }
            return PickRequest(types, allowMultiple)
        }

        /** A MediaStore "directory" type ("vnd.android.cursor.dir/image") as a MIME pattern. */
        private fun normalize(type: String): String {
            val t = type.trim().lowercase()
            return when {
                t == "*" -> "*/*"
                t.startsWith("vnd.android.cursor.dir/") -> when (t.substringAfter('/')) {
                    "image" -> "image/*"
                    "video" -> "video/*"
                    else -> ""
                }
                else -> t
            }
        }

        private fun String.kindMatches(kind: String): Boolean = this == "*/*" || substringBefore('/') == kind

        /** "image/\*" matches "image/png"; "\*\/\*" matches anything. */
        fun mimeMatches(pattern: String, mimeType: String): Boolean {
            val p = pattern.lowercase()
            val m = mimeType.lowercase()
            if (p == "*/*" || p == m) return true
            val (pType, pSub) = p.split('/', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            return pSub == "*" && m.substringBefore('/') == pType
        }
    }
}
