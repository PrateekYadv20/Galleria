package com.prateek.galleria.data

import com.prateek.galleria.data.model.Media
import java.text.DateFormatSymbols
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * Gallery search. Every word of the query must match the item somewhere:
 * - its file name, ignoring case, accents and separators ("beach sunset" finds
 *   "Beach_Sunset-01.jpg", "cafe" finds "Café.jpg"). Folder (album) names are not searched, so
 *   searching "camera" doesn't list the whole Camera folder;
 * - a type word: photo(s)/picture(s)/image(s), video(s), gif(s), raw, favourite(s);
 * - a date: a year ("2024"), a month name in English or the phone's language ("march", "mar"),
 *   or "today" / "yesterday".
 * Words are combined, so "beach 2024 videos" works. Plural words also match their singular.
 *
 * [ranked] puts the closest matches first: the query found as typed in the file name, then file
 * names that have every word, then items found through a type or date word.
 */
class MediaSearch(
    query: String,
    private val zone: ZoneId = ZoneId.systemDefault(),
    now: Long = System.currentTimeMillis(),
    locale: Locale = Locale.getDefault(),
) {
    private val terms: List<Term>
    private val phrase: String
    private val today: LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    private val needsDate: Boolean

    init {
        val months = monthNames(locale)
        phrase = normalize(query)
        terms = phrase.split(' ').filter { it.isNotEmpty() }.map { word -> Term.of(word, months) }
        needsDate = terms.any { it.year != null || it.month != null || it.daysAgo != null }
    }

    val isBlank: Boolean get() = terms.isEmpty()

    fun matches(media: Media): Boolean = rank(media) != NO_MATCH

    /**
     * How closely [media] matches: [EXACT] when the file name holds the query as typed,
     * [NAME] when it holds every word, [MEANING] when some words only match as a type or date,
     * [NO_MATCH] otherwise.
     */
    fun rank(media: Media): Int {
        if (terms.isEmpty()) return EXACT
        val text = SearchText(media)
        if (text.contains(phrase)) return EXACT
        var rank = NAME
        var date: LocalDate? = null
        for (term in terms) {
            if (term.words.any { text.contains(it) }) continue
            if (date == null && needsDate) date = Instant.ofEpochMilli(media.dateTaken).atZone(zone).toLocalDate()
            if (!term.hasMeaning(media, date, today)) return NO_MATCH
            rank = MEANING
        }
        return rank
    }

    /** [items] that match, closest matches first, keeping the order of [items] within each rank. */
    fun ranked(items: List<Media>): List<Media> {
        if (terms.isEmpty()) return items
        return items.map { it to rank(it) }.filter { it.second != NO_MATCH }.sortedBy { it.second }.map { it.first }
    }

    /** One word of the query, with whatever extra meaning it has (a type, a year, a month…). */
    private class Term(
        val words: List<String>,
        val kind: Kind?,
        val year: Int?,
        val month: Int?,
        val daysAgo: Long?,
    ) {
        /** Whether the word matches [media] as a type or a date rather than as text. */
        fun hasMeaning(media: Media, date: LocalDate?, today: LocalDate): Boolean {
            if (kind != null && kind.matches(media)) return true
            if (date != null) {
                if (year != null && date.year == year) return true
                if (month != null && date.monthValue == month) return true
                if (daysAgo != null && date == today.minusDays(daysAgo)) return true
            }
            return false
        }

        companion object {
            fun of(word: String, months: Map<String, Int>): Term {
                // "screenshots" should still find "Screenshot_1.png".
                val singular = if (word.length > 3 && word.endsWith('s')) word.dropLast(1) else null
                return Term(
                    words = listOfNotNull(word, singular),
                    kind = Kind.byWord[word] ?: singular?.let { Kind.byWord[it] },
                    year = word.toIntOrNull()?.takeIf { word.length == 4 && it in 1900..2200 },
                    month = months[word],
                    daysAgo = when (word) {
                        "today" -> 0
                        "yesterday" -> 1
                        else -> null
                    },
                )
            }
        }
    }

    private enum class Kind(vararg val words: String) {
        PHOTO("photo", "picture", "pic", "image"),
        VIDEO("video", "vid", "movie", "clip"),
        GIF("gif", "animation", "animated"),
        RAW("raw", "dng"),
        FAVORITE("favorite", "favourite", "fav", "fave", "starred", "liked");

        fun matches(media: Media): Boolean = when (this) {
            PHOTO -> !media.isVideo
            VIDEO -> media.isVideo
            GIF -> media.isGif
            RAW -> media.isRaw
            FAVORITE -> media.isFavorite
        }

        companion object {
            val byWord: Map<String, Kind> = entries.flatMap { kind -> kind.words.map { it to kind } }.toMap()
        }
    }

    /** The searchable text of one item (its file name), in the same normalized form as the query. */
    private class SearchText(media: Media) {
        private val spaced = normalize(media.name)

        // Also without separators, so "beachsunset" or "img0002" still match.
        private val joined by lazy { spaced.replace(" ", "") }

        fun contains(word: String): Boolean = spaced.contains(word) || joined.contains(word)
    }

    companion object {
        const val EXACT = 0
        const val NAME = 1
        const val MEANING = 2
        const val NO_MATCH = Int.MAX_VALUE

        private val SEPARATORS = Regex("[\\s_\\-.,()\\[\\]{}/\\\\+]+")
        private val MARKS = Regex("\\p{Mn}+")

        /** Lower case, no accents, and every separator turned into a single space. */
        fun normalize(text: String): String {
            var s = text.lowercase(Locale.ROOT)
            if (s.any { it.code > 0x7F }) s = MARKS.replace(Normalizer.normalize(s, Normalizer.Form.NFD), "")
            return SEPARATORS.replace(s, " ").trim()
        }

        /** Full and short month names, in English and in the phone's language, to 1..12. */
        private fun monthNames(locale: Locale): Map<String, Int> {
            val names = HashMap<String, Int>()
            for (l in setOf(Locale.ENGLISH, locale)) {
                val symbols = DateFormatSymbols.getInstance(l)
                symbols.months.forEachIndexed { i, name -> if (name.isNotBlank()) names[normalize(name)] = i + 1 }
                symbols.shortMonths.forEachIndexed { i, name ->
                    if (name.isNotBlank()) names[normalize(name)] = i + 1
                }
            }
            names["sept"] = 9
            return names
        }
    }
}
