package com.prateek.galleria.util

/** What "Convert" can save a picture as. */
enum class ConvertFormat(val label: String, val extension: String, val mimeType: String) {
    PNG("PNG", "png", "image/png"),
    JPG("JPG", "jpg", "image/jpeg"),
    GIF("GIF", "gif", "image/gif"),
    ;

    companion object {
        /** The format a file of [mimeType] already is; null for any other kind (WebP, HEIC…). */
        fun of(mimeType: String): ConvertFormat? = when (mimeType.lowercase()) {
            "image/png" -> PNG
            "image/jpeg", "image/jpg" -> JPG
            "image/gif" -> GIF
            else -> null
        }

        /**
         * The formats on offer for items of these [mimeTypes]: all but one every item already is
         * (a PNG can't be converted to PNG). In a mixed selection every format stays, and the
         * items already in the one picked are left alone.
         */
        fun choicesFor(mimeTypes: List<String>): List<ConvertFormat> {
            val sources = mimeTypes.map(::of)
            return entries.filter { format -> sources.any { it != format } }
        }
    }
}
