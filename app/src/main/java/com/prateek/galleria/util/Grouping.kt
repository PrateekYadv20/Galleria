package com.prateek.galleria.util

import com.prateek.galleria.data.model.Media
import com.prateek.galleria.data.settings.Grouping
import com.prateek.galleria.data.settings.SortOrder
import com.prateek.galleria.ui.components.GridEntry
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * Puts [media] in display order: sorted by [sort], then (stable) bucketed by [grouping] so each
 * group is contiguous. The grid *and* the viewer use this order, so swiping follows the grid.
 */
fun arrange(
    media: List<Media>,
    sort: SortOrder,
    grouping: Grouping,
    zone: ZoneId = ZoneId.systemDefault(),
): List<Media> {
    val sorted = media.sortedWith(sort.comparator())
    // Date groups are already contiguous when sorting by that same date.
    if (grouping == Grouping.NONE || (grouping.isDate && sort.isDate)) return sorted
    val keyComparator = grouping.keyComparator(sort.descending)
    return sorted
        .map { it to grouping.keyOf(it, sort, zone) }
        .sortedWith { a, b -> keyComparator.compare(a.second, b.second) }
        .map { it.first }
}

/** Inserts a header before each group of an [arrange]d list. */
fun withHeaders(
    arranged: List<Media>,
    sort: SortOrder,
    grouping: Grouping,
    zone: ZoneId = ZoneId.systemDefault(),
): List<GridEntry> {
    if (grouping == Grouping.NONE) return ungrouped(arranged)
    val today = LocalDate.now(zone)
    val out = ArrayList<GridEntry>(arranged.size + arranged.size / 8)
    var current: Any? = null
    for (m in arranged) {
        val key = grouping.keyOf(m, sort, zone)
        if (key != current) {
            current = key
            out += GridEntry.Header(grouping.label(key, today))
        }
        out += GridEntry.Item(m)
    }
    return out
}

/** Timeline default: newest first, a header per day. */
fun groupByDay(media: List<Media>, zone: ZoneId = ZoneId.systemDefault()): List<GridEntry> =
    withHeaders(media, SortOrder(), Grouping.DAY, zone)

fun ungrouped(media: List<Media>): List<GridEntry> = media.map(GridEntry::Item)

val Grouping.isDate: Boolean
    get() = this == Grouping.DAY || this == Grouping.MONTH || this == Grouping.YEAR

private fun Grouping.keyOf(m: Media, sort: SortOrder, zone: ZoneId): Any = when (this) {
    Grouping.NONE -> Unit
    Grouping.DAY -> epochToLocalDate(sort.dateOf(m), zone).toEpochDay()
    Grouping.MONTH -> epochToLocalDate(sort.dateOf(m), zone).let { it.year * 12L + (it.monthValue - 1) }
    Grouping.YEAR -> epochToLocalDate(sort.dateOf(m), zone).year.toLong()
    Grouping.FILE_TYPE -> when {
        m.isGif -> 2
        m.isVideo -> 1
        else -> 0
    }
    Grouping.EXTENSION -> m.name.substringAfterLast('.', "").uppercase(Locale.ROOT)
    Grouping.FOLDER -> m.bucketName
}

private fun Grouping.keyComparator(descending: Boolean): Comparator<Any> = when (this) {
    Grouping.DAY, Grouping.MONTH, Grouping.YEAR -> {
        val c = compareBy<Any> { it as Long }
        if (descending) c.reversed() else c
    }
    Grouping.FILE_TYPE -> compareBy { it as Int }
    Grouping.EXTENSION, Grouping.FOLDER -> Comparator { a, b -> (a as String).compareTo(b as String, ignoreCase = true) }
    Grouping.NONE -> Comparator { _, _ -> 0 }
}

private fun Grouping.label(key: Any, today: LocalDate): String = when (this) {
    Grouping.DAY -> dayLabel(LocalDate.ofEpochDay(key as Long), today)
    Grouping.MONTH -> {
        val k = key as Long
        val year = (k / 12).toInt()
        val month = Month.of((k % 12).toInt() + 1).getDisplayName(TextStyle.FULL, Locale.getDefault())
        if (year == today.year) month else "$month $year"
    }
    Grouping.YEAR -> key.toString()
    Grouping.FILE_TYPE -> when (key as Int) {
        2 -> "GIFs"
        1 -> "Videos"
        else -> "Photos"
    }
    Grouping.EXTENSION -> (key as String).ifEmpty { "Other" }
    Grouping.FOLDER -> key as String
    Grouping.NONE -> ""
}
