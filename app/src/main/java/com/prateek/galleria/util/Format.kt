package com.prateek.galleria.util

import com.prateek.galleria.data.settings.Grouping
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}

/** A time down to hundredths of a second, for precise seeking: "1:05.25", "1:02:03.40". */
fun formatPreciseTime(ms: Long): String {
    val safe = ms.coerceAtLeast(0)
    val hundredths = (safe % 1000) / 10
    return String.format(Locale.US, "%s.%02d", formatDuration(safe), hundredths)
}

/** An album's count: "53 Photos · 4 GIFs · 2 Videos", leaving out the kinds it has none of. */
fun mediaCountLabel(photos: Int, gifs: Int, videos: Int): String = buildList {
    if (photos > 0) add(if (photos == 1) "1 Photo" else "$photos Photos")
    if (gifs > 0) add(if (gifs == 1) "1 GIF" else "$gifs GIFs")
    if (videos > 0) add(if (videos == 1) "1 Video" else "$videos Videos")
}.joinToString(" · ")

fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes / 1024.0
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return String.format(Locale.getDefault(), "%.1f %s", value, units[unit])
}

private val dayFormatter = DateTimeFormatter.ofPattern("EEE, d MMM")
private val dayYearFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
private val fullFormatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)

fun epochToLocalDate(ms: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

/** "Today", "Yesterday", "Mon, 3 Nov", or "Mon, 3 Nov 2024" for other years. */
fun dayLabel(date: LocalDate, today: LocalDate): String = when {
    date == today -> "Today"
    date == today.minusDays(1) -> "Yesterday"
    date.year == today.year -> date.format(dayFormatter)
    else -> date.format(dayYearFormatter)
}

/**
 * The date over the Galleria page while scrolling, as its tab shows dates: "Nov 3, 2026" (All
 * and Days), "November 2026" (Months) or "2026" (Years).
 */
fun scrollDateLabel(
    ms: Long,
    grouping: Grouping,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String {
    val date = epochToLocalDate(ms, zone)
    return when (grouping) {
        Grouping.YEAR -> date.year.toString()
        Grouping.MONTH -> date.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
        else -> date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", locale))
    }
}

fun formatDateTime(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(fullFormatter)

private val longDateTimeFormatter = DateTimeFormatter.ofPattern("MMMM d, yyyy 'at' h:mm a", Locale.US)

/** "November 3, 2026 at 6:25 PM". */
fun formatLongDateTime(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(ms).atZone(zone).format(longDateTimeFormatter)

/** A file name cut to its first [length] characters plus "....", or the whole name when it is that short. */
fun shortName(name: String, length: Int = SHORT_NAME_LENGTH): String =
    if (name.length <= length) name else name.take(length) + "...."

/** Dialogs: 12 characters. */
private const val SHORT_NAME_LENGTH = 12

/** The viewer's top bar: 17 characters, then "....". */
const val VIEWER_NAME_LENGTH = 17
